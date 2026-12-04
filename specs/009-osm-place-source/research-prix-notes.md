# Spike #19 : prix et notes pour les restaurants OSM

Mesures et lectures du 2026-12-04, sans compte ni clé.

## Recommandation

**Aucune source tierce. Aucune note en V2.** Pour le prix, au plus une extraction opportuniste depuis le site du restaurant (enrichissement de la spec 007) : environ **11 %** des restaurants de la zone (estimation). Le prix reste donc une information d'affichage quand elle existe, jamais un filtre strict. Si ce gain ne justifie pas le développement : « aucune ».

- Tripadvisor Terra : écarté, les CGU interdisent l'usage avec un LLM face aux utilisateurs.
- Foursquare : écarté pour son coût (environ 280 $ pour 1 000 recherches) et l'interdiction de cache.

## 1. Site du restaurant

### Méthode

- Une requête Overpass (`amenity=restaurant`, 1 000 m autour de 48.8710, 2.3319) : 941 restaurants, dont 289 avec `website` (31 % ; le HANDOFF notait 983 et 35 %, centre ou date différents).
- Échantillon aléatoire de 50 (graine 19).
- Une requête à la fois, 1 s d'écart, robots.txt respecté. Page d'accueil puis au plus une page « menu/carte » du même domaine.
- Pas de JavaScript exécuté, PDF et images non lus, aucune plateforme tierce appelée quand le tag ou la redirection y mène (Instagram, TheFork, etc.).
- Prix en € : montants de 3 à 500 € dans le texte visible.

### Résultats (sur 50)

| Mesure | Sites | Part |
|---|---|---|
| Page lisible | 41 | 82 % |
| JSON-LD `priceRange` | 10 | 20 % |
| Au moins un montant en € (accueil ou menu) | 18 | 36 % |
| Au moins 3 montants en € (carte probable) | 15 | 30 % |
| **`priceRange` ou au moins 3 montants** | **18** | **36 %** |
| `priceRange` ou au moins un montant | 21 | 42 % |

- 9 échecs : 4 domaines morts, 2 réponses 403, 1 erreur TLS, 1 lien Instagram, 1 page vide.
- 8 sites sans prix exploitable renvoient vers une carte en PDF ou externe, non lue.
- Estimation sur toute la zone : 31 % avec site × 36 % ≈ **11 %**.

### Limites

- Les montants n'ont pas été vérifiés à la main : privatisation, bons cadeaux ou formules de groupe peuvent compter à tort.
- `priceRange` est surtout un symbole (`€` à `€€€€`, une fois « Moderate », une fois « EUR 20-40 »), à normaliser. Un montant de la carte n'est pas un prix moyen : la règle de conversion reste à définir.
- Un seul quartier central ; non généralisable.
- Notes : non mesurées (une note publiée par le restaurant sur lui-même n'est pas une source fiable).
- Coût : pas de frais d'API ; latence et jetons LLM éventuels non mesurés. Le droit de réutiliser et stocker les prix lus sur les sites n'a pas été étudié.

## 2. Foursquare Places

| Point | Constat |
|---|---|
| Champs | `price` (1 à 4) et `rating` (0 à 10, pas toujours présent), tous deux **Premium** ([champs](https://docs.foursquare.com/fsq-developers-places/reference/response-fields)) |
| Tarif Premium | 18,75 $ / 1 000 appels jusqu'à 100 000 ; aucun palier gratuit affiché ([tarifs](https://foursquare.com/pricing/)) |
| Tarif Pro | 500 appels gratuits, puis 15 $ / 1 000 ([changements au 2026-06-01](https://docs.foursquare.com/developer/reference/upcoming-changes)). La page tarifs dit encore « up to 10,000 free calls » : contradiction |
| Crédit de 200 $/mois | **Non retrouvé** sur les pages officielles lues |
| Quota technique | 50 requêtes/s ([limites](https://docs.foursquare.com/fsq-developers-places/reference/rate-limits)) |
| Stockage | Pay as You Go : cache **interdit** sauf `fsq_place_id` et identifiants de photos ([règles](https://docs.foursquare.com/fsq-developers-places/reference/usage-guidelines)) |
| Affichage | « Powered by Foursquare » sur chaque écran, pages protégées contre le crawl ([EULA](https://foursquare.com/legal/terms/apilicenseagreement/), 2.2 et 2.3). Aucune obligation d'utiliser leur carte trouvée dans l'EULA |
| LLM | Pas de clause LLM dans l'EULA Places. Les [Master Terms atteints](https://foursquare.com/legal/terms/enterprise-developermasterterms/) interdisent de développer des opérations de machine learning avec le service (7.5.8) et de le fusionner dans un autre programme (7.5.5) |
| Croisement avec OSM | L'[AUP](https://foursquare.com/legal/terms/aup/) interdit de combiner ou mêler des jeux de données avec les services Foursquare |

**Coût pour 1 000 recherches** (calcul, 15 candidats, un appel Premium par candidat) : 15 000 × 18,75 $ / 1 000 = **281 $**.

Non vérifié : que les Master Terms et l'AUP lus (URL de redirection, version « enterprise » pour les premiers) s'appliquent au compte self-service ; qu'un seul appel Place Match suffise à obtenir les champs Premium ; qu'envoyer `price`/`rating` à un LLM soit permis ; taux de correspondance et couverture prix/note (impossible sans clé).

## 3. Tripadvisor Terra

| Point | Constat |
|---|---|
| Champs | `price_level` (restaurants : Cheap Eats, Mid Range, Fine Dining) et `traveler_ratings.overall` ([Location Details](https://docs.terra.tripadvisor.com/reference/locationget.md)) |
| Gratuit | 1 000 entités **une seule fois** par compte (offre Discover) ([tarifs](https://docs.terra.tripadvisor.com/docs/usage-based-pricing.md)) |
| Tarif | 0,015 $ par entité, dégressif jusqu'à 0,009 $ au-delà de 5 000 par période ; chaque ID renvoyé par une recherche compte |
| Stockage | Interdit sauf le Location ID ([cache](https://docs.terra.tripadvisor.com/docs/caching-policy.md)) |
| Affichage | Logo et lien retour obligatoires, pas d'indexation ; pas de mélange avec d'autres notes, pas d'affichage sélectif des notes, pas à côté d'une réservation tierce ; pas de contenu similaire d'autres sources, notamment d'utilisateurs ([Master Terms](https://docs.terra.tripadvisor.com/docs/api-master-terms.md), 3.4.2 à 3.4.5) |
| LLM | **Interdit** : seul le « grounding » interne, non commercial, de test est permis ; tout autre usage IA exige un accord signé séparé (3.1.2) |
| Carte | Aucune obligation de carte trouvée dans les Master Terms |

**Coût pour 1 000 recherches** (calcul) : environ **151 $** à 15 000 entités (ID déjà connus), environ **286 $** à 30 000 (une entité de recherche en plus par candidat, au minimum). Les 1 000 entités gratuites couvrent au plus 66 recherches.

Non vérifié : présence de `price_level` et des notes dans l'offre Discover ; politiques de liens, de sites interdits et guides de marque (liés, non lus) ; taux de correspondance et couverture (impossible sans clé).

## Critères de l'issue non remplis

Le taux de correspondance et la part avec prix et note de Foursquare et Tripadvisor ne sont pas mesurés (spike sans clé). L'écart avec le `research.md` demandé par l'issue est volontaire : ce fichier est `research-prix-notes.md`.
