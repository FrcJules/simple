# 0011 — Une case « À l'aide » qui appelle un proche

Statut : accepté (2026-12-23), à la demande du mainteneur.

## Contexte
Les téléphones et les lanceurs pour personnes âgées ont presque tous un bouton d'urgence (Doro, BIG Launcher, BaldPhone). Il répond à une vraie peur des familles, mais un appel involontaire inquiète tout le monde, et un bouton « SOS » qui ne joint pas les secours peut tromper.

## Décision
- Une case **facultative**, « À l'aide », que la famille ajoute à l'accueil. Elle ouvre « Qui appeler ? » : trois proches au plus, choisis dans « Réglages famille › Proches », un grand bouton « Appeler Marie » chacun.
- **Deux touchers, puis « J'appelle Marie… » que l'on peut annuler pendant 4 secondes** (1,5 seconde ailleurs, où une question a déjà été posée) : pas d'appel involontaire. Le bouton nomme la personne : il vaut confirmation, donc pas de question de plus.
- Après l'appel, l'écran est toujours là : si Marie ne répond pas, Jules est à un toucher.
- Sans choix de la famille, les premiers proches d'« Appeler » sont proposés : la case n'est jamais une impasse.
- Elle n'appelle **pas les secours**, et les réglages disent qu'elle ne remplace pas une téléassistance. Le mot « SOS » est évité.
- Ni position, ni SMS envoyés : aucune nouvelle permission.

## Alternatives écartées
Appel immédiat au premier toucher (appels involontaires) ; appels en chaîne automatiques (il faudrait savoir si quelqu'un a décroché, donc de nouvelles permissions) ; envoi de la position (permission de localisation, donnée sensible) ; appel du 112 (Android réserve l'appel direct des numéros d'urgence au composeur).
