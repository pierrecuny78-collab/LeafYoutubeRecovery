# LeafYoutubeRecovery 0.29.0

Application Android native de gestion de chaînes et de vidéos YouTube. Identité LeafColour : bleu nuit #0F1B2B et vert #22C55E.

## Bibliothèque de chaînes
- Catégories de chaînes personnalisables : ajouter, renommer, supprimer.
- Fiches avec description, notes, favoris, playlists et collections.
- Recherche locale et raccourci de recherche YouTube.
- Export/import JSON.

## Bibliothèque de vidéos (0.5.0)
- Plusieurs liens vidéo par chaîne.
- Miniatures YouTube lorsque l'identifiant vidéo est extrait du lien.
- Lecture de chaque vidéo dans LeafPlayer, intégré avec le lecteur officiel YouTube (connexion Internet requise).
- Classement individuel dans : À classer, À regarder, À revoir, Favoris, Tutoriels, Musique, Divertissement, Jeux vidéo, Autres.
- Filtres par catégorie et sauvegarde des classements avec la fiche de chaîne.
- Les classements sont inclus dans l'export/import JSON.

## Modules Leaf
Barre inférieure horizontale configurable : LeafPlayer, LeafTranscript, LeafTranslate, LeafSummary, LeafSubtitles, LeafChapters, LeafLinks, LeafVocabulary, LeafNotes, LeafSimilar, LeafDiscover, LeafPlaylist, LeafGraph, LeafStats, LeafSound, LeafColour, LeafBridge, LeafTracker, LeafWallpaper, LeafSearch, LeafExport. Plusieurs sont encore des espaces d'intégration et ne disposent pas tous d'un moteur complet.

## Limites
- Lecture en streaming via le lecteur officiel ; aucun téléchargement vidéo ni lecture hors ligne.
- Les titres des vidéos et descriptions de chaîne ne sont pas encore récupérés automatiquement.
- Transcription, traduction, résumé et recommandations restent à connecter.

## Build
JDK 17, Gradle 8.9, Android SDK 35. `gradle :app:assembleDebug`.
Application ID : `com.leafvibe.youtuberecovery`


## Version 0.6.0 — Bibliothèque vidéo globale
- Bibliothèque unique regroupant les vidéos enregistrées dans toutes les chaînes.
- Recherche par URL ou nom de chaîne.
- Filtres par catégorie vidéo : à classer, à regarder, à revoir, favoris, tutoriels, musique, divertissement, jeux vidéo et autres.
- Classement d'une vidéo depuis la bibliothèque centrale, avec sauvegarde dans la fiche de sa chaîne.
- Lecture depuis la bibliothèque via LeafPlayer.


## Version 0.6.1 — Connexions entre les outils vidéo
- Depuis la bibliothèque vidéo globale, ouvrir directement les notes, chapitres ou liens d'une vidéo.
- LeafPlayer reçoit l'outil demandé et ouvre directement son espace associé à la vidéo.
- Les notes, chapitres et liens restent stockés par identifiant de vidéo dans les préférences locales.


## Version 0.7.0 — Playlists communes
- Création de playlists globales qui regroupent des vidéos de plusieurs chaînes.
- Ajout et retrait d'une vidéo d'une ou plusieurs playlists depuis sa carte.
- Filtrage de la bibliothèque par playlist.
- Export JSON version 3 incluant les playlists communes.
- Import JSON avec fusion des playlists et déduplication des URL.


## Version 0.7.1 — Fiabilité des sauvegardes
- Correction du format JSON des playlists globales dans les exports.
- Import compatible avec les exports précédents où les playlists étaient sérialisées sous forme de texte JSON.


## Version 0.8.0 — Connexions vidéo et sauvegarde complète
- Gestion des playlists communes : création, renommage, suppression et classement des vidéos de plusieurs chaînes.
- Reconnaissance plus fiable des liens YouTube standards, courts, Shorts, directs et intégrés.
- Export JSON des notes, chapitres et liens enregistrés par vidéo.
- Import fusionné des outils vidéo : les notes déjà présentes sur l'appareil ne sont pas écrasées.


