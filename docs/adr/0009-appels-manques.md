# 0009 — Appels manqués sur l'accueil, lus dans les notifications

Statut : accepté (2026-12-23). Complète l'[ADR 0002](0002-notifications-plutot-que-journal-d-appels.md) et revient sur un point : l'application Téléphone est de nouveau dans la liste blanche.

## Contexte
La v0.2.0 a cessé de lire les notifications de l'application Téléphone, parce que les appels manqués ne servaient qu'à l'écran maison, abandonné. Résultat : si Marie appelle pendant que Jean-Pierre est au jardin, son écran d'accueil ne lui en dit rien. C'est contraire au but du produit.

## Décision
- L'accueil affiche **un seul bandeau** : photo, « Marie a appelé », « à 11:20 », **Rappeler**, **C'est vu**. Il prend la place de la salutation et n'existe que s'il y a quelque chose à faire. Plusieurs appelants : les contacts d'abord, du plus récent au plus ancien, puis les numéros inconnus ; « et 2 autres appels » dit qu'il y en a d'autres.
- **« C'est vu » se reprend** : « C'est noté » et « Annuler » restent 8 secondes avant que rien ne soit écrit ; un second toucher trop rapide n'atteint jamais l'appel suivant.
- Source : les notifications des applications Téléphone connues et de WhatsApp (accès facultatif, déjà demandé pour WhatsApp). **Aucune nouvelle permission** ; `READ_CALL_LOG` reste interdit.
- **Rappeler** n'existe que pour un contact reconnu sans ambiguïté (numéro du carnet, ou nom porté par un seul contact) et passe par la confirmation habituelle. Le numéro composé est **celui du carnet**, jamais celui de la notification : la recherche d'Android est approximative (derniers chiffres), donc le numéro doit être le même en entier. Un numéro inconnu est affiché, jamais proposé : les arnaques au rappel visent justement les personnes âgées. Un appel WhatsApp manqué est rappelé par téléphone, le seul moyen d'appeler dans Simple.
- Gardé, sur le téléphone seulement : nom ou numéro affiché par la notification, heure, vu ou non. Une entrée par nom ou numéro affiché, 20 au plus, **6 jours** (le nom du jour ne peut alors désigner qu'une date), effacées du téléphone au plus tard à l'ouverture suivante de Simple, ou avec les messages dans « Réglages famille ».
- **Pas d'interrupteur séparé** : l'accès aux notifications est déjà un choix facultatif de la famille, dont l'écran dit à quoi il sert (messages et appels manqués). Un réglage de plus ferait surtout manquer des appels à qui l'a oublié. Les appels de groupe sont ignorés : il n'y a personne à rappeler.
- Un appel vu est retenu jusqu'à son expiration, car les applications Téléphone republient leurs notifications : il ne doit pas revenir.

## Conséquences
- Si une application Téléphone n'indique pas l'heure de l'appel, un second appel de la même personne, annoncé dans la même notification avec les mêmes mots, ne se distingue pas d'une simple republication ; et un appel vu peut revenir si elle republie sa notification après un redémarrage. À observer pendant l'essai réel avant d'ajouter une règle.
- Dépend du texte et de la catégorie des notifications de chaque fabricant : à essayer sur de vrais téléphones ([guide](../real-phone-test.md)). Si rien n'est reconnu, rien ne s'affiche ; la notification d'Android reste.
- Simple ne sait pas si la famille a rappelé ensuite, ni si l'appel a été traité ailleurs : « C'est vu » suffit.

## Alternatives écartées
Journal d'appels (interdit par Play à un lanceur) ; rôle Téléphone (appels d'urgence) ; une case ou une liste d'appels (un écran de plus à comprendre).
