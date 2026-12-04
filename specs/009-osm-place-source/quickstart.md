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
| « Je veux manger à opera » (3 essais) | deck non vide, < 20 s en moyenne | | |
| « une pizza » | cuisine `pizza` ou nom correspondant | | |
| « végétarien » | `diet:vegetarian=yes/only` seulement | | |
| « pas cher » | aucun restaurant exclu pour le prix | | |
| phrases de référence des specs 002 et 008 | deck ou « aucun restaurant » justifié | | |

Sur chaque écran (deck, choix, résultats, itinéraire) : « © OpenStreetMap contributors » visible, lien vers la page de copyright, pas de « Google Maps ».

## 5. Mémoire (SC-004, #16)

Image backend construite, fichier France monté en lecture seule, `-Xmx384m`, 10 recherches enchaînées, puis `docker stats --no-stream` : mémoire résidente < 600 Mo. Noter la mesure dans `docs/deployment.md`.
