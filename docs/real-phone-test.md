# Essai sur un vrai téléphone (SMS et MMS)

Ce que l'émulateur ne peut pas vérifier : les **vrais SMS et MMS d'un opérateur**, la double SIM, la dictée, le son. Depuis la v0.2.0, la version Google Play propose déjà le rôle SMS : cet essai doit confirmer qu'il est sûr avant le test fermé et la production. La version de test (APK debug) propose en plus le « mode direct » (voir plus bas).

> ⚠️ **Pas sur le téléphone de Jean-Pierre, ni sur un téléphone dont vous avez besoin au quotidien.** La version de test devient l'application SMS du téléphone : tant que les MMS n'ont pas été éprouvés, un message pourrait être perdu. Utilisez **votre** téléphone, avec une SIM, et un second téléphone (ou un proche) pour envoyer les messages.

## 1. Installer la version de test
1. Sur GitHub, onglet *Actions* → dernier run vert de la branche `main` → artefact **`launcher-debug-apk`** → télécharger et décompresser.
   En ligne de commande : `gh run download <id-du-run> -n launcher-debug-apk`.
2. Copier `app-debug.apk` sur le téléphone et l'ouvrir (autoriser « Installer des applications inconnues » pour l'application utilisée). Ou, avec le débogage USB : `adb install -r app-debug.apk`.
3. Appuyer sur Accueil : Android propose de choisir l'application d'accueil → **Simple**, « Toujours ».

## 2. Devenir l'application SMS
Sur l'accueil, toucher **Messages**. L'explication s'affiche ; **Continuer**, puis « Oui » à la question d'Android. Vos anciens SMS sont copiés dans Simple (ils restent aussi dans Android).

## 3. Les essais (cochez, notez ce qui ne va pas)
Avec un **autre téléphone** (ou un proche) :
- [ ] Il envoie un **SMS** : il apparaît dans Simple, avec la notification, le nom de la personne si elle est dans vos contacts.
- [ ] Vous **répondez** en dictant : le message part, passe à « Envoyé » puis « Reçu ».
- [ ] Il envoie une **photo par MMS** (application Messages, *pas* WhatsApp) : la bulle « Photo en cours de réception… » apparaît, puis la photo.
- [ ] Il envoie une photo **avec du texte**.
- [ ] Il envoie **plusieurs photos** d'un coup.
- [ ] Vous touchez la photo : elle s'agrandit, **Retour** revient.
- [ ] Mettez le téléphone en **mode avion**, faites envoyer une photo, remettez le réseau : la photo doit arriver ou apparaître « Cette photo n'est pas arrivée » avec **Recevoir à nouveau**.
- [ ] Vous **envoyez une photo** : *Envoyer une photo* → prendre / choisir → aperçu → *Envoyer* : elle arrive sur l'autre téléphone.
- [ ] La même photo envoyée **n'apparaît pas deux fois** chez vous (l'opérateur ne renvoie pas la notification).
- [ ] **WhatsApp** : un proche vous écrit sur WhatsApp (notification **non balayée**) : le message apparaît dans Simple ; vous **répondez** en dictant ; il reçoit la réponse sur WhatsApp. Balayez ensuite la notification : le bouton « Répondre » est remplacé par « Ouvrir WhatsApp ».
- [ ] **À l'aide** : choisissez deux proches, ajoutez la case, appelez le premier, raccrochez : le second est toujours proposé.
- [ ] **Rappel** : créez-en un dans 5 minutes, éteignez l'écran : le téléphone sonne (notez le retard) ; ne répondez pas : il sonne de nouveau un quart d'heure plus tard ; **C'est fait** l'arrête. Redémarrez le téléphone : le rappel du lendemain sonne.
- [ ] **Son coupé** : baissez la sonnerie jusqu'au vibreur, puis au silence : l'accueil affiche « Le son est coupé » ; **Remettre le son** le rétablit (ou ouvre le réglage du son : notez-le, avec la marque du téléphone). Même essai en **mode avion**.
- [ ] **Écouter** avec le volume des médias à zéro : on entend la voix ; **Arrêter** la coupe aussitôt.
- [ ] **Appel manqué** (accès aux notifications activé) : un proche enregistré dans les contacts appelle, ne décrochez pas : « … a appelé » s'affiche sur l'accueil avec sa photo et la bonne heure ; **Rappeler** demande confirmation puis appelle, et le bandeau disparaît. Recommencez avec un **appel WhatsApp**, puis avec un numéro **absent** des contacts (pas de bouton Rappeler). Touchez **C'est vu**, attendez 10 secondes, redémarrez le téléphone : le bandeau ne revient pas. Refaites un appel manqué, touchez **C'est vu** puis **Annuler** : le bandeau revient. **Note pour la famille** : si l'heure affichée n'est pas celle de l'appel, ou si le bandeau revient seul, notez la marque du téléphone (certaines applications Téléphone ne donnent pas l'heure de l'appel).
- [ ] Un **code de sécurité** reçu par SMS (banque, site) est masqué (« Message de sécurité ») et n'est pas lu à voix haute.
- [ ] Vous recevez un message d'un **numéro inconnu** : il s'affiche par son numéro.

