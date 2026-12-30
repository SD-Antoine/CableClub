# Cable Club (anciennement SLT — Soul Link Together)

Application Windows et Android pour jouer **à plusieurs** sur les jeux Pokémon
de la **1re à la 5e génération**, chacun dans sa propre partie, **en se voyant
en direct**, avec les règles du défi **appliquées automatiquement dans les
jeux**. Quatre modes de jeu :

- **Soul Link** (2 à 5 joueurs) : les Pokémon capturés dans une même zone sont
  liés ; si l'un meurt, son partenaire aussi.
- **Nuzlocke** (1 à 10 joueurs, chacun le sien) : un Pokémon K.O. est mort, et
  seul le premier Pokémon sauvage de chaque zone peut être capturé.
- **Sololocke** (1 à 10 joueurs) : un Nuzlocke avec **un seul Pokémon dans
  l'équipe** ; Cable Club envoie les autres au PC.
- **Shinylocke** (1 à 10 joueurs, 2e à 5e génération) : seuls les Pokémon
  **chromatiques** peuvent être capturés, avec un taux de chromatiques au choix
  (de 1/8192 à 8192/8192).

Option **Nuzlocke Hardcore** (Nuzlocke, Sololocke, Shinylocke) : plafond de
niveau du prochain champion d'arène (lu dans la ROM, les Pokémon trop forts vont
au PC), pas d'objets en combat, style de combat Défini imposé, équipe entière
K.O. = partie perdue. Le mode **Nuzlocke Hardcore** (onglet Nuzlocke) est le
Nuzlocke avec cette option toujours active.

**Règles classiques du Nuzlocke**, appliquées elles aussi dans les jeux : pas
d'objets de soin, pas de Master Ball, de Repousse ni de Multi Exp (retirés du
sac), pas d'objet tenu (remis dans le sac), pas de Vol (CS retirée, attaque
oubliée), mode Défini, pas d'évolution (retirées de la ROM de la salle), pas de
capture équipe pleine, et un Pokémon de CS qui ne doit jamais gagner
d'expérience.