## Version 0.8.1 — Correction de compilation
- Correction du parcours des clés JSON lors de la suppression d'une playlist.
- Build Android relancé après correction.


## Version 0.9.0 — Navigation et outils vidéo reliés
- Depuis chaque vidéo d'une fiche de chaîne, ouvrir directement ses Notes, Chapitres ou Liens dans LeafPlayer.
- Depuis la bibliothèque vidéo globale, revenir directement à la fiche de la chaîne d'origine.
- Afficher les indicateurs Notes, Chapitres et Liens lorsqu'un contenu existe déjà pour la vidéo.
- Utiliser le même extracteur d'identifiant YouTube dans les fiches et la bibliothèque, y compris pour les URL Shorts, live, embed et youtu.be.


## Version 0.9.1 — Favoris et historique vidéo
- Ajouter et retirer une vidéo des favoris depuis la bibliothèque globale.
- Filtrer la bibliothèque par favoris et historique des vidéos ouvertes.
- Enregistrer automatiquement l'ouverture d'une vidéo dans l'historique du lecteur.
- Actualiser les états après retour du lecteur.
- Inclure favoris et historique dans les sauvegardes JSON (format 5), avec fusion non destructive à l'import.


## Version 0.9.2 — Statuts de visionnage
- Statut individuel par vidéo : À regarder, En cours ou Terminé.
- Filtres croisés avec les favoris, l'historique, les catégories et les playlists.
- Sauvegarde JSON des statuts avec fusion non destructive à l'import.


## Version 0.9.3 — Fiches et historique intelligent
- Fiche vidéo regroupant chaîne, catégorie, classement, statut, favoris, lien, notes, chapitres et liens associés.
- Date de dernière ouverture enregistrée automatiquement par LeafPlayer.
- Filtre Historique trié de la vidéo la plus récemment ouverte à la plus ancienne.
- Compteurs des vidéos en cours et terminées.
- Export/import JSON des dates d'historique avec fusion conservant la date la plus récente.


## Version 0.9.4 — Outils vidéo réellement utilisables
- Les modules Transcription, Traduction, Résumé, Sous-titres et Vocabulaire ouvrent désormais un éditeur de texte sauvegardé par identifiant vidéo.
- Les outils complémentaires sont accessibles depuis les fiches de vidéos dans la bibliothèque globale et les fiches de chaînes.
- Les fiches vidéo affichent également les contenus enregistrés dans ces nouveaux outils.
- L’export/import JSON inclut tous les contenus texte par vidéo (notes, chapitres, liens, transcription, traduction, résumé, sous-titres et vocabulaire).
- Les modules de la barre d’accueil orientent vers la bibliothèque vidéo pour sélectionner un contenu. Les fonctions automatiques externes ne sont pas simulées : elles restent explicitement identifiées comme non intégrées.


## Version 0.9.5 — Connexions des modules internes
- Les modules vidéo de la barre Leaf ouvrent leur éditeur après sélection d'une vidéo dans la bibliothèque.
- LeafStats affiche les statistiques locales (chaînes, catégories, vidéos, favoris, historique, statuts et playlists).
- LeafGraph présente les relations entre catégories et chaînes enregistrées.
- LeafSimilar regroupe les chaînes par catégorie pour faciliter leur comparaison.
- LeafDiscover lance une recherche YouTube depuis son écran ; LeafSearch recherche localement dans les chaînes enregistrées.
- LeafPlaylist ouvre le gestionnaire de playlists multi-chaînes existant.
- Les applications Leaf autonomes restent à connecter via leurs identifiants Android officiels : aucune connexion fictive n'est affichée.


## Version 0.9.6 — Fiabilisation des chaînes
- Validation des liens de chaîne YouTube lors de l'ajout (URL de chaîne, @handle ou ID UC…).
- Normalisation des URL de chaînes et refus des doublons exacts.
- Recherche étendue aux descriptions et notes des chaînes.
- Les liens non reconnus affichent une explication au lieu d'enregistrer une fiche inutilisable.


