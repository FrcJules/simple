---
description: Lance toute la vérification qualité (build local plafonné, puis CI)
---
1. Sur la machine de dev : `. ~/tools/env.sh` puis, dans `apps/launcher-android`, `~/.local/bin/build gradle --console=plain :app:lintDebug :app:lintRelease :app:testDebugUnitTest :app:assembleDebug -Proborazzi.test.record=true` (jamais `gradle` sans le wrapper, jamais deux builds à la fois, au premier plan). Regarde les captures de `app/build/outputs/roborazzi/` si l'interface a changé.
2. Pousse la branche, ouvre ou mets à jour sa PR, puis suis la CI : `gh pr checks <n> --watch`. Lis **tous** les checks (y compris CodeQL et les tests sur émulateur), pas seulement `ci-ok`.
3. En cas d'échec, lis le journal (`gh run view <id> --log-failed` ou le log local) et résume les erreurs avec fichier:ligne, puis propose des corrections. Ne corrige rien sans le dire.
