# 0013 — Installation guidée, code facultatif, derniers appels, très grandes lettres

Statut : accepté (2026-12-24). Complète les ADR [0002](0002-notifications-plutot-que-journal-d-appels.md), [0005](0005-sms-par-defaut-et-historique-illimite.md) et [0009](0009-appels-manques.md).

## Contexte
Premier essai par la famille : WhatsApp ne marchait pas, rien ne proposait de faire de Simple l'application SMS, le code famille était imposé, il n'y avait pas d'historique d'appels, l'appel partait avant la fin de « J'appelle Marie… », et des textes étaient coupés sur un téléphone réglé avec de très grandes lettres.

## Décision
- **Une étape après l'autre** : écran d'accueil, application SMS, contacts et appels, accès aux notifications. Un seul bouton « Continuer » demande ce qui manque, dans les premiers pas comme dans « Réglages famille ». Après plusieurs refus, Android répond « non » sans rien afficher : une réponse en moins d'une seconde est prise pour cela, et la page de réglages d'Android s'ouvre à la place. « Actualiser » demande aussi ce qui manque.
- **Pas de seconde application** pour les messages : Simple sait déjà lire et envoyer des SMS et MMS ; il lui faut seulement le rôle « application SMS », qu'une autre application devrait demander de la même façon.
- **Code famille facultatif.** Sans code, les réglages s'ouvrent directement (icône, ou 7 touches sur l'heure). Il se choisit et se retire dans « Réglages famille ». Risque accepté : sans code, quiconque tient le téléphone peut changer les réglages ; effacer demande toujours deux touches.
- **Derniers appels**, dans « Appeler » : appels manqués vus par notification et appels passés depuis Simple, 50 au plus, **30 jours**, sur le téléphone seulement, effacés avec les messages. Un numéro inconnu est montré, jamais proposé. `READ_CALL_LOG` reste interdit : les appels **reçus et décrochés** n'y sont pas ; « Tous les appels » ouvre la liste du téléphone.
- **WhatsApp** : chaque ligne montrée par une notification est gardée une seule fois (identifiant tiré de la conversation, de l'heure et du texte), y compris celles déjà affichées quand Simple commence à écouter. Ce que la famille a effacé ne revient pas (seule l'heure de l'effacement est gardée). Simple redemande l'écoute à Android à chaque retour. « Ouvrir WhatsApp » mène à la conversation du proche.
- **L'appel attend la fin de la phrase** : 3 secondes au moins, puis la fin de la voix, 8 secondes de plus au maximum.
- **Très grandes lettres** : les textes de Simple partent de 24 sp, presque le double de l'usage. L'agrandissement du téléphone est donc plafonné selon la largeur de l'écran (×1,3 sous 340 dp, ×1,5 sous 400 dp, ×1,7 sous 600 dp) : les phrases restent entières et les textes restent plus grands qu'ailleurs. Vérifié par les captures `huge` et `huge360`.

## Alternatives écartées
Reconnaître les appels décrochés dans les notifications d'appel en cours (trop différentes d'un fabricant à l'autre) ; défilement ou texte réduit à la place du plafond (geste caché, illisible).
