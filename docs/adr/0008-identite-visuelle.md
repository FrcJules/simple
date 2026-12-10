# 0008 — Identité visuelle : nom, logo, palette, police, vue daltonienne

Statut : accepté (2026-12-10).

## Contexte
L'application n'avait pas d'identité : une icône en cœur sur fond bleu, la police du système, une seule palette bleue, et un titre de Store (« Simple : accueil senior ») qui dit « senior » sans dire ce que fait l'app. Le nom « Présence » a été écarté : le produit est un **téléphone simplifié**, le nom doit le dire. Avec l'âge, la vue baisse (contraste, cristallin qui jaunit) et environ 8 % des hommes sont daltoniens : les couleurs doivent rester distinctes pour eux.

## Décision
- **Nom** : on garde « Simple » ; titre du Store « Simple : téléphone facile » (« Simple: easy phone »). Jamais « senior », « papy » ou « âge » dans le nom : la personne doit être fière de son téléphone. L'identifiant du paquet ne change pas.
- **Logo** : quatre grandes cases, la première pleine — l'accueil lui-même. Deux couleurs, lisible à 20 px, même dessin pour l'icône monochrome d'Android 13+.
- **Palette par défaut « Châtaigne »**, un brun chaud (`#7A4419` sur `#FFFBF6`) : chaleureuse ; même en vue daltonienne simulée, texte ≥ 14:1, bouton ≥ 7:1, couleur principale sur une case ≥ 6:1. Un rouge brique (`#9C3412`) a été écarté après revue : sur un téléphone, le rouge veut dire « raccrocher » ou « danger », et c'est la couleur du bouton sur lequel le senior doit appuyer. Quatre autres palettes prêtes (`ThemePreset`) : Bleu nuit (l'ancienne), Sapin, Contraste maximal, Sombre doux, au choix dans les réglages famille.
- **Police Atkinson Hyperlegible** (Braille Institute), Regular et Bold seulement (≈ 110 Ko), licence SIL OFL 1.1 compatible Apache-2.0, fichiers non modifiés et licence dans `apps/launcher-android/third_party/atkinson-hyperlegible/`. Son zéro barré (« 3Ø »), qui le distingue du O, est gardé : on observera la réaction lors de l'essai sur un vrai téléphone.
- **Vue daltonienne vérifiée** : `Contrast.worstRatio` recalcule chaque contraste après simulation (matrices de Machado, Oliveira & Fernandes 2009 : protanopie, deutéranopie, tritanopie ; la vision sans couleur n'a pas besoin de simulation, le ratio WCAG ne dépend que de la luminance) et le parser applique ses seuils au plus faible résultat **pour tout nouveau fichier**. Un fichier déjà enregistré est rechargé avec la règle d'avant, pour qu'une mise à jour ne fasse jamais perdre en silence les cases et les couleurs de la famille. Les palettes prêtes sont testées avec des seuils plus stricts (`ThemePresetTest`).
- **Cases de l'accueil entourées** d'un trait de 2 dp couleur du texte : la couleur de case est proche du fond (≈ 1,2:1) dans toutes les palettes, le contour montre où chaque case commence.
- Règle inchangée et toujours prioritaire : **aucune information portée par la couleur seule** (forme, texte, bordure en plus).

## Conséquences
- Un nouveau fichier d'apparence peut être refusé s'il oppose deux couleurs de même clarté (rouge/vert typiquement) ou s'il est juste au-dessus des seuils : les simulations baissent de 10 à 15 % le contraste des paires saturées. C'est voulu ; le message le dit.
- Un téléphone sans fichier d'apparence passe du bleu au brun à la mise à jour : annoncé dans les notes de version Play (`distribution/whatsnew/`), pour la famille.
- Les captures d'écran (Roborazzi, Store) changent toutes de couleur et de police.
- Une police embarquée de plus : à mettre à jour à la main si le Braille Institute publie une correction (pas de dépendance réseau ni de Google Fonts téléchargeable, l'app n'a pas Internet).
- « Œil âgé » (cristallin jauni, flou) n'est pas simulé par les tests : pas de modèle fiable ; la palette Contraste maximal sert ce cas.