**Vos propres modes** (« Mes modes ») : composez un mode à partir des mêmes
briques (joueurs liés ou non, première rencontre ou chromatiques seuls, équipe
libre ou d'un seul Pokémon), choisissez les règles proposées, leurs valeurs et
celles qui sont fixées, ajoutez des objectifs, puis créez une salle avec. Un mode
est un fichier `.ccmode.json` à exporter et à importer : des règles et des
textes, jamais de code (format : [docs/modes.md](docs/modes.md)). Un mode peut
être **publié** dans la galerie du serveur (« Modes publics ») : les autres joueurs
le trouvent, le reprennent, créent des salles avec (publiques si le mode est
publié) et peuvent le signaler aux modérateurs.

**Autour du jeu** : les **objectifs** du mode et la progression de chaque joueur
(badges, captures, Maître) dans la salle et dans le panneau du jeu ; vos
**statistiques** par mode (parties terminées, victoires, captures, morts, survie)
dans l'onglet Historique ; des **classements** par mode, par jeu et par nombre de
joueurs (solo à 10), où ne figurent que les joueurs qui l'ont demandé dans leur
profil, et seulement des parties vérifiées (contrôles du serveur, signalement et
modération : [docs/run-checks.md](docs/run-checks.md)). Le mode **Vanilla** est le jeu
sans aucune modification, à plusieurs et sans règle (sur une copie reconnue : les conditions
sont dans le même document) ; chaque grand combat gagné y donne un titre, une fois par
compte, visible sur le profil, comme quelques exploits hors histoire (conversations et argent
dépensé cumulés d'une partie à l'autre, un sac bien garni, une rencontre de Platine, une visite
dans Noir et Blanc).

Contribuer (modes, modules pour d'autres jeux, code) : [CONTRIBUTING.md](CONTRIBUTING.md) et
[docs/fan-games.md](docs/fan-games.md) — les fan games reprenant une franchise tierce ne sont pas pris
en charge.

**[⬇ Télécharger la dernière version](https://github.com/princesse-solla/CableClub/releases/latest)**
(`CableClub-x.y.z-windows-x64.zip` : décompressez-le et lancez `CableClub.exe`, rien à
installer). Les nouveautés de chaque version sont dans [CHANGELOG.md](CHANGELOG.md).

**Sur téléphone** : `CableClub-x.y.z-android.apk` (Android 11 ou plus récent), sur la
même page. Même compte et mêmes salles que sur PC ; jeu avec boutons à l'écran ou
manette, partenaires visibles dans le jeu, chat et journal (sans les écrans des
partenaires en direct). Voir [Version Android](#version-android).

- **Comptes et amis** : chaque joueur a un compte sur le serveur Cable Club de son
  groupe ; on ajoute ses amis pour les inviter en un clic (présence en ligne).
- **Salles de 1 à 4 joueurs** : le chef crée la salle (jeu, règles,
  randomisation), invite ses amis ou partage un code. Chacun génère sa ROM,
  se déclare **Prêt**, et le chef appuie sur **Lancer**. Il peut ensuite
  **ouvrir / fermer l'aventure** (pause pour tout le monde) et **ajuster les
  règles à tout moment**.
- **Le jeu s'affiche dans la fenêtre principale** de Cable Club (émulateurs mGBA et
  DeSmuME intégrés, son, manette Xbox, clavier configurable, écran tactile DS à
  la souris, avance rapide, plein écran).
- **Les joueurs se voient dans le jeu** (générations 1 à 5) : chaque
  partenaire apparaît dans votre partie, à sa vraie position sur la carte, avec
  son vrai sprite (direction, marche, vélo), **son pseudo au-dessus de la tête**
  et une icône d'état : combat (deux Poké Balls et un choc), dialogue (trois
  points qui sautent), échange (deux Poké Balls et deux flèches), déconnecté
  (Wi-Fi barré). Ses déplacements sont rejoués image par image, comme dans son
  jeu. Les partenaires ne s'affichent que quand vous avez la main (jamais
  par-dessus un combat, un dialogue, un menu ou une transition) ; un partenaire
  en combat reste visible là où il a quitté la carte, avec son icône. En 5e
  génération, le décor est en 3D : les partenaires sont placés avec la caméra
  de votre jeu (même quand elle tourne ou zoome), plus petits au loin, et leur
  sprite est lu dans la ROM.
- **Échanges entre partenaires** depuis la salle ou le panneau du jeu : le
  Pokémon passe d'un jeu à l'autre en quelques secondes (chromatiques
  uniquement tant que les deux joueurs n'ont pas battu le Maître).
- **Écrans en direct** pour tous les jeux : à côté de son jeu, chacun voit
  l'écran de ses partenaires (cliquable pour l'agrandir), leur zone, leur équipe
  et leurs PV, et le journal de la salle.
- **Journal de chaque action** : entrée dans une zone, rencontre, capture
  (espèce, niveau, zone), combat de dresseur lancé / gagné / perdu, Pokémon mort,
  objet utilisé (en combat ou non), acheté, vendu ou obtenu, badge, évolution,
  surnom, Maître de la Ligue battu…
- **Historique** : toutes les parties (en cours, terminées, abandonnées) avec
  leur journal complet et leur bilan.
- **Bilan de fin** : par joueur, Pokémon capturés, morts, mis K.O., chromatiques,
  objets utilisés en combat et hors combat (lesquels et combien), achats.
- **Mises à jour automatiques** : Cable Club signale chaque nouvelle version publiée
  sur GitHub ; un clic la télécharge, l'installe à la place de l'ancienne et
  redémarre Cable Club, sans toucher aux données (salles, sauvegardes, ROMs, réglages).
- Interface sobre : thème **Onyx** (noir délavé) par défaut, **Blanc** ou
  **Bleu nuit** au choix.

> Cable Club ne contient **aucun jeu ni aucune ROM**. Chaque joueur utilise la copie de
> son propre jeu. Projet de fans non officiel, sous licence GPLv3.

## Règles du Soul Link appliquées par Cable Club

Le **serveur Cable Club est l'arbitre** : chaque jeu lui envoie ce qui s'y passe (lu
dans la mémoire de l'émulateur), il applique les règles de la salle et renvoie à
chaque jeu ce qu'il doit appliquer.

| Règle | Ce que fait Cable Club |
|---|---|
| Un seul Pokémon par zone | La première rencontre d'une zone compte. Une fois un Pokémon **capturé ou mis K.O.** dans une zone, une nouvelle capture y est refusée : le Pokémon est **relâché, c'est-à-dire supprimé du jeu** (de l'équipe ou du PC). |
| Pokémon liés par zone | Quand chaque joueur a capturé le Pokémon d'une zone, ils sont liés. |
| Surnom choisi par le chef | Dès que tout le monde a capturé, **les jeux se mettent en pause** et le chef choisit le surnom ; il est **écrit dans chaque jeu**, puis les parties reprennent. |
| Mort partagée | Si un Pokémon lié tombe K.O., ses âmes liées meurent aussi : **mises K.O. dans les jeux, impossibles à soigner** (même au Centre Pokémon) et **déposées dans la boîte « MORTS » du PC**. |
| Zone annulée | Si un joueur met K.O. le premier Pokémon d'une zone, la zone est annulée : les Pokémon capturés là sont relâchés (supprimés du jeu) et **les objets utilisés pour les capturer sont rendus dans le sac**. |
| Clause des doublons | Une lignée d'évolution déjà possédée dans la salle ne compte pas : la rencontre est ignorée et une capture est relâchée. Elle ne compte pas non plus pour la zone : **tant que ce joueur n'a pas capturé un vrai Pokémon de la zone, le lien n'est pas complet et le chef ne peut pas le nommer** (la salle affiche qui manque). Le partenaire lié par la même zone ne compte pas comme doublon (sinon une zone à espèce unique serait bloquée). |
| Clause chromatique | Un chromatique peut toujours être capturé (sans lien). |
| Légendaires / Pokémon offerts | Légendaires autorisés par défaut, Pokémon offerts interdits par défaut : un Pokémon interdit, capturé ou reçu, est relâché aussitôt. |
| Départ aux Poké Balls | Le Soul Link ne commence vraiment que quand **chaque joueur a au moins une Poké Ball** : avant, un Pokémon K.O. (le starter par exemple) ne meurt pas et les rencontres ne comptent pas. La salle affiche qui attend encore. |
| Morts dans les statistiques | Seul le joueur dont le Pokémon est tombé en premier compte la mort ; les âmes liées qui meurent avec lui ne comptent pas chez les partenaires. |
| Échanges | Un Pokémon échangé quitte son lien et appartient au receveur (sans lien). Tant que les deux joueurs n'ont pas battu le Maître, seuls les chromatiques s'échangent. |
| Fin | **Fin automatique contre le Maître** (règle activée par défaut) : Cable Club détecte la victoire dans le jeu et termine le Soul Link (quand tous l'ont battu, ou dès le premier, au choix). Sinon, défaite si une équipe entière tombe, ou fin déclarée par le chef. |

## Version Android

L'application Android (dossier [`android/`](android/)) fait tourner **le même code que
la version PC** : l'interface (`web/`), l'API locale, le lien au serveur, le suivi
automatique, la présence en jeu, la randomisation. Seules quelques classes ont une
version Android du même nom (`android/app/src/main/java/cableclub/…`) : l'émulateur (une
petite bibliothèque native, `android/app/src/main/jni/cclibretro.c`, à la place de
l'API « foreign function » de Java), le son, les images, les requêtes réseau, le
lancement du jeu (un service dans un processus à part, comme le processus du jeu
sur PC), les mises à jour (APK confié à l'installateur d'Android).

- Cœurs libretro pour Android : **mGBA** (GB, GBC, GBA) et **melonDS DS** (DS, bien
  plus rapide que DeSmuME sur un processeur de téléphone ; version officielle v1.4.0,
  téléphones ARM 64 bits seulement : pas de jeux DS sur les appareils x86_64). Les sauvegardes de jeu
  DS sont converties entre le format de DeSmuME (`rom.dsv`) et le format brut
  (serveur, téléphone) : une partie se continue d'un appareil à l'autre.
- Construire : `.\build-android.ps1` (JDK 21, SDK Android avec le NDK ; la clé de
  signature est lue dans `%USERPROFILE%\.cableclub\android-signing.properties`,
  jamais dans le dépôt).
- Pas d'hébergement de serveur sur téléphone.
- Interface : une barre en bas (Salles, Amis, Chat, ROMs, Mon compte). « Mon compte », l'onglet
  de la photo de profil, mène aux réglages, d'où l'on ouvre son profil.

## Randomisation

Moteur : Universal Pokemon Randomizer ZX 4.6.1 (préréglages + toutes les options
avancées), plus les ajouts de Cable Club :

- **Même ROM pour tout le monde** : même jeu + mêmes options + même seed ⇒ ROM
  identique pour chaque joueur, vérifiée par son CRC avant le lancement.
- **Une ROM différente par joueur** (option) : chaque joueur a sa propre seed.
- **Vendeurs secondaires** randomisés — le second vendeur des boutiques et
  Centres Pokémon, celui des Balls inhabituelles et des CT, les étages de grand
  magasin, les marchés, les herboristes… Le vendeur principal (Poké Balls,
  Potions, stock qui évolue avec l'aventure) ne change pas. Jamais de Master Ball
  ni d'objet qui se revend plus cher qu'il ne s'achète ; un vendeur de CT vend
  d'autres CT (jamais de CS). En 3e génération, Cable Club trouve ces vendeurs
  directement dans les scripts de la ROM (toutes versions et langues ; Émeraude
  FR : 11 vendeurs) ; en 4e et 5e génération, il s'appuie sur le randomiseur.
- **Objets au sol** et **CT** aléatoires (jamais les CS).

Les ROMs ne transitent jamais par le réseau : chaque joueur génère la sienne à
partir de sa propre copie du jeu. « Télécharger » donne une copie de la ROM de la
salle ; sur un nouveau PC, on la **régénère à l'identique** (même seed) et on
**récupère sa sauvegarde depuis le serveur** (Cable Club y copie la sauvegarde du jeu).

## État d’avancement

Ce que Cable Club sait faire dans chaque jeu et qui change ce que la salle propose
(chromatiques, objets tenus, combats de dresseurs, fin automatique, partenaires
visibles, boîte des morts) est décrit en données dans
[web/js/data/capabilities.json](web/js/data/capabilities.json) : le serveur et
l'interface lisent ce même fichier, et une règle ou un mode qu'un jeu ne peut pas
appliquer n'est pas proposé pour ce jeu (le serveur refuse de l'activer).

| | 1re gén. | 2e gén. | 3e gén. | 4e gén. | 5e gén. |
|---|---|---|---|---|---|
| Suivi (captures, zones, K.O., évolutions, badges, rencontres) | ✓ | ✓ | ✓ | ✓ | ✓ |
| Joueurs visibles dans le jeu (sprite, pseudo, icône d'état) | **✓ vérifié** (Rouge) | **✓ vérifié** (Cristal) | **✓ vérifié** (Rubis, Émeraude, Rouge Feu) | **✓ vérifié** (Platine, Diamant, Or HeartGold) | **✓ vérifié** (Blanche 2, à pied)⁵ |
| Mort liée en jeu (K.O., impossible à soigner) | ✓ | ✓ | ✓ | ✓ | ✓ |
| Surnom du lien écrit dans le jeu | **✓ vérifié** | ✓ | **✓ vérifié** | ✓² | **✓ vérifié** (Blanc 2) |
| Pokémon morts rangés dans le PC | **✓ vérifié** (boîte actuelle) | **✓ vérifié** (boîte actuelle, Cristal)³ | **✓ vérifié** (boîte MORTS) | ✓² (boîte 18 MORTS) | **✓ vérifié** (boîte 24 MORTS) |
| Relâché = supprimé du jeu | **✓ vérifié** | équipe | ✓ | ✓ | ✓ |
| Départ aux premières Poké Balls | ✓ | ✓ | ✓ | ✓ | ✓ |
| Échanges entre partenaires | ✓ | ✓ | **✓ vérifié** | ✓ | ✓ |
| Maître de la Ligue battu (fin automatique) | **✓ vérifié**⁴ | ✓ (Panthéon) | ✓ | ✓ (salle du Panthéon) | ✓ (Salle de la Gloire) |
| Vendeurs secondaires randomisés | — | — | **✓ vérifié** | ✓ (UPR) | ✓ (UPR) |
| Objets utilisés / achetés / obtenus | ✓ | — | **✓ vérifié** | ✓ | ✓ |
| Objets rendus (zone annulée) | — | — | **✓ vérifié** | — | — |
| Combats de dresseurs (lancé / gagné / perdu) | ✓ | Cristal | **✓ vérifié** | — | — |

**✓ vérifié** : testé dans le jeu (versions françaises). ✓ : implémenté et
testé hors du jeu ou sur une autre version de la même famille.

² Structure de sauvegarde vérifiée sur Diamant, Platine et HeartGold FR (boîtes,
noms de boîtes, alphabet des surnoms) ; en 4e et 5e génération, l'équipe n'est
modifiée qu'au **prochain changement de lieu** (pendant un combat, le jeu
travaille sur une copie de l'équipe et l'écraserait).
³ En 2e génération (Or, Argent, Cristal), la boîte courante est dans la mémoire
de sauvegarde de la cartouche : après le chargement d'une sauvegarde d'état, le
rangement attend le prochain lancement du jeu.
⁴ Simulé (compteur du Panthéon).
⁵ À vélo ou en surf, le partenaire s'affiche debout (sprite de marche) ; il
passe toujours devant le décor (jamais caché par un arbre ou un bâtiment).

Pas encore fait :

- **Combats entre partenaires** : un vrai combat en lien entre deux jeux
  demande un câble link / une connexion sans fil que les émulateurs intégrés ne
  savent pas faire à travers Internet.
- **Patch des scripts des ROMs** (légendaires, PNJ qui donnent un Pokémon) :
  Cable Club applique ces règles **à l'exécution** (Pokémon relâché à la réception).
- **Objets donnés par les PNJ** randomisés (hors objets clés).

## Utilisation

1. Lancer `CableClub.exe` (Java et les émulateurs sont inclus).
2. Premier lancement : **Serveur Cable Club (recommandé)** (play.cableclub.app),
   ou le serveur d'un ami (code d'invitation), ou héberger le serveur sur ce PC
   (options avancées), puis créer son compte.
3. **Mes ROMs** → ajouter le dossier de ses ROMs.
4. **Salles** → **Nouvelle salle** (jeu, nombre de joueurs, règles,
   randomisation) → **Inviter** ses amis.
5. Chacun : ROM générée automatiquement → **Je suis prêt**. Le chef : **Lancer**.
6. **Jouer** : le jeu s'ouvre dans la fenêtre ; tout le reste est automatique.

Contrôles par défaut (AZERTY) : flèches, X = A, W = B, S / Q = X / Y (DS),
A / Z = L / R, Entrée = Start, Retour arrière = Select, Tab (maintenir) ou T =
avance rapide, P = pause, F11 = plein écran. Modifiables dans **Réglages → Contrôles**.

### Le serveur Cable Club

Les comptes, amis, salles, journaux et copies des sauvegardes vivent sur un
serveur Cable Club :

- **Dans l'application** : Réglages → Serveur → Avancé → « Héberger un serveur sur ce PC »
  (port TCP 47330). Windows demande d'autoriser Cable Club dans le pare-feu.
- **Seul**, sur un PC ou un serveur allumé en permanence :
  `CableClub.exe --server [--port=47330] [--data=dossier] [--name="Mon serveur"] [--min-version=0.12]`
  (le code d'invitation s'affiche dans son journal). `--min-version` refuse les applications plus anciennes
  que cette version (et celles d'avant la 0.12, qui n'envoient pas leur version), avec un message qui
  invite à mettre Cable Club à jour.

**Jouer avec des amis à distance, sans VPN** (ce que Hamachi ou Tailscale
feraient, intégré à Cable Club) :

- **« Accessible depuis Internet »** : Cable Club demande à la box (UPnP) de rediriger
  le port vers ce PC, le renouvelle tant que Cable Club tourne et le referme quand
  l'hébergement s'arrête. Si la box refuse, Cable Club l'indique (activer « UPnP »
  dans la box, ou ouvrir le port à la main).
- **Code d'invitation** (`CC1-…`, bouton « Copier » dans Réglages → Serveur) :
  il contient toutes les adresses du serveur (adresse publique de la box,
  adresses IPv6 publiques, adresse locale) et l'empreinte de son certificat.
  L'ami le colle à la place d'une adresse : Cable Club essaie toutes les adresses à
  la fois et garde la première qui répond avec le bon certificat, et repasse
  sur une autre si elle cesse de répondre.
- **Connexion chiffrée** (HTTPS) : le serveur crée son propre certificat au
  premier lancement ; les amis le reconnaissent par son empreinte (dans le code,
  ou mémorisée au premier contact avec une adresse tapée à la main). Option
  `--http` du serveur seul pour revenir en clair (derrière un reverse proxy).

- **Diagnostic** : si aucune adresse ne répond, Cable Club dit pourquoi (code copié
  avant l'ouverture du port, adresse Internet sans réponse = pare-feu ou box,
  connexion refusée = Cable Club fermé chez l'hôte, autre certificat = code périmé) ;
  chaque essai est noté dans `cableclub.log`. Côté hôte, Réglages > Serveur signale
  une box derrière une autre box, une adresse IPv4 partagée par l'opérateur, ou
  un pare-feu Windows qui bloque Cable Club (bouton « Autoriser Cable Club dans le pare-feu »,
  qui demande l'accord de Windows).

Contrairement à un VPN, il n'y a pas de serveur relais au milieu : si la box
de l'hôte refuse toute ouverture (UPnP désactivé, adresse IPv4 partagée) et que
l'ami n'a pas l'IPv6, un VPN (Tailscale…) reste nécessaire.

Les mots de passe sont stockés hachés (PBKDF2-SHA256), les jetons de session
seulement par leur empreinte.

## Architecture

```
src/cableclub/
  Main                  CableClub.exe : application, --server ou --player
  server/               serveur Cable Club (JDK HttpServer, JSON sur disque, flux SSE)
    Accounts            comptes, sessions, amis
    Rooms, Room         salles, arbitre du Soul Link, journal, aperçus, sauvegardes
    Mode                ce qui distingue les modes (rencontres, captures, morts, équipe, début et fin)
    ModeSpec            un mode est un fichier déclaratif .ccmode.json (catalogue fermé, validateur)
    Hub                 présence et diffusion temps réel
  client/               application d'un joueur (API locale 127.0.0.1)
    ServerLink          connexion au serveur (requêtes + flux relayé à l'interface)
    Library, RoomRoms   ROMs du joueur, génération de la ROM de chaque salle
    Rando, CableClubPatches   pont vers UPR ZX, ajouts Cable Club (boutiques, lignées)
    Players             lancement du lecteur, relais des événements / directives
    Hosting             serveur Cable Club intégré
    Updates             mises à jour depuis les releases GitHub
  player/               lecteur sans fenêtre : libretro via l'API FFM de Java 21
    Session, WsServer   boucle d'émulation, images vers la fenêtre en WebSocket
    TrackerHost         lecture mémoire + application des règles en jeu
    GbPresence, Gen3Presence, Gen5Presence   joueurs visibles en jeu (Gen5Sprites : sprites lus dans la ROM)
    track/              lecteurs mémoire (GbReader, Gen3Reader, NdsReader), TrackerEngine
web/                    interface (HTML / CSS / JS modules, sans framework)
docs/events.md          schéma des événements (contrat adaptateurs ↔ arbitre)
tests/                  non-régression de l'arbitre (golden), simulateur de combat
build.ps1               compilation + dist\CableClub\CableClub.exe (jpackage)
```

## Compiler

Prérequis : JDK 21 et git.

```powershell
.\build.ps1              # dist\CableClub\CableClub.exe et dist\CableClub-<version>-windows-x64.zip
.\build.ps1 -NoPackage   # compile seulement
.\build.ps1 -Out dossier # paquet dans un autre dossier que dist (tests)
.\run-dev.ps1            # application en mode développement (interface servie depuis web\)
.\run-dev.ps1 -Data data2 -Port 47341   # 2e joueur sur le même PC (tests)
.\run-dev.ps1 -Server    # serveur seul
```

## Tests

```powershell
.\tests\golden.ps1           # non-régression de l'arbitre (server\Room.java)
.\tests\golden.ps1 -Update   # réécrit les références : seulement pour un changement de comportement décidé
node tests\battleteam.test.mjs   # équipes des combats dans le simulateur
node tests\capabilities.test.mjs # ce que l'interface propose pour chaque jeu (capacités)
node tests\objectives.test.mjs   # objectifs des modes et progression des joueurs
node tests\titles.test.mjs       # copies reconnues pour le mode Vanilla, affichage des titres
```

`tests\golden\*.json` sont des scénarios (joueurs, règles, puis événements des
jeux tels que le suivi les envoie) ; le harnais `tests\java\cableclub\server\RoomReplay.java`
les rejoue sur une salle et compare ce qu'elle produit (journal, messages aux
joueurs, directives de chaque jeu, état final) à la référence `.txt` du même nom.
Une différence est une régression, sauf si le changement de comportement était
voulu : la référence est alors réécrite avec `-Update` et relue dans le diff.

## Publier une version

1. Mettre le numéro dans `src/cableclub/Version.java` et décrire les nouveautés dans
   une section `## x.y.z` de [CHANGELOG.md](CHANGELOG.md).
2. Commit, puis `git tag vx.y.z` et `git push --follow-tags`.
3. GitHub Actions ([release.yml](.github/workflows/release.yml)) compile Cable Club sous
   Windows et publie la release (zip + empreinte SHA-256, notes tirées du
   CHANGELOG). Les Cable Club installés la proposent alors à leurs joueurs.

## Code signing policy

Free code signing provided by [SignPath.io](https://about.signpath.io/), certificate by
[SignPath Foundation](https://signpath.org/).

`CableClub.exe` (version Windows) est signé par SignPath à chaque version publiée, à partir du
code de ce dépôt compilé par GitHub Actions ([release.yml](.github/workflows/release.yml)) ;
rien d'autre n'est signé avec ce certificat. Chaque signature est approuvée à la main.

- Auteurs (committers) et relecteurs (reviewers) : [membres du dépôt](https://github.com/princesse-solla/CableClub/graphs/contributors),
  aujourd'hui [princesse-solla](https://github.com/princesse-solla). Toute contribution extérieure passe par une
  pull request relue.
- Approbateurs (approvers) : [princesse-solla](https://github.com/princesse-solla).

Confidentialité : Cable Club ne transmet des informations qu'aux serveurs que l'utilisateur choisit
(serveur Cable Club, serveur d'un ami) et à GitHub pour les mises à jour ; voir la
[politique de confidentialité](https://play.cableclub.app/confidentialite) du serveur officiel.

## Ce que Cable Club ne fait pas

- **Aucun jeu fourni** : pas de ROM, ni dans le dépôt, ni dans les releases, ni sur le serveur. Chaque
  joueur utilise sa propre copie de ses jeux, et aucun lien ni aucune aide pour en obtenir n'est donné.
- **Aucun BIOS, firmware ni clé propriétaire** : les émulateurs tournent sans (HLE / FreeBIOS), et
  Cable Club n'en télécharge jamais.
- **Aucun hébergement ni partage de jeux** : une ROM ne passe jamais par le réseau ; la ROM d'une salle
  est générée par chaque joueur, sur son appareil, à partir de sa propre copie. Le serveur ne garde que
  des données de partie (sauvegardes de cartouche envoyées par le joueur, journal, règles).
- **Aucun contenu tiré d'un jeu** dans le projet : pas de sprite, musique, texte, carte ni capture
  d'écran de jeu. Ce qui s'affiche des jeux est lu à l'exécution dans la copie du joueur. La CI refuse
  ces fichiers ([tests/assets-check.mjs](tests/assets-check.mjs)).
- **Aucune prise en charge des fan games** qui reprennent une franchise tierce
  ([docs/fan-games.md](docs/fan-games.md)), et aucun code exécutable dans les modes partagés
  ([docs/modes.md](docs/modes.md)).
- **Pas un jeu à part** : Cable Club reste une surcouche autour des jeux émulés ; il ne remplace ni
  leurs menus, ni leurs combats, ni leurs écrans.

## Licence

GPLv3 — voir [LICENSE](LICENSE) et [THIRD-PARTY.txt](THIRD-PARTY.txt). La source exacte de chaque
cœur d'émulation livré est jointe à chaque release (`CableClub-<version>-sources-coeurs.zip`).
Pokémon © Nintendo, Creatures Inc., GAME FREAK inc. Cable Club n'est ni affilié à Nintendo,
Creatures, GAME FREAK ou The Pokémon Company, ni approuvé par eux.
[Conditions d'utilisation](https://play.cableclub.app/conditions) du serveur officiel.
