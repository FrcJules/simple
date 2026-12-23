# 0009 — Appels manqués sur l'accueil, lus dans les notifications

Statut : accepté (2026-12-23). Complète l'[ADR 0002](0002-notifications-plutot-que-journal-d-appels.md) et revient sur un point : l'application Téléphone est de nouveau dans la liste blanche.

## Contexte
La v0.2.0 a cessé de lire les notifications de l'application Téléphone, parce que les appels manqués ne servaient qu'à l'écran maison, abandonné. Résultat : si Marie appelle pendant que Jean-Pierre est au jardin, son écran d'accueil ne lui en dit rien. C'est contraire au but du produit.

## Décision
- L'accueil affiche **un seul bandeau** : photo, « Marie a appelé », « à 11:20 », **Rappeler**, **C'est vu**. Il prend la place de la salutation et n'existe que s'il y a quelque chose à faire. Plusieurs appelants : le plus récent, puis le suivant.
- Source : les notifications des applications Téléphone connues et de WhatsApp (accès facultatif, déjà demandé pour WhatsApp). **Aucune nouvelle permission** ; `READ_CALL_LOG` reste interdit.
- **Rappeler** n'existe que pour un contact reconnu sans ambiguïté (numéro du carnet, ou nom porté par un seul contact) et passe par la confirmation habituelle. Un numéro inconnu est affiché, jamais proposé : les arnaques au rappel visent justement les personnes âgées. Un appel WhatsApp manqué est rappelé par téléphone, le seul moyen d'appeler dans Simple.
- Gardé, sur le téléphone seulement : nom ou numéro affiché par la notification, heure, vu ou non. Une entrée par appelant, 20 au plus, **6 jours** (le nom du jour ne peut alors désigner qu'une date), effacées avec « Effacer les messages ».
- Un appel vu est retenu jusqu'à son expiration, car les applications Téléphone republient leurs notifications : il ne doit pas revenir.

## Conséquences
- Dépend du texte et de la catégorie des notifications de chaque fabricant : à essayer sur de vrais téléphones ([guide](../real-phone-test.md)). Si rien n'est reconnu, rien ne s'affiche ; la notification d'Android reste.
- Simple ne sait pas si la famille a rappelé ensuite, ni si l'appel a été traité ailleurs : « C'est vu » suffit.

## Alternatives écartées
Journal d'appels (interdit par Play à un lanceur) ; rôle Téléphone (appels d'urgence) ; une case ou une liste d'appels (un écran de plus à comprendre).
