# Modèle de données : source OSM importée

Aucune entité nouvelle côté API. Les types existants changent comme suit.

## Fichier de restaurants (entrée)

Format : [contracts/fichier-osm.md](contracts/fichier-osm.md). Une ligne d'en-tête, puis une `Feature` GeoJSON par élément `amenity=restaurant`.

## Restaurant (`search/restaurant/Restaurant.java`, inchangé)

Construit au chargement par `OsmRestaurantMapper`, sans `distanceMeters` ; `withLocation` ajoute la distance à chaque recherche.

| Champ | Source OSM | Règle |
|---|---|---|
| `name` | `name` | Obligatoire : un élément sans nom n'est pas chargé (FR-004). Coupé à 100 caractères. |
| `location` | point, ou centre de la boîte englobante d'une surface | Coordonnée invalide : élément non chargé. |
| `distanceMeters` | calculé | Distance haversine à la position GPS. |
| `cuisine` | `cuisine` | Valeur brute (`pizza;italian`), coupée à 100 caractères. |
| `diets` | `diet:<x>=yes` ou `only` | Ordre alphabétique (FR-011). |
| `openingHours` | `opening_hours` | `OsmOpeningHours.parse` ; non lisible : absent (horaires inconnus). |
| `address` | `addr:housenumber`, `addr:street`, `addr:postcode`, `addr:city`, chacun avec repli `contact:*` | Toujours rempli : parties présentes (numéro seulement avec la rue), sinon « lat, lon » à 5 décimales (FR-007, Q5). |
| `phone` | `phone`, sinon `contact:phone` | |
| `website` | `website`, sinon `contact:website` | Première valeur utilisable (règle `WebsiteAddress`). |
| `placeId` | `@type` + `@id` | `node/123`, `way/456`, `relation/789` : unique, non nul. |
| `attributions` | constante | `[{provider: "© OpenStreetMap contributors", providerUri: "https://www.openstreetmap.org/copyright"}]` |
| `priceLevel`, `photoUrl`, `keywords`, `menu`, `signatureDish` | — | Absents (`signatureDish` et `reason` viennent du modèle). |
| `photoAttributions`, `photoSourceUri` | — | Supprimés en #18. |

## PlaceQuery (`search/restaurant/PlaceQuery.java`)

| Avant | Après |
|---|---|
| `text, center, radiusMeters, priceLevels` | `text, center, radiusMeters, cuisines` |
| `PRICE_LEVELS` | supprimé |
| `DIETS` | inchangé |

`cuisines` : valeurs de la liste fermée seulement, vide = pas de filtre.

## Place (`search/restaurant/Place.java`)

Jusqu'à #18 : `OsmPlaceSource` remplit `isRestaurant = true`, `closed = false`, `rating = null`, `reviews = 0`, `summary = null`. En #18, ces champs sont supprimés et, s'il ne reste que `restaurant`, `Place` disparaît au profit de `Restaurant`.

## Configuration

| Clé | Valeur | Origine |
|---|---|---|
| `osm.data-file` | `${OSM_DATA_FILE:}` | FR-016 ; vide ou absent : échec au démarrage. |
| `search.tool.max-radius-meters` | 2500 (était 5000) | FR-005 |
| `search.tool.min-radius-meters` | 300 (inchangé) | FR-005 |
| `search.default-radius-km` | 2.5 (inchangé) | FR-005 |
| `search.tool.cuisines` | liste validée par le développeur | FR-012, Q1 |
| `google-places.*` | supprimé | FR-002, #18 |

## États

Aucun. L'index est construit une fois au démarrage et ne change plus (FR-014).
