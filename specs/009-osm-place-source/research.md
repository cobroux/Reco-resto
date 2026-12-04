# Recherche : source OSM importée (spike #8)

Mesures du 2026-12-04. Extraits Geofabrik `ile-de-france-latest` et `france-latest`, données OSM au `2026-12-03T23:00:51Z`, MD5 vérifiés contre les fichiers `.md5` de Geofabrik.

Machine : Mac ARM64, 8 cœurs, 8 Gio. osmium 1.19.1 (libosmium 2.23.1), Temurin 25.0.4 (compilation `--release 21`), SQLite 3.51.0.

## Commandes

```bash
brew install osmium-tool
curl -sSfL -C - -o <data>/<zone>.osm.pbf https://download.geofabrik.de/europe/france-latest.osm.pbf   # idem france/ile-de-france-latest
osmium tags-filter -O -o <zone>.filtered.osm.pbf <data>/<zone>.osm.pbf nwr/amenity=restaurant
osmium export -O -f geojsonseq -a type,id --geometry-types=point,polygon -o <zone>.raw.geojsonseq <zone>.filtered.osm.pbf
grep -a '"amenity":"restaurant"' <zone>.raw.geojsonseq > <zone>.geojsonseq   # retire les nœuds seulement référencés
python3 -I stats.py <zone>.geojsonseq <zone>.sqlite
java -Xmx384m -XX:+UseSerialGC Idx <zone>.geojsonseq compact|alltags
```

`stats.py`, `Idx.java` et `Hours.java` sont des programmes jetables, hors dépôt (`/private/tmp/claude-501/s/986003989264/scratchpad/code`, effaçable au redémarrage).

## Volumes

| | Île-de-France | France |
|---|---|---|
| Extrait `.osm.pbf` | 341 Mo | 5,13 Go |
| PBF filtré | 1,2 Mo | 7,6 Mo |
| Restaurants (`amenity=restaurant`) | **17 610** | **92 748** |
| GeoJSONSeq | 7,1 Mo | 38,2 Mo |
| SQLite + R-tree (après `VACUUM`) | **2,7 Mo** | **14,3 Mo** |
| SQLite compressé (gzip) | 1,3 Mo | 6,9 Mo |
| Tags en JSON, moyenne par restaurant | 254 o | 247 o |

## Part de chaque tag

| Tag | Île-de-France | France |
|---|---|---|
| `name` | 98,3 % | 96,9 % |
| `opening_hours` | 45,2 % | 35,4 % |
| `addr:street` | 38,5 % | 35,8 % |
| au moins un `addr:*` | 41,6 % | 39,3 % |
| `website` | 29,3 % | 28,1 % |
| `website` ou `contact:website` | 32,9 % | 32,0 % |
| `cuisine` | 66,2 % | 54,5 % |
| `diet:*` | 11,5 % | 9,0 % |
| `phone` ou `contact:phone` | 42,9 % | 44,0 % |

`OsmOpeningHours` (version de `83d2caf^`) lit 7 090 des 7 958 valeurs en IDF (89 %, soit 40 % des restaurants) et 28 836 des 32 816 valeurs non vides en France (88 %, soit 31 % des restaurants).

## Trois zones

Distance au centre du point (ou du centre de l'emprise pour les surfaces). **Les centres de Lyon et de la petite ville, et leurs rayons, sont des choix du spike, non validés.**

| | Opéra, 1 km (48.8708, 2.3318) | Lyon Presqu'île, 1 km (45.7640, 4.8357) | Uzès, 2,5 km (44.0121, 4.4196) |
|---|---|---|---|
| Restaurants | 928 | 535 | 30 |
| `opening_hours` | 44,8 % | 66,9 % | 23,3 % |
| horaires lisibles par `OsmOpeningHours` | 366 (39 %) | 324 (61 %) | 5 (17 %) |
| `addr:street` | 37,5 % | 11,0 % | 43,3 % |
| `website` ou `contact:website` | 36,2 % | 52,7 % | 30,0 % |
| `cuisine` | 66,7 % | 65,6 % | 43,3 % |
| `diet:*` | 10,2 % | 21,3 % | 3,3 % |

Opéra à 2,5 km (rayon maximal de l'application) : 4 047 restaurants, 44,0 % avec horaires (1 606 lisibles, 40 %).

La mesure Overpass du 2026-12-02 à l'Opéra donnait 983 restaurants ; l'écart avec 928 n'est pas expliqué (le calcul du rayon ou le traitement des surfaces peuvent différer).

## Heap de l'index Java

`-Xmx384m -XX:+UseSerialGC`. Index : liste de records dans une grille de 0,02°, horaires déjà analysés. Heap mesuré par `MemoryMXBean` après trois `System.gc()`, moins la valeur de départ (3,2 Mo).

| Variante | Île-de-France | France |
|---|---|---|
| `compact` (champs utiles) : retenu | 10,6 Mo (631 o/restaurant) | **50,9 Mo** (575 o) |
| `compact` : somme des pics par pool pendant le chargement | 51 Mo | 91 Mo |
| `alltags` (tous les tags gardés) : retenu | 27,0 Mo | 134,7 Mo |
| `alltags` : somme des pics | 68 Mo | 175 Mo |
| Temps de chargement (`compact`) | 0,4 s | 1,5 s |

La somme des pics par pool majore le pic réel.

Limites :
- programme seul, sans Spring ni le reste du backend, dont le heap n'a pas été mesuré ;
- JDK 25 sur Mac, pas Java 21 sur l'EC2 ;
- un rechargement à chaud garderait deux index à la fois (non mesuré).

## SQLite

Une table `place` (14 colonnes) et une table virtuelle `rtree`. Requête « carré de 2,5 km de demi-côté autour de l'Opéra » : 4 622 lignes, médiane sur 20 exécutions de 6 ms (base IDF) et 13 ms (base France), en Python, cache chaud. Le filtre circulaire reste à faire après le R-tree.

Non vérifié : heap et mémoire native avec `sqlite-jdbc` en Java (dépendance absente, non mesurée), taille de son JAR, performances sur l'EC2, cache froid.

## Recommandation : index en mémoire, France entière

La France entière en `compact` retient environ 51 Mo sur 384 Mo, soit 13 %. Le critère qui aurait justifié SQLite (heap insuffisant) n'est pas rempli. L'index en mémoire évite une dépendance, un schéma et du SQL. Zone compatible avec `-Xmx384m` : France.

Conditions : ne garder que les champs utiles, et vérifier le heap dans le backend complet au moment de #13.

SQLite (14 Mo sur disque) reste le repli si la zone s'étend au-delà de la France ou si le backend complet manque de heap.

## Import (#12)

Ne pas filtrer l'extrait sur l'EC2 de 1 Gio sans mesure préalable : produire le fichier ailleurs et ne livrer que le résultat.

| `osmium tags-filter` sur le Mac | Durée | Mémoire résidente maximale |
|---|---|---|
| Île-de-France | 3,4 s | 1,1 Go |
| France | 112 s | 404 Mo |

Le chiffre France inférieur au chiffre IDF n'est pas expliqué (mesure unique, `/usr/bin/time -l`) : ne pas s'en servir pour dimensionner.

Le téléchargement de la France a pris environ 4 h depuis ce poste, avec des coupures reprises par `curl -C -`.

## Non traité par ce spike

Points de l'issue #8 restant ouverts :
- comparaison avec les decks Google sur les phrases de référence de la spec 008 ;
- vérification des affirmations sur Overture, FSQ OS Places et Foursquare (horaires, licence, prix).
