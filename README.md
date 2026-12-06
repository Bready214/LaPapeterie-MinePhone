<div align="center">

# 📱 La Papeterie — MinePhone

**Un téléphone complet dans Minecraft : carte SIM, appels, messages, groupes, photos, MineChats, MineGram, GPS, Bluetooth, banque et même un ordinateur avec imprimante.**

![Minecraft](https://img.shields.io/badge/Minecraft-1.20.1-62B47A)
![Forge](https://img.shields.io/badge/Forge-47.x-E04E14)
![Java](https://img.shields.io/badge/Java-17-007396)
![Version](https://img.shields.io/badge/version-2.15.4-6C5CE7)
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

- **Écran vivant en main** : l'iPhone tenu en main affiche son écran verrouillé, avec son propre fond d'écran, l'heure qui avance, la date et les notifications reçues.
### 📞 Téléphone et communications
- Téléphones avec **carte SIM**, numéro, code PIN et code PUK.
- Contacts, appels vocaux, SMS, historique et notifications. **Photo de contact** : sur la fiche d'un contact, touche son avatar pour choisir une image de la galerie (visible dans Contacts, Messages et pendant les appels).
- **Fiches contact** : dans une conversation, « + » → **Contact** pour envoyer une fiche, ou « Partager la fiche » sur la fiche d'un contact. Toucher une fiche reçue l'ajoute à tes contacts (nom et numéro préremplis).
- **Enregistrer une photo reçue** : clic droit sur une photo dans Messages (ou une publication partagée sur MineGram) → « Enregistrer la photo » : elle va dans la galerie.
- **Propriétaire** : le premier joueur qui déverrouille un téléphone (ou qui s'en sert, s'il n'a pas de code) en devient le propriétaire ; son nom s'affiche en haut des Réglages et sur « Ma fiche ». Il peut y choisir sa **photo de profil** dans la galerie.
- Photos, galerie, envoi de photos, snaps et stories MineChats/MineGram. Dans MineChats, l'heure affichée est l'**heure Minecraft** (« 14:05 », ou « Mar. 22 Mars · 14:05 » les jours d'avant).
- **Groupes de discussion** dans iMessage, MineChats et MineGram (« 👥 Nouveau groupe » : nom + membres). Bouton **ⓘ** dans la conversation : renommer le groupe, ajouter ou retirer des membres (tout membre), quitter. Bouton **☎** : **appel de groupe** (tous les membres connectés sonnent, chacun décroche quand il veut).
- **Appels via Simple Voice Chat** : si le mod [Simple Voice Chat](https://modrinth.com/plugin/simple-voice-chat) est installé, chaque appel (à deux ou en groupe) passe par un groupe Voice Chat caché ; sinon MinePhone utilise son propre micro.
- **AirPods** : quand le téléphone joue du son (musique, vidéo, appel) sans enceinte Bluetooth, le joueur porte automatiquement des AirPods, visibles par tous.
- Connexion MineChats / MineGram par **nom d'utilisateur + mot de passe** (l'adresse mail ne sert qu'à l'inscription).
- **Mot de passe oublié** (MineChats, MineGram, aussi sur le PC) : un mot de passe provisoire arrive par mail sur l'adresse MineMail du compte.
- **Changer son @** et son mot de passe : MineGram → *Modifier le profil* ; MineChats → l'avatar en haut à gauche. Le profil MineGram affiche toujours l'@ choisi.
- **MineGram** : photo de profil (choisie dans la galerie), j'aime sur les commentaires, **partage** d'une publication en message privé (bouton ➤), **identification** @pseudo dans une légende ou un commentaire (en bleu, la personne est notifiée) ; dès que tu tapes @ et une lettre, les joueurs correspondants sont proposés (touche pour compléter). Onglet ♡ : photo de profil de chacun, bouton **Suivre en retour** pour un nouvel abonné (ou **Message** si tu le suis déjà). Commentaires façon Insta : le nom, puis le message en dessous ; bouton **Répondre** (les réponses s'affichent en retrait sous le commentaire, son auteur est notifié).
- **Émojis** : bouton ☺ dans les champs de message, commentaire, légende et bio.
- Le **pavé numérique** fonctionne partout, y compris dans le navigateur.
- Messages privés MineGram directement dans l'appli, notifications classées par application.
- Ouvrez le téléphone au clic droit ou avec la touche **Y** (modifiable dans les contrôles Minecraft).

### 💻 Nouveautés 2.0 : un vrai petit réseau informatique
- **Ordinateur portable** avec interface à fenêtres et applications intégrées.
- **Box Internet** pour créer un réseau Wi-Fi local.
- **Imprimante** pour imprimer des documents et photos compatibles.
- Sites internes de rôle-play : messagerie, réseau social, banque, ANTS et services publics.

### 📲 Applications et services
- MineChats, MineGram, Mail, navigateur, appareil photo, galerie et réglages.
- **Connexions gardées** : MineGram, MineChats, MineMail et les sites MineConnect (ANTS, Info.gouv, CréditCraft…) restent connectés quand tu quittes le jeu ou que le serveur redémarre, jusqu'à « Se déconnecter ».
- Services CréditCraft : comptes, IBAN, virements et historique, selon les fonctionnalités disponibles.
- Cartes d’identité, permis, amendes et applications complémentaires.
- API `Economy`, `Identity` et `BusinessApi` pour les intégrations avec d’autres mods.

### 🧭 GPS
- Appli **GPS** : destination par **adresse**, **balise Xaero's Minimap** ou coordonnées **X Y Z**.
- Itinéraire avec **durée, distance et heure d'arrivée**, guidage **vocal** activable, mini-carte en bas à gauche quand le téléphone est rangé.
- **Voiture** : uniquement sur les routes [FlenixRoads](https://github.com/Bready214/LaPapeterie-FlenixRoads) et les chemins de terre (pelle sur l'herbe), qui servent à rejoindre la route. **À pied** : le trajet le plus court.
- Destination ajoutée en point de passage temporaire sur Xaero's Minimap si le mod est installé.
- **Partage** d'une destination (bouton ⇪) par iMessage, MineChats ou MineGram : le destinataire touche le message pour lancer le GPS.
- Appli PC **Gestion GPS** (admins) : adresses nommées partagées avec tous les joueurs, et onglet **Rues**.
- **Réseau de rues** tracé à l'**Outil Voirie** (admins) : rues, allées, avenues, boulevards, impasses, chemins, routes, voies rapides, autoroutes, parkings, voies piétonnes. Par voie : nom, **sens unique** ou double sens, vitesse, **péage**, **pont** ou **tunnel**, interdite aux voitures. Le GPS calcule alors sur ce réseau (sens uniques respectés, option « Sans péage ») et annonce les noms de rues.

### 👻 MineChats
- **Stories** : barre de progression découpée en segments (un par snap), clic gauche ou **clic droit à droite** = suivant, **clic droit à gauche** = précédent.
- Bouton **⬇** pendant la lecture : enregistre le snap (photo ou vidéo) dans la galerie.
- **Vidéos** sans limite de durée (envoyées en plusieurs morceaux).
- **Story depuis la galerie** (onglet Stories → 🖼) et **Souvenirs** (⟲) : tes snaps et stories reviennent 3 jours après leur envoi (republier, envoyer, enregistrer).
- **Flammes 🔥** : 3 jours d'affilée où les deux amis s'envoient chacun au moins un snap photo/vidéo = 3 flammes, puis +1 par jour. Un jour manqué remet la série à zéro (⌛ = série en danger).
- Couleurs façon Snapchat : **violet** = vidéo, **rouge** = photo, **bleu** = chat.
- **Snap Map** (bouton ⌖) : tes amis connectés sur la carte, avec « Chat » et « Y aller » (GPS). Mode **fantôme** pour te cacher.

### 📅 Calendrier du monde
- Date commune à tout le serveur, fournie par [La Papeterie - Temps](https://github.com/Yahiito/LaPapeterie-Temps).
- Téléphone, PC et horodatage des messages affichent la vraie date (« Mardi 22 Mars 2010 »). Appli **Calendrier** (vue du mois, événements personnels).
- Le calendrier, l'heure (lever et coucher du soleil selon la saison) et les réglages viennent de **La Papeterie - Temps**, obligatoire.

### 🔊 Enceinte Bluetooth
- Bloc **Enceinte Bluetooth** : clic droit pour l'allumer ou l'éteindre.
- *Réglages → Bluetooth* : recherche des enceintes allumées à **50 blocs** et connexion.
- La musique du téléphone (YouTube Music, vidéos…) sort sur l'enceinte : **tous les joueurs proches l'entendent**, plus faible avec la distance. Les auditeurs rejouent le titre sur youtube.com : leur propre musique YouTube Music n'est plus mise en pause.
- Chaque téléphone reste indépendant : si tu écoutes ta propre musique, les enceintes des autres se taisent pour toi (pas de superposition) et reprennent, synchronisées, dès que tu la mets en pause ou l'arrêtes.

### 🌦️ Météo par zones
- Outil **Zone météo** (admins) : sélection A/B façon WorldEdit, nommée « ville, pays ». L'appli Météo affiche la ville, le pays et la température de la zone où l'on se trouve.

### 🏠 Écran d'accueil
- Icônes **déplaçables** (appui long) et **plusieurs pages** avec balayage gauche/droite.
- Navigateur et sites intranet adaptés au mobile ; CréditCraft redessiné (logo, bénéficiaires enregistrés).

### 🏢 MineBusiness (entreprises)
- Un joueur fait une **demande de création** (nom, activité) depuis l’appli MineBusiness (à installer depuis le Store). Il peut avoir plusieurs entreprises : chacune passe par une demande.
- La demande est **acceptée ou refusée** par un admin (permission 2) ou un joueur ayant le rôle **mairie** (`/minebusiness mairie ajouter|retirer <joueur>`), depuis le bouton « Mairie » de l’appli.
- Chaque entreprise acceptée a **son propre compte bancaire** (compte de la banque *La Papeterie - Économie* si le mod est présent, sinon compte CréditCraft interne) : solde, opérations, virement vers le compte perso du patron, apports des membres.
- Le patron ajoute ou retire des **membres** ; l’onglet **Ventes** liste pour l’instant les ventes des stations-service reliées (mod Véhicules).
- API serveur `com.minephone.api.BusinessApi` pour les autres mods : entreprises d’un joueur, UUID du compte, nom, crédit/débit et `recordSale(...)` (crédite le compte et l’inscrit dans « Ventes » — voir la Javadoc pour l’appel par réflexion depuis une station-service).

Le catalogue et les fonctions disponibles dépendent des applications installées, des objets utilisés et des mods d’intégration présents.

### Nouveautés 2.35.0
- Le calendrier, l'heure et les saisons passent dans le nouveau mod **La Papeterie - Temps**, désormais obligatoire. MinePhone lit la date et l'heure chez lui (l'heure suit le soleil selon la saison) ; `/date`, `/minephone date` et la gestion de `/time set` sont retirés de MinePhone. Les réglages existants sont repris automatiquement par Temps.
- La météo du téléphone suit la saison (températures de La Papeterie - Temps) et les prévisions heure par heure suivent la vraie course du soleil.

### Nouveautés 2.34.1
- Dates fixes avec les mods qui changent la durée des journées (Time System Overclock…) : la date d'une transaction, d'un mail ou d'un message ne recule plus. Le serveur note l'heure du monde au fil du temps (minephone_timeline.dat dans le monde).

### Nouveautés 2.34.0
- Lumi Studio › Vocabulaire : ajoute des mots que Lumi doit reconnaître (noms d'applis, de joueurs, de lieux…), avec leur prononciation s'ils ne s'écrivent pas comme ils se disent (« MineGram » se dit « mine gramme »).
- Les mots de tes commandes Lumi Studio sont appris automatiquement, et Lumi compare maintenant les sons : « ouvre magne grammes » est reconnu comme « Ouvre MineGram ».

### Nouveautés 2.33.0
- Lumi comprend les titres anglais : une écoute anglaise tourne en parallèle, et pour un titre de musique (« mets Believer », « mets Blinding Lights sur la télé ») elle garde la version la mieux entendue. Elle répond toujours en français.

### Nouveautés 2.32.0
- Vrai cast : pendant une diffusion, YouTube et YouTube Music affichent une télécommande avec l'image de la télé, le titre, la barre d'avance (cliquable), lecture/pause, ±10 s et arrêt. Choisir une autre vidéo sur le téléphone l'envoie directement sur la télé.
- Lumi comprend mieux les titres et les lieux : « mets Ciel de Gims » ne part plus sur la météo, « où est la station de métro la plus proche » est bien compris (transcription libre utilisée quand la grammaire se trompe, nouveaux mots de lieux).

### Nouveautés 2.31.0
- Lumi lance directement sur la télé : « mets Ciel de Gims sur la télé » cherche le titre et le diffuse sur l'écran CinemaTV le plus proche ; « mets de la musique sur la télé » sans rien en cours lance une sélection de hits.

### Nouveautés 2.30.1
- Lumi diffuse aussi la musique lancée par elle-même sur YouTube Music (« mets de la musique sur la télé » répondait à tort qu'aucune musique ne jouait).

### Nouveautés 2.30.0
- Ordinateur › Photos : ouvre une photo puis « Vers le tél. » pour l'envoyer par Bluetooth dans la galerie du téléphone.
- Ordinateur › Paramètres › Écran : choix de la police (Minecraft d'origine par défaut, ou police lisse).
- Lumi comprend enfin les demandes de diffusion (« mets la musique sur la télé », « caste la vidéo », « arrête la diffusion ») : ces mots manquaient à sa reconnaissance vocale.

### Nouveautés 2.29.0
- Retour à la police d'origine par défaut. La police lisse reste disponible en option (Réglages › affichage › « Police lisse (HD) »), maintenant nette à chaque taille de texte.
- Lumi diffuse sur la télé : « mets la musique sur la télé » envoie le morceau ou la vidéo en cours sur l'écran CinemaTV le plus proche ; sinon elle dit qu'aucun appareil n'est connecté. « Arrête la diffusion » pour couper.
- Avec CinemaTV 1.18.1 : le son de YouTube et YouTube Music revient sur le téléphone.

### Nouveautés 2.28.0
- Police HD plus lisible : lettres un peu plus grandes et jamais plus fines que l'écran. Réglages › Luminosité et affichage › « Police lisse (HD) » pour revenir à la police d'origine.
- Bouton Cast : gros bouton rond à droite, au-dessus de la barre de YouTube, enfin cliquable.
- Le GPS dit « 330 mètres » et « 1,2 kilomètres » en entier.
- Lumi : « mets Ciel de Gims » lance bien la musique (ne répond plus la météo).
- Ordinateur : photo personnelle en fond d'écran (Paramètres › Personnalisation) et import d'images depuis ton vrai PC (Photos › « Importer depuis le PC… »).

### Nouveautés 2.27.1
- Lumi comprend les messages dits directement : « envoie salut à Mélissa », « écris j'arrive à Paul ».

### Nouveautés 2.27.0
- Cast : sur une vidéo YouTube, touche l'icône en haut à droite et envoie la vidéo sur un écran CinemaTV proche (elle reprend au même moment). Bouton pour arrêter la diffusion.
- Le GPS parle avec la voix de Lumi, au volume du téléphone, et la musique baisse pendant les annonces.
- Police HD plus nette : finesse adaptée à la taille d'interface (plus de lettres qui disparaissent) et plus d'effet dédoublé sur le texte en gras.
- Noms des rues de la carte GPS de nouveau lisibles.
- Barre d'état : « SIM bloquée » ne passe plus sous l'encoche.

### Nouveautés 2.26.2
- Store : le bouton « Supprimer » ne chevauche plus « Ouvrir » avec la nouvelle police.

### Nouveautés 2.26.1
- Texte HD plus net : lissage des lettres quand le texte est réduit (plus de traits manquants).
- Plus d'ombre portée sous la police HD : le texte ne paraît plus dédoublé.

### Nouveautés 2.26.0
- Lumi comprend bien mieux : une phrase à peu près reconnue (mot mal entendu, article en trop) déclenche quand même la bonne commande de Lumi Studio.
- Nouvelle commande : « ouvre / lance » suivi du nom de n'importe quelle appli (appareil photo, YouTube, réglages…).
- Police lisse haute définition sur le téléphone et l'ordinateur.
- Fonds d'écran HD, fenêtres avec ombres douces, barre des tâches translucide, menu Démarrer et navigateur restylés.
- Les nouveautés défilent à la molette, avec une barre de défilement.

### Nouveautés 2.25.1
- Lumi Studio redessiné : bandeau aux couleurs de Lumi, phrases et réponses en étiquettes, actions en cartes colorées.
- Actions choisies dans des menus : toutes les applis du téléphone (installées ou non), les adresses du GPS, lampe, volume…
- Commandes du serveur : liste de toutes les commandes du jeu et des mods, avec leurs utilisations possibles.
- Texte libre toujours possible partout, avec {x}, {heure}, {date} et {joueur}.

### Nouveautés 2.25.0
- Lumi trouve le lieu le plus proche dans le GPS (« où est le McDo le plus proche », « la gare la plus proche ») : nom, adresse, ville, distance, puis propose le guidage.
- Calculs : « combien font 12 fois 7 », « 20 pour cent de 150 », « racine de 81 »…
- Minuteur, météo, pile ou face, dé, nombre au hasard, blagues, « où suis-je ? ».
- Contacts mieux reconnus (prénom seul) ; si un nom est mal compris, Lumi demande « Quel contact ? ».

### Nouveautés 2.24.6
- Quand Lumi croit entendre son nom, elle écoute 3 secondes en silence : elle ne répond que si une demande suit.
- Si elle ne comprend pas, elle ne dit plus rien (fini les « je n'ai pas compris » après un simple « hey »).

### Nouveautés 2.24.5
- YouTube Music ne se recharge plus tout seul quand une musique joue (la détection d'erreur se trompait).
- Écran verrouillé : « suivant » passe bien au morceau suivant, « précédent » revient au début ou au morceau d'avant.

### Nouveautés 2.24.4
- Une fois ta demande terminée, Lumi ne réagit plus à ce que tu dis ou chantes : il faut redire « Lumi » ou « dis Lumi ».

### Nouveautés 2.24.3
- Quand tu parles à Lumi, la musique baisse (sans pause) le temps qu'elle t'écoute et te réponde, puis revient à son volume.

### Nouveautés 2.24.2
- Lumi agit dès la fin de ta phrase, sans attendre un nouveau bruit.
- Écran verrouillé : le lecteur est placé sous l'heure, et les boutons précédent et suivant fonctionnent.

### Nouveautés 2.24.1
- YouTube Music : après une musique lancée par Lumi, tu peux changer de morceau à la main sans que l'appli relance la recherche.

### Nouveautés 2.24.1
- YouTube Music ne se recharge plus en boucle quand tu reviens dans l'appli après une musique lancée par Lumi.
- Lumi ne reclique plus sur les résultats une fois le morceau lancé : tu peux changer de musique à la main.

### Nouveautés 2.24.0
- Écran verrouillé : le morceau en cours (titre, artiste) avec précédent, lecture/pause et suivant.
- Rotation de YouTube Music corrigée : la page se réadapte en paysage comme en portrait.
- Lumi règle le volume précisément : « mets le son à 15 % », « volume à cinquante pour cent ».

### Nouveautés 2.23.1
- Lumi répond plus vite une fois que tu as fini de parler.
- « Quel jour on est ? » et « quelle date » fonctionnent (la détection était cassée).
- Titres de musique mieux compris, même quand « mets » est mal entendu.
- Un « oui » ou « euh » parasite en début de phrase est ignoré.

### Nouveautés 2.23.0
- Lumi Studio sur l'ordinateur (admins) : ajoute à Lumi tes propres phrases, avec variantes et morceau libre {x}.
- Réponses au choix, avec {x}, {heure}, {date} et {joueur}.
- Actions enchaînées : ouvrir une appli, musique, GPS, appel, message, lampe, volume, question oui/non et commande serveur.
- Les commandes sont partagées avec tous les téléphones du serveur.

**Exemple Lumi Studio** — Phrases : `donne moi un diamant | je veux un diamant` · Réponses : `Tout de suite, {joueur} !` · Actions : `question:Tu es sûr ? ; cmd:/give {joueur} diamond 1`

### Nouveautés 2.22.1
- Lumi attend la fin de ta phrase avant d'agir (plus longtemps si la phrase semble inachevée).
- Lumi ignore les mots parasites : « dis », « est-ce que », « s'il te plaît »…
- « Quel jour on est ? » : Lumi donne la date du monde.
- « Qu'est-ce que tu sais faire ? » : Lumi présente ses fonctions.

### Nouveautés 2.22.0
- Première configuration des téléphones neufs : installation de MineOS, présentation, thème, taille des icônes, texte en gras, connexion au compte MineMail (créé avec PersoManager), Mail connecté.
- Écran de mise à jour : résumé de toutes les versions manquées (`assets/minephone/historique.txt`).
- Lumi : réponses oui/non corrigées, lampe torche, heure naturelle, délai avant « Oui ? », « Lumi » coupe sa phrase.
- Volume médias sur une courbe douce ; touche R ignorée pendant une saisie (aussi dans les pages web) et avec Verr. Num.

### Nouveautés 2.21.5
- Store : téléchargements en arrière-plan (continuent hors du Store), icône sur l'écran d'accueil avec anneau de progression ; Lumi utilise le même téléchargement.

### Nouveautés 2.21.4
- Lumi : deux reconnaissances Vosk en parallèle (vocabulaire guidé : commandes, contacts, lieux, rues, favoris ; libre : titres et texte des messages).
- Voix de Lumi au volume « Médias » du téléphone, relu en continu.
- Appli manquante (YouTube Music, GPS) : Lumi propose de la télécharger, réponse oui / non.

### Nouveautés 2.21.3
- Lumi : texte de Vosk décodé en UTF-8 (accents), repérage approché du mot « Lumi » (aussi en cours de phrase), numéros de maison dictés en lettres, phrases entendues écrites dans les logs (« Lumi entend : … »).

### Nouveautés 2.21.2
- Écran de mise à jour : détecté aussi quand les nouveautés changent, trace dans les logs (« MineOS : installé … »).

### Nouveautés 2.21.1
- Lumi : correction de l'extraction du modèle de reconnaissance ; micro pris dans Simple Voice Chat s'il est installé (sinon micro Java).
- GPS : adresse complète du point affichée sur plusieurs lignes.
- Textes de l'écran de mise à jour et de l'appli Lumi ajustés.

### Nouveautés 2.21.0 : Lumi, l'assistante vocale
- Dis **« Lumi »** quand ton téléphone est dans l'inventaire ; « Lumi ? » seul et elle te répond « Oui ? » ou « Hum ? ».
- Appels, messages, musique sur YouTube Music, destination GPS (lieux, rues, contacts avec adresse, favoris), volume.
- Tout est hors ligne : reconnaissance [Vosk](https://alphacephei.com/vosk/) (modèle français *small 0.22*) et voix neuronale [Piper](https://github.com/rhasspy/piper) (*fr_FR-siwis-medium*, Windows). Sur Mac/Linux, la reconnaissance n'est pas incluse.
- Appli **Lumi** par défaut : toucher l'orbe pour parler, interrupteur pour couper l'écoute.
- Compiler avec Lumi : placer `vosk-0.3.45.jar` dans `lumi_dl/` et les fichiers `model.zip`, `piper.zip` (dossier `piper/` de Piper Windows), `voice.onnx`, `voice.onnx.json` dans `lumi_assets/assets/minephone/lumi/` (non versionnés).

### Nouveautés 2.20.2
- **Mise à jour de MineOS** : à chaque nouvelle version du mod, le téléphone impose l'installation (téléchargement, installation, puis page des nouveautés, une seule fois par version). Version affichée dans Réglages. Texte des nouveautés : `src/main/resources/assets/minephone/nouveautes.txt`.
- GPS : toucher la carte sur une adresse affiche l'adresse.

### Nouveautés 2.20.1
- Carte GPS : clic gauche glissé = déplacer, **clic droit glissé = tourner** ; boussole en aiguille (toucher = nord en haut).
- Volet ouvert : toucher la carte le replie (le point ne se pose qu'en plein écran).
- Noms des rues orientés le long de la route.
- Contacts : suggestions d'adresse avec ville et pays.

### Nouveautés 2.20.0
- GPS : plus de tracé bleu des rues (noms seulement) ; **boussole** — toucher le N = mode boussole (la carte suit ton regard) / retour au nord, Maj + molette = rotation libre.
- GPS : toucher un lieu de la liste l'affiche sur la carte (S'y rendre, ☆ favori, ⇪ partager) ; onglet **Favoris** (trajet + mode voiture/à pied) ; ☆ aussi pendant le guidage.
- Partage d'un lieu, d'un point ou d'une destination dans Messages (iMessage), MineChats, MineGram.
- Contacts : **adresse** (recherche dans les lieux du GPS ou position actuelle) ; la toucher sur la fiche lance le GPS.

### Nouveautés 2.19.6
- Carte GPS rendue avec le shader de carte de Xaero (le même que sa minimap) : terrain identique à la World Map.
- Outil Adresses : clic droit sur un numéro déjà posé → il s'ouvre en modification (numéro, complément, nom, suppression).

### Nouveautés 2.19.5
- Carte Xaero dans le GPS : terrain complet (plus seulement les villages).
- Zoom à la molette partout sur la carte (centré sur la souris), 10 niveaux de ×0,125 à ×4.

### Nouveautés 2.19.4
- Carte GPS : affiche directement les textures de **Xaero's World Map** (comme sa minimap, sans dépendre d'elle) ; les régions explorées sont chargées à la demande.
- Navigation libre sur la carte sans trajet ; volet repliable (toucher la poignée).
- Toucher la carte pose un point → **S'y rendre**.

### Nouveautés 2.19.3
- Carte de l'appli GPS et mini-carte lues depuis **Xaero's World Map** s'il est installé : tout ce que tu as exploré s'affiche, sans recalcul (scan local en secours).
- Appli GPS : zoom bien plus large (5 niveaux, jusqu'à ×0,25).
- Mini-carte : 4 niveaux de zoom (touche N), seul l'itinéraire bleu est tracé, sans noms de rue dans la carte.

### Nouveautés 2.19.2
- **Mini-carte** : vitesse réelle en km/h (en rouge au-dessus de la limite) et panneau de limitation de la rue ; zoom à 3 niveaux avec la touche **N** (modifiable dans les commandes), zoom moyen par défaut.

### Nouveautés 2.19.1
- **Carte du GPS** : on la fait glisser à la souris pour se déplacer, bouton ⌖ pour revenir sur sa position.
- **Mini-carte** pendant un trajet : noms des rues, et rue actuelle affichée au-dessus.

### Nouveautés 2.19.0
- **Appli GPS redessinée** façon Plans : volet du bas avec recherche, liste « À proximité » des lieux et des rues, bandeau de guidage sombre, panneau de limitation de vitesse, boutons de carte regroupés.
- **Recherche** : les rues tracées et les adresses numérotées apparaissent directement dans le GPS.
- **Rues** : ville, code postal et pays (préremplis d'une rue à l'autre), aussi modifiables sur l'ordinateur.
- **Outil Adresses** : clic droit sur une maison pour lui donner un numéro (bis, ter… et nom de commerce facultatif) dans la rue la plus proche ; numéro proposé selon le côté (pairs à droite, impairs à gauche dans le sens du tracé). Numéros et noms de rues affichés en étiquettes quand on tient un des outils.

### Nouveautés 2.18.1
- **Péages débités** : en véhicule sur une voie à péage, le montant est prélevé sur le compte bancaire (Économie si présent), une fois par passage.
- **Carte du GPS** : les rues tracées y sont dessinées (tunnels en pointillés) avec leur nom.
- **Accès au réseau** : le trajet entre ta position et la première rue, puis entre la dernière rue et l'arrivée, suit le terrain (A*) au lieu d'une ligne droite.

### Nouveautés 2.18.0
- **Outil Voirie** : clic droit sur la route pour poser les points (raccord automatique aux carrefours, y compris au milieu d'une rue existante), clic gauche pour retirer le dernier, accroupi + clic gauche pour supprimer un point, clic droit dans le vide pour la fiche de la voie. Le réseau s'affiche en couleur dans le monde avec des flèches pour les sens uniques.
- **Ponts et tunnels** : les points sont en 3D, une voie qui passe au-dessus ou en dessous n'est pas reliée à l'autre.
- **GPS** : itinéraire sur le réseau quand il couvre le départ et l'arrivée (sinon calcul sur les blocs comme avant), « tournez à droite sur Rue de la Paix », annonces de péage, pont et tunnel, total des péages, option « Sans péage ».

### Nouveautés 2.15.4
- Correctif : plantage au rendu d'un joueur qui tient un téléphone (vue 3ᵉ personne).

### Nouveautés 2.14.0
- **CréditCraft** : connexion avec l'e-mail et le mot de passe du personnage (PersoManager), session gardée. Liste de bénéficiaires avec ✕ pour changer de destinataire sans retaper le montant.
- **Appareils** : chaque téléphone (UUID) et chaque PC a sa propre mémoire (comptes, banque, photos, applis). Le propriétaire est le premier qui équipe le téléphone ou ouvre le PC. Un téléphone copié en créatif est vierge.
- **Reconnexion automatique** réparée après un redémarrage du serveur (MineGram, MineChats, mail, banque).
- **Groupes** : photo de groupe ; **MineChats** : photo de profil.
- Le jour du calendrier change à **minuit (18000 ticks)**. Les icônes des applis système se déplacent aussi.
- Téléphone tenu droit, bras levé, en vue 3ᵉ personne. Widget Météo et détail d'opération recadrés.

### Nouveautés 2.13.0
- 🔤 **Textes toujours dans l'écran** : sur le téléphone et le PC, un texte trop long est réduit puis coupé proprement (« … ») au lieu de déborder ; barres de titre et lignes de Réglages ne se chevauchent plus.
- 🖥️ **Grandes tailles d'interface** : si l'interface de Minecraft est trop grande, le téléphone et le PC baissent automatiquement d'un cran le temps d'être ouverts (tout reste visible).
- 🎵 Les vidéos enregistrent aussi la musique de **CinemaTV** (≥ 1.10.0) : enceintes, tables DJ, écrans.

### Nouveautés 2.12.0
- 🎬 **Vraies vidéos** : la caméra filme le monde en **MP4 H.264** (20 images/s, 640 px de large) avec le son : ton micro et les voix des joueurs proches via Simple Voice Chat (atténuées par la distance). Durée illimitée.
- ☁️ Les vidéos sont stockées sur le serveur (`minephone_photos/videos/<id>.mp4`) et téléchargées à la demande par chaque joueur (cache local `minephone/cache/`). Les anciennes vidéos sont converties automatiquement.
- 💾 **Stockage réel de 32 Go par téléphone** (Réglages › Général) : applis + photos + vidéos, selon la taille réelle des fichiers. Téléphone plein = plus de photo, de vidéo ni d'installation d'appli.

### Nouveautés 2.11.x
- 🌐 **Navigateurs** : Safari intégré au téléphone, appli **Chrome** à télécharger dans le Store ; sur PC, **Edge** intégré et **Chrome** (wifi requis).
- ⭐ **Store** : chaque appli a sa page (description, taille, catégorie) et des **notes et avis** partagés par tout le serveur.
- 📅 **Date du monde partout** : messages, banque, mails, sites et GPS affichent l'heure et le jour Minecraft. `/time set` n'avance que vers l'avant (le calendrier ne recule jamais).
- 📱 **Comptes liés au téléphone** : les sessions (mail, réseaux…) appartiennent au téléphone, pas au joueur.
- 🔊 Enceinte : les auditeurs entendent exactement le même morceau. La musique s'arrête si le téléphone n'est plus sur le joueur.
- Calendrier installé par défaut, messages de groupe qui restent lus, textes qui ne débordent plus.

## 📦 Installation

| Composant | Requis ? | Détail |
|---|---|---|
| Minecraft | Oui | 1.20.1 |
| Minecraft Forge | Oui | 47.x |
| [MCEF](https://www.curseforge.com/minecraft/mc-mods/mcef) | **Oui côté client** | Version compatible Minecraft 1.20.1; utilisé pour le contenu Chromium. |
| [La Papeterie - Temps](https://github.com/Yahiito/LaPapeterie-Temps) | **Oui** | Calendrier du monde, heure et saisons. Sans lui, MinePhone ne démarre pas. |
| La Papeterie - Économie | Non | Intégration facultative si le mod est installé. |
| La Papeterie - Véhicules | Non | Intégration facultative pour les fonctions liées aux permis/amendes. |
| La Papeterie - FlenixRoads | Non | Routes reconnues par le GPS en mode voiture. |
| Simple Voice Chat | Non | Les appels passent par Voice Chat s'il est installé (serveur + clients). |
| Xaero's Minimap | Non | Balises utilisables comme destinations GPS, destination affichée sur la minimap. |

1. Installez Minecraft 1.20.1 avec Forge 47.x.
2. Téléchargez [`lapapeterie_minephone-2.15.4.jar`](../../releases/latest) depuis les [Releases](../../releases).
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

Le JAR est généré dans `build/libs/`. Certaines dépendances d’intégration utilisées uniquement pour le développement peuvent devoir être fournies dans `libs/`; elles ne sont pas nécessaires à l’installation de base du mod.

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
