# Quickstart : valider la source OSM

## Prérequis

- `brew install osmium-tool` ; JDK 21 ; Node pour le front ; `LLM_BASE_URL` et `LLM_API_KEY` dans `.env`.
- Aucune variable `GOOGLE_PLACES_*`.

## 1. Produire le fichier (récit 4, #12)

```bash
infra/osm/import.sh                       # France : environ 2 min de filtrage après téléchargement
zcat restaurants.geojsonseq.gz | head -1  # en-tête {"osm_timestamp":…}
git status --short                        # le fichier n'apparaît pas
osmium fileinfo -e <extrait>.osm.pbf | grep -i bbox   # couverture : métropole seule (FR-003), à noter ici
```

Attendu : environ 92 700 restaurants (mesure du 2026-12-04), comptage des cuisines affiché.

Import du 2026-12-04 (données 2026-12-03T23:00:51Z) : 92 748 restaurants ; métropole et Corse seulement (lat 41,37 à 51,09, lon -5,10 à 9,56).

## 2. Tests

```bash
mvn -f backend test
npm --prefix frontend test -- --watch=false
```

Couvrent : rayon et ordre sur la fixture Opéra, `Mo-Fr 12:00-14:30` un samedi à 13 h exclu, `PH off` gardé, sans nom exclu, adresse de repli, `diet:*=only`, cuisine hors liste ignorée, aucun `rating`/`summary` envoyé au modèle, fichier absent nommant `OSM_DATA_FILE`, mention OSM sur carte et tuile, itinéraire sur coordonnées.

## 3. Démarrage

```bash
OSM_DATA_FILE=$PWD/restaurants.geojsonseq.gz mvn -f backend spring-boot:run
```

Attendu dans les journaux : date des données et nombre de restaurants chargés. Sans `OSM_DATA_FILE` : échec avec un message qui le nomme.

## 4. Parcours (SC-002, SC-003, SC-005)

`npm --prefix frontend start`, position simulée à l'Opéra (48.8708, 2.3318) :

| Phrase | Attendu | Résultat | Durée |
|---|---|---|---|
| « Je veux manger à opera » (3 essais) | deck non vide, < 20 s en moyenne | 15 cartes, max 932 m, toutes avec adresse | 6,6 / 4,1 / 4,4 s (moyenne 5,0 s) ; navigateur : deck affiché en moins de 8 s |
| « une pizza » | cuisine `pizza` ou nom correspondant | 2 essais : 1 conforme (noms Pizza…) ; 1 NON conforme : le modèle n'a pas passé `cuisines`, 8 des 15 cartes sont des restaurants français, avec une raison inventée (« une pizza française ») | 4,0 s / 4,2 s |
| « végétarien » | `diet:vegetarian=yes/only` seulement | 15 cartes, toutes `diets` ⊇ vegetarian | 3,7 s |
| « pas cher » | aucun restaurant exclu pour le prix | aucun filtre de prix ; mais le modèle a posé `cuisines [french]` et un rayon de 300 m : 9 cartes | 3,9 s |
| phrases de référence des specs 002 et 008 | deck ou « aucun restaurant » justifié | « asiatique et/ou végétarien… » 15 cartes ; « halal près d'Opéra » 13 ; « italien ce soir près de la gare de Lyon » 15 (« ce soir » ignoré, position simulée Opéra) ; « asiatique ou italien, et végétarien » 15 ; « blablabla » : 422 NOT_UNDERSTOOD | 4,7 / 4,6 / 3,5 / 4,3 / 1,0 s |

Sur chaque écran (deck, choix, résultats, itinéraire) : « © OpenStreetMap contributors » visible, lien vers la page de copyright, pas de « Google Maps ».

## 5. Mémoire (SC-004, #16)

Image backend construite, fichier France monté en lecture seule, `-Xmx384m`, 10 recherches enchaînées, puis `docker stats --no-stream` : mémoire résidente < 600 Mo. Noter la mesure dans `docs/deployment.md`.

## Validation T047 (2026-12-06, branche chore/validation-009)

Image backend Docker, `-Xmx384m`, fichier France en lecture seule, vrai modèle, 19 recherches payantes ; front sur le port 4311, position simulée à l'Opéra.

- Démarrage : 89 884 restaurants chargés (2 864 lignes ignorées ; 92 748 annoncés plus haut), 7 s.
- SC-001 : rayon et adresse respectés sur toutes les cartes mesurées ; non vérifié : fermeture au moment visé.
- SC-004 : 310 MiB après 6 recherches, 317 MiB après 19 (< 600 Mo).
- SC-005 : « © OpenStreetMap contributors » sur recto, verso, écran résultats et écran de décision (itinéraire tracé) ; lien `openstreetmap.org/copyright` (`_blank`), cible 166 x 24 px ; aucun « Google » dans le texte. Défauts : « 1 min à pied · 70 m » recouvre l'attribution de la carte sur l'écran résultats ; pastille verte vide sur le recto.
- SC-006 : aucun appel Google ; non vérifié côté réseau.
- Non vérifié : tests §2, tuile de la liste, clic réel sur « Itinéraire ».
