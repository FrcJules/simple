# État du projet (pour reprendre le travail)

*Mis à jour le 27 décembre 2026. À tenir à jour à la fin de chaque session de travail (humaine ou Claude).*

## Où en est l'application
- **v0.3.0** (23 décembre 2026) publiée sur la piste **test interne** de Google Play : c'est la version à installer pour l'essai réel. Simple est proposé comme **application SMS par défaut** ; l'application n'a **aucun accès à Internet** (vérifié en CI).
- **Fusionné, pas encore publié (future v0.4.0)** : téléphone injoignable ([ADR 0010](adr/0010-telephone-joignable.md)), case « À l'aide » ([ADR 0011](adr/0011-case-a-l-aide.md)), rappels quotidiens ([ADR 0012](adr/0012-rappels.md)), installation guidée, code famille facultatif, derniers appels et très grandes lettres ([ADR 0013](adr/0013-installation-guidee-et-historique-d-appels.md)). Notes de version prêtes dans `distribution/whatsnew/`.
- **Relecture complète du 2026-12-27** (sécurité, fiabilité, interface, très grandes lettres), aussi à fusionner dans la v0.4.0 : « Réessayer » sans doublon, « Non envoyé » visible dans la liste, SMS jamais perdu, historique endommagé recopié, mobile préféré au fixe pour écrire, 15/17/18, flèches sur les listes longues.
- L'écran maison Raspberry Pi est **abandonné** (2026-11-28) : code retiré du dépôt, documents et ADR marqués caducs.
- **Essais sur un vrai téléphone** (Galaxy S21, 2026-12-23 et 24) : accueil, son coupé, rappels, « À l'aide », installation guidée, derniers appels, très grandes lettres ; résultats et corrections dans [real-phone-test.md](real-phone-test.md).
- **Jamais essayé sur un vrai téléphone** : SMS envoyé et reçu par le réseau, **MMS avec un vrai opérateur**, dictée, réponse WhatsApp ([real-phone-test.md](real-phone-test.md)). C'est la priorité avant toute promotion au-delà du test interne.

## Ce qui attend le mainteneur (rien de cela ne peut être fait par Claude)
1. Installer la version de test interne, faire l'essai réel (SMS, MMS, WhatsApp, dictée).
2. Déplacer les 5 secrets de signature et Play dans l'environnement GitHub `release` ([release.md](release.md)).
3. Play Console ([play-store/README.md](play-store/README.md)) : fiche et captures (prêtes dans `fastlane/`), classification, public cible, sécurité des données, **déclaration SMS + vidéo**, puis **test fermé 12 testeurs × 14 jours**, puis demande d'accès à la production.
4. **Applications de santé** : lire le formulaire de la Play Console et décider de la réponse, à cause des rappels ([declarations.md](play-store/declarations.md)), avant toute promotion de la v0.4.0 au-delà du test interne.

## Prochains chantiers techniques
- **Avant le 2027-03-01** : vérifier si CodeQL analyse Kotlin ≥ 2.4.30 ; si oui, retirer la règle `ignore` de `.github/dependabot.yml` (plugin Kotlin Compose bloqué en 2.4.x en attendant) et faire la mise à jour.
- Conversation (fait le 2026-12-01, #155) : nom de l'expéditeur sur la ligne de l'heure, en-tête compact, boutons 72 dp quand la place manque.
- Identité visuelle (2026-12-10, [ADR 0008](adr/0008-identite-visuelle.md)) : logo « quatre cases », palette Châtaigne (brun chaud) par défaut + 4 palettes au choix dans les réglages famille, police Atkinson Hyperlegible, contrastes vérifiés aussi en vue daltonienne. Fait (#166). Captures du Store, icône 512 px, bannière et titre à jour dans `fastlane/` ; notes de version Play prêtes. Reste au mainteneur : recopier titre, icône, bannière et captures dans la Play Console (la publication n'envoie que l'AAB et les notes de version). Pendant l'essai réel, observer la réaction au zéro barré d'Atkinson (« 3Ø »).
- Revue UI (fait le 2026-12-10) : bouton secondaire commun `SecondaryButton` (bordure épaisse couleur du texte du thème), échelle `SimpleType`, bouton Retour / Annuler toujours en bas, pastille aux couleurs du thème. Reste : passer les tailles écrites en dur restantes sur `SimpleType` au fil des modifications.
- v0.3 (2026-12-23, [conception](superpowers/specs/2026-12-23-v0.3-design.md)) : accueil plus rapide (rien sur le disque depuis le fil principal), appels manqués sur l'accueil ([ADR 0009](adr/0009-appels-manques.md)), écran « Répondre à … » refait, boutons « Plus anciens / Plus récents », code famille de 6 chiffres. Reste : essai réel des notifications d'appel manqué selon les fabricants et WhatsApp, mesure du démarrage sur un vrai téléphone. Plus tard : proposer à une famille dont le code a 4 ou 5 chiffres d'en choisir un plus long.
- v0.4 (2026-12-23) : à observer sur d'autres marques que Samsung : retard des rappels, réparation du son depuis le silencieux, mots exacts des réglages d'Android. Idées gardées pour plus tard : « Écouter » sur le bandeau d'un rappel, une image par rappel, les jours de la semaine.
- Relecture du 2026-12-27, gardé pour plus tard : regrouper les conversations par numéro international et non par les 9 derniers chiffres (migration) ; retrouver un proche par sa clé Android stable plutôt que son numéro interne ; masquer les fenêtres superposées dans les réglages (`HIDE_OVERLAY_WINDOWS`) ; touches de recherche de 48 dp ; expression « revenez à l'accueil » quand le téléphone est en navigation par gestes.
- CI : elle ne vérifie que l'absence d'`INTERNET` ; comparer toute la liste des permissions de l'APK à une liste versionnée.
- `MmsFileProvider` non exporté depuis v0.2.0 : à confirmer pendant l'essai MMS réel.

## Comment on travaille ici (leçons apprises)
- **Compiler sur la machine de dev seulement via `~/.local/bin/build`** (un build à la fois, mémoire plafonnée : un build lancé sans ce wrapper a déjà fait planter la machine), par la session principale, au premier plan. Ou dans la CI, ou dans une session **Claude Code sur le web**, dont l'environnement installe Gradle et le SDK Android ([`scripts/cloud-setup.sh`](../scripts/cloud-setup.sh), à copier dans le « Setup script » de l'environnement). Pas d'émulateur dans le cloud : les tests d'interface restent dans la CI.
- Toute PR : relecteurs de `.claude/agents` selon `CLAUDE.md`, **tous** les checks verts (y compris CodeQL, pas seulement `ci-ok`) avant fusion ; ne supprimer une branche qu'une fois la PR vraiment fusionnée.
- `main` est protégée (PR, `ci-ok`, CodeQL sans alerte grave) ; seuls les administrateurs créent des tags `v*`.
- Publier : tag `vX.Y.Z` → le run *Release* attend l'approbation de l'environnement `release` → AAB signé → test interne Play → release GitHub avec l'AAB.
- Captures pour voir un changement d'interface sans téléphone : artefact CI `launcher-screenshots-jvm` (variantes `phone`, `small`, `font200`, `store` = format Play).
- Dépôt public : jamais de secret, de chemin de clé ni de donnée personnelle dans un commit, une issue ou une PR ; les failles se signalent en privé.