## Version 0.12.0 — Barre Leaf et sauvegardes groupées
- Gestionnaire de barre inférieure enrichi : tous les modules Leaf connus sont listés, cochables/décochables, avec actions Tout cocher et Tout décocher.
- Les sélections de la barre restent enregistrées localement dans les préférences de LeafYoutubeRecovery.
- Import multiple de fichiers JSON via le sélecteur Android (plusieurs fichiers en une opération).
- Import des archives ZIP contenant des fichiers JSON.
- Déduplication des fichiers importés par empreinte SHA-256.
- Fusion non destructive des chaînes, vidéos, catégories, favoris, historique, statuts, playlists, notes, transcriptions, traductions, résumés, sous-titres et autres outils vidéo.
- Les données de chaque LeafLibrary restent isolées par identifiant de module ; le stockage SD reste sélectionnable via le fournisseur de documents Android.
- Palette de l'interface harmonisée avec les couleurs LeafColour actuellement définies dans le projet.

## Import groupé
Depuis Accueil > Importer > Choisir plusieurs fichiers JSON / ZIP. Les fichiers déjà importés sont détectés et ignorés. Les archives ZIP sont parcourues à la recherche de fichiers JSON. L'import fusionne les données existantes ; il ne remplace pas les chaînes locales par des entrées importées portant la même URL.

## Limites à connaître
- Les modules tiers listés dans la barre sont des raccourcis/espaces d'intégration tant que leur APK ou leur écran spécialisé n'est pas connecté.
- La lecture vidéo utilise le lecteur officiel YouTube intégré et nécessite Internet ; les vidéos dont l'intégration est interdite ne pourront pas être lues dans LeafPlayer.
- L'import groupé prend en charge les sauvegardes JSON LeafYoutubeRecovery et les ZIP qui contiennent ces JSON ; il ne convertit pas automatiquement les formats JSON arbitraires d'autres applications.


### 0.12.1
Correction du gestionnaire de barre inférieure : aucun module Leaf n'est lancé lors de l'ouverture du panneau de personnalisation. La barre n'affiche que les modules cochés ; migration des installations existantes vers une sélection initiale minimale. Les applications installées sont détectées sans les démarrer.


## Version 0.12.2 — Bibliothèque vidéo personnalisable
- Catégories vidéo personnalisées : création, renommage et suppression depuis la bibliothèque globale.
- Les catégories sont partagées entre les fiches de chaînes et la bibliothèque centrale.
- Lorsqu'une catégorie est renommée, les vidéos déjà classées suivent automatiquement le nouveau nom.
- Lorsqu'une catégorie est supprimée, ses vidéos reviennent dans « À classer » ; aucune vidéo n'est effacée.
- Retrait individuel d'une vidéo de la bibliothèque, avec nettoyage de son classement, de ses favoris, de son historique, de son statut et de ses playlists.
- Les catégories vidéo personnalisées sont incluses dans les sauvegardes JSON et fusionnées à l'import JSON/ZIP.
- Les playlists, favoris, historique, statuts, notes, chapitres, liens, transcriptions, traductions, résumés, sous-titres et vocabulaire restent disponibles.


## Version 0.13.0 — LeafPlayer plein écran et bibliothèque simplifiée
- LeafPlayer démarre avec la vidéo dégagée sur toute la surface disponible, sans barres système Android ; un petit bouton flottant en bas permet de retrouver les commandes Leaf.
- Le mode plein écran demandé par le lecteur YouTube reste pris en charge ; retour à l'orientation précédente à la fermeture.
- Correction de la compilation Kotlin du lecteur : couleur de fond explicitement nommée et boutons d'action correctement dimensionnés.
- Bibliothèque vidéo simplifiée : les actions secondaires (favoris, historique, classement, file, playlists et outils par vidéo) sont regroupées dans un menu « Plus » pour éviter une rangée de boutons interminable.
- Les catégories, playlists, statuts, favoris, historique, file d'attente et fiches vidéo existants sont conservés.


