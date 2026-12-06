# Plan d'implémentation : source de restaurants OpenStreetMap importée

**Branche** : `docs/009-recherche` | **Date** : 2026-12-04 | **Spec** : [spec.md](spec.md)

**Entrée** : `specs/009-osm-place-source/spec.md`, issues #12 à #16 et #18, port `PlaceSource` de la PR #20 (`origin/feat/place-source`), `OsmOpeningHours` et `OsmRestaurantMapper` de `83d2caf^`.

**Statut** : brouillon. `/speckit-tasks` attend les réponses aux questions ouvertes (fin du document).

## Résumé

Le port `PlaceSource` de la PR #20 reçoit un seul adaptateur, `OsmPlaceSource`, qui lit au démarrage un fichier GeoJSONSeq gzippé produit hors serveur par `infra/osm/import.sh`, garde la liste des restaurants en mémoire et répond par un parcours linéaire (boîte englobante, puis distance). Le reste de la chaîne ne change pas : outil `search_restaurants` du modèle, `RestaurantFilters`, `CriteriaMatcher`, `DeckSelector`. L'outil perd `price_levels` et gagne `cuisines` (liste fermée) ; l'adaptateur filtre sur la cuisine et met en tête les noms qui correspondent à la demande. La mention ODbL passe par le champ existant `attributions`. Google Places est supprimé (back et front), sauf le lien d'itinéraire sans API.

## Contexte technique

**Langage/Version** : Java 21 (back), TypeScript / Angular 22 (front), existants.

**Dépendances principales** : Spring Boot 4.1.1, Jackson 3 (`tools.jackson`) pour lire les lignes GeoJSON, `java.util.zip.GZIPInputStream`. **Aucune nouvelle dépendance** Maven ou npm. Hors dépôt, sur le poste du développeur : `curl`, `osmium-tool` (`brew install osmium-tool`), `gzip`, `grep`.

**Stockage** : un fichier `.geojsonseq.gz` non versionné, chargé en mémoire au démarrage (FR-014). Pas de base, pas de SQLite (research.md, recommandation du spike).

**Tests** : JUnit 5 + Mockito (back), Vitest (front). Petite fixture réelle dans `backend/src/test/resources/osm/`.

**Plateforme cible** : conteneur `eclipse-temurin:21-jre` ARM64, `-Xmx384m`. Aucun serveur aujourd'hui : mesures en local (SC-004).

**Type de projet** : application web (back `backend/`, front `frontend/`).

