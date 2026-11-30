# Parties vérifiées (point 3e)

Les classements ne comptent que des **parties vérifiées**. Ce document décrit la mécanique, publique ;
les règles de détection du serveur officiel ne sont **pas** dans ce dépôt (elles le resteraient lisibles
par ceux qu'elles visent).

## Ce qui fait qu'une partie est vérifiée

Une partie terminée (bilan de fin de la salle) entre dans un classement si :
- aucun **contrôle** du serveur ne l'a signalée, ou un modérateur l'a examinée et déclarée « vérifiée » ;
- aucun modérateur ne l'a **retirée des classements** (après un signalement de joueur, ou de lui-même).

Une partie signalée par un contrôle et pas encore examinée apparaît au joueur « en cours de
vérification », sans dire pourquoi. Les statistiques personnelles (onglet Historique) comptent toutes ses
parties.

## Les contrôles

`src/cableclub/server/RunCheck.java` : un contrôle reçoit, dans l'ordre, chaque événement que le jeu d'un joueur
envoie (`docs/events.md`), avec la salle, le mode, le jeu, les règles et une mémoire propre à cette
partie (gardée avec la salle). Il peut **lever un signalement** (un code et un texte pour les
modérateurs) ; il ne change jamais ni la partie ni la salle. Un contrôle qui échoue (exception) est
ignoré pour cet événement : la salle continue.

Les contrôles sont chargés au démarrage par `ServiceLoader` depuis le classpath du serveur
(`META-INF/services/cableclub.server.RunCheck` dans un jar). **Le serveur publié avec Cable Club n'en a
aucun** : sur un serveur auto-hébergé, toute partie terminée est vérifiée. Le serveur officiel ajoute le
sien à son classpath ; ce module n'est pas distribué (s'il l'était, la GPL s'appliquerait à lui).

## Mode Vanilla et titres

Le mode **Vanilla** est le jeu sans aucune modification, à plusieurs et sans règle (à ne pas confondre avec
une partie vérifiée : ses conditions sont publiques, puisque le joueur doit les connaître).
`src/cableclub/server/TitleRun.java` refuse la salle à sa création, une randomisation demandée ensuite, puis le
joueur qui se dit prêt et le lancement si l'une d'elles manque :

- le jeu original : sans randomisation, avec le taux de chromatiques du jeu ;
- une ROM identique à la copie du joueur (`crc` égal à `sourceCrc`) ;
- une copie reconnue : `web/js/data/known-roms.json`, des empreintes par jeu et par langue, rien d'autre ;
- un client assez récent (`TitleRun.MIN_CLIENT`).

Les empreintes et la version sont annoncées par le client : cela écarte une ROM modifiée ou un ancien
client, pas un client modifié.

Une salle Vanilla donne des **titres** (`web/js/data/titles.json`, `src/cableclub/server/Titles.java`, un
exemplaire par compte, dans `titres.json`) : les combats majeurs vus en cours de partie (événement
`milestone`), avec le badge du champion, un à la fois ; les quatre membres du Conseil 4 sans que toute
l'équipe tombe entre eux ; le Maître avec tous ses badges. Elle n'en donne qu'à une nouvelle partie : aucun badge à la première lecture,
et une première équipe d'un seul Pokémon de bas niveau (`TitleRun.MAX_START_LEVEL`). Elle n'en donne aucun non
plus si un contrôle a signalé la partie, ni dès que les sauvegardes d'état sont permises une fois l'aventure
lancée (une sauvegarde d'état peut défaire un combat) ; pas d'échanges entre joueurs tant qu'elle en donne. Ce qui prouve un titre au-delà de cela relève des contrôles
ci-dessus : pas dans ce dépôt.

## Signalements et modération

- Un joueur signale les résultats d'un autre depuis un classement (drapeau sur sa ligne) :
  `POST /api/report` avec `leaderboard` (le mode) et `userId`.
- Les modérateurs voient dans Mon profil › Modération les signalements, et sous « Parties à vérifier »
  les parties signalées par les contrôles (`GET /api/admin/runs`, ou `?userId=…&mode=…` pour les parties
  d'un joueur), avec ce que les contrôles ont relevé.
- Décision : « Vérifiée » ou « Retirer des classements » (`POST /api/admin/runs/review`), gardée dans
  `parties-verifiees.json` ; un compte supprimé emporte les décisions qui le concernent.
- Titres : depuis la fiche d'un joueur (« Titres (modération) »), tous ses titres, v2 pas encore montrée comprise
  (`GET /api/admin/users/{id}/titles`), et le retrait d'un titre ou de sa seule v2
  (`POST /api/admin/titles/revoke` avec `userId`, `titleId`, `variant`), noté dans le journal du serveur.