## Version 0.14.0 — bibliothèque enrichie et sauvegarde simplifiée
- Export JSON via le sélecteur Android « Enregistrer dans », pour choisir l'emplacement et le nom du fichier.
- Import JSON collé et import de fichiers JSON/ZIP fusionnent les chaînes et vidéos sans supprimer les éléments déjà présents.
- Validation du format avant de marquer un fichier comme déjà importé ; un fichier invalide peut être retenté après correction.
- Les cartes vidéo affichent le titre YouTube récupéré via oEmbed lorsque le service le permet ; le titre est mis en cache localement.
- Actions des cartes regroupées : favoris, historique daté, classement par catégorie, file d'attente, playlists et outils.
- Correction de l'action de classement : une vraie fenêtre de choix de catégorie remplace le menu sans ancrage.
- LeafPlayer conserve son état lors du passage en paysage/plein écran grâce à la gestion des changements d'orientation.


## Version 0.15.0 — LeafQueue ordonnée
- Nouvelle file de lecture persistante, avec ordre explicite en JSON.
- Ajout et retrait des vidéos depuis les cartes et depuis LeafPlayer.
- Gestion dédiée de la file : déplacement haut/bas, lecture d'un élément, suppression individuelle et vidage complet.
- Le filtre « File » respecte maintenant l'ordre enregistré.
- Migration automatique de l'ancienne file Set vers le nouveau stockage ordonné.
- L'ancien champ `video_queue` reste synchronisé pour compatibilité.
- Les sauvegardes JSON contiennent désormais `videoQueueOrder`; l'import fusionne la file existante avec l'ordre importé.

- Ajout en masse de liens dans une fiche chaîne : validation des URL YouTube, détection des doublons et rapport des liens ignorés.
- Nouveaux filtres intelligents « À reprendre » et « À voir » basés sur le statut de visionnage.
- LeafPlayer propose des commandes précédente/suivante qui suivent l'ordre de LeafQueue.


## Version 0.16.0 — outils d'import/export des playlists
- Importer une liste de liens vidéo YouTube collés, avec un nom de playlist et une chaîne de destination.
- Détecter les doublons par identifiant vidéo et réutiliser les URL déjà enregistrées dans la bibliothèque.
- Ajouter uniquement les nouvelles vidéos à la chaîne de destination ; conserver les vidéos déjà classées dans leurs chaînes.
- Créer une playlist globale à partir des liens importés et afficher un bilan des liens valides, invalides et doublons.
- Exporter chaque playlist au format texte (.txt), un lien par ligne.
- L'import ne prétend pas extraire automatiquement les vidéos d'une playlist YouTube distante : il traite les liens fournis par l'utilisateur.


## Version 0.17.0 — Contrôle des doublons
- Analyse les identifiants YouTube pour repérer les vidéos enregistrées plusieurs fois dans une même chaîne, même si les URL diffèrent.
- Présente les doublons avant toute action ; aucun nettoyage automatique à l'ouverture.
- Nettoyage manuel et non destructif : conserve le premier lien et son classement.
- Une vidéo présente dans plusieurs chaînes reste dans chacune d'elles afin de préserver les classements propres à chaque chaîne.
- Les liens non reconnus comme URL YouTube ne sont pas supprimés par le contrôle.


## Version 0.18.0 — Imports sans doublons
- Les vidéos importées sont comparées par identifiant YouTube, pas seulement par URL.
- Les variantes youtu.be, watch, shorts, live et embed d'une même vidéo sont regroupées pendant la fusion des sauvegardes.
- Les playlists globales évitent elles aussi de réinsérer la même vidéo sous une URL différente.
- La première URL rencontrée est conservée ; les données existantes ne sont pas remplacées.


## Version 0.19.0 — import de playlists par chaîne
- Corrige l'import d'une playlist : une vidéo déjà présente dans une autre chaîne peut aussi être ajoutée à la chaîne de destination.
- Chaque chaîne conserve son propre classement et sa propre fiche vidéo ; les doublons restent évités à l'intérieur de la chaîne cible.
- Le bilan d'import précise maintenant le nombre de vidéos ajoutées à la chaîne sélectionnée.