### Déjà essayé
**Samsung Galaxy S21, Android 15 (One UI 7), 23 décembre 2026**, version de test de la future v0.4.0, sans SMS ni appel :
- Bon : accueil (démarrage à froid en 0,9 s, défilement fluide), son remis depuis le vibreur en un geste et depuis « Muet » par les réglages, rappel qui sonne écran éteint (2 minutes de retard pour une attente de moins de 3 minutes), « C'est fait » et « Annuler », écran « Qui appeler ? ».
- Corrigé, puis revérifié le même jour : un rappel du lendemain pouvait sonner jusqu'à une heure trop tard (après correction, réglé 32 minutes avant : 14 h 50 pile, répétition avec 2 minutes de retard, écran allumé) ; sonnerie à 1 sur 15 au retour de « Muet » (12 après correction) ; mots de Samsung ; « Ouvrir le réglage » qui ramenait une ancienne page des réglages.
- **Écran verrouillé** : selon son réglage, Samsung ne montre des notifications que de petites icônes. Pour voir « Un rappel », la famille choisit l'affichage en cartes (Réglages › Notifications › Notifications sur l'écran de verrouillage). Ce choix vaut pour toutes les applications : **gardez le contenu masqué**, sinon les messages se lisent sans déverrouiller. À vérifier : « Un rappel » reste lisible.
- Pas essayé : mode avion, rappel après une longue veille (toute une nuit), redémarrage, SMS, MMS, WhatsApp, appels.

**Même téléphone, 24 décembre 2026**, lettres au maximum (×2) et affichage agrandi (écran équivalent à 320 dp) :
- Bon : textes entiers sur l'accueil, l'installation, « Appeler », « Derniers appels », « Mes messages » et une conversation ; réglages ouverts sans code ; liste d'appels du téléphone ; l'appel part 0,8 s après la fin de la voix (mesuré sans appeler : autorisation d'appeler retirée, le clavier s'ouvre à la place) ; anciens SMS repris.
- Corrigé, puis revérifié : après le choix de l'écran d'accueil, les questions s'arrêtaient (Android ouvre le nouvel accueil dans une seconde tâche) ; Simple tenait le rôle SMS mais se croyait refusé (`getDefaultSmsPackage` répond « personne » à une application SMS sans l'accès aux alertes d'urgence : c'est le rôle lui-même qui est lu maintenant).
- Envoi d'un SMS : accepté par Android, mais la SIM par défaut n'avait pas de réseau : « Non envoyé » et « Réessayer » s'affichent bien.
- Pas essayé : SMS qui part et qui arrive vraiment, MMS, WhatsApp, vrai appel manqué, mode avion, longue veille, redémarrage.

**Même téléphone, 27 décembre 2026**, lettres au maximum (×2) :
- Bon : 15 demandes hostiles d'autres applications (liens, codes d'opérateur, fichiers abîmés) refusées ou sans effet, aucune donnée personnelle dans les journaux ; mode avion annoncé sur l'accueil ; « Réessayer » touché deux fois de suite : un seul envoi, un seul message ; « Non envoyé » dans la liste ; flèches ; « Écouter » et « Arrêter » ; « Retour » ferme la recherche sans quitter « Appeler ».
- Corrigé : après un historique endommagé, « Pas encore de messages » restait affiché alors que le téléphone avait encore les SMS ; après un envoi, le nouveau message restait sous le bord de l'écran.
- Toujours pas essayé : SMS qui part et qui arrive vraiment, MMS, WhatsApp, vrai appel manqué, longue veille, redémarrage avec un code.

## 4. Revenir en arrière
Réglages Android → Applications → Applications par défaut → **Application SMS** → choisissez l'ancienne. Rien n'est perdu côté Android.

## 5. Ce qu'il faut me renvoyer
- Pour chaque case : OK ou ce qui s'est passé (capture d'écran si possible).
- Votre **opérateur** et le modèle du téléphone.
- Si un MMS n'arrive pas : l'heure exacte, et si l'application d'origine le recevait.

### Option : me laisser regarder les journaux en direct
Je ne peux pas accéder à votre téléphone par défaut. Si vous le souhaitez, vous pouvez activer *Options pour les développeurs → Débogage sans fil* et me donner l'adresse et le port affichés, **uniquement sur votre réseau Wi-Fi**, le temps de l'essai ; ADB donne un contrôle complet du téléphone : désactivez-le après. Ce n'est pas nécessaire : les journaux de l'application ne contiennent volontairement ni messages, ni numéros.

## Ouvrir les réglages de la famille
- **Première installation** : le guide demande chaque étape avec « Continuer ». Tant qu'il en manque une, un bouton « Pour la famille : finir l'installation » reste en bas de l'accueil pendant **30 minutes**. Le code famille est facultatif (« Réglages famille › Code famille »).
- **Ensuite** : touchez 7 fois de suite l'heure sur l'accueil, ou ouvrez l'icône « Réglages » de Simple dans la liste des applications (si Simple est le lanceur : Réglages Android › Applications › Simple › Ouvrir). Les deux demandent le code, s'il y en a un.
- Dans les réglages : « Qui voulez-vous appeler ? » affiche deux onglets, **Favoris** (les personnes choisies ici) et **Général** (tous les contacts du téléphone), plus un bouton **Chercher** avec un gros clavier pour trouver une personne par les premières lettres de son prénom.
- « Écrire un message » : si Simple n'est pas encore l'application SMS par défaut, la question est reposée ; si elle n'est pas disponible dans cette version, un message simple s'affiche (jamais Google Messages).

