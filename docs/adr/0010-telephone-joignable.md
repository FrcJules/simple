# 0010 — Prévenir quand le téléphone ne peut pas sonner

Statut : accepté (2026-12-23)

## Contexte
Des proches racontent la même panne : le téléphone se retrouve en mode avion ou en silencieux par un geste involontaire, personne ne s'en rend compte, et la famille s'inquiète de ne plus obtenir de réponse ([exemple 1](https://ozbargain.com.au/node/578814), [exemple 2](https://eu.community.samsung.com/t5/galaxy-a-series/flight-mode/m-p/12231491/highlight/true), [exemple 3](https://discussions.apple.com/thread/255369077)). Simple est l'accueil : c'est le bon endroit pour le dire.

## Décision
- Un bandeau à la place de la salutation, sans rien à fermer : il disparaît quand le téléphone peut de nouveau sonner.
  - « Le son est coupé » → **Remettre le son** : sonnerie normale à 80 %, avec un son bref comme preuve. Possible depuis le vibreur ou un volume à zéro. **Depuis le mode silencieux, le bouton devient « Réparer » et passe par la même page d'explication** : Android lie ce mode à « Ne pas déranger » et refuse à une application ordinaire d'en sortir.
  - « Personne ne peut vous appeler » (mode avion) → **Réparer**, puis une page qui dit quoi toucher, puis le réglage : Android n'autorise aucune application à l'éteindre.
- La page dit quoi toucher avec les mots du téléphone : Samsung écrit « Mode Hors ligne » et « Son / Vibreur / Muet ». Au retour de ses réglages, la sonnerie peut être presque nulle (1 sur 15 sur un Galaxy S21) : juste après « Réparer », Simple la remonte si elle est presque nulle (moins de 15 %) ; au-dessus, le volume n'est pas touché.
- Un seul bandeau à la fois : mode avion, puis appel manqué, puis son coupé.
- Le vibreur compte comme un son coupé.
- « Ne pas déranger » avec exceptions n'est jamais signalé : c'est souvent un choix de la famille. Le silence total ne l'est qu'entre 8 h et 21 h.
- **Aucune permission** : ces réglages sont lisibles par toutes les applications. Rien n'est enregistré, rien n'est observé hors de l'écran d'accueil.
- « Écouter » remet le volume des voix à la moitié s'il est à zéro, et seulement dans ce cas.

## Conséquences
- Le mode silencieux demande donc un passage par les réglages d'Android. À observer sur de vrais téléphones avant d'envisager cette autorisation.
- En mode avion avec le Wi-Fi rallumé, certains opérateurs font encore sonner les appels : le bandeau reste affiché quand même.
- L'absence de réseau ou de carte SIM n'est pas signalée (il faudrait la permission de lire l'état du téléphone).

## Alternatives écartées
Bloquer le volume ou le mode avion (réservé aux téléphones gérés par une entreprise) ; remettre le son sans demander (le silence peut être voulu : église, hôpital).
