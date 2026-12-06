# Tâches : source de restaurants OpenStreetMap importée

**Entrée** : `specs/009-osm-place-source/` (spec, plan, data-model, contracts, quickstart). Les propositions Q1 à Q8 de plan.md sont validées.

**Tests** : d'abord, et vus échouer avant l'implémentation (constitution II).

**Découpage** : une phase et une PR par issue. `[P]` = parallélisable avec les autres `[P]` voisines (fichiers distincts). `[USn]` = récit de spec.md.

**Chemins abrégés** : `search/…` = `backend/src/main/java/hr/emocio/recoresto/search/…` ; `search-test/…` = `backend/src/test/java/hr/emocio/recoresto/search/…` ; `app/…` = `frontend/src/app/…`.

## Phase 1 : prérequis

- [ ] T001 Faire fusionner la PR #20 (port `PlaceSource`, `origin/feat/place-source`) avec l'accord du développeur, puis partir de `main` à jour (`search/restaurant/PlaceSource.java` présent)
- [ ] T002 [P] Aligner le texte des issues #13, #14, #15 et #18 sur le plan (Q8) : pas de `PLACES_SOURCE` ni d'`OsmPlaceIndex`, pas de champ `source`, lien d'itinéraire conservé

## Phase 2 : #12, import (US4, bloquant)

**But** : produire le fichier de `contracts/fichier-osm.md`. **Test indépendant** : lancer le script sur un petit extrait, contrôler le contenu et `git status`.

- [ ] T003 [US4] Écrire le test `infra/osm/import.test.sh` (petite entrée construite avec `osmium`, avec `osmosis_replication_timestamp`) : en-tête `osm_timestamp` en ligne 1, seuls les `amenity=restaurant` (nœuds référencés exclus), comptage des cuisines découpé sur `;` et trié ; le voir échouer
- [ ] T004 [US4] Écrire `infra/osm/import.sh` selon `contracts/fichier-osm.md` (URL ou chemin en entrée, France par défaut, `curl -C -`, sortie `restaurants.geojsonseq.gz`, nombre de restaurants et comptage des cuisines) ; un échec d'une étape ne laisse pas de fichier de sortie partiel
- [ ] T005 [P] [US4] Ignorer `*.geojsonseq.gz` dans `.gitignore`, avec l'exception `!backend/src/test/resources/osm/*.geojsonseq.gz`
- [ ] T006 [US4] Produire `backend/src/test/resources/osm/opera.geojsonseq.gz` : extrait réel, 500 m autour de 48.8708, 2.3318 (Q7), avec en-tête
- [ ] T007 [P] [US4] Documenter la commande d'import et ses prérequis dans `docs/deployment.md`
- [ ] T008 [US4] Lancer l'import France ; noter dans `specs/009-osm-place-source/quickstart.md` le nombre de restaurants et la couverture (métropole seule, FR-003)
- [ ] T009 [US4] **Validation du développeur** : les 30 premières valeurs de `cuisine` de T008, revues à la main (Q1, FR-012). Bloque la phase 4

## Phase 3 : #13, adaptateur OSM (US1, MVP)

**But** : un deck issu du fichier, sans Google. **Test indépendant** : recherche à l'Opéra sur la fixture, comparée à son contenu.

### Tests

- [ ] T010 [P] [US1] Restaurer `search-test/osm/OsmOpeningHoursTest.java` depuis `83d2caf^` ; ajouter `Mo-Fr 12:00-14:30` un samedi à 13 h (fermé) et `PH off` (inconnu)
- [ ] T011 [P] [US1] Restaurer `search-test/osm/OsmRestaurantMapperTest.java` depuis `83d2caf^`, adapté au GeoJSON : champs de `data-model.md` (Restaurant), sans nom ou coordonnées invalides exclu, centre d'emprise `Polygon`/`MultiPolygon`, adresse complète, partielle et repli à 5 décimales (Q5), `diet:*=only`, replis `contact:*`, site refusé par `WebsiteAddress`, tag `image` ignoré, attribution
- [ ] T012 [P] [US1] Écrire `search-test/osm/OsmPlaceSourceTest.java` : rayon et ordre par distance sur la fixture, `placeId` distincts, RS `0x1E` ignoré, ligne illisible ignorée ; fichier vide, absent, non gzip, sans en-tête ou réglage vide : échec nommant `OSM_DATA_FILE` ; date des données journalisée
- [ ] T013 [P] [US1] Dans `backend/src/test/java/hr/emocio/recoresto/RecoRestoApplicationTests.java`, pointer `osm.data-file` sur la fixture et démarrer sans clé Google ; dans `search-test/config/ToolSearchPropertiesTest.java`, rayon maximal 2500

### Implémentation