## Version 0.20.0 — Connexion LeafPlayer et bibliothèque globale
- Le sélecteur de catégorie lors de l'ajout d'une chaîne est un menu déroulant compact.
- Les vidéos ouvertes directement dans LeafPlayer apparaissent aussi dans la bibliothèque globale, même sans fiche de chaîne.
- Les vidéos issues de l'historique LeafPlayer peuvent être classées dans les catégories de la bibliothèque.
- Les sauvegardes JSON incluent les catégories attribuées à ces vidéos et la sélection des modules Leaf visibles.
- L'import fusionne ces données sans écraser les réglages et classements déjà présents.

## Version 0.23.0 — LeafTranscribe et bibliothèque allégée

- LeafTranscribe devient un espace de dictée vocale et d'édition de transcription, au lieu d'ouvrir un simple navigateur avec favoris.
- Dictée via le service de reconnaissance vocale Android, avec affichage du texte partiel, ajout des phrases reconnues et sauvegarde automatique.
- Choix de langue (français, anglais, espagnol), correction manuelle, copie et export TXT.
- Les transcriptions sont enregistrées par identifiant de vidéo et réutilisées depuis la bibliothèque.
- Depuis les fiches de chaînes, les huit outils vidéo sont regroupés dans un seul menu « Outils de cette vidéo ».
- Le raccourci Transcription depuis une vidéo ouvre directement LeafTranscribe avec cette vidéo liée.
- La bibliothèque globale conserve une fiche unique par vidéo tout en affichant les différentes chaînes et catégories associées.
- Limite clairement indiquée : la dictée vocale utilise le microphone Android ; la récupération et la transcription automatique de la piste audio interne d'une vidéo YouTube nécessitent encore un moteur audio dédié. Le mode hors ligne dépend du service vocal installé.

## Correctif de stabilité — 16 décembre 2026
- Le chargement de la bibliothèque de chaînes traite désormais chaque entrée JSON indépendamment : une fiche incomplète ou mal formée ne bloque plus l'affichage des autres chaînes.
- Les champs optionnels et les anciennes entrées sont relus avec des valeurs de repli, sans réinitialiser les données sauvegardées.
- Correctif ciblé sur la lecture locale ; les autres fonctionnalités et formats de sauvegarde sont conservés.


## Version 0.29.0 — catalogue de chaînes et déduplication non destructive

- Ajout d'un catalogue JSON intégré : `app/src/main/assets/youtube_channels_catalogue.json` (64 chaînes publiques de départ, réparties en 13 catégories).
- Nouveau bouton d'import en une action depuis l'accueil ; les chaînes déjà présentes sont reconnues par identifiant de chaîne ou handle YouTube normalisé.
- Fusion des doublons de chaînes sans perdre les vidéos, notes, playlists, favoris, collections, descriptions, avatars, liens sociaux ni classements de vidéos.
- Les chaînes déjà enregistrées ne sont jamais supprimées automatiquement. Une suppression reste une action manuelle depuis la fiche, avec confirmation explicite.
- L'import du catalogue crée une sauvegarde locale de l'état précédent ; le bouton « Annuler import » restaure les chaînes et catégories antérieures.
- Une suppression manuelle crée également une sauvegarde locale restaurable depuis l'accueil.
- Les imports de sauvegardes JSON/ZIP utilisent désormais la même identité canonique des chaînes, pour éviter les doublons dus aux variantes d'URL.
- Le workflow GitHub Actions accepte les PR ciblant les branches `feature/**`, valide le catalogue, exécute les tests unitaires Android, compile Debug et Release, vérifie le package/l'icône/la signature Debug et publie les deux artefacts.

### Limites du catalogue

Le catalogue est une sélection initiale de chaînes publiques, pas une liste exhaustive de YouTube. Les handles et URL peuvent évoluer ; une chaîne inaccessible peut être corrigée ou retirée manuellement. L'import ne récupère pas automatiquement les vidéos privées, les abonnements du compte ni les données personnelles YouTube.

### Signature et installation

L'APK Debug de GitHub Actions est signée avec la clé Debug de l'environnement CI. L'APK Release produite par le workflow est non signée tant qu'une configuration de signature privée n'est pas fournie via les secrets GitHub. La compatibilité de mise à jour par-dessus une installation existante ne peut donc pas être garantie sans comparer les certificats des APK.
