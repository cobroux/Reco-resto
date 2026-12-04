# Contrat : écarts de `POST /api/search` et de l'outil du modèle

Référence : `specs/008-google-places-source/contracts/search-api.openapi.yaml`. Aucun chemin, code d'erreur ni champ obligatoire ne change (FR-017).

## Réponse : `Restaurant`

| Champ | Changement |
|---|---|
| `address` | Toujours présent (déjà obligatoire) ; peut valoir « 48.87080, 2.33180 » (FR-007). |
| `placeId` | Identifiant OSM `node/123`, `way/456` ou `relation/789` (au lieu de l'identifiant Google). |
| `attributions` | Toujours `[{"provider":"© OpenStreetMap contributors","providerUri":"https://www.openstreetmap.org/copyright"}]`. |
| `priceLevel`, `photoUrl` | Toujours absents (photo : enrichissement 007). |
| `photoAttributions`, `photoSourceUri` | Retirés du schéma en #18 (jamais remplis). |
| `cuisine` | Valeur OSM brute, éventuellement `a;b`. |

Chemin `/api/photos/{placeId}/{photoId}` : supprimé en #18.

## Réponse : `SearchCriteria`

Inchangé. `query` n'est plus envoyé à Google : c'est le texte dont les mots servent au classement par nom.

## Outil `search_restaurants` (interne, back ↔ modèle)

| Paramètre | Changement |
|---|---|
| `query` | Inchangé (texte court en français). |
| `price_levels` | Retiré (FR-010). |
| `cuisines` | Ajouté : tableau, `enum` = `search.tool.cuisines`. Valeur hors liste ignorée. |
| `radius_m` | Ramené entre 300 et 2 500. |
| `open_at`, `walking_minutes`, `diets` | Inchangés. |

Candidats envoyés au modèle : `id`, `name`, `cuisine`, `distance_m`, `diets` quand présents ; jamais `rating`, `reviews`, `summary` ni `price` (récit 3.5).

Prompt système : retrait des consignes de budget ; consigne de choisir `cuisines` dans la liste seulement quand la phrase nomme une cuisine ou un plat ; relance plus large = moins de cuisines ou rayon plus grand.

## Front

- Le libellé « Google Maps » disparaît ; `attributions` est rendu sur la carte du deck (existant) et sur la tuile (`restaurant-tile`).
- `googleMapsRouteUrl` : `destination=lat,lon` quand `address` est le repli de coordonnées (Q3), sinon « nom, adresse ».
