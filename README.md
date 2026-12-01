# Poker Banque

Application Android qui sert de **banque** pour une soirée poker : jetons de chacun, mises, pot, gagnant.
Les cartes restent physiques, l'appli ne gère que l'argent.

## Comment ça marche

- **Téléphone hôte** : il lance un petit serveur (port 8080) et affiche les liens à donner (`http://192.168.x.x:8080`).
- **Les autres joueurs** : ils ouvrent le lien dans n'importe quel navigateur, ou dans l'appli (bouton « Rejoindre une table »).
- **Sans internet** : le serveur est interne au réseau. Il suffit que tout le monde soit sur le même Wi-Fi, ou que l'hôte active le **partage de connexion** (point d'accès Wi-Fi) et que les autres s'y connectent. Aucun accès internet n'est nécessaire.

## Utilisation

1. Hôte : ouvrir l'appli, « Je suis l'hôte », régler les jetons de départ (⚙ Réglages), puis partager le lien.
2. Joueurs : ouvrir le lien, saisir un prénom, s'asseoir.
3. En jeu, il n'y a pas d'ordre de passage : dès que quelqu'un mise, les autres voient « Paie X pour suivre, relance, ou couche-toi » et peuvent suivre, relancer ou se coucher.
4. C'est toujours l'hôte qui attribue le pot en appuyant sur « Gagnant » (ou « Égalité »). À ce moment, tous les joueurs couchés reviennent dans la partie.
5. « Nouveau tour de mises » remet les mises du tour à zéro (le pot reste).
6. Un joueur à 0 jeton : l'hôte appuie sur « 💸 Endetter » et choisit le montant. Le joueur repart avec ces jetons, sa dette est affichée (badge « dette ») jusqu'à « Nouvelle partie ».
7. L'hôte peut aussi ajouter/retirer des jetons et exclure un joueur.

Tourner l'écran ne coupe ni le serveur ni la partie. Les actions d'administration ne marchent que depuis le téléphone hôte.

## Compiler l'APK

1. Ouvrir ce dossier dans Android Studio (version récente), laisser Gradle se synchroniser.
2. Brancher un téléphone ou utiliser un émulateur, puis Run.
3. Pour un APK partageable : Build > Build APK(s).

Le code n'a pas pu être compilé ni testé dans cet environnement (pas d'accès réseau pour Gradle). Il faudra peut-être corriger de petites erreurs à la première compilation.

## Limites de cette V1

- Le serveur s'arrête si Android ferme l'appli en arrière-plan : garder l'écran de l'hôte ouvert (l'écran reste allumé automatiquement).
- Pas de mot de passe de table : n'importe qui sur le même réseau avec le lien peut rejoindre.
- Pas de QR code ni de service en arrière-plan (idées pour la V2), ni de blinds automatiques.
- Jouer à distance via internet nécessiterait un tunnel ou un serveur public, non inclus.
