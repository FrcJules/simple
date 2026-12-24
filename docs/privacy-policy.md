# Politique de confidentialité — Simple

*Dernière mise à jour : 24 décembre 2026. Changement : à partir de la version 0.3, si l'accès aux notifications est activé, Simple affiche aussi les appels manqués du téléphone et de WhatsApp ; à partir de la version 0.4, la famille peut écrire des rappels quotidiens, gardés sur le téléphone, et « Derniers appels » montre pendant 30 jours les appels manqués et ceux passés depuis Simple.*

Simple est une application libre et gratuite. Elle n'a **ni compte, ni publicité, ni outil de mesure d'audience**, et **aucun accès à Internet**. Le développeur ne reçoit **aucune donnée** vous concernant.

## Ce que l'application utilise, et pourquoi

| Donnée | Pourquoi | Où elle va |
|---|---|---|
| Contacts (nom, photo, numéro) | Afficher les proches en photos, les appeler, leur écrire, reconnaître l'expéditeur d'un message | Reste sur le téléphone |
| Autorisation d'appeler | Lancer l'appel après votre confirmation | Reste sur le téléphone |
| SMS et MMS (si Simple est votre application de messages) | Recevoir, afficher, lire à voix haute et envoyer vos messages | Reste sur le téléphone |
| Notifications de SMS et de WhatsApp (expéditeur, heure, texte) — **facultatif**, si la famille active l'accès aux notifications | Afficher les messages WhatsApp (et les SMS si Simple n'est pas votre application de messages) dans Simple, et répondre à WhatsApp | Reste sur le téléphone |
| Notifications d'appel manqué du téléphone et de WhatsApp (nom ou numéro, heure) — **facultatif**, même accès aux notifications, à partir de la version 0.3 | Afficher « Marie a appelé » sur l'accueil et proposer de rappeler un proche | Reste sur le téléphone : 6 jours au plus sur l'accueil, 30 jours au plus dans « Derniers appels » |
| Appels passés depuis Simple (nom, numéro composé, heure), à partir de la version 0.4 | Afficher « Derniers appels » | Reste sur le téléphone, 30 jours au plus |
| Photos choisies par la famille pour les proches (sélecteur de photos d'Android, sans autorisation supplémentaire) | Reconnaître la personne | Copiées dans l'application, restent sur le téléphone |
| Rappels écrits par la famille (phrase, heure, dernier jour confirmé) — **facultatif** | Afficher et faire sonner le rappel | Restent sur le téléphone, jusqu'à ce que la famille les retire |
| Proches choisis pour l'accueil et pour « À l'aide » (identifiants de contact) | Les montrer en premier, les appeler | Restent sur le téléphone, exclus des sauvegardes |
| Prénom, code famille (facultatif), réglages d'apparence | Réglages de la famille | Restent sur le téléphone, exclus des sauvegardes |

L'application ne lit que les notifications des applications Messages, WhatsApp et Téléphone (celle-ci pour les appels manqués seulement), et ignore toutes les autres. Elle ne lit jamais le journal d'appels.

## Simple comme application de messages (SMS)
Simple peut devenir votre application de messages par défaut ; c'est vous (ou votre famille) qui l'acceptez dans la question posée par Android, et vous pouvez revenir à une autre application à tout moment dans les réglages d'Android. Simple reçoit alors vos SMS et MMS : ils sont enregistrés dans la boîte de réception d'Android (comme avec toute application de messages) et dans l'historique de Simple, **sur votre téléphone uniquement**. Les messages existants sont copiés à l'activation. Les photos reçues par MMS sont téléchargées par Android auprès de votre opérateur, puis gardées dans le stockage privé de Simple, jamais dans votre galerie. Les messages que vous envoyez partent par votre opérateur, au destinataire que vous avez choisi, comme avec toute application de messages. Les codes de sécurité et alertes bancaires sont conservés mais masqués, et jamais lus à voix haute.

## Conservation
- **Historique des messages** (SMS, MMS, WhatsApp) : conservé sans limite de durée tant que vous ne l'effacez pas, pour pouvoir le relire et l'écouter ; stockage privé de l'application, exclu des sauvegardes, supprimé à la désinstallation. Les SMS enregistrés dans la boîte de réception d'Android, eux, **restent** dans Android, comme avec toute application de messages, même après la désinstallation de Simple.
- **Appels** : un appel manqué est montré 6 jours au plus sur l'accueil. « Derniers appels » garde 30 jours, et 50 appels au plus, les appels manqués et ceux passés depuis Simple ; ils sont ensuite effacés, au plus tard à l'ouverture suivante de Simple ; vous pouvez aussi les effacer avec les messages dans « Réglages famille ».
- **Rappels** : gardés jusqu'à ce que la famille les retire, sans historique de ce qui a été fait ; stockage privé, exclus des sauvegardes. La phrase peut révéler une information de santé (« Médicaments du matin ») : elle n'est affichée que sur l'accueil et dans « Réglages famille », jamais dans la notification.
- Photos choisies pour les proches : stockage privé de l'application, jamais dans vos contacts, supprimées à la désinstallation.

## Dictée et lecture à voix haute
Ces deux fonctions sont **facultatives** et ne se déclenchent que lorsque vous touchez le bouton. Elles utilisent les services de reconnaissance et de synthèse vocales **de votre téléphone** (généralement ceux de Google). Simple demande un traitement hors ligne, mais votre téléphone peut envoyer l'audio à ces services selon ses réglages : consultez la politique de confidentialité de votre fournisseur. Simple ne reçoit que le texte dicté.

## Répondre à WhatsApp
Si vous répondez à un message WhatsApp avec Simple, votre texte est remis à WhatsApp par sa notification ; Simple ne se connecte pas à WhatsApp. « Ouvrir WhatsApp » lui transmet le numéro du proche, pour arriver sur sa conversation. Rien d'autre n'est partagé.

## Partage
Aucune donnée n'est vendue, partagée ou transmise au développeur ni à un tiers.

## Vos droits
Vous pouvez effacer les messages et appels conservés, les photos des proches, les rappels et les proches choisis dans « Réglages famille ». Vous pouvez à tout moment retirer l'accès aux contacts, aux notifications ou le rôle d'application de messages dans les réglages d'Android, ou désinstaller l'application, ce qui supprime toutes les données que Simple a stockées (sauf la boîte SMS d'Android, voir plus haut).

## Enfants
Simple ne s'adresse pas aux enfants.

## Contact
Questions : ouvrez une issue sur https://github.com/FrcJules/simple ou écrivez à rateur42@gmail.com.

Le code source est public : vous pouvez vérifier ces engagements.
