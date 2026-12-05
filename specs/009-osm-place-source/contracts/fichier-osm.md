# Contrat : fichier de restaurants OSM

Produit par `infra/osm/import.sh` sur le poste du développeur, lu par `OsmPlaceSource` au démarrage. Non versionné (`*.geojsonseq.gz` dans `.gitignore`), sauf la fixture de test.

## Forme

Fichier gzip, texte UTF-8, une valeur JSON par ligne.

Ligne 1, en-tête obligatoire :

```json
{"osm_timestamp":"2026-12-03T23:00:51Z"}
```

`osm_timestamp` : `osmosis_replication_timestamp` de l'extrait Geofabrik (`osmium fileinfo -g header.option.osmosis_replication_timestamp`). Journalisé au démarrage (FR-018).

Lignes suivantes : sortie de `osmium export -f geojsonseq -a type,id --geometry-types=point,polygon`, ne gardant que les lignes contenant `"amenity":"restaurant"`. Exemple :

```json
{"type":"Feature","geometry":{"type":"Point","coordinates":[2.3318,48.8708]},"properties":{"@type":"node","@id":123,"amenity":"restaurant","name":"…","cuisine":"pizza"}}
```

La ligne peut commencer par le séparateur RS (`0x1E`) de la RFC 8142 selon la version d'osmium : le lecteur l'ignore.

## Lecture

- Fichier absent, illisible, non gzip, première ligne sans `osm_timestamp`, ou aucun restaurant chargé : échec du démarrage, message nommant `OSM_DATA_FILE`.
- Ligne illisible ou élément sans nom, sans `amenity=restaurant` ou sans coordonnées valides : ignoré, compté dans un journal de démarrage.
- Géométrie `Point` : ses coordonnées. `Polygon` / `MultiPolygon` : centre de la boîte englobante.
- Les coordonnées GeoJSON sont `[longitude, latitude]`.

## Script `infra/osm/import.sh`

Entrée : URL ou chemin d'un extrait `.osm.pbf` (par défaut `https://download.geofabrik.de/europe/france-latest.osm.pbf`). Sortie : `restaurants.geojsonseq.gz` et, sur la sortie standard, le nombre de restaurants et le comptage des valeurs de `cuisine` (découpées sur `;`), du plus fréquent au moins fréquent.

Outils : `curl -C -`, `osmium`, `grep`, `gzip`. Le filtrage se fait hors du serveur (research.md, « Import »).
