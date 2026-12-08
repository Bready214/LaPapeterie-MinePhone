<div align="center">

# 📱 La Papeterie — MinePhone

**Un téléphone complet dans Minecraft : carte SIM, appels, messages, groupes, photos, MineChats, MineGram, GPS, Bluetooth, banque et même un ordinateur avec imprimante.**

![Minecraft](https://img.shields.io/badge/Minecraft-1.20.1-62B47A)
![Forge](https://img.shields.io/badge/Forge-47.x-E04E14)
![Java](https://img.shields.io/badge/Java-17-007396)
![Version](https://img.shields.io/badge/version-2.35.0-6C5CE7)
![Licence](https://img.shields.io/badge/licence-All%20Rights%20Reserved-lightgrey)

</div>

---

## Sommaire

- [Fonctionnalités](#-fonctionnalités)
- [Installation](#-installation)
- [Prise en main](#-prise-en-main)
- [Ordinateur, box et imprimante](#-ordinateur-box-et-imprimante)
- [Applications et intégrations](#-applications-et-intégrations)
- [Commandes et configuration](#-commandes-et-configuration)
- [Données et sécurité](#-données-et-sécurité)
- [Compiler depuis les sources](#-compiler-depuis-les-sources)
- [La suite La Papeterie](#-la-suite-la-papeterie)
- [Crédits et licence](#-crédits-et-licence)

## ✨ Fonctionnalités

### 📱 Téléphone et MineOS
- Téléphones avec **carte SIM**, numéro, code **PIN** et code **PUK**. Ouverture au clic droit ou avec la touche **Y** (modifiable dans les contrôles).
- **Propriétaire** : le premier joueur qui déverrouille le téléphone (ou qui s'en sert, sans code) en devient propriétaire ; son nom s'affiche dans Réglages et sur « Ma fiche », avec sa **photo de profil** choisie dans la galerie.
- **Une mémoire par appareil** : chaque téléphone (UUID) et chaque PC garde ses comptes, sa banque, ses photos et ses applis. Les sessions appartiennent à l'appareil, pas au joueur. Un téléphone copié en créatif est vierge.
- **Écran vivant en main** (Forge et Fabric) : le téléphone tenu affiche son écran verrouillé (fond d'écran, heure, date, notifications) ; tenu droit, bras levé, en vue 3ᵉ personne. En qualité **Réaliste** ([La Papeterie - Qualité](https://github.com/Yahiito/LaPapeterie-Qualite)), l'écran tenu montre l'interface ouverte (application en cours), et les joueurs proches (64 blocs) voient le vrai écran du téléphone, envoyé une fois par seconde en petite image. Sinon (repli léger) : écran verrouillé chez soi, écran neutre (heure, date) chez les autres.
- **Écran verrouillé** : morceau en cours (titre, artiste) avec précédent, lecture/pause et suivant.
- **Écran d'accueil** : icônes **déplaçables** (appui long), **plusieurs pages** avec balayage gauche/droite.
- **Première configuration** d'un téléphone neuf : installation de MineOS, présentation, thème, taille des icônes, texte en gras, connexion au compte MineMail.
- **Mises à jour de MineOS** : à chaque nouvelle version du mod, le téléphone installe la mise à jour puis affiche les nouveautés (avec un résumé des versions manquées). Version affichée dans Réglages.
- **Stockage réel de 32 Go** (Réglages › Général) : applis, photos et vidéos selon leur vraie taille. Téléphone plein = plus de photo, de vidéo ni d'installation.
- **Affichage** : police d'origine ou **police lisse HD** (Réglages › Luminosité et affichage), textes trop longs réduits puis coupés proprement (« … »), interface réduite d'un cran si l'échelle de Minecraft est trop grande.
- Volume médias sur une courbe douce, **émojis** (bouton ☺) dans les champs de texte, **pavé numérique** partout, y compris dans le navigateur.
- **Notifications** classées par application.

### 📞 Appels, messages et contacts
- Contacts, appels vocaux, SMS (iMessage), historique et notifications.
- **Photo de contact** (choisie dans la galerie, visible dans Contacts, Messages et pendant les appels) et **adresse** de contact (recherche dans les lieux du GPS ou position actuelle ; la toucher lance le GPS).
- **Fiches contact** : envoi par « + » → **Contact** ou « Partager la fiche » ; toucher une fiche reçue l'ajoute aux contacts.
- **Groupes de discussion** dans iMessage, MineChats et MineGram : nom, photo, membres ; bouton **ⓘ** pour renommer, ajouter ou retirer des membres, quitter ; bouton **☎** pour un **appel de groupe**.
- **Appels via Simple Voice Chat** s'il est installé (groupe Voice Chat caché) ; sinon micro propre à MinePhone.
- **AirPods** : quand le téléphone joue du son sans enceinte Bluetooth, le joueur porte des AirPods visibles par tous.
- **Enregistrer une photo reçue** : clic droit sur une photo dans Messages ou sur une publication partagée → « Enregistrer la photo ».
- **Partage** d'un lieu, d'un point ou d'une destination GPS dans Messages, MineChats et MineGram.

### 📷 Photos et vidéos
- Appareil photo et galerie.
- **Vraies vidéos MP4 H.264** (20 images/s, 640 px) avec le son : micro, voix des joueurs proches via Simple Voice Chat, musique de CinemaTV. Durée illimitée.
- Vidéos stockées sur le serveur (`minephone_photos/videos/`) et téléchargées à la demande (cache local `minephone/cache/`).

### 👻 MineChats
- Snaps photo et vidéo (sans limite de durée), chats et **stories** avec barre découpée par snap (clic droit à droite/à gauche pour avancer/reculer), bouton **⬇** pour enregistrer un snap.
- **Story depuis la galerie** et **Souvenirs** : tes snaps reviennent 3 jours après leur envoi (republier, envoyer, enregistrer).
- **Flammes 🔥** : 3 jours d'échange de snaps d'affilée = 3 flammes, puis +1 par jour ; ⌛ = série en danger.
- Couleurs façon Snapchat : **violet** = vidéo, **rouge** = photo, **bleu** = chat.
- **Snap Map** (⌖) : amis connectés sur la carte, avec « Chat » et « Y aller » (GPS). Mode **fantôme**.
- Heure affichée = heure Minecraft (« 14:05 », ou « Mar. 22 Mars · 14:05 » les jours d'avant).

### 📸 MineGram
- Publications, photo de profil, j'aime (aussi sur les commentaires), commentaires façon Insta avec **Répondre** (réponses en retrait, auteur notifié).
- **Messages privés** dans l'appli, **partage** d'une publication en message privé (➤).
- **Identification** @pseudo dans une légende ou un commentaire, avec suggestions dès la première lettre ; la personne est notifiée.
- Onglet ♡ : **Suivre en retour** un nouvel abonné, ou **Message** si tu le suis déjà.

### 🔐 Comptes
- Connexion MineChats / MineGram par **nom d'utilisateur + mot de passe** (l'adresse mail ne sert qu'à l'inscription).
- **Mot de passe oublié** (téléphone et PC) : mot de passe provisoire envoyé sur MineMail.
- **Changer son @** et son mot de passe (MineGram › Modifier le profil ; MineChats › avatar).
- **Connexions gardées** : MineGram, MineChats, MineMail et les sites MineConnect (ANTS, Info.gouv, CréditCraft…) restent connectés après une déconnexion du jeu ou un redémarrage du serveur, jusqu'à « Se déconnecter ».

### 📲 Applications
- **Store** : page de chaque appli (description, taille, catégorie), **notes et avis** partagés par tout le serveur, téléchargements en arrière-plan avec anneau de progression sur l'écran d'accueil.
- **Navigateurs** : Safari intégré, **Chrome** à télécharger (Chromium via MCEF) et appli **Internet** (sites intranet du mod, adaptés au mobile).
- **YouTube** et **YouTube Music** avec lecture en arrière-plan.
- Mail (MineMail), Notes, Calculatrice, Boussole (cap et coordonnées), Lampe torche, Météo, Calendrier, Réglages.
- Jeux : **Serpent**, **Fusion** (tuiles à fusionner) et **Envol** (passer entre les tuyaux).
- Le catalogue dépend des applis installées, des objets utilisés et des mods d'intégration présents.

### 📺 Cast vers CinemaTV
- Sur une vidéo YouTube ou un titre YouTube Music, le bouton Cast envoie la lecture sur un écran **CinemaTV** proche (reprise au même moment).
- **Télécommande** pendant la diffusion : image de la télé, titre, barre d'avance cliquable, lecture/pause, ±10 s, arrêt. Choisir une autre vidéo l'envoie directement sur la télé.

### 🗣️ Lumi, l'assistante vocale
- Dis **« Lumi »** avec le téléphone dans l'inventaire ; elle répond « Oui ? » et écoute ta demande. Appli **Lumi** : toucher l'orbe pour parler, interrupteur pour couper l'écoute.
- **Hors ligne** : reconnaissance [Vosk](https://alphacephei.com/vosk/) (français, avec écoute anglaise en parallèle pour les titres) et voix [Piper](https://github.com/rhasspy/piper) (Windows). Micro de Simple Voice Chat s'il est installé.
- Appels, messages dictés (« envoie salut à Mélissa »), ouverture de n'importe quelle appli, musique sur YouTube Music, diffusion sur la télé (« mets Ciel de Gims sur la télé », « arrête la diffusion »), volume précis, lampe.
- GPS : destination par lieu, rue, contact ou favori, et **lieu le plus proche** (« où est la gare la plus proche »).
- Heure, date, météo, calculs, minuteur, pile ou face, dé, nombre au hasard, blagues, « où suis-je ? ».
- Propose de télécharger une appli manquante ; baisse la musique pendant qu'elle écoute et répond ; ignore les mots parasites et attend la fin de la phrase.
- **Lumi Studio** sur l'ordinateur (admins) : phrases personnalisées avec variantes et morceau libre `{x}`, réponses avec `{x}`, `{heure}`, `{date}`, `{joueur}`, actions enchaînées (appli, musique, GPS, appel, message, lampe, volume, question oui/non, commande serveur), **vocabulaire** avec prononciation. Commandes partagées avec tous les téléphones du serveur.

  Exemple — Phrases : `donne moi un diamant | je veux un diamant` · Réponses : `Tout de suite, {joueur} !` · Actions : `question:Tu es sûr ? ; cmd:/give {joueur} diamond 1`

### 🧭 GPS
- Destination par **adresse**, **lieu**, **balise Xaero's Minimap**, coordonnées **X Y Z**, contact ou **favori** ; liste « À proximité » des lieux et des rues.
- Itinéraire avec **durée, distance, heure d'arrivée**, guidage **vocal** (voix de Lumi, la musique baisse pendant les annonces).
- **Voiture** : routes [FlenixRoads](https://github.com/Bready214/LaPapeterie-FlenixRoads) et chemins de terre ; **à pied** : trajet le plus court.
- **Carte** lue depuis les textures de **Xaero's World Map** (scan local en secours) : glisser pour se déplacer, clic droit glissé pour tourner, molette pour zoomer, boussole (mode boussole ou nord en haut). Toucher la carte pose un point → **S'y rendre** ou affiche l'adresse.
- **Mini-carte** quand le téléphone est rangé : itinéraire, rue actuelle, vitesse en km/h (rouge au-dessus de la limite), panneau de limitation, zoom à la touche **N**.
- Destination ajoutée en point de passage temporaire sur Xaero's Minimap ; **partage** d'une destination (⇪) par message.
- **Réseau de rues** tracé à l'**Outil Voirie** (admins) : types de voie, nom, sens unique, vitesse, **péage**, **pont** ou **tunnel**, interdiction aux voitures, ville, code postal et pays. Le GPS calcule sur ce réseau (sens uniques respectés, option « Sans péage »), annonce les rues (« tournez à droite sur Rue de la Paix »), les péages, ponts et tunnels.
- **Péages débités** sur le compte bancaire en passant en véhicule.
- **Outil Adresses** : numéros de maison (bis, ter, nom de commerce) proposés selon le côté de la rue ; étiquettes affichées en tenant un outil.
- Appli PC **Gestion GPS** (admins) : adresses nommées partagées et onglet **Rues**.

### 📅 Date, heure et météo
- Date et heure du monde fournies par [La Papeterie - Temps](https://github.com/Yahiito/LaPapeterie-Temps) (**obligatoire**) : téléphone, PC, messages, banque, mails et sites affichent le jour et l'heure Minecraft (« Mardi 22 Mars 2010 »). L'heure suit le soleil selon la saison.
- Les dates enregistrées restent fixes, même quand la durée des journées change.
- Appli **Calendrier** : vue du mois et événements personnels.
- **Météo par zones** : outil **Zone météo** (admins, sélection A/B nommée « ville, pays ») ; l'appli Météo affiche la ville, le pays, la température de saison, les **prévisions** de Temps (heure par heure : beau temps, pluie, orage ; « Pluie vers 14:00 », « Fin de l'orage vers 18:30 ») et l'heure du **lever et du coucher du soleil** du jour (selon la saison).

### 🔊 Enceinte Bluetooth
- Bloc **Enceinte Bluetooth** (clic droit pour l'allumer) ; *Réglages → Bluetooth* : recherche des enceintes allumées à **50 blocs**.
- La musique du téléphone sort sur l'enceinte : **tous les joueurs proches l'entendent**, synchronisés, plus faible avec la distance. Chaque téléphone reste indépendant (pas de superposition). La musique s'arrête si le téléphone n'est plus sur le joueur.
- **Autoradio des véhicules** : avec La Papeterie - Véhicules, les radios des véhicules MTS apparaissent aussi dans la liste et diffusent la musique en suivant le véhicule.

### 💻 Ordinateur, box et imprimante
- **Ordinateur portable** à fenêtres : navigateurs **Edge** et **Chrome** (Wi-Fi requis), Photos (import depuis ton vrai PC, envoi vers le téléphone par Bluetooth), Bloc-notes, Paramètres (fond d'écran personnel, police), Lumi Studio et Gestion GPS.
- **Box Internet** pour créer un réseau Wi-Fi local, **imprimante** pour les documents et photos.
- Sites de rôle-play : messagerie, réseau social, banque, ANTS et services publics.

### 🏦 Banque et administration
- **CréditCraft** : connexion avec l'e-mail et le mot de passe du personnage (PersoManager), comptes, IBAN, virements, bénéficiaires enregistrés et historique.
- Cartes d'identité, permis et amendes (Info.gouv, ANTS).
- API `Economy`, `Identity` et `BusinessApi` pour les autres mods.

### 🏢 MineBusiness (entreprises)
- **Demande de création** (nom, activité) depuis l'appli MineBusiness (Store) ; plusieurs entreprises possibles.
- Demande **acceptée ou refusée** par un admin (permission 2) ou un joueur au rôle **mairie** (`/minebusiness mairie ajouter|retirer <joueur>`).
- Chaque entreprise a **son propre compte bancaire** (La Papeterie - Économie si présent, sinon CréditCraft interne) : solde, opérations, virement vers le compte du patron, apports des membres.
- Le patron gère les **membres** ; l'onglet **Ventes** liste les ventes des stations-service reliées (mod Véhicules).
- API serveur `com.minephone.api.BusinessApi` : entreprises d'un joueur, compte, crédit/débit et `recordSale(...)` (voir la Javadoc).

## 📦 Installation

| Composant | Requis ? | Détail |
|---|---|---|
| Minecraft | Oui | 1.20.1 |
| Minecraft Forge **ou** Fabric | Oui | Forge 47.x, ou Fabric Loader 0.16+ avec Fabric API |
| [MCEF](https://www.curseforge.com/minecraft/mc-mods/mcef) | **Oui côté client** | Version compatible Minecraft 1.20.1; utilisé pour le contenu Chromium. |
| [La Papeterie - Temps](https://github.com/Yahiito/LaPapeterie-Temps) | **Oui** | Calendrier du monde, heure et saisons. Sans lui, MinePhone ne démarre pas. |
| La Papeterie - Économie | Non | Intégration facultative si le mod est installé. |
| La Papeterie - Véhicules | Non | Intégration facultative pour les fonctions liées aux permis/amendes. |
| La Papeterie - FlenixRoads | Non | Routes reconnues par le GPS en mode voiture. |
| Simple Voice Chat | Non | Les appels passent par Voice Chat s'il est installé (serveur + clients). |
| Xaero's Minimap | Non | Balises utilisables comme destinations GPS, destination affichée sur la minimap. |

1. Installez Minecraft 1.20.1 avec Forge 47.x, ou avec Fabric Loader et Fabric API.
2. Téléchargez depuis les [Releases](../../releases) `lapapeterie_minephone-<version>.jar` (Forge) ou `lapapeterie_minephone-fabric-<version>.jar` (Fabric), avec la version de La Papeterie - Temps du même loader.
3. Installez MinePhone sur le serveur et les clients du serveur moddé.
4. Installez **MCEF sur les clients** : MinePhone le déclare comme dépendance client obligatoire.
5. Installez les mods facultatifs de la suite si vous souhaitez utiliser leurs intégrations.

## 🎮 Prise en main

1. Récupérez un téléphone et une carte SIM dans le jeu (ou dans l’onglet créatif).
2. Activez la carte SIM en la plaçant dans votre inventaire; consultez son infobulle pour ses informations de déverrouillage.
3. Insérez la SIM dans le téléphone, puis utilisez le téléphone au clic droit ou avec **Y**.
4. Utilisez les applications pour gérer vos contacts, messages, photos et services.
5. Après plusieurs erreurs de PIN, utilisez le PUK de la carte SIM pour la débloquer.

Le PIN et le PUK sont associés à la carte et visibles dans son infobulle : traitez la carte comme un objet de jeu permettant l’accès au compte lié.

## 🖥️ Ordinateur, box et imprimante

- Placez la **box Internet** et configurez le réseau depuis son interface.
- Connectez un ordinateur à un réseau Wi-Fi disponible dans sa portée (jusqu’à 40 blocs selon le code du mod).
- Interagissez avec l’ordinateur pour ouvrir son interface et lancer les applications/sites intégrés.
- Reliez ou utilisez une imprimante réseau depuis les fonctions prévues en jeu.
- Le navigateur de l’ordinateur propose des **sites internes prédéfinis**; il ne s’agit pas d’un navigateur général destiné à ouvrir librement n’importe quel site Internet.

## 🧩 Applications et intégrations

Certaines fonctions nécessitent un autre mod de la suite :

| Intégration | Fonction |
|---|---|
| [La Papeterie - Économie](https://github.com/Yahiito/LaPapeterie-Economie) | Services économiques et paiements ; comptes bancaires des entreprises MineBusiness. |
| [La Papeterie - Qualité](https://github.com/Yahiito/LaPapeterie-Qualite) | Yahiito | Un seul écran pour choisir la qualité des textures de chaque mod, de 16x16 à 512x512. |
| [La Papeterie - Véhicules](https://github.com/Yahiito/LaPapeterie-Vehicules) | Fonctions liées aux amendes et aux permis. |
| [PersoManager](https://github.com/Bready214/LaPapeterie-PersoManager) | Intégration d’identité ; un **changement de nom** change l'adresse mail perso (prenom.nom@minemail.fr) partout (comptes MineChats/MineGram, messages, carte d'identité), mots de passe inchangés ; partout où une personne est nommée (banque, sites, virements, contacts…), le téléphone affiche son **prénom + nom RP** (repli sur le pseudo si le personnage n’est pas créé). |

Ces mods ne sont **pas** requis pour installer ou utiliser le téléphone et les applications de base.

## 💬 Commandes et configuration

### Commandes

| Commande | Permission | Effet |
|---|---:|---|
| `/minephone mail <adresse> <categorie>` | 2 | Définit une catégorie/rôle pour une adresse connue (`agent`, `banquier`, `particulier`). |
| `/minephone pro <joueur> <role>` | 2 | Gère le droit de créer un compte professionnel (`agent`, `banquier`, `aucun`). |
| `/creditcraft donner <joueur> <montant>` | 2 | Crédite le compte CréditCraft du joueur. |
| `/creditcraft amende <joueur> <montant> <motif>` | 2 | Ajoute une amende au joueur. |
| `/minebusiness mairie ajouter <joueur>` / `retirer <joueur>` | 2 | Donne ou retire le rôle mairie (valide les demandes d’entreprise). |
| `/minephone sim <numéro> [joueur]` | 2 | Redonne une carte SIM déjà attribuée (même numéro, PIN et PUK), par exemple après la perte du téléphone. |
| `/minephone revoquer <joueur>` | 2 | Révoque l'identité (comme « Révoquer » sur Info.gouv). |

Les adresses GPS partagées se gèrent dans l'appli PC **Gestion GPS**, et les zones météo avec l'objet **Zone météo** (réservés aux admins).

Certaines fonctions et intégrations téléphoniques sont accessibles par les applications plutôt que par une commande.

**Révocation d'identité** (Info.gouv ou commande) : tout ce qui concerne la personne est supprimé : boîtes mail, comptes MineChats/MineGram et tout leur contenu (publications, messages, j'aime, commentaires, stories, scores), compte bancaire, entreprises dont elle est propriétaire (et leur compte), rôle pro. Avec PersoManager, son personnage est effacé : elle en recrée un (à sa prochaine connexion si elle est absente).

### Configuration

Le calendrier du monde, l'heure et les saisons sont réglés dans La Papeterie - Temps (`config/lapapeterie-temps.json`, commandes `/date` et `/temps`).

## 💾 Données et sécurité

- Les données téléphoniques du serveur sont sauvegardées dans les données du monde (`minephone.dat`).
- Les fichiers de photos sont conservés dans `minephone_photos/` à côté des données du monde.
- Les messages, photos et autres données peuvent être visibles ou accessibles par les joueurs concernés; utilisez le mod en connaissance de cause sur un serveur partagé.
- Le téléphone utilise MCEF côté client pour les contenus Chromium. La disponibilité des services externes et des pages web dépend de leur accès réseau et de leurs conditions d’utilisation.

### 🖼️ Qualité des textures

> **Réaliste** : toutes les textures sont redessinées de zéro en 512 px : téléphones, ordinateur, imprimante, box, papiers, enceinte (face par face d'après le modèle 3D) et les photos MineGram (paysages peints, avatars en têtes cubiques éclairées). Dans `lapapeterie_quality/realistic/`.

Les textures sont en **64x64 par défaut** (qualité Moyenne). Avec [La Papeterie - Qualité](https://github.com/Yahiito/LaPapeterie-Qualite), chaque joueur choisit la qualité de ce mod : très basse (16x16), basse (32x32), moyenne (64x64), haute (128x128), très haute (256x256) ou ultra (512x512).
Les textures d'origine sont gardées dans `src/main/resources/lapapeterie_quality/very_low/` (16x16) et `low/` (32x32) ; une texture faite à la main pour un niveau se range dans `lapapeterie_quality/<niveau>/assets/...`. Les autres niveaux sont générés par La Papeterie - Qualité.
Pour repasser une texture ajoutée en 64x64 : `java tools/Upscale64.java .` (l'original est sauvegardé automatiquement dans le bon niveau).

## 🛠️ Compiler depuis les sources

Prérequis : **JDK 17**.

```bash
# Windows
./gradlew.bat build

# Linux / macOS
./gradlew build
```

Le JAR Forge est généré dans `build/libs/`. Version Fabric : `./gradlew -p fabric build`, JAR dans `fabric/build/libs/` (MCEF et le jar Fabric de La Papeterie - Temps sont pris dans `../../New Fabric/mods` et `../../LaPapeterie-Temps-main` ou `../../../LaPapeterie-Temps`, sinon MCEF vient de Modrinth). Certaines dépendances d’intégration utilisées uniquement pour le développement peuvent devoir être fournies dans `libs/`; elles ne sont pas nécessaires à l’installation de base du mod.

**La Papeterie - Temps** est obligatoire : place son jar dans `libs/` ou compile-le dans `../../LaPapeterie-Temps/build/libs/`.

**Lumi** (non versionné) : place `vosk-0.3.45.jar` dans `lumi_dl/` et les fichiers `model.zip`, `piper.zip` (dossier `piper/` de Piper Windows), `voice.onnx`, `voice.onnx.json` dans `lumi_assets/assets/minephone/lumi/`. Sur Mac/Linux, la reconnaissance vocale n’est pas incluse.

## 🧩 La suite La Papeterie

La Papeterie est une suite de mods développée par **Bready**, en collaboration avec **Yahiito**. Les projets restent indépendants : leurs dépendances sont indiquées dans chaque dépôt.

| Mod | Auteur | Description |
|---|---|---|
| [La Papeterie - ArchitectureCraft](https://github.com/Bready214/LaPapeterie-ArchitectureCraft) | Bready | Portage 1.20.1 d'ArchitectureCraft : toits, colonnes, arches, fenêtres, escaliers… |
| [La Papeterie - Casino](https://github.com/Bready214/LaPapeterie-Casino) | Bready | Jetons de casino et caisse de change pour MineVegas Casino. |
| [La Papeterie - CinemaTV](https://github.com/Bready214/LaPapeterie-CinemaTV) | Bready | Écrans de cinéma et télévisions avec un OS intégré et un navigateur web. |
| [La Papeterie - ColonyLife](https://github.com/Bready214/LaPapeterie-ColonyLife) | Bready | Citoyens MineColonies vivants : discussions par IA, mémoire, affinité. |
| [La Papeterie - EarthHudFix](https://github.com/Bready214/LaPapeterie-EarthHudFix) | Bready | Masque les lignes de debug d'Earth Platform quand l'écran F3 est fermé. |
| [La Papeterie - Économie](https://github.com/Yahiito/LaPapeterie-Economie) | Yahiito | Euros, comptes bancaires, cartes bancaires avec code, distributeurs. |
| [La Papeterie - Electricity](https://github.com/Bready214/LaPapeterie-Electricity) | Bready | Électricité réaliste : volts, ampères, câbles, générateurs, batteries et machines. |
| [La Papeterie - EssentialsX](https://github.com/Yahiito/LaPapeterie-EssentialsX) | Yahiito | Commandes essentielles (téléportation, admin, chat, modération) avec rôles et permissions. |
| [La Papeterie - FlenixRoads](https://github.com/Bready214/LaPapeterie-FlenixRoads) | Bready | Portage 1.20.1 de FlenixRoads : routes à hauteur variable, peintures au sol, trottoirs. |
| [La Papeterie - MalisisDoors](https://github.com/Bready214/LaPapeterie-MalisisDoors) | Bready | Portage 1.20.1 de MalisisDoors : portes animées et coulissantes, rideaux, digicode… |
| [La Papeterie - MinePhone](https://github.com/Bready214/LaPapeterie-MinePhone) | Bready | Téléphones fonctionnels : carte SIM, appels, messages, photos, store d'applications, MineChats. |
| [La Papeterie - MTR](https://github.com/Yahiito/LaPapeterie-MTR) | Yahiito | Addon Minecraft Transit Railway : rails tout droit et rapides, styles de voie, rames, écrans et annonces de gare. |
| [La Papeterie - NoCraft](https://github.com/Yahiito/LaPapeterie-NoCraft) | Yahiito | Désactivation des recettes de craft en jeu, par recette ou par mod. |
| [La Papeterie - PersoManager](https://github.com/Bready214/LaPapeterie-PersoManager) | Bready | Création et personnalisation du personnage (taille, carrure, tête, couleur, nom RP). |
| [La Papeterie - Temps](https://github.com/Yahiito/LaPapeterie-Temps) | Yahiito | Durée des journées réglable, soleil qui se couche plus tard l'été, calendrier du monde commun aux mods. |
| [La Papeterie - Véhicules](https://github.com/Yahiito/LaPapeterie-Vehicules) | Yahiito | Addon Immersive Vehicles : stations-service, radars, avis de contravention, cartes grises. |
| [La Papeterie - WorldGuard](https://github.com/Yahiito/LaPapeterie-WorldGuard) | Yahiito | Régions protégées avec flags, membres et règles pour chaque mod installé. |

## 📄 Crédits et licence

Mod développé par **Bready** pour la suite La Papeterie.

Tous droits réservés.
