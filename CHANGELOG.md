# Changelog
Format [Keep a Changelog](https://keepachangelog.com/fr/1.1.0/), versionnage [SemVer](https://semver.org/lang/fr/).

## [Non publié]
### Ajouté
- L'accueil prévient quand le téléphone ne peut pas sonner (« Le son est coupé », mode avion) et propose de le réparer ([ADR 0010](docs/adr/0010-telephone-joignable.md)). Aucune nouvelle permission.
- « Écouter » devient « Arrêter » pendant la lecture, et s'entend même si le volume était à zéro.
- Case facultative **« À l'aide »** : trois proches au plus, choisis par la famille, à appeler en deux touchers ([ADR 0011](docs/adr/0011-case-a-l-aide.md)). Elle n'appelle pas les secours.
- **Rappels** : une phrase écrite par la famille, chaque jour à la même heure, avec « C'est fait » ([ADR 0012](docs/adr/0012-rappels.md)). Aide à la mémoire, pas un dispositif médical. Permission ordinaire ajoutée : `RECEIVE_BOOT_COMPLETED`.
### Corrigé
- Une lecture à voix haute arrêtée avant le démarrage de la voix ne repart plus toute seule.

## [0.3.0] - 2026-12-23
### Ajouté
- **Identité visuelle** : nouveau logo (quatre grandes cases, l'accueil lui-même), palette « Châtaigne » (brun chaud) par défaut, police **Atkinson Hyperlegible** (conçue pour les personnes malvoyantes), titre du Store « Simple : téléphone facile ».
- **Appels manqués sur l'accueil** : photo, « Marie a appelé à 11:20 », « Rappeler » (contacts seulement, au numéro du carnet) et « C'est vu », que l'on peut annuler. Lus dans les notifications si la famille a activé cet accès ; rien ne quitte le téléphone ([ADR 0009](docs/adr/0009-appels-manques.md)).
- Conversation : « Plus anciens » et « Plus récents » pour se déplacer sans faire défiler.
- Réglages famille → **Couleurs** : cinq palettes prêtes (Châtaigne, Bleu nuit, Sapin, Contraste maximal, Sombre doux), sans fichier JSON.
### Modifié
- Les contrastes d'un nouveau fichier d'apparence sont aussi vérifiés pour une vue daltonienne (protanopie, deutéranopie, tritanopie) ; un fichier déjà importé reste utilisé. Dans un fichier partiel, les couleurs manquantes sont celles de la palette Châtaigne.
- Accueil plus rapide et plus solide : plus aucune lecture du disque sur le fil principal.
- Répondre : « Écouter », « Dire autre chose » et ce qui va se passer restent toujours visibles au-dessus du bouton d'envoi.
- Code famille : 6 à 8 chiffres pour un nouveau code ; un code de 4 ou 5 chiffres déjà choisi marche toujours.
- Fichier d'apparence : `primary` doit aussi se détacher de `accent` (3:1) dans un nouveau fichier.
- Cases de l'accueil entourées d'un trait couleur du texte, pour voir où chacune commence ; icône de notification redessinée pour rester lisible.

## [0.2.2] - 2026-12-10
### Modifié
- Conversation : plus de messages visibles sur un petit téléphone ou avec une grande police ; l'auteur (« Marie », « Vous ») est écrit en gras sur la ligne de l'heure de chaque bulle, et TalkBack lit chaque bulle d'un seul tenant. « Reçu » devient « Bien arrivé ».
- Boutons secondaires (Retour, Plus tard, Non…) bien visibles : bordure épaisse dans la couleur du texte. Le bouton Retour ou Annuler est toujours en bas de l'écran. Pastille des nouveaux messages aux couleurs du thème.
- Thème JSON : le bouton principal doit contraster (3:1) avec le fond et les tuiles.
- Publication : les tests tournent dans une étape sans aucun secret, avant la signature.

## [0.2.1] - 2026-11-28
### Modifié
- Publication : chaque version est publiée directement sur la piste de test interne de Google Play (et plus en brouillon), après validation dans GitHub.
- Dépôt : code de l'écran maison retiré, CodeQL analyse le Kotlin/Java de l'application.
### Retiré
- Code de l'écran maison Raspberry Pi (`apps/hub`, `apps/display`, `packages/contracts`, `deploy/`) et outillage JavaScript : le projet est désormais l'application Android seule. L'historique git le conserve.
### Modifié
- CodeQL analyse maintenant le code Kotlin/Java de l'application et les workflows GitHub.

## [0.2.0] - 2026-11-28
### Ajouté
- **Simple est proposé comme application SMS par défaut** dans la version Google Play : réception et envoi des SMS et MMS, lecture à voix haute, réponse dictée et confirmée avant l'envoi. Le « mode direct » (permissions SMS sans le rôle) reste réservé aux versions de test.
### Modifié
- Texte et boutons toujours lisibles avec la police agrandie d'Android ou un petit écran ; plus aucun mot coupé au milieu.
- Liens `sms:` venant d'autres applications : numéro vérifié, texte prérempli seulement pour un contact connu.
### Retiré
- Écran maison (Raspberry Pi) dans l'application : plus d'envoi des appels et messages au hub, plus d'appairage par QR code ni de réglages « Écran maison ». **L'application n'a plus aucun accès à Internet** (permission `INTERNET` retirée). Les données d'appairage d'une version précédente sont effacées au premier démarrage.
- Lecture des notifications de l'application Téléphone (elles ne servaient qu'à l'écran maison).
### Corrigé
- Build du hub (`tsup.config.ts`) ; CI : permissions de `paths-filter`, `ci-ok` dépend de `changes`.
### Ajouté (SMS)
- Application SMS par défaut (facultative) : réception, envoi, import de l'historique du téléphone, conversations par personne, statut d'envoi, codes de sécurité masqués, liens `sms:`. MMS à venir ; rôle non proposé en release.

### Ajouté (appairage)
- Appairage par QR code : `npm run pair -w @presence/hub` affiche un QR code à **secret à usage unique** (2 minutes) et l'empreinte du hub ; le téléphone l'échange contre **son propre jeton d'appareil** (haché côté hub, révocable) après comparaison de l'empreinte par la famille. Adresses normalisées et strictes (identifiants, chemin, zéros en tête refusés).

### Ajouté (sécurité)
- « Réglages famille » protégés par un code famille (empreinte PBKDF2, blocage progressif) ; jeton d'appairage chiffré par le Keystore Android.

### Ajouté (WhatsApp)
- Répondre à un message WhatsApp par la dictée, via l'action « Répondre » de sa notification ; sinon bouton « Ouvrir WhatsApp ».

### Ajouté (MMS)
- Envoi d'une photo par MMS (prendre ou choisir, aperçu et confirmation, réduction sans métadonnées, statut, réessai).
- Réception des MMS (durcie après revue de sécurité : décodeur borné, adresse filtrée, annonces plafonnées, images vérifiées, effacement complet) : photos affichées dans la conversation, « en cours de réception », « pas arrivée » avec réessai, visionneuse plein écran, accusé de réception à l'opérateur. Décodeur issu d'`android-smsmms` (Apache-2.0).

### Modifié
- Messages : historique **illimité** sur le téléphone (base SQLite, migration automatique de l'ancien fichier), à la place de 30 messages / 7 jours.

### Ajouté
- Apparence de l'accueil configurable par un fichier JSON validé (contraste imposé, texte jamais plus petit) ; import dans « Réglages famille ».
- Launcher : écran Messages (liste, détail, lecture à voix haute, dictée et réponse via l'application Messages), pastille « nouveaux » sur l'accueil, mémoire locale bornée (ADR 0004).
- Launcher : photos des proches choisies par la famille dans « Réglages famille ».
- Launcher : thème à fort contraste, vraies icônes, écran d'explication avant les permissions, écran « J'appelle Marie… » annulable, retour haptique, prénom configurable, orientation portrait.
- Launcher : contacts favoris en photos, appel direct avec confirmation, tuiles appareil photo / galerie / messages.
- Lecture des notifications (appels manqués, SMS, WhatsApp) → hub → écran maison ; événement `new_message`.
- Transport hub ↔ téléphone en HTTPS avec certificat épinglé (ADR 0003).
- Écran « Réglages famille » (adresse du hub, jeton, accès aux notifications).
- Squelette du monorepo : launcher Android, hub, écran, contrats, CI/CD.