**Objectifs de performance** : SC-003 (< 20 s jusqu'à la première carte, dominé par le modèle) ; chargement du fichier mesuré à 1,5 s pour la France dans le spike.

**Contraintes** : heap 384 Mo, mémoire résidente < 600 Mo après 10 recherches (SC-004) ; index France mesuré à environ 51 Mo dans un programme seul, à revérifier dans le service (#13, #16).

**Volume** : 92 748 restaurants (France) ; jusqu'à environ 4 000 dans le rayon maximal à l'Opéra.

## Vérification de la constitution

| Principe | Statut |
|---|---|
| I. Spec Kit | Spec validée le 2026-12-04, plan en cours. |
| II. Tests d'abord | Chaque étape commence par ses tests (voir « Ordre de réalisation »). |
| III. Ne jamais deviner | Valeurs non fixées par la spec rendues en questions, avec proposition. Rien n'est codé avant réponse. |
| IV. DRY | Réutilise `OsmOpeningHours` et la logique de `OsmRestaurantMapper` (83d2caf^), `RestaurantFilters`, `CriteriaMatcher`, `DeckSelector`, `DataProvider`/`attributions` et leur rendu sur la carte du deck. Supprime Google Places, `price_levels`, le libellé « Google Maps ». |
| V. Langue | Docs en français, code en anglais. |

Aucune violation : pas de tableau de complexité. Revérifié après la phase 1 : inchangé.

## Structure

### Documentation

```text
specs/009-osm-place-source/
├── spec.md, research.md (spike + décisions du plan), research-prix-notes.md
├── plan.md                     # ce fichier
├── data-model.md
├── quickstart.md
└── contracts/
    ├── fichier-osm.md          # format du fichier importé
    └── search-api.md           # écarts de POST /api/search et de l'outil du modèle
```

### Code touché

```text
infra/osm/import.sh                                   # nouveau (#12)
.gitignore                                            # *.geojsonseq.gz (#12)
backend/src/main/java/hr/emocio/recoresto/search/
├── osm/OsmPlaceSource.java                           # nouveau : chargement + recherche (#13)
├── osm/OsmRestaurantMapper.java                      # restauré de 83d2caf^, adapté au GeoJSON (#13)
├── osm/OsmOpeningHours.java                          # restauré de 83d2caf^, sans changement de règle (#13)
├── config/OsmProperties.java                         # nouveau : osm.data-file (#13)
├── restaurant/PlaceQuery.java                        # - priceLevels, + cuisines (#14)
├── restaurant/RestaurantFilters.java                 # adresse toujours présente : règle inchangée (#13)
├── config/ToolSearchProperties.java                  # + cuisines (#14)
├── SearchService.java                                # outil, prompt, plus de tri par distance (#14)
└── google/*, api/PhotoController.java, config/GooglePlacesProperties.java   # supprimés (#13, #18)
backend/src/main/resources/application.yml            # osm.data-file, max-radius 2500, cuisines ; - google-places
backend/src/test/resources/osm/opera.geojsonseq.gz    # fixture réelle (#12)
frontend/src/app/
├── deck/swipe-card/swipe-card.component.html         # - « Google Maps », - photoAttributions (#15, #18)
├── deck/deck.texts.ts                                # - googleMaps (#15)
├── restaurant/restaurant-tile/…component.html        # + mention attributions (#15)
├── placeholders/route-placeholder.component.ts       # + mention, si Q4 = oui (#15)
├── restaurant/google-maps.ts                         # coordonnées sans addr:* (#15)
└── search/search-result.ts, restaurant/restaurant.ts, search/deck-input.ts   # - photoAttributions, photoSourceUri (#18)
docker-compose.yml, .env.example, .github/workflows/deploy.yml, docs/deployment.md   # #16, #18
```

**Structure retenue** : paquet `search/osm/` à côté de `search/google/` (back par domaine), qui disparaît. Front inchangé dans son découpage.

## Décisions de conception

Détail et raisons : research.md, section « Décisions du plan ».

1. **Un seul adaptateur, pas de flag.** `OsmPlaceSource` est l'unique `PlaceSource` dès #13 ; `GooglePlaceSource` et son test sont supprimés dans la même PR (deux beans `PlaceSource` ne peuvent pas coexister). Le mode `PLACES_SOURCE=osm` de l'issue #13 est abandonné (spec : « aucun flag »). Le reste de Google part en #18.
2. **Une classe pour l'index et la recherche.** `OsmPlaceSource` charge le fichier dans son constructeur (liste de `Restaurant` prêts, sans distance) et parcourt la liste à chaque recherche. Pas de grille ni d'`OsmPlaceIndex` séparé : 92 748 comparaisons de coordonnées par recherche coûtent quelques millisecondes (à confirmer par le test de #16).
3. **Fichier** : GeoJSONSeq gzippé tel que produit par `osmium export`, précédé d'une ligne d'en-tête portant la date des données (FR-018). Format : contracts/fichier-osm.md.
4. **Démarrage** : fichier absent, illisible ou sans en-tête : exception au démarrage avec un message qui nomme `OSM_DATA_FILE` (FR-016). Le test de contexte Spring pointe sur la fixture.
5. **Adresse** : construite par le back (le contrat 008 exige `address`) : `addr:*` présents dans l'ordre « numéro rue, code postal ville », sinon « lat, lon » à 5 décimales (FR-007). `RestaurantFilters.hasAddress` reste vrai pour tout restaurant OSM.
6. **Itinéraire** : `googleMapsRouteUrl` vise `lat,lon` quand l'adresse est le repli de coordonnées (reconnu à son format), sinon « nom, adresse » comme aujourd'hui. Voir Q3.
7. **Cuisine et nom** (#14) : l'outil reçoit `cuisines` (énumération = liste fermée de `application.yml`) ; valeurs hors liste ignorées. L'adaptateur garde un restaurant si une valeur de son tag `cuisine` (séparé par `;`) est demandée ou si son nom correspond ; puis met en tête, par distance, ceux dont le nom correspond aux mots de `query`, puis les autres par distance. `SearchService` ne trie plus par distance (la source donne l'ordre). Règle de correspondance : Q2.
8. **Prix** : `price_levels`, `PlaceQuery.PRICE_LEVELS` et les consignes de budget du prompt sont retirés (FR-010). Le champ `priceLevel` reste dans le contrat, toujours absent.
9. **Régimes** : `diet:<régime>=yes` ou `only` (FR-011) ; `CriteriaMatcher` inchangé.
10. **Attribution** : chaque restaurant porte `attributions: [{provider: "© OpenStreetMap contributors", providerUri: "https://www.openstreetmap.org/copyright"}]`, déjà rendu sur la carte du deck ; ajouté à la tuile (choix, résultats, carte MapLibre comprise). Pas de champ `source`.
11. **Photo** : le tag `image` n'est plus lu (l'ancien mapper le prenait) ; photo seulement par l'enrichissement 007, déjà déclenché pour `website` sans `photoUrl`.
12. **Nettoyage #18** : `Place` perd les champs propres à Google (`isRestaurant`, `closed`, `rating`, `reviews`, `summary`) ; s'il ne reste que `restaurant`, `PlaceSource` renvoie directement des `Restaurant` et `Place` disparaît. `forModel` n'envoie plus que nom, cuisine, distance, régimes.

## Flux d'une recherche

1. `SearchService` appelle le modèle avec l'outil `search_restaurants` (`query`, `cuisines`, `open_at`, `radius_m`, `walking_minutes`, `diets`).
2. Arguments vérifiés : cuisines hors liste retirées, rayon ramené entre 300 et 2 500 m.
3. `OsmPlaceSource.search(PlaceQuery)` : boîte englobante, distance ≤ rayon, filtre cuisine/nom, tri (nom correspondant d'abord, puis distance), `withLocation(location, distance)`.
4. `RestaurantFilters` (ouvert au moment visé, régimes), `DeckSelector` (une carte par chaîne, 20 candidats au plus pour le modèle).
5. Le modèle classe ; la réponse garde la forme actuelle (contracts/search-api.md).

## Ordre de réalisation

Tests d'abord à chaque étape. Les étapes 3 et 4 peuvent avancer en parallèle une fois l'étape 2 fusionnée.

1. **PR #20** (port `PlaceSource`) fusionnée : prérequis.
2. **#12 Import** : `infra/osm/import.sh` (téléchargement, `tags-filter`, `export`, filtre `amenity=restaurant`, en-tête, gzip, comptage des cuisines), `.gitignore`, fixture `opera.geojsonseq.gz`. Le développeur valide la liste des cuisines (bloque l'étape 4).
3. **#13 Source** : `OsmOpeningHours` et ses tests restaurés ; `OsmRestaurantMapper` adapté (GeoJSON, centre d'emprise, sans nom exclu, adresse de repli, `only`, téléphone et site avec repli `contact:*`, attribution) ; `OsmPlaceSource` ; `OsmProperties` ; suppression de `GooglePlaceSource` ; `max-radius-meters: 2500` ; date des données journalisée.
4. **#14 Outil** : `cuisines` dans l'outil et `PlaceQuery`, retrait des prix, prompt, filtre et tri dans l'adaptateur, plus de tri dans `SearchService` ; tests avec réponses de modèle enregistrées.
5. **#15 Front** : retrait de « Google Maps », mention sur la tuile (et l'écran d'itinéraire selon Q4), itinéraire sur coordonnées ; vérification que l'enrichissement part pour un restaurant OSM avec site.
6. **#16 Déploiement** : volume en lecture seule et `OSM_DATA_FILE` dans `docker-compose.yml`, procédure dans `docs/deployment.md`, mesure SC-004 en local.
7. **#18 Retrait de Google** : `google/*`, `PhotoController`, `GooglePlacesProperties`, `google-places` de `application.yml`, `GOOGLE_PLACES_*` (`.env.example`, `deploy.yml`), `photoAttributions`/`photoSourceUri` (back et front), nettoyage de `Place` ; `.env.example` perd aussi ses lignes `OVERPASS_*` périmées.

## Risques

- **Heap** : une entrée `Restaurant` avec ses horaires analysés pèse peut-être plus que les 575 o du spike ; mesurer dès #13 (`MemoryMXBean` après chargement de la France) avant #16.
- **Réponse `includeZone`** : la zone peut contenir plus d'un millier de restaurants ; le front ne l'utilise pas aujourd'hui.
- **Fixture réelle** : données ODbL versionnées dans un dépôt ; les obligations au-delà de l'attribution ne sont pas étudiées (hypothèse de la spec).
- **Mention sur la carte MapLibre** : la mention d'OpenFreeMap est repliée par défaut ; la mention de la tuile couvre l'écran, à confirmer (Q4).
- **Couverture de `france-latest`** : outre-mer exclu à vérifier à l'import (quickstart).
- Valeurs non vérifiées : temps de parcours linéaire, mémoire résidente, comportement de Google Maps avec `destination=lat,lon`.

## Questions ouvertes

Chacune avec la proposition retenue par défaut dans ce plan.

- **Q1 – Taille de la liste fermée des cuisines (FR-012).** « Les valeurs les plus fréquentes » : combien ? Proposition : les 30 premières valeurs du comptage France (après découpage sur `;`), puis validation à la main.
- **Q2 – Correspondance de nom (récit 3).** Décision du développeur (2026-12-06) : nom et mots mis en minuscules et sans accents, tout caractère autre qu'une lettre ou un chiffre lu comme une espace ; un mot correspond s'il **commence** un mot du nom (« asian » ne trouve pas « Caucasian » ; « pizz » trouve « Pizzeria »). Seuls les mots de `query` de 4 lettres ou plus comptent ; « restaurant » est ignoré. Le filtre cuisine-ou-nom cherche, pour chaque cuisine demandée, la valeur (`_` remplacé par une espace : `steak_house` = l'expression « steak house ») et les mots français de `search.tool.cuisine-words` (`application.yml`, ex. `pizza` : `pizz` ; `italian` : `italien`, `trattoria`), en plus de la valeur anglaise.
- **Q3 – Itinéraire sans `addr:*`.** Proposition (conforme à la spec) : le front reconnaît l'adresse de repli à son format « nombre à 5 décimales, nombre à 5 décimales » et vise les coordonnées. Plus simple : viser toujours les coordonnées (une ligne, plus précis pour un point OSM), mais cela change le comportement actuel pour les restaurants avec adresse : à accepter ou refuser.
- **Q4 – Écrans à attribuer (FR-013).** Proposition : carte du deck (existant), tuile des écrans « choix » et « résultats » (qui contient la carte MapLibre), et l'écran d'itinéraire provisoire, qui affiche le nom du restaurant. La mention repliée de MapLibre est gardée telle quelle.
- **Q5 – Adresse partielle (FR-007).** Proposition : même forme que l'ancien mapper, « numéro rue, code postal ville », en sautant les parties absentes (« 75002 Paris », « Rue X, Paris ») ; les autres `addr:*` (`addr:place`, `addr:suburb`…) ne sont pas lus.
- **Q6 – Emplacement du fichier en déploiement (#16).** Proposition : `./osm/restaurants.geojsonseq.gz` à côté de `docker-compose.yml`, monté en `/data/restaurants.geojsonseq.gz:ro`, `OSM_DATA_FILE=/data/restaurants.geojsonseq.gz`.
- **Q7 – Fixture de test (#12).** Proposition : extrait réel d'un rayon de 500 m autour de l'Opéra (48.8708, 2.3318) à la date de l'import ; les cas absents de l'extrait (horaires `Mo-Fr 12:00-14:30`, `PH off`, sans nom, surface) sont écrits en ligne dans les tests unitaires.
- **Q8 – Issues à mettre à jour.** #13 cite `PLACES_SOURCE=osm` et `OsmPlaceIndex` ; #14 dit « Google continue d'utiliser `query` » ; #15 lit un champ `source`. Ce plan les abandonne : corriger le texte des issues ?