## Messages en mode direct
*Versions de test seulement.* Si Android ne propose pas de faire de Simple l'application SMS (cas fréquent d'une application installée à la main), touchez « Continuer » dans « Messages » : après la question du rôle, Simple demande les permissions **SMS** (autorisez-les) et **copie vos SMS existants** dans son historique ; les nouveaux sont copiés à chaque ouverture. « Écrire un message » envoie ensuite directement. Les SMS envoyés ainsi n'apparaissent pas dans l'autre application de messages. Si les permissions SMS sont grisées : voir l'aide « paramètres restreints » ci-dessous.

## Les messages ne marchent pas ?
Ouvrez « Réglages famille » : la section **Messages** dit en clair où ça bloque.
1. **« Application SMS du téléphone : une autre »** → touchez **Faire de Simple l'application SMS** et acceptez la question d'Android. Sans cela, Simple ne voit que les SMS annoncés par les notifications, et ne peut pas écrire elle-même.
2. **La question ne s'affiche pas, ou le bouton ne change rien** → si le texte « installée à la main » est présent, c'est le blocage d'Android 13+ pour les applications hors boutique : touchez **Ouvrir les infos de l'application**, puis ⋮ (en haut à droite) › **Autoriser les paramètres restreints**, puis revenez et réessayez. La même autorisation débloque « Lecture des notifications ».
3. **« Lecture des notifications : désactivée »** → touchez « Ouvrir l'accès aux notifications » plus bas, activez Simple (voir 2 si c'est grisé).
4. **Rien de tout cela** → notez le texte exact affiché dans cette section et le modèle du téléphone, et ouvrez une issue.
Une version « release » (Google Play) propose le rôle SMS mais **pas** le mode direct (voir le commentaire de `src/debug/AndroidManifest.xml`) : pour essayer le mode direct, utilisez l'APK debug de la CI.

## Changer les cases de l'accueil
« Réglages famille › Cases de l'accueil » : montez, descendez ou retirez une case, remettez une case d'origine, ou **ajoutez une application du téléphone** (WhatsApp, une application de vidéos…) : la case reprend le nom et l'icône de l'application. De 1 à 8 cases. Vérifiez sur l'accueil que chaque case ouvre bien ce qu'elle annonce.

### Revenir à l'accueil depuis une application
Simple est l'application d'**accueil** du téléphone (choisissez-la dans Android : Réglages › Applications › Applications par défaut › Application d'accueil). Depuis n'importe quelle application ouverte par une case, le bouton **Accueil** d'Android (la maison, ou le geste « glisser vers le haut ») ramène sur l'accueil de Jean-Pierre. Gardez de préférence la **navigation à 3 boutons** (Réglages › Système › Navigation) : le bouton maison est toujours visible. Une case dont l'application a été désinstallée affiche un triangle d'avertissement et « Application absente ».

## Écrire un message à quelqu'un
« Messages › Écrire un message » ouvre le même choix que pour appeler : **Favoris**, **Général** (tous les contacts du téléphone) et **Chercher** (clavier de lettres : le début du prénom suffit). « Reculer » et « Recommencer » restent à côté des lettres tapées.

## Message pas reçu ? Le journal de Réglages famille
« Réglages famille › Messages » montre « Ce qui s'est passé ces derniers temps » : une ligne par message vu par Simple, avec la raison quand il est écarté (« catégorie … : pas un message », « sans expéditeur », « ressemble à un code »…), et quand les SMS sont copiés. Envoyez-vous un message WhatsApp et un SMS, attendez quelques secondes, touchez « Actualiser » :
- **aucune ligne « Notification WhatsApp »** → l'accès aux notifications est coupé ou bloqué (bouton « Ouvrir l'accès aux notifications » juste au-dessus ; voir « paramètres restreints ») ;
- **« Notification … : ignorée (…) »** → la raison est écrite : envoyez-la moi ;
- **aucune ligne « SMS reçu »** → la permission de réception des SMS n'est pas accordée (touchez « Autoriser la lecture et l'envoi des SMS »).
Le journal ne contient ni nom, ni numéro, ni texte de message.

## Un contact est introuvable ?
« Réglages famille » indique, au bas de « Qui apparaît dans Appeler », **combien de contacts Simple voit**. Seuls les contacts qui ont un **numéro de téléphone** enregistré sont listés (un contact créé seulement par WhatsApp, sans numéro dans le carnet du téléphone, n'en fait pas partie). Dans la recherche, tapez les lettres **sans tiret ni espace** : « JEANB » trouve « Jean-Baptiste », « MAMAN » trouve « Maman », « Grand-maman » et « Paul Maman ». Si l'écran dit « Je vois N contacts », comparez avec votre carnet.

