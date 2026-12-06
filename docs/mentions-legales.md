# Mentions légales et confidentialité (brouillon)

À compléter, faire relire et afficher dans l'application avant toute mise en ligne. Ce n'est pas un avis juridique.

## Éditeur

Particulier, à titre non professionnel : [nom à compléter].
Contact : [adresse de contact à compléter].
Hébergeur : [nom, adresse et contact à compléter ; aucun hébergement à ce jour].

## Données traitées

| Donnée | Pourquoi | Destinataire |
|---|---|---|
| Phrase de recherche | comprendre la demande | modèle Amazon Nova Lite, via un relais hébergé sur AWS (région eu-west-3) |
| Position (si autorisée) | trouver des restaurants proches | aucun tiers : recherche dans un fichier OpenStreetMap hébergé avec l'application |
| Position (si autorisée) | itinéraire à pied | routing.openstreetmap.de |
| Adresse IP | afficher la carte | OpenFreeMap |
| Adresse IP | afficher les photos | sites des restaurants |
| Adresse IP | limiter les abus, journaux techniques | hébergeur |

L'application n'utilise ni compte, ni cookie, ni stockage dans le navigateur.

## À compléter

- Base légale proposée : intérêt légitime pour la recherche et la sécurité, consentement pour la position.
- Durée de conservation des journaux : 30 jours. Pas encore appliquée : à configurer chez l'hébergeur (la rotation Docker se règle en taille, pas en durée).
- Transferts hors de l'Union européenne (région d'exécution du modèle) : [à vérifier].
- Conditions du relais LLM (qui l'exploite, conserve-t-il les phrases ?) : [à vérifier].
- Droits : accès, rectification, effacement, opposition via l'adresse de contact ; réclamation possible auprès de la CNIL.

## Sources de données

Restaurants : © OpenStreetMap contributors, licence ODbL (https://www.openstreetmap.org/copyright).
