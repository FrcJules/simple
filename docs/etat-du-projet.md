# État du projet (pour reprendre le travail)

*Mis à jour le 10 décembre 2026. À tenir à jour à la fin de chaque session de travail (humaine ou Claude).*

## Où en est l'application
- **v0.2.1** publiée sur la piste **test interne** de Google Play (v0.2.0 y est restée en brouillon). Simple est proposé comme **application SMS par défaut** ; l'application n'a **aucun accès à Internet** (vérifié en CI).
- L'écran maison Raspberry Pi est **abandonné** (2026-11-28) : code retiré du dépôt, documents et ADR marqués caducs.
- **Jamais essayé sur un vrai téléphone** : SMS, **MMS avec un vrai opérateur**, dictée, réponse WhatsApp ([real-phone-test.md](real-phone-test.md)). C'est la priorité avant toute promotion au-delà du test interne.

## Ce qui attend le mainteneur (rien de cela ne peut être fait par Claude)
1. Installer la version de test interne, faire l'essai réel (SMS, MMS, WhatsApp, dictée).
2. Déplacer les 5 secrets de signature et Play dans l'environnement GitHub `release` ([release.md](release.md)).
3. Play Console ([play-store/README.md](play-store/README.md)) : fiche et captures (prêtes dans `fastlane/`), classification, public cible, sécurité des données, **déclaration SMS + vidéo**, puis **test fermé 12 testeurs × 14 jours**, puis demande d'accès à la production.

## Prochains chantiers techniques
- **Avant le 2027-03-01** : vérifier si CodeQL analyse Kotlin ≥ 2.4.30 ; si oui, retirer la règle `ignore` de `.github/dependabot.yml` (plugin Kotlin Compose bloqué en 2.4.x en attendant) et faire la mise à jour.
- Conversation (fait le 2026-12-01, #155) : nom de l'expéditeur sur la ligne de l'heure, en-tête compact, boutons 72 dp quand la place manque ; reste à signaler qu'il y a des messages plus haut (flèche ou fondu) quand la liste défile.
- Identité visuelle (2026-12-10, [ADR 0008](adr/0008-identite-visuelle.md)) : logo « quatre cases », palette Châtaigne (brun chaud) par défaut + 4 palettes au choix dans les réglages famille, police Atkinson Hyperlegible, contrastes vérifiés aussi en vue daltonienne. Fait (#166). Captures du Store, icône 512 px, bannière et titre à jour dans `fastlane/` ; notes de version Play prêtes. Reste au mainteneur : recopier titre, icône, bannière et captures dans la Play Console (la publication n'envoie que l'AAB et les notes de version). Pendant l'essai réel, observer la réaction au zéro barré d'Atkinson (« 3Ø »).
- Revue UI (fait le 2026-12-10) : bouton secondaire commun `SecondaryButton` (bordure épaisse couleur du texte du thème), échelle `SimpleType`, bouton Retour / Annuler toujours en bas, pastille aux couleurs du thème. Reste : passer les tailles écrites en dur restantes sur `SimpleType` au fil des modifications.
- Écran « Répondre à … » (`ReplyConfirmScreen`) sur petit écran : le texte d'explication est coupé, « Écouter ma réponse » et « Dire autre chose » sont cachés dans la zone qui défile ; trois boutons à contour forment un bloc lourd (passer les deux du milieu en boutons texte avec icône). Boutons sur 2 lignes : centrer texte et icône comme les boutons sur une ligne (un `PrimaryButton(icon, label)` commun).
- Code famille : 4 chiffres minimum aujourd'hui, prévoir 6 et refuser les années de naissance ; calcul PBKDF2 hors du fil principal.
- `MmsFileProvider` non exporté depuis v0.2.0 : à confirmer pendant l'essai MMS réel.

## Comment on travaille ici (leçons apprises)
- **Compiler sur la machine de dev seulement via `~/.local/bin/build`** (un build à la fois, mémoire plafonnée : un build lancé sans ce wrapper a déjà fait planter la machine), par la session principale, au premier plan. Ou dans la CI, ou dans une session **Claude Code sur le web**, dont l'environnement installe Gradle et le SDK Android ([`scripts/cloud-setup.sh`](../scripts/cloud-setup.sh), à copier dans le « Setup script » de l'environnement). Pas d'émulateur dans le cloud : les tests d'interface restent dans la CI.
- Toute PR : relecteurs de `.claude/agents` selon `CLAUDE.md`, **tous** les checks verts (y compris CodeQL, pas seulement `ci-ok`) avant fusion ; ne supprimer une branche qu'une fois la PR vraiment fusionnée.
- `main` est protégée (PR, `ci-ok`, CodeQL sans alerte grave) ; seuls les administrateurs créent des tags `v*`.
- Publier : tag `vX.Y.Z` → le run *Release* attend l'approbation de l'environnement `release` → AAB signé → test interne Play → release GitHub avec l'AAB.
- Captures pour voir un changement d'interface sans téléphone : artefact CI `launcher-screenshots-jvm` (variantes `phone`, `small`, `font200`, `store` = format Play).
- Dépôt public : jamais de secret, de chemin de clé ni de donnée personnelle dans un commit, une issue ou une PR ; les failles se signalent en privé.
