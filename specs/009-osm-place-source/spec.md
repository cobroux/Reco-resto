# Spécification : source de restaurants OpenStreetMap importée

**Branche** : `docs/009-recherche`

**Créée** : 2026-12-04

**Statut** : questions tranchées le 2026-12-04, prête pour `/speckit-plan`

**Entrée** : issue #9 (les décisions des 2026-12-02 et 2026-12-04 font foi), issues #12 à #18, mesures de `research.md` (#8) et `research-prix-notes.md` (#19).

**Périmètre** : la V2 remplace entièrement Google Places (spec 008) par un fichier de restaurants OpenStreetMap importé. Aucun flag, aucune période d'observation. Impacte les specs 002, 003, 004, 006, 007 et 008, sans les modifier.

## Scénarios utilisateur et tests *(obligatoire)*

### Récit 1 - Obtenir mon deck sans Google (P1)

Philipe écrit sa phrase et reçoit un deck de restaurants autour de sa position, issus d'OpenStreetMap, sans service payant ni clé de source de données.

**Pourquoi** : c'est le remplacement lui-même.

**Test indépendant** : avec un fichier de données connu et une position à Opéra, lancer une recherche et comparer le deck au contenu du fichier.

1. **Étant donné** des restaurants autour de la position, **Quand** Philipe cherche, **Alors** le deck ne contient que des restaurants du fichier, dans le rayon, du plus proche au plus loin avant classement par le modèle.
2. **Étant donné** un restaurant tagué `Mo-Fr 12:00-14:30`, **Quand** il cherche un samedi à 13 h, **Alors** ce restaurant est exclu.
3. **Étant donné** un restaurant dont les horaires sont absents ou non lisibles, **Quand** il cherche, **Alors** il est gardé, avec des horaires inconnus.
4. **Étant donné** un restaurant sans adresse dans OpenStreetMap, **Quand** il est dans le rayon, **Alors** il est gardé, avec une adresse construite selon FR-007.
5. **Étant donné** aucune clé Google configurée, **Quand** l'application démarre, **Alors** la recherche fonctionne.

---

### Récit 2 - Voir des cartes honnêtes et attribuées (P1)

Les cartes montrent ce qu'OpenStreetMap et le site du restaurant savent, rien d'inventé, avec l'attribution obligatoire.

**Pourquoi** : obligation de licence (ODbL) et confiance de l'utilisateur.

**Test indépendant** : afficher le deck d'un fichier connu et contrôler chaque champ et la mention.

1. **Étant donné** un restaurant OpenStreetMap, **Quand** une de ses données s'affiche, **Alors** la mention « © OpenStreetMap contributors » est visible, avec un lien vers https://www.openstreetmap.org/copyright, et « Google Maps » n'apparaît pas comme source.
2. **Étant donné** un restaurant sans note ni prix, **Quand** sa carte s'affiche, **Alors** aucune note n'apparaît et aucun prix n'est inventé.
3. **Étant donné** un restaurant avec un site web et sans photo, **Quand** il entre dans le deck, **Alors** l'enrichissement de la spec 007 est demandé pour ce site.
4. **Étant donné** un site qui donne un prix, **Quand** l'enrichissement aboutit, **Alors** aucun prix n'est extrait ni affiché.
5. **Étant donné** un restaurant, **Quand** Philipe demande l'itinéraire, **Alors** le lien Google Maps (sans API) s'ouvre, comme aujourd'hui.

---

### Récit 3 - Chercher par cuisine et régime (P2)

Philipe dit « une pizza » ou « végétarien » et le deck le respecte.

**Pourquoi** : sans notes ni résumés, la cuisine est le principal critère de pertinence.

**Test indépendant** : réponses de modèle enregistrées, sur un fichier connu.

