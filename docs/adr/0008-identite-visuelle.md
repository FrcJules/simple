# 0008 — Identité visuelle : nom, logo, palette, police, vue daltonienne

Statut : accepté (2026-12-10).

## Contexte
L'application n'avait pas d'identité : une icône en cœur sur fond bleu, la police du système, une seule palette bleue, et un titre de Store (« Simple : accueil senior ») qui dit « senior » sans dire ce que fait l'app. Le nom « Présence » a été écarté : le produit est un **téléphone simplifié**, le nom doit le dire. Avec l'âge, la vue baisse (contraste, cristallin qui jaunit) et environ 8 % des hommes sont daltoniens : les couleurs doivent rester distinctes pour eux.

## Décision
- **Nom** : on garde « Simple » ; titre du Store « Simple : téléphone facile » (« Simple: easy phone »). Jamais « senior », « papy » ou « âge » dans le nom : la personne doit être fière de son téléphone. L'identifiant du paquet ne change pas.
- **Logo** : quatre grandes cases, la première pleine — l'accueil lui-même. Deux couleurs, lisible à 20 px, même dessin pour l'icône monochrome d'Android 13+.
- **Palette par défaut « Brique »** (`#9C3412` sur `#FFFBF6`) : chaleureuse, au moins 6:1 partout. Quatre autres palettes prêtes (`ThemePreset`) : Bleu nuit (l'ancienne), Sapin, Contraste maximal, Sombre doux, au choix dans les réglages famille.
- **Police Atkinson Hyperlegible** (Braille Institute), Regular et Bold seulement (≈ 110 Ko), licence SIL OFL 1.1 compatible Apache-2.0, fichiers non modifiés et licence dans `apps/launcher-android/third_party/atkinson-hyperlegible/`.
- **Vue daltonienne vérifiée** : `Contrast.worstRatio` recalcule chaque contraste après simulation (matrices de Machado, Oliveira & Fernandes 2009 : protanopie, deutéranopie, tritanopie ; et vision sans couleur) et le parser applique ses seuils au plus faible résultat. Les palettes prêtes sont testées avec des seuils plus stricts (`ThemePresetTest`).
- Règle inchangée et toujours prioritaire : **aucune information portée par la couleur seule** (forme, texte, bordure en plus).

## Conséquences
- Un fichier d'apparence qui passait avant peut être refusé s'il oppose deux couleurs de même clarté (rouge/vert typiquement) : c'est voulu.
- Les captures d'écran (Roborazzi, Store) changent toutes de couleur et de police.
- Une police embarquée de plus : à mettre à jour à la main si le Braille Institute publie une correction (pas de dépendance réseau ni de Google Fonts téléchargeable, l'app n'a pas Internet).
- « Œil âgé » (cristallin jauni, flou) n'est pas simulé par les tests : pas de modèle fiable ; la palette Contraste maximal sert ce cas.