- [ ] T014 [P] [US1] Restaurer `search/osm/OsmOpeningHours.java` depuis `83d2caf^`, sans changement de règle
- [ ] T015 [US1] Restaurer `search/osm/OsmRestaurantMapper.java` depuis `83d2caf^` et l'adapter : `data-model.md` `Restaurant.name`, `Restaurant.location`, `Restaurant.cuisine`, `Restaurant.diets`, `Restaurant.openingHours`, `Restaurant.address`, `Restaurant.phone`, `Restaurant.website`, `Restaurant.placeId`, `Restaurant.attributions` ; site validé par `WebsiteAddress` comme dans `GooglePlaceMapper`
- [ ] T016 [US1] Créer `search/config/OsmProperties.java` (l'enregistrer comme les autres propriétés), `osm.data-file` et `search.tool.max-radius-meters` dans `backend/src/main/resources/application.yml` (`data-model.md`, Configuration), `OSM_DATA_FILE` dans `.env.example`
- [ ] T017 [US1] Créer `search/osm/OsmPlaceSource.java` : chargement au constructeur, journal (date, nombre chargés et ignorés), boîte englobante puis distance, `withLocation`, `Place` rempli selon `data-model.md` (Place) ; supprimer `search/google/GooglePlaceSource.java` et `search-test/google/GooglePlaceSourceTest.java`
- [ ] T018 [US1] `mvn -f backend test` ; démarrer sur le fichier France avec `-Xmx384m` et noter dans `research.md` le heap retenu après chargement (`MemoryMXBean`) et la durée de chargement. Si le heap ne tient pas, s'arrêter et demander

**Point de contrôle** : MVP local. Le déploiement ne démarre pas avant la phase 6 (#16). La mention OSM n'est complète qu'après la phase 5 (#15) : ne pas déployer entre-temps.

## Phase 4 : #14, cuisines et candidats (US3)

**Dépend de** : #13 et T009. **Test indépendant** : réponses de modèle enregistrées, sur un fichier connu.

### Tests

- [x] T019 [P] [US3] Dans `search-test/osm/OsmPlaceSourceTest.java` : filtre cuisine (OU, valeurs `a;b`) ou nom, correspondance Q2 (casse, accents, 4 lettres, `restaurant` ignoré, `_`), noms correspondants en tête puis distance, sans filtre par le nom seul quand `cuisines` est vide, régime `only`
- [x] T020 [P] [US3] Dans `search-test/SearchServiceTest.java` : `cuisines=["pizza"]`, `["inventee"]` ignorée, plus de `price_levels` (« pas cher » n'exclut rien), ordre de la source conservé, rayon borné à 300-2500, candidats sans `rating`, `reviews`, `summary`, `price`
- [x] T021 [P] [US3] Dans `search-test/config/ToolSearchPropertiesTest.java` : liste `cuisines` chargée

### Implémentation

- [x] T022 [US3] Remplacer `priceLevels`/`PRICE_LEVELS` par `cuisines` dans `search/restaurant/PlaceQuery.java` (`data-model.md`, `PlaceQuery.cuisines`) ; ajouter `cuisines` à `search/config/ToolSearchProperties.java` et `search.tool.cuisines` (liste de T009) à `backend/src/main/resources/application.yml`
- [x] T023 [US3] Filtre et tri dans `search/osm/OsmPlaceSource.java` (règle Q2)
- [x] T024 [US3] Dans `search/SearchService.java` : outil, description, prompt et `forModel` selon `contracts/search-api.md`, retrait des prix et du tri par distance ; `mvn -f backend test`

## Phase 5 : #15, front (US2)

**Dépend de** : #13 pour la fusion (retirer « Google Maps » avant laisserait des données Google sans mention). Le code peut avancer en parallèle dès maintenant. **Test indépendant** : deck d'un fichier connu, chaque écran contrôlé.

### Tests

- [x] T025 [P] [US2] `app/deck/swipe-card/swipe-card.component.spec.ts` : mention et lien OSM sur le recto et le verso, pas de « Google Maps », ni note ni prix inventés
- [x] T026 [P] [US2] `app/restaurant/restaurant-tile/restaurant-tile.component.spec.ts` : mention et lien sur la tuile, avec carte, photo et détail ouvert
- [x] T027 [P] [US2] `app/placeholders/route-placeholder.component.spec.ts` : mention et lien
- [x] T028 [P] [US2] `app/restaurant/google-maps.spec.ts` : `destination=lat,lon` si l'adresse est le repli à 5 décimales (négatifs compris), sinon « nom, adresse » (Q3)
- [x] T029 [P] [US2] Vérifier par un test, à côté du déclencheur existant de la spec 007, qu'un restaurant avec `website` et sans `photoUrl` demande l'enrichissement ; l'ajouter s'il manque (il peut passer d'emblée)

### Implémentation

- [x] T030 [US2] `app/deck/swipe-card/swipe-card.component.{html,css,ts}` et `app/deck/deck.texts.ts` : retirer `googleMaps`, mention `attributions` sur le recto et le verso (FR-013), sans dupliquer le gabarit
- [x] T031 [P] [US2] Mention `attributions` dans `app/restaurant/restaurant-tile/` (couvre choix et résultats, carte comprise)
- [x] T032 [P] [US2] Mention dans `app/placeholders/route-placeholder.component.ts`
- [x] T033 [P] [US2] Repli sur coordonnées dans `app/restaurant/google-maps.ts`
- [x] T034 [US2] `npm --prefix frontend test -- --watch=false` et `npm --prefix frontend run build` ; vérifier la forme de la mention sur openstreetmap.org/copyright

## Phase 6 : #16, déploiement (US4)

**Dépend de** : #13. Pas de test automatisé : la vérification est la procédure elle-même.

- [x] T035 [US4] Dans `docker-compose.yml` : monter `./osm/restaurants.geojsonseq.gz` en `/data/restaurants.geojsonseq.gz:ro` et définir `OSM_DATA_FILE` (Q6) ; vérifier `-Xmx384m`
- [x] T036 [P] [US4] Décrire dans `docs/deployment.md` la copie du fichier et sa mise à jour (redémarrage, sans reconstruire l'image)
- [x] T037 [US4] En local : suivre la procédure avec un second fichier, vérifier la nouvelle date dans les journaux sans reconstruction ; 10 recherches puis `docker stats --no-stream` (SC-004, < 600 Mo), mesure notée dans `docs/deployment.md`

## Phase 7 : #18, retrait de Google (US1, US2)

**Dépend de** : #13, #14, #15, #16 fusionnées.

### Tests d'abord (adapter, puis voir échouer à la compilation ou à l'assertion)

- [ ] T038 [P] `search-test/api/SearchControllerTest.java` : contrat sans `photoAttributions`/`photoSourceUri`, textes Google retirés
- [ ] T039 [P] Adapter à `Restaurant` seul (si `Place` disparaît) `search-test/SearchServiceTest.java`, `search-test/restaurant/*Test.java`, `search-test/criteria/CriteriaMatcherTest.java`, `search-test/osm/OsmPlaceSourceTest.java`
- [ ] T040 [P] Retirer ces champs des `*.spec.ts` de `frontend/src/app/`

### Implémentation

- [ ] T041 Supprimer `search/google/`, `search/api/PhotoController.java`, `search/config/GooglePlacesProperties.java`, `search/restaurant/Attribution.java`, leurs tests, `backend/dev/google-places-fixture.json` et la section `google-places` de `application.yml`
- [ ] T042 Retirer `photoAttributions`/`photoSourceUri` de `search/restaurant/Restaurant.java` (`data-model.md`, `Restaurant.photoAttributions`, `Restaurant.photoSourceUri`) ; réduire `Place` (`data-model.md`, Place) dans `search/restaurant/`, `search/criteria/CriteriaMatcher.java`, `search/SearchService.java`, `search/osm/OsmPlaceSource.java` ; mettre à jour les commentaires qui citent Google
- [ ] T043 [P] Retirer ces champs de `app/search/search-result.ts`, `app/restaurant/restaurant.ts`, `app/search/deck-input.ts`, `app/deck/swipe-card/` (dont `data-testid="google-attribution"`)
- [ ] T044 [P] Retirer `GOOGLE_PLACES_*` et les lignes `OVERPASS_*` de `.env.example`, `GOOGLE_PLACES_*` de `.github/workflows/deploy.yml` et `docs/deployment.md`
- [ ] T045 [P] Remplacer Google Places par OpenStreetMap dans `docs/mentions-legales.md` et `CLAUDE.md`, après accord du développeur pour ces deux textes
- [ ] T046 Vérifier : tests back et front, build front, `grep -ri google backend/src/main` (restent seulement le lien d'itinéraire et les domaines `google.*` de la liste des chaînes), démarrage sans `GOOGLE_PLACES_API_KEY`

## Phase 8 : validation finale

- [ ] T047 Dérouler `specs/009-osm-place-source/quickstart.md` (SC-001 à SC-003, SC-005, SC-006) et y noter résultats et durées

## Dépendances et parallélisme

```text
PR #20 -> #12 -> #13 -> #14 (aussi après T009) -.
                    |-> #15 ---------------------+-> #18 -> T047
                    '-> #16 ---------------------'
```

- Après #13 : #14 (back), #15 (front) et #16 (infra) en parallèle. #14 et #16 ne partagent aucun fichier ; #16, #12 et #18 touchent `docs/deployment.md`.
- #15 peut se coder dès le début (contrat fixé), mais fusionne après #13.
- #14 ne démarre pas en même temps que #13 : même adaptateur.
- Dans une phase : les tests `[P]` ensemble (T010-T013, T019-T021, T025-T029, T038-T040), puis l'implémentation.

## Stratégie

MVP = #12 + #13 (US1), validé en local. US1 et US2 (P1) sont toutes deux requises avant tout déploiement.