1. **Étant donné** une demande de pizza, **Quand** la recherche s'exécute, **Alors** le deck ne contient que des restaurants dont la cuisine OpenStreetMap contient `pizza` ou dont le nom commence un mot par la cuisine ou par son équivalent français configuré (plusieurs cuisines demandées : l'une ou l'autre suffit) ; les autres, dont ceux sans cuisine, sont exclus.
2. **Étant donné** une cuisine hors de la liste retenue (FR-012), **Quand** le modèle l'envoie, **Alors** elle est ignorée et la recherche part sans ce filtre.
3. **Étant donné** un plat ou un nom dans la phrase, **Quand** la recherche s'exécute, **Alors** les restaurants dont le nom correspond aux mots de la demande sont classés en tête, sans filtrer par le nom seul.
4. **Étant donné** un régime exigé, **Quand** la recherche s'exécute, **Alors** seuls les restaurants tagués `diet:<régime>=yes` ou `only` sont gardés.
5. **Étant donné** la source OpenStreetMap, **Quand** les candidats sont envoyés au modèle, **Alors** aucun champ de note, d'avis ou de résumé n'est envoyé.
6. **Étant donné** « pas cher », **Quand** la recherche s'exécute, **Alors** aucun restaurant n'est exclu à cause de son prix : il n'y a pas de filtre de prix.

---

### Récit 4 - Mettre à jour les données (P2)

Le développeur lance un script avant un déploiement et livre le nouveau fichier.

**Pourquoi** : sans mise à jour, les données vieillissent.

**Test indépendant** : lancer l'import, déployer le fichier, vérifier qu'une recherche le lit.

1. **Étant donné** un extrait OpenStreetMap, **Quand** on lance le script, **Alors** le fichier produit ne contient que les éléments `amenity=restaurant`, avec leurs informations, et n'est pas versionné.
2. **Étant donné** un nouveau fichier, **Quand** on suit la procédure documentée, **Alors** l'application redémarre dessus sans reconstruire l'image.
3. **Étant donné** un fichier absent ou illisible, **Quand** l'application démarre, **Alors** elle échoue avec un message qui nomme le réglage `OSM_DATA_FILE`.

### Cas limites

- Restaurant sans nom (3,1 % en France, `research.md`) : il est exclu.
- `opening_hours` hors du sous-ensemble lu (dont `PH off`, environ 12 % des valeurs) : horaires inconnus, restaurant gardé.
- Surfaces (bâtiments) : la position est le centre de l'emprise.
- Aucun restaurant (dont position hors de la zone importée) : message « aucun restaurant trouvé » de la spec 002 (hors zone : même message).
- Peu ou pas de résultats à cause de la cuisine : le modèle peut relancer une seule fois, plus large (comportement actuel).
- Position GPS absente : « lieu requis », comme aujourd'hui.
- Même chaîne plusieurs fois : une carte par chaîne dans le deck (spec 008 FR-018, inchangée).
- Établissement fermé mais encore tagué `amenity=restaurant` : il peut apparaître jusqu'à correction dans OpenStreetMap et réimport.
- Demande d'un rayon supérieur au maximum : ramené à 2 500 m.

## Exigences *(obligatoire)*

