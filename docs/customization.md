# Personnaliser l'interface (JSON)

L'apparence de l'écran d'accueil du launcher est décrite par un fichier JSON : couleurs, taille du texte, liste et ordre des tuiles, libellés, icônes. Aucun code à modifier.

- **Défaut livré** : [`apps/launcher-android/app/src/main/assets/ui-config.default.json`](../apps/launcher-android/app/src/main/assets/ui-config.default.json).
- **Sur un téléphone, sans fichier** : « Réglages famille » → *Couleurs* : cinq palettes prêtes, chacune montrée avec ses propres couleurs (Châtaigne par défaut, Bleu nuit, Sapin, Contraste maximal pour une vue faible, Sombre doux contre l'éblouissement). Le choix garde les cases et la taille du texte. Toutes passent les garde-fous ci-dessous, y compris pour une personne daltonienne. Si les couleurs enregistrées viennent d'un fichier importé, une ligne « Couleurs personnalisées » l'indique ; choisir une palette les remplace.
- **Sur un téléphone, avec un fichier** : « Réglages famille » → *Apparence (avancé)* → *Importer un fichier d'apparence (JSON)*. Le fichier est vérifié ; s'il est refusé, la raison est affichée et rien ne change. *Revenir à l'apparence par défaut* annule l'import.
- **Pour un développeur** : modifiez le fichier par défaut dans le dépôt. Un schéma JSON pour votre éditeur est fourni : [`ui-config.schema.json`](ui-config.schema.json) (`"$schema"` accepté mais facultatif).

## Format (version 1)
```json
{
  "schemaVersion": 1,
  "theme": {
    "background": "#FFFBF6",
    "text": "#1B1411",
    "primary": "#7A4419",
    "onPrimary": "#FFFFFF",
    "tile": "#F4E6D9",
    "accent": "#FFE0BF",
    "fontScale": 1.0
  },
  "home": {
    "columns": 2,
    "tiles": [
      { "id": "call", "action": "call", "icon": "call" },
      { "id": "messages", "action": "messages", "label": "Courrier", "icon": "sms" }
    ]
  }
}
```
Tous les champs sauf `schemaVersion` sont facultatifs : ce qui manque prend la valeur par défaut (couleurs de la palette Châtaigne).

| Champ | Règle |
|---|---|
| `theme.*` (couleurs) | `#RRGGBB` |
| `theme.fontScale` | de 1 à 1,6. Multiplie la taille de tout le texte ; **jamais en dessous de 1** pour garder le texte à 24 sp minimum |
| `home.columns` | 1 ou 2 |
| `home.tiles` | de 1 à 8 tuiles, `id` unique (1–32 caractères) |
| `tiles[].action` | `call`, `messages`, `camera`, `gallery`, `help` (« À l'aide »), `app` (liste fermée : le JSON ne peut pas lancer autre chose) |
| `tiles[].package` | **obligatoire pour `app`, interdit sinon** : le nom Android de l'application à ouvrir (`com.whatsapp`). La tuile affiche le nom et l'icône de cette application ; si elle n'est plus installée, un message simple s'affiche au toucher |
| `tiles[].label` | facultatif, 1–24 caractères ; sinon libellé français par défaut de l'action |
| `tiles[].icon` | `call`, `sms`, `camera`, `photos`, `favorite`, `home`, `person`, `music`, `tv`, `sun`, `help` ; sinon l'icône de l'action |

## Modifier les cases sans fichier : « Cases de l'accueil »
Dans « Réglages famille », la section **Cases de l'accueil** permet de **monter, descendre, retirer** une case, de **remettre** une case d'origine retirée (Appeler, Messages, Photo, Mes photos) et d'**ajouter une application** du téléphone (liste avec icônes, recherche par le début du nom). De 1 à 8 cases (au-delà de 4, les images sont plus petites pour que tout tienne sans faire défiler) ; la dernière ne peut pas être retirée. Retirer demande deux touches et s'annule tout seul après 4 secondes. Certaines applications sont **refusées** : Réglages, boutiques d'applications, installateurs, prise de contrôle à distance et Simple elle-même ; une case application garde toujours le nom réel de l'application (pas de `label`). Les couleurs et la taille du texte ne changent pas. « Remettre les 4 cases d'origine » annule tout. Le launcher voit seulement les applications qui ont une icône de lancement (aucune permission « toutes les applications »).

## Garde-fous pour les seniors
Un mauvais fichier ne doit jamais rendre le téléphone illisible, donc il est **refusé** (pas corrigé en silence) si :
- le contraste (WCAG) est inférieur à **4,5:1** entre `text` et `background`, `tile` ou `accent`, ou entre `onPrimary` et `primary` (visez 7:1, comme la palette par défaut), ou inférieur à **3:1** entre `primary` et `background`, `tile` ou `accent` (le bouton principal doit se détacher du fond ; pour `accent`, dans un nouveau fichier seulement) ;
- **et, pour un nouveau fichier, ces seuils valent aussi pour une personne daltonienne** : chaque paire est recalculée après simulation de la protanopie, de la deutéranopie et de la tritanopie (matrices de Machado et al., 2009), et c'est le plus faible des résultats qui compte. Un bouton rouge sur une tuile verte de même clarté est refusé, mais aussi un fichier juste au-dessus des seuils (blanc sur bleu `#1976D2` : 4,6:1 en vue normale, 4,0:1 en tritanopie). Un fichier importé avant cette règle continue d'être utilisé ; il est revérifié à l'import suivant ;
- le texte serait plus petit que par défaut ;
- le fichier dépasse 20 000 caractères ou contient une action inconnue.

## Ce qui n'est pas (encore) personnalisable
Les textes des autres écrans (appel, messages), la disposition de ces écrans et l'ajout de nouvelles actions : cela demande du code. Les nouvelles actions sont ajoutées dans `TileAction` (`config/UiConfig.kt`).

## Réglages famille (accès caché)

Les réglages ne sont pas visibles sur l'accueil de Jean-Pierre. Pour les ouvrir : toucher **7 fois de suite, rapidement (moins de 4 secondes), l'heure** en haut de l'accueil. Si la famille a choisi un code, il est ensuite demandé.

Dans les réglages, la section « Qui apparaît sur l'accueil » liste tous les contacts du téléphone (avec recherche) : activer un interrupteur affiche la personne sur l'accueil. Si personne n'est activé, ce sont les contacts marqués d'une étoile qui s'affichent. Seuls les identifiants des contacts choisis sont mémorisés, sur le téléphone.
