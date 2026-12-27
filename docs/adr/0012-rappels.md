# 0012 — Rappels quotidiens écrits par la famille

Statut : accepté (2026-12-23), à la demande du mainteneur.

## Contexte
Les rappels de médicaments sont courants dans les applications pour personnes âgées (BaldPhone). Un rappel faux, tardif ou répété peut pourtant faire prendre une dose en trop ou au mauvais moment.

## Décision
- Un rappel est **une phrase de la famille, chaque jour à la même heure** (« Médicaments du matin », « Arroser les plantes ») : ni dose, ni nom de médicament demandé, ni conseil. Six au plus.
- À l'heure dite : une notification qui sonne, et sur l'accueil la phrase avec **« C'est fait »** (annulable 8 secondes). Elle sonne de nouveau tous les quarts d'heure pendant une heure. Un téléphone rallumé plus tard montre le rappel sans sonner.
- Sur l'accueil, le rappel passe avant tout autre bandeau **tant qu'il sonne** (la première heure), même le mode avion : seul « C'est fait » l'arrête. Ensuite, le mode avion et l'appel manqué reprennent la première place. Si le son est coupé, le bandeau du rappel le dit.
- Seul le bouton « C'est fait » répond, jamais la carte entière, même sur un petit écran : toucher la phrase pour la lire ne doit pas la noter comme faite.
- **Au bout de trois heures le rappel disparaît** : afficher « Médicaments du matin » le soir serait dangereux.
- « C'est fait » vaut pour la journée, sans historique : Simple ne sait pas si la chose a été faite, et ne prétend pas le savoir. Personne n'est prévenu d'un oubli ; les réglages le disent, et disent que ce n'est pas un dispositif médical.
- La notification dit « Un rappel » et l'heure, **jamais la phrase** : elle peut parler de santé, et un écran verrouillé, une montre ou une application qui lit les notifications la verraient. La phrase est sur l'accueil.
- Heure approximative (`setAndAllowWhileIdle`) : quelques minutes de retard possibles. Android s'accorde une marge des trois quarts de l'attente, **jusqu'à une heure** (mesuré sur un Galaxy S21) : Simple se fait donc réveiller par étapes, de plus en plus près de l'heure, et la marge finale est d'environ six minutes (neuf sur Android 11 et avant, onze pour les répétitions). C'est un calcul : à mesurer sur un téléphone en veille. L'alarme exacte demande une autorisation que Google Play réserve aux réveils et agendas.
- Nouvelle permission ordinaire : `RECEIVE_BOOT_COMPLETED`, car Android oublie les alarmes au redémarrage.

## Conséquences
- Play Console : répondre à la **déclaration « Applications de santé »** avant de promouvoir cette version, et ne pas présenter Simple comme une application de suivi de traitement.
- Un constructeur qui bloque les applications en arrière-plan peut retarder la sonnerie : à essayer sur de vrais téléphones. Le bandeau de l'accueil ne dépend pas de l'alarme.
- Après un redémarrage (panne de batterie, mise à jour de nuit), rien ne sonne **tant que le téléphone n'a pas été déverrouillé une fois** si un code le protège : Android ne donne pas les données des applications avant.

## Alternatives écartées
Prévenir la famille d'un oubli (envoi de SMS automatique, donnée de santé) ; doses, stocks, ordonnances (application médicale) ; jours de la semaine (à ajouter si une famille le demande).