- **FR-001** : les restaurants de toute recherche DOIVENT venir d'un fichier OpenStreetMap importé ; aucune requête à Google Places ni à Overpass pendant une recherche.
- **FR-002** : Google Places DOIT être retiré (source, relais de photos, réglages, clé, libellé « Google Maps » d'attribution) ; seul reste le lien d'itinéraire Google Maps sans API.
- **FR-003** : la zone importée est la France métropolitaine ; l'outre-mer est exclu.
- **FR-004** : seuls les éléments `amenity=restaurant` ayant un nom sont retenus à la recherche.
- **FR-005** : la recherche se fait autour de la position GPS, rayon par défaut et maximal de 2,5 km, minimal de 300 m.
- **FR-006** : les règles existantes restent : ouvert au moment visé (et ouvrant bientôt pour une recherche « maintenant »), horaires inconnus gardés, taille du deck, une carte par chaîne, messages d'échec de la spec 002.
- **FR-007** : un restaurant sans adresse DOIT être gardé, avec l'adresse partielle tirée des `addr:*` présents (repli sur `contact:*`, numéro de rue seulement avec la rue), sinon « latitude, longitude » à 5 décimales. Sans géocodage externe. Sans `addr:*` ni `contact:*`, l'itinéraire vise les coordonnées seules.
- **FR-008** : chaque restaurant fournit, quand la donnée existe : nom, position, distance, adresse, cuisine, régimes, horaires, site web (`website`, ou `contact:website` si `website` est absent ou inutilisable), téléphone (`phone` ou `contact:phone`). Une donnée absente reste absente. Nom et cuisine sont coupés à 100 caractères.
- **FR-009** : aucune note, aucun avis, aucun prix et aucune source tierce.
- **FR-010** : aucune extraction de prix en V2 et le filtre de prix est retiré de la recherche (décision du 2026-12-04, remplace « prix affiché quand le site le donne » de l'issue #9).
- **FR-011** : un régime n'est listé que s'il est tagué `yes` ou `only` ; l'absence de tag ne veut pas dire « non servi ».
- **FR-012** : le modèle choisit les cuisines dans une liste fermée : les valeurs les plus fréquentes du fichier France, comptées à l'import et validées par le développeur avant #14 ; toute valeur hors liste est ignorée.
- **FR-013** : tout écran montrant des données OpenStreetMap, carte comprise, DOIT afficher « © OpenStreetMap contributors » avec le lien vers la page de copyright (ODbL).
- **FR-014** : les données restent en mémoire du service ; les données mises à jour sont prises en compte au redémarrage.
- **FR-015** : la mise à jour est manuelle, par un script lancé avant un déploiement, hors du serveur ; le fichier produit n'est pas versionné.
- **FR-016** : un fichier absent, illisible ou sans aucun restaurant chargé DOIT empêcher le démarrage, avec un message explicite.
- **FR-017** : le contrat de recherche reste compatible : les champs ajoutés sont optionnels et aucun champ existant ne change de sens.
- **FR-018** : la date des données est notée dans les journaux au démarrage et n'est pas montrée à l'utilisateur.

### Entités clés

- **Fichier de restaurants** : export daté d'OpenStreetMap, zone France, `amenity=restaurant`.
- **Restaurant** : même entité qu'aux specs 002 et 008, sans note ni prix ; photo uniquement via le site (spec 007).
- **Attribution** : mention ODbL et lien.

## Critères de succès *(obligatoire)*

- **SC-001** : 100 % des restaurants rendus sont dans le rayon, ont une adresse et ne sont pas connus comme fermés au moment visé.
- **SC-002** : chaque phrase de référence des specs 002 et 008 donne un deck non vide ou un « aucun restaurant » justifié, consigné avec sa durée dans le quickstart.
- **SC-003** : moins de 20 s entre « Commencer » et la première carte, moyenne de 3 essais de « Je veux manger à opera ».
- **SC-004** : après 10 recherches enchaînées en local, avec un tas plafonné à 384 Mo, la mémoire résidente du conteneur reste sous 600 Mo (cible non encore mesurée).
- **SC-005** : 100 % des écrans montrant des données OpenStreetMap affichent l'attribution.
- **SC-006** : coût de la source de restaurants par recherche : 0 €.

## Hypothèses

- Volume mesuré le 2026-12-04 : 92 748 restaurants en France, index d'environ 51 Mo retenus (programme seul, JDK 25 sur Mac) ; à revérifier dans le service complet (#13).
- Couverture mesurée (France) : nom 97 %, horaires 35 % (88 % des valeurs lisibles), adresse 39 %, site 32 %, cuisine 55 %, régime 9 %. Les cartes seront nettement plus pauvres qu'avec Google ; c'est accepté par la décision de remplacement.
- Prix sur le site : environ 11 % des restaurants (estimation sur un seul quartier), jugé insuffisant pour la V2.
- La couverture exacte de l'extrait `france-latest` (métropole seule) est à vérifier à l'import.
- La comparaison avec les decks Google (#8) n'a pas été faite.
- Les obligations ODbL au-delà de l'attribution (partage à l'identique d'une base dérivée) n'ont pas été étudiées ; la forme exacte de la mention est à vérifier sur openstreetmap.org/copyright.
- Le déploiement n'a plus de serveur aujourd'hui ; SC-004 est donc mesuré en local.

## Hors périmètre

Notes et avis ; extraction et filtre de prix ; sources tierces (Foursquare, Tripadvisor, Overture) ; autres types que `restaurant` ; mise à jour automatique ou à chaud ; recherche autour d'un lieu cité (position GPS seule) ; hors de France ; géocodage inverse par un service externe ; remplacement du lien d'itinéraire.
