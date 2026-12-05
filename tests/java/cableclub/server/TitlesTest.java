package cableclub.server;

import cableclub.Http;
import cableclub.Json;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Comparator;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.stream.Stream;

/**
 * The titles: the catalogue holds together, an account earns a title once and keeps it, a room gives one only for the
 * fights and the badges seen being won in a Vanilla room that started new and that no check flagged.
 */
public final class TitlesTest {

    private static final Set<String> KINDS = Set.of("gym", "elite", "champion", "boss", "postgame", "story", "region", "feat", "count");

    private static int failed;

    public static void main(String[] args) throws IOException {
        Path dir = Files.createTempDirectory("cableclub-titres-comptes");
        try {
            catalogue();
            accounts(dir);
            rooms(dir);
            remake(dir);
            secret(dir.resolve("secret"));
            secretRoute(dir.resolve("route"));
        } finally {
            Room.checks = List.of();
            Room.titleGrant = (userId, titleId, gameId, roomId) -> true;
            Room.titleHeld = (userId, titleId) -> true;
            try (Stream<Path> files = Files.walk(dir)) {
                files.sorted(Comparator.reverseOrder()).forEach(p -> p.toFile().delete());
            }
        }
        System.out.println(failed == 0 ? "ok     titres" : "ÉCHEC  titres : " + failed + " cas");
        System.exit(failed == 0 ? 0 : 1);
    }

    private static void catalogue() {
        List<Map<String, Object>> all = Titles.catalogue();
        check(all.size() >= 83, "les titres des générations 1 à 5 sont au catalogue");
        Set<String> ids = new HashSet<>();
        Set<String> names = new HashSet<>();
        Map<Object, Integer> leagues = new java.util.HashMap<>();
        Set<Object> games = new HashSet<>();
        for (Map<String, Object> t : all) {
            String id = String.valueOf(t.get("id"));
            boolean every = id.startsWith("any.");
            check(id.matches("g[1-5]\\.[a-z]+[0-9]*[a-z]?") || id.matches("any\\.[a-z]+[0-9]*"), id + " : identifiant neutre");
            check(ids.add(id), id + " : en double");
            check(names.add(String.valueOf(t.get("name"))), id + " : nom en double");
            check(KINDS.contains(Json.str(t, "kind")), id + " : sorte inconnue");
            check(Json.str(t, "name") != null && !Json.str(t, "name").isBlank() && Json.str(t, "text") != null, id + " : sans texte");
            check(every ? t.get("games") == null && t.get("gen") == null : Json.arr(t.get("games")) != null && !Json.arr(t.get("games")).isEmpty(),
                    id + (every ? " : un titre de tous les jeux n'a ni jeux ni génération" : " : sans jeu"));
            List<Object> needs = Json.arr(t.get("needs"));
            List<Object> any = Json.arr(t.get("anyOf"));
            boolean counter = t.get("count") != null;
            check(((needs != null && !needs.isEmpty()) ? 1 : 0) + ((any != null && !any.isEmpty()) ? 1 : 0) + (counter ? 1 : 0) == 1,
                    id + " : « needs », « anyOf » ou « count », un seul");
            check(counter == "count".equals(Json.str(t, "kind")) && (!counter || (every && Json.num(t, "atLeast", 0) > 0)),
                    id + " : un compteur est un titre de tous les jeux, avec son seuil");
            check(!t.containsKey("proof"), id + " : ce qui prouve un titre n'est pas dans le dépôt public");
            if (t.get("games") != null) {
                games.addAll(Json.arr(t.get("games")));
            }
            if (Json.bool(t, "league", false)) {
                for (Object g : Json.arr(t.get("games"))) {
                    leagues.merge(g, 1, Integer::sum);
                }
            }
            if (t.get("badgeOnly") != null) {
                check(Json.arr(t.get("games")).containsAll(Json.arr(t.get("badgeOnly"))) && Json.num(t, "badge", -1) >= 0,
                        id + " : « badgeOnly », des jeux du titre et un badge");
            }
            if (t.get("v2") != null) {
                check(java.util.Collections.disjoint(Json.arr(t.get("v2")), Json.arr(t.get("games"))), id + " : un remake n'est pas un jeu du titre");
            }
        }
        for (Object g : games) {
            check(leagues.getOrDefault(g, 0) == 1, g + " : un titre de Ligue par jeu (celui de sa génération, le Maître peut changer)");
        }
        // the titles beyond the story: one of a single game, one of every game, those of the counters
        check(ids(Titles.won("platinum", Set.of("g4.agent"), 0, 0)).equals(Set.of("g4.story1"))
                && Titles.won("diamond", Set.of("g4.agent"), 0, 0).isEmpty(), "l'agent de la police internationale : Platine seulement");
        check(ids(Titles.won("black", Set.of("g5.agent"), 0, 0)).equals(Set.of("g5.story1"))
                && ids(Titles.won("white", Set.of("g5.agent"), 0, 0)).equals(Set.of("g5.story1"))
                && Titles.won("white2", Set.of("g5.agent"), 0, 0).isEmpty() && Titles.won("white", Set.of("g4.agent"), 0, 0).isEmpty()
                && Titles.won("platinum", Set.of("g5.agent"), 0, 0).isEmpty(), "sa visite après l'histoire : Noir et Blanc seulement");
        check(ids(Titles.won("red", Set.of("stock999"), 0, 0)).equals(Set.of("any.stock"))
                && ids(Titles.won("white2", Set.of("stock999"), 0, 0)).equals(Set.of("any.stock")), "un titre de tous les jeux, dans chacun");
        check(ids(Titles.won("red", Set.of("stock99"), 0, 0)).equals(Set.of("any.smallstock"))
                && ids(Titles.won("crystal", Set.of("many50"), 0, 0)).equals(Set.of("any.merchant")), "petit monopole, marchand");
        check(Titles.won("red", Set.of(), 0, 0xFF).isEmpty(), "un titre de tous les jeux sans ce qu'il demande : rien");
        check(ids(Titles.counted("talks", 2499)).isEmpty() && ids(Titles.counted("talks", 2500)).equals(Set.of("any.talks")), "conversations : le seuil");
        check(ids(Titles.counted("spent", 100_000)).equals(Set.of("any.spent1", "any.spent2"))
                && ids(Titles.counted("spent", 5_000_000)).equals(Set.of("any.spent1", "any.spent2", "any.spent3")), "argent dépensé : les paliers atteints");
        check(Titles.counted("steps", 1_000_000).isEmpty() && Titles.counted(null, 1_000_000).isEmpty(), "un compteur inconnu : rien");
        check(Titles.newBadge(0, 1) == 1 && Titles.newBadge(0x7F, 0xFF) == 0x80, "un badge gagné");
        check(Titles.newBadge(1, 1) == 0 && Titles.newBadge(1, 0) == 0, "aucun badge gagné, ou un badge perdu");
        check(Titles.newBadge(0, 3) == 0, "deux badges d'un coup : pas des combats");
        check(Titles.knownFight("g1.gym1") && Titles.knownFight("g1.elite4"), "des combats du catalogue");
        check(!Titles.knownFight("g9.inconnu") && !Titles.knownFight("champion") && !Titles.knownFight(null), "ni un combat inconnu, ni la fin de la Ligue");
        check(Titles.sameAttempt("g1.elite1") && Titles.sameAttempt("champion") && !Titles.sameAttempt("g1.gym1"), "ce qu'une équipe K.O. fait recommencer");
        check(ids(Titles.won("red", Set.of("g1.gym1"), 1, 1)).equals(Set.of("g1.gym1")), "champion : le combat et son badge");
        check(ids(Titles.won("yellow", Set.of("g1.gym1"), 1, 1)).equals(Set.of("g1.gym1")), "même titre dans un autre jeu de la génération");
        check(Titles.won("red", Set.of("g1.gym1"), 0, 1).isEmpty(), "le combat sans le badge vu : rien");
        check(Titles.won("red", Set.of(), 1, 1).isEmpty(), "le badge sans le combat vu : rien");
        check(Titles.won("emerald", Set.of("g1.gym1"), 1, 1).isEmpty(), "pas de titre de la 1re génération en Hoenn");
        check(ids(Titles.won("red", Set.of("g1.boss1"), 0, 0)).equals(Set.of("g1.boss1")), "boss");
        check(ids(Titles.won("yellow", Set.of("g1.boss1", "g1.duo"), 0, 0)).equals(Set.of("g1.boss1", "g1.boss2"))
                && Titles.won("red", Set.of("g1.duo"), 0, 0).isEmpty() && Titles.won("firered", Set.of("g1.duo"), 0, 0).isEmpty(), "Jaune : le duo de l'organisation, là seulement");
        Set<String> four = Set.of("g1.elite1", "g1.elite2", "g1.elite3", "g1.elite4");
        check(Titles.won("red", Set.of("g1.elite1", "g1.elite2", "g1.elite3"), 0, 0xFF).isEmpty(), "trois membres du Conseil 4 : rien");
        check(ids(Titles.won("red", four, 0, 0xFF)).equals(Set.of("g1.elite")), "les quatre : le Conseil 4");
        Set<String> league = new HashSet<>(four);
        league.add("champion");
        check(ids(Titles.won("red", league, 0, 0xFF)).equals(Set.of("g1.elite", "g1.champion")), "et le Maître");
        check(ids(Titles.won("red", league, 0, 0x7F)).equals(Set.of("g1.elite")), "le Maître sans les 8 badges : pas son titre");

        // generation 2: the gyms of Johto (badges in the order of their leaders), Kanto all together, the executives, Red
        check(ids(Titles.won("crystal", Set.of("g2.gym5"), 1 << 4, 1 << 4)).equals(Set.of("g2.gym5"))
                && ids(Titles.won("gold", Set.of("g2.gym6"), 1 << 5, 1 << 5)).equals(Set.of("g2.gym6")), "les 5e et 6e champions de Johto et leurs badges");
        check(Titles.won("silver", Set.of("g2.gym5"), 1 << 5, 1 << 5).isEmpty(), "un badge qui n'est pas le sien : rien");
        Set<String> kanto = new HashSet<>();
        for (int i = 1; i <= 7; i++) {
            kanto.add("g2.kanto" + i);
        }
        check(Titles.won("crystal", kanto, 0, 0x7FFF).isEmpty(), "sept arènes de Kanto : rien");
        kanto.add("g2.kanto8");
        check(ids(Titles.won("crystal", kanto, 0, 0xFFFF)).equals(Set.of("g2.kanto")), "les huit : « Here we go again »");
        check(ids(Titles.won("gold", Set.of("g2.rocket1"), 0, 0)).equals(Set.of("g2.boss1")), "le chef de l'organisation");
        check(ids(Titles.won("gold", Set.of("g2.rocket3"), 0, 0)).equals(Set.of("g2.boss2"))
                && ids(Titles.won("crystal", Set.of("g2.rocket5"), 0, 0)).equals(Set.of("g2.boss4")), "un lieutenant combattu deux fois : l'un des combats suffit");
        check(Titles.knownFight("g2.rocket6") && Titles.knownFight("g2.red"), "les combats de « anyOf » et de l'après-Ligue sont connus");
        check(ids(Titles.won("crystal", Set.of("g2.red"), 0, 0xFFFF)).equals(Set.of("g2.postgame1")), "Red");
        check(Titles.won("red", Set.of("g2.red", "g2.rocket1"), 0, 0).isEmpty(), "pas de titre de la 2e génération dans un jeu de la 1re");

        // generation 3: Hoenn (the 8th gym leader and the Champion change in Emerald), then the remakes of generation 1
        check(ids(Titles.won("ruby", Set.of("g3.gym1"), 1, 1)).equals(Set.of("g3.gym1"))
                && ids(Titles.won("emerald", Set.of("g3.gym1"), 1, 1)).equals(Set.of("g3.gym1")), "le 1er champion de Hoenn");
        check(ids(Titles.won("sapphire", Set.of("g3.gym8"), 1 << 7, 0xFF)).equals(Set.of("g3.gym8"))
                && ids(Titles.won("emerald", Set.of("g3.gym8"), 1 << 7, 0xFF)).equals(Set.of("g3.gym8b")), "le 8e champion : un autre en Émeraude");
        Set<String> hoenn = new HashSet<>(Set.of("g3.elite1", "g3.elite2", "g3.elite3", "g3.elite4", "champion"));
        check(ids(Titles.won("ruby", hoenn, 0, 0xFF)).equals(Set.of("g3.elite", "g3.champion"))
                && ids(Titles.won("emerald", hoenn, 0, 0xFF)).equals(Set.of("g3.elite", "g3.champion2")), "le Maître : un autre en Émeraude");
        check(ids(Titles.won("emerald", Set.of("g3.magma1", "g3.aqua3"), 0, 0)).equals(Set.of("g3.boss1", "g3.boss6")), "les chefs et lieutenants des deux organisations");
        check(ids(Titles.won("emerald", Set.of("g3.post1"), 0, 0xFF)).equals(Set.of("g3.postgame1"))
                && Titles.won("ruby", Set.of("g3.post1"), 0, 0xFF).isEmpty(), "l'ancien Maître après la Ligue, en Émeraude seulement");
        check(Titles.won("emerald", Set.of("g2.gym1", "g1.gym1"), 1, 1).isEmpty(), "ni Johto ni Kanto en Hoenn");
        check(ids(Titles.won("firered", Set.of("g1.gym6"), 1 << 5, 1 << 5)).equals(Set.of("g1.gym6"))
                && ids(Titles.won("leafgreen", Set.of("g1.boss1"), 0, 0)).equals(Set.of("g1.boss1")), "Rouge Feu et Vert Feuille : les titres de Kanto");
        check("v2".equals(Titles.variant(Titles.byId("g1.gym1"), "firered")) && "base".equals(Titles.variant(Titles.byId("g1.gym1"), "red"))
                && "base".equals(Titles.variant(Titles.byId("g3.gym1"), "emerald")), "en v2 dans un remake seulement");
        check(Titles.won("firered", Set.of("g3.gym1", "g2.kanto1"), 1, 1).isEmpty(), "pas de titre de Hoenn ni de Johto à Kanto");

        // generation 4: Sinnoh (the badges in the same order in Platinum, its gyms in another), then the remakes of generation 2
        check(ids(Titles.won("diamond", Set.of("g4.gym1"), 1, 1)).equals(Set.of("g4.gym1"))
                && ids(Titles.won("platinum", Set.of("g4.gym5"), 1 << 4, 0b10111)).equals(Set.of("g4.gym5")), "les champions de Sinnoh, par badge");
        Set<String> sinnoh = new HashSet<>(Set.of("g4.elite1", "g4.elite2", "g4.elite3", "g4.elite4", "champion"));
        check(ids(Titles.won("pearl", sinnoh, 0, 0xFF)).equals(Set.of("g4.elite", "g4.champion"))
                && ids(Titles.won("platinum", sinnoh, 0, 0xFF)).equals(Set.of("g4.elite", "g4.champion")), "la Ligue de Sinnoh");
        check(ids(Titles.won("platinum", Set.of("g4.galactic1", "g4.galactic4"), 0, 0)).equals(Set.of("g4.boss1", "g4.boss4")), "le chef et les commandants");
        check(Titles.won("diamond", Set.of("g3.gym1", "g2.gym1"), 1, 1).isEmpty(), "ni Hoenn ni Johto à Sinnoh");
        check(ids(Titles.won("soulsilver", Set.of("g2.gym1", "g2.red"), 1, 1)).equals(Set.of("g2.gym1", "g2.postgame1"))
                && "v2".equals(Titles.variant(Titles.byId("g2.gym1"), "heartgold")), "HeartGold et SoulSilver : les titres de Johto en v2");
        check(ids(Titles.won("heartgold", Set.of("g2.gym5"), 1 << 5, 0x3F)).equals(Set.of("g2.gym5"))
                && Titles.won("heartgold", Set.of("g2.gym5"), 1 << 4, 0x3F).isEmpty()
                && ids(Titles.won("crystal", Set.of("g2.gym5"), 1 << 4, 0x1F)).equals(Set.of("g2.gym5"))
                && ids(Titles.won("soulsilver", Set.of("g2.gym6"), 1 << 4, 0x1F)).equals(Set.of("g2.gym6")), "le badge d'un titre à sa place dans le remake");
        check(Titles.won("soulsilver", Set.of("g4.gym1"), 1, 1).isEmpty(), "pas de titre de Sinnoh à Johto");

        // generation 5: Black 2 and White 2 (the leader of the dragons there with the 7th badge)
        check(ids(Titles.won("black2", Set.of("g5.gym1b"), 1, 1)).equals(Set.of("g5.gym1b"))
                && ids(Titles.won("white2", Set.of("g5.gym8a"), 1 << 6, 0x7F)).equals(Set.of("g5.gym8a"))
                && ids(Titles.won("white2", Set.of("g5.gym8a"), 1 << 7, 0xFF)).equals(Set.of("g5.gym8c")), "les champions d'Unys, par badge");
        // their gym leaders raise no flag of the game: the badge seen being won is enough there, not in Black and White
        check(ids(Titles.won("white2", Set.of(), 1, 1)).equals(Set.of("g5.gym1b"))
                && ids(Titles.won("black2", Set.of(), 1 << 6, 0x7F)).equals(Set.of("g5.gym8a"))
                && ids(Titles.won("white2", Set.of(), 1 << 2, 0b111)).equals(Set.of("g5.gym3")), "Noir 2 et Blanc 2 : le badge vu gagné suffit");
        check(Titles.won("white2", Set.of(), 0, 1).isEmpty() && Titles.won("white2", Set.of(), 0, 0xFF).isEmpty(),
                "Noir 2 et Blanc 2 : des badges seulement relus ne donnent rien");
        check(Titles.won("white", Set.of(), 1 << 2, 0b111).isEmpty() && Titles.won("black", Set.of(), 1 << 7, 0xFF).isEmpty(),
                "Noir et Blanc : le combat reste demandé");
        Set<String> unova = new HashSet<>(Set.of("g5.elite1", "g5.elite2", "g5.elite3", "g5.elite4", "champion"));
        check(ids(Titles.won("black2", unova, 0, 0xFF)).equals(Set.of("g5.elite", "g5.champion2")), "la Ligue d'Unys, deux ans plus tard");
        check(ids(Titles.won("white2", Set.of("g5.plasma3", "g5.plasma5"), 0, 0)).equals(Set.of("g5.boss3", "g5.boss5")), "le chef, le savant et le sage");
        check("base".equals(Titles.variant(Titles.byId("g5.gym3"), "black2")), "une suite, pas un remake : pas de v2");
        // (the badge alone gives its own title there: never one of another region)
        check(ids(Titles.won("black2", Set.of("g4.gym1", "g2.gym1"), 1, 1)).equals(Set.of("g5.gym1b"))
                && Titles.won("platinum", Set.of("g5.gym1b"), 1, 1).isEmpty(), "ni Sinnoh ni Johto à Unys, ni l'inverse");

        // Black and White: the titles met again two years later, the 8th gym leader of each version, the League ended by the boss
        check(ids(Titles.won("white", Set.of("g5.gym3"), 1 << 2, 0b111)).equals(Set.of("g5.gym3"))
                && ids(Titles.won("black2", Set.of("g5.gym3"), 1 << 2, 0b111)).equals(Set.of("g5.gym3")), "un champion des deux paires de jeux, même titre");
        check(ids(Titles.won("black", Set.of("g5.gym8a"), 1 << 7, 0xFF)).equals(Set.of("g5.gym8a"))
                && Titles.won("black", Set.of("g5.gym8a"), 1 << 6, 0x7F).isEmpty(), "le champion des dragons : 8e badge en Noir, 7e deux ans plus tard");
        check(ids(Titles.won("white", Set.of("g5.gym8b"), 1 << 7, 0xFF)).equals(Set.of("g5.gym8b"))
                && Titles.won("black", Set.of("g5.gym8b"), 1 << 7, 0xFF).isEmpty()
                && Titles.won("white", Set.of("g5.gym8a"), 1 << 7, 0xFF).isEmpty(), "le 8e champion de chaque version");
        Set<String> castle = new HashSet<>(Set.of("g5.elite1", "g5.elite2", "g5.elite3", "g5.elite4", "g5.plasma2"));
        check(ids(Titles.won("black", castle, 0, 0xFF)).equals(Set.of("g5.elite", "g5.champion", "g5.boss2")), "la Ligue de Noir et Blanc : le Conseil 4, puis le chef");
        check(Titles.sameAttempt("g5.plasma2") && !Titles.sameAttempt("g5.plasma1"), "une défaite contre le chef fait recommencer le Conseil 4");
        check(ids(Titles.won("black2", Set.of("g5.post2"), 0, 0xFF)).equals(Set.of("g5.postgame2"))
                && Titles.won("black", Set.of("g5.post2"), 0, 0xFF).isEmpty(), "l'ancienne Maître d'une autre région, après la Ligue de Noir 2 et Blanc 2");
        check(ids(Titles.won("white", Set.of("g5.post1"), 0, 0xFF)).equals(Set.of("g5.postgame1"))
                && Titles.won("white2", Set.of("g5.post1"), 0, 0xFF).isEmpty(), "le Maître de Noir et Blanc, après l'histoire");
        check(ids(Titles.won("white", unova, 0, 0xFF)).equals(Set.of("g5.elite"))
                && ids(Titles.won("black2", Set.of("g5.gym1", "g5.plasma1"), 1, 1)).equals(Set.of("g5.gym1b")), "chaque paire de jeux ses propres titres");
        check(ids(Titles.won("heartgold", Set.of("g2.gym6"), 1 << 4, 0x1F)).equals(Set.of("g2.gym6"))
                && ids(Titles.won("gold", Set.of("g2.gym6"), 1 << 5, 0x3F)).equals(Set.of("g2.gym6")), "« badgeIn » pour un remake aussi");
    }

    /** The secret access: a League title of an original game for each of the 5 generations, the title itself. */
    private static void secret(Path dir) throws IOException {
        Files.createDirectories(dir);
        Titles titles = new Titles(dir);
        check(Titles.originalLeague(Titles.byId("g3.champion2")) && Titles.originalLeague(Titles.byId("g5.champion"))
                && !Titles.originalLeague(Titles.byId("g5.champion2")) && !Titles.originalLeague(Titles.byId("g1.elite")), "les titres de Ligue des jeux d'origine");
        titles.grant("u", "g1.champion", "yellow", "s1");
        titles.grant("u", "g2.champion", "crystal", "s2");
        titles.grant("u", "g3.champion2", "emerald", "s3");
        titles.grant("u", "g4.champion", "platinum", "s4");
        titles.grant("u", "g5.champion2", "white2", "s5");
        check(!titles.unlocked("u") && titles.secret("u") == null, "quatre générations et la Ligue d'une suite : rien");
        titles.grant("v", "g1.champion", "red", "s1");
        titles.grant("v", "g2.champion", "heartgold", "s2");
        titles.grant("v", "g3.champion", "ruby", "s3");
        titles.grant("v", "g4.champion", "diamond", "s4");
        titles.grant("v", "g5.champion", "black", "s5");
        check(!titles.unlocked("v"), "une v2 ne compte pas");
        titles.grant("u", "g5.champion", "black", "s6");
        check(titles.unlocked("u") && new Titles(dir).unlocked("u"), "les 5 générations : l'accès est ouvert");
        check(titles.secret("u") == null, "sans texte sur le serveur : rien à montrer");
        Files.writeString(dir.resolve("secret.txt"), "  \n");
        check(titles.secret("u") == null, "un texte vide : rien non plus");
        Files.writeString(dir.resolve("secret.txt"), "Une énigme.\n");
        check("Une énigme.".equals(titles.secret("u")) && titles.secret("v") == null, "le texte, au seul compte qui a ouvert l'accès");
        check(titles.revoke("u", "g4.champion", "base", "modo") && !titles.unlocked("u") && titles.secret("u") == null,
                "un titre de Ligue retiré : l'accès se referme");
        titles.grant("u", "g4.champion", "pearl", "s7");
        check(titles.unlocked("u"), "puis regagné : rouvert");
        titles.forget("u");
        check(!titles.unlocked("u") && titles.secret("u") == null, "les titres partis, l'accès se referme");
    }

    /** The route of the secret access, on a real server: the answer of a path that does not exist, unless opened. */
    private static void secretRoute(Path dir) throws IOException {
        CableClubServer server = new CableClubServer(dir, "test");
        try {
            server.start("127.0.0.1", 0, null, null);
            String base = "http://127.0.0.1:" + server.port();
            java.net.http.HttpClient http = java.net.http.HttpClient.newHttpClient();
            String open = token(http, base, "ouvert");
            String closed = token(http, base, "ferme");
            for (String[] t : new String[][]{{"g1.champion", "red"}, {"g2.champion", "gold"}, {"g3.champion", "sapphire"},
                    {"g4.champion", "pearl"}, {"g5.champion", "white"}}) {
                server.titles.grant(userId(http, base, open), t[0], t[1], "salle");
            }
            Files.writeString(dir.resolve("secret.txt"), "Le message.");
            String[] mine = get(http, base + "/api/me/secret", open);
            String[] other = get(http, base + "/api/me/secret", closed);
            String[] none = get(http, base + "/api/me/rien", closed);
            check("200".equals(mine[0]) && "Le message.".equals(Json.str(Json.parseObject(mine[1]), "text")), "la route : le texte au compte qui a ouvert l'accès");
            check("404".equals(other[0]) && other[1].equals(none[1].replace("/api/me/rien", "/api/me/secret")),
                    "les autres comptes : la même réponse qu'une adresse qui n'existe pas");
            // the moderators: the titles of a player, then one taken back (the secret access closes)
            String modo = token(http, base, "modo");
            Files.writeString(dir.resolve("admins.txt"), "modo\n");
            String openId = userId(http, base, open);
            String[] list = get(http, base + "/api/admin/users/" + openId + "/titles", modo);
            String[] refused = post(http, base + "/api/admin/titles/revoke", closed, Json.map("userId", openId, "titleId", "g4.champion"));
            String[] taken = post(http, base + "/api/admin/titles/revoke", modo, Json.map("userId", openId, "titleId", "g4.champion"));
            String[] again = post(http, base + "/api/admin/titles/revoke", modo, Json.map("userId", openId, "titleId", "g4.champion"));
            check("200".equals(list[0]) && Json.arr(Json.parseObject(list[1]).get("titles")).size() == 5, "les modérateurs voient les titres d'un joueur");
            check("403".equals(refused[0]) && "200".equals(taken[0]) && "404".equals(again[0]), "seul un modérateur retire un titre, une fois");
            check("404".equals(get(http, base + "/api/me/secret", open)[0]), "le titre de Ligue retiré : l'accès secret se referme");
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            check(false, "requête interrompue");
        } catch (Exception e) {
            check(false, "serveur de test : " + e);
        } finally {
            server.stop();
        }
    }

    private static String token(java.net.http.HttpClient http, String base, String name) throws IOException, InterruptedException {
        String body = Json.stringify(Json.map("username", name, "password", "mot-de-passe-de-test", "name", name, "terms", true));
        var res = http.send(java.net.http.HttpRequest.newBuilder(java.net.URI.create(base + "/api/auth/register"))
                .header("Content-Type", "application/json").POST(java.net.http.HttpRequest.BodyPublishers.ofString(body)).build(),
                java.net.http.HttpResponse.BodyHandlers.ofString());
        return Json.str(Json.parseObject(res.body()), "token");
    }

    private static String userId(java.net.http.HttpClient http, String base, String token) throws IOException, InterruptedException {
        return Json.str(Json.parseObject(get(http, base + "/api/me", token)[1]), "id");
    }

    private static String[] post(java.net.http.HttpClient http, String url, String token, Map<String, Object> body)
            throws IOException, InterruptedException {
        var res = http.send(java.net.http.HttpRequest.newBuilder(java.net.URI.create(url)).header("Authorization", "Bearer " + token)
                .header("Content-Type", "application/json").POST(java.net.http.HttpRequest.BodyPublishers.ofString(Json.stringify(body))).build(),
                java.net.http.HttpResponse.BodyHandlers.ofString());
        return new String[]{String.valueOf(res.statusCode()), res.body()};
    }

    private static String[] get(java.net.http.HttpClient http, String url, String token) throws IOException, InterruptedException {
        var res = http.send(java.net.http.HttpRequest.newBuilder(java.net.URI.create(url)).header("Authorization", "Bearer " + token).GET().build(),
                java.net.http.HttpResponse.BodyHandlers.ofString());
        return new String[]{String.valueOf(res.statusCode()), res.body()};
    }

    private static Set<String> ids(List<Map<String, Object>> titles) {
        Set<String> out = new HashSet<>();
        for (Map<String, Object> t : titles) {
            out.add(Json.str(t, "id"));
        }
        return out;
    }

    private static void accounts(Path dir) {
        Titles titles = new Titles(dir);
        check(titles.grant("u1", "g1.gym1", "red", "salle"), "premier gain");
        check(!titles.grant("u1", "g1.gym1", "blue", "autre"), "un titre ne s'obtient qu'une fois");
        check(titles.grant("u2", "g1.gym1", "red", "salle"), "un autre compte a le sien");
        List<Object> mine = titles.of("u1");
        check(mine.size() == 1, "un seul exemplaire");
        Map<String, Object> shown = Json.obj(mine.get(0));
        check(Titles.byId("g1.gym1").get("name").equals(shown.get("name")) && "red".equals(Json.str(shown, "game")) && !shown.containsKey("room"),
                "ce qui est montré : les mots du titre, pas la salle");
        check(new Titles(dir).owns("u1", "g1.gym1"), "relu au redémarrage");

        titles.checkFeatured("u1", "g1.gym1");
        titles.checkFeatured("u1", null);
        titles.checkFeatured("u1", "");
        try {
            titles.checkFeatured("u1", "g1.gym2");
            check(false, "un titre non obtenu ne se met pas en avant");
        } catch (Http.Fail e) {
            check(e.getMessage() != null, "refus expliqué");
        }

        // a v2: once each, kept before the title itself, shown with it
        check(titles.grant("u3", "g1.gym2", "firered", "salle"), "la v2 gagnée avant le titre : gardée");
        check(!titles.grant("u3", "g1.gym2", "leafgreen", "autre"), "la v2 ne s'obtient qu'une fois");
        check(titles.of("u3").isEmpty() && !titles.owns("u3", "g1.gym2") && titles.owns("u3", "g1.gym2", "v2"), "pas encore montrée");
        try {
            titles.checkFeatured("u3", "g1.gym2");
            check(false, "une v2 sans son titre ne se met pas en avant");
        } catch (Http.Fail e) {
            check(true, "refus");
        }
        check(titles.grant("u3", "g1.gym2", "red", "plus-tard"), "puis le titre lui-même");
        List<Object> both = new Titles(dir).of("u3");
        check(both.size() == 2 && both.stream().anyMatch(o -> "v2".equals(Json.obj(o).get("variant")))
                && both.stream().anyMatch(o -> "base".equals(Json.obj(o).get("variant"))), "les deux montrés, la v2 avec sa mention");
        check(!titles.grant("u3", "g1.gym2", "blue", "encore"), "le titre une seule fois");

        // a moderator takes a title back: the title itself, or its v2 only
        check(!titles.revoke("u3", "g1.gym1", "base", "modo"), "un titre que le compte n'a pas : rien à retirer");
        check(titles.revoke("u3", "g1.gym2", "v2", "modo") && titles.owns("u3", "g1.gym2") && !titles.owns("u3", "g1.gym2", "v2"),
                "la v2 seule retirée, le titre reste");
        check(titles.revoke("u3", "g1.gym2", null, "modo") && !new Titles(dir).owns("u3", "g1.gym2"), "le titre retiré, relu au redémarrage");
        check(titles.grant("u3", "g1.gym2", "red", "rejoue"), "regagné dans une nouvelle partie");
        check(titles.forModeration("u2").size() == 1 && "salle".equals(Json.str(Json.obj(titles.forModeration("u2").get(0)), "room")),
                "les modérateurs voient la salle de chaque titre");
        titles.forget("u1");
        check(titles.of("u1").isEmpty() && !new Titles(dir).owns("u1", "g1.gym1"), "compte supprimé : titres effacés");
        check(titles.owns("u2", "g1.gym1"), "les autres comptes gardent les leurs");
    }

    private static Map<String, Object> badges(long count, long mask) {
        return Json.map("type", "badges", "count", count, "mask", mask);
    }

    private static Map<String, Object> fight(String id) {
        return Json.map("type", "milestone", "id", id, "map", 54L);
    }

    private static Map<String, Object> team(long... levels) {
        List<Object> mons = new java.util.ArrayList<>();
        for (long level : levels) {
            mons.add(Json.map("uid", "m" + mons.size(), "species", 4L, "level", level));
        }
        return Json.map("type", "team", "mons", mons);
    }

    private static Room room(boolean titled) {
        Room r = new Room();
        r.id = "salle-titres";
        r.name = "Test";
        r.mode = titled ? "vanilla" : "nuzlocke";
        r.game = new RoomGame(Json.map("gameId", "red", "name", "Pokémon Rouge", "gen", 1L));
        r.rules = r.spec().defaults();
        r.state = "running";
        Room.Member m = new Room.Member();
        m.userId = "joueur";
        m.name = "Alice";
        r.members.add(m);
        return r;
    }

    private static Room.Out send(Room r, Map<String, Object> ev) {
        Room.Out out = new Room.Out();
        r.event(r.members.get(0), ev, out);
        return out;
    }

    /** A new game: its first team and its first reading, without any badge. */
    private static Room started(boolean titled) {
        Room r = room(titled);
        send(r, team(5));
        send(r, badges(0, 0));
        return r;
    }

    private static boolean titleLogged(Room.Out out) {
        return out.logs.stream().anyMatch(l -> "title".equals(l.get("type")));
    }

    /** A remake: its fights give the titles of generation 1 as their v2, which wait for the titles themselves. */
    private static void remake(Path dir) throws IOException {
        Titles titles = new Titles(Files.createDirectories(dir.resolve("remake")));
        Room.titleGrant = titles::grant;
        Room.titleHeld = titles::owns;
        Room r = room(true);
        r.game = new RoomGame(Json.map("gameId", "firered", "name", "Pokémon Rouge Feu", "gen", 3L));
        send(r, team(5));
        send(r, badges(0, 0));
        Room.Out out = send(r, fight("g1.boss1"));
        check(titleLogged(out) && titles.owns("joueur", "g1.boss1", "v2") && !titles.owns("joueur", "g1.boss1"), "Rouge Feu : la v2 du titre");
        check(out.notices.get("joueur").stream().anyMatch(n -> String.valueOf(n.get("text")).contains("jeu d'origine")), "qui attend le titre du jeu d'origine : le joueur le sait");
        titles.grant("joueur", "g1.gym1", "red", "avant");
        send(r, badges(1, 1));
        Room.Out next = send(r, fight("g1.gym1"));
        check(titleLogged(next) && titles.owns("joueur", "g1.gym1", "v2"), "le titre déjà gagné dans le jeu d'origine : sa v2");
        check(next.notices.values().stream().flatMap(List::stream).noneMatch(n -> String.valueOf(n.get("text")).contains("jeu d'origine")), "sans message d'attente");
    }

    private static void rooms(Path dir) throws IOException {
        Path sub = Files.createDirectories(dir.resolve("salles"));
        Titles titles = new Titles(sub);
        Room.titleGrant = titles::grant;

        Room plain = started(false);
        send(plain, fight("g1.gym1"));
        send(plain, badges(1, 1));
        check(titles.of("joueur").isEmpty() && plain.members.get(0).fights.isEmpty(), "une salle ordinaire ne donne aucun titre");
        check(!Json.stringify(plain.toStore()).contains("fights") && !Json.stringify(plain.toStore()).contains("liveBadges"), "et n'en garde rien");

        Room old = room(true);
        send(old, team(5));
        send(old, badges(1, 1));
        send(old, fight("g1.gym2"));
        send(old, badges(2, 3));
        check(old.members.get(0).notNewGame && titles.of("joueur").isEmpty(), "un jeu déjà avancé ne donne aucun titre");
        check(Room.fromStore(Json.parseObject(Json.stringify(old.toStore()))).members.get(0).notNewGame, "et s'en souvient");
        check(!Json.stringify(room(true).toStore()).contains("notNewGame"), "rien de plus dans une salle sans ce cas");

        // the first team: one Pokémon of a low level, whatever comes before or after
        check(TitleRun.newGameTeam(Json.arr(team(5).get("mons"))) && TitleRun.newGameTeam(Json.arr(team(TitleRun.MAX_START_LEVEL).get("mons"))), "un Pokémon de bas niveau");
        check(!TitleRun.newGameTeam(Json.arr(team(TitleRun.MAX_START_LEVEL + 1).get("mons"))), "un Pokémon déjà avancé");
        check(!TitleRun.newGameTeam(Json.arr(team(5, 5).get("mons"))), "plusieurs Pokémon d'emblée");
        Room strong = room(true);
        send(strong, badges(0, 0));
        send(strong, team(50));
        send(strong, fight("g1.gym1"));
        send(strong, badges(1, 1));
        check(strong.members.get(0).notNewGame && titles.of("joueur").isEmpty(), "aucun badge mais une équipe avancée : aucun titre");
        Room plainTeam = room(false);
        send(plainTeam, team(50));
        check(!plainTeam.members.get(0).notNewGame && !Json.stringify(plainTeam.toStore()).contains("teamSeen"), "une salle ordinaire n'en garde rien");
        Room noTeam = room(true);
        send(noTeam, badges(0, 0));
        send(noTeam, fight("g1.gym1"));
        send(noTeam, badges(1, 1));
        check(titles.of("joueur").isEmpty(), "un combat sans équipe vue : aucun titre");
        Room grown = started(true);
        send(grown, team(20, 15));
        check(!grown.members.get(0).notNewGame, "l'équipe grandit ensuite : la partie reste nouvelle");

        // a gym: its fight and its badge, in any order
        Room gym = started(true);
        check(!titleLogged(send(gym, badges(1, 1))) && titles.of("joueur").isEmpty(), "le badge seul ne donne rien");
        check(titleLogged(send(gym, fight("g1.gym1"))) && titles.owns("joueur", "g1.gym1"), "son combat donne le titre");
        check(!titleLogged(send(gym, badges(1, 1))), "pas deux fois");
        check(!titleLogged(send(gym, fight("g1.gym2"))) && !titles.owns("joueur", "g1.gym2"), "le combat seul ne donne rien");
        check(titleLogged(send(gym, badges(2, 3))) && titles.owns("joueur", "g1.gym2"), "son badge donne le titre");
        check(Room.fromStore(Json.parseObject(Json.stringify(gym.toStore()))).members.get(0).titles.size() == 2, "relu avec la salle");
        Room jump = started(true);
        send(jump, fight("g1.gym3"));
        send(jump, badges(2, 0b101));
        check(!titles.owns("joueur", "g1.gym3"), "deux badges d'un coup : pas de titre");
        send(started(true), fight("inconnu"));

        // a run a check flags gives no title, from the event that flagged it on
        Room.checks = List.of((run, ev) -> "g1.boss1".equals(Json.str(ev, "id")) ? List.of(new RunCheck.Flag("test", "test")) : List.of());
        Room flagged = started(true);
        check(!titleLogged(send(flagged, fight("g1.boss1"))) && !titles.owns("joueur", "g1.boss1"), "partie signalée par ce même événement : pas de titre");
        send(flagged, fight("g1.gym4"));
        send(flagged, badges(1, 8));
        check(!titles.owns("joueur", "g1.gym4"), "partie signalée : plus aucun titre ensuite");
        Room.checks = List.of();

        // the account already has it: no line in the journal
        Room again = started(true);
        send(again, fight("g1.gym1"));
        check(!titleLogged(send(again, badges(1, 1))) && titles.of("joueur").size() == 2, "titre déjà obtenu dans une autre salle : rien de plus");

        // the Elite Four and the Champion: one attempt
        Room league = started(true);
        send(league, badges(8, 0xFF));
        send(league, fight("g1.elite1"));
        send(league, fight("g1.elite2"));
        send(league, fight("g1.elite3"));
        send(league, Json.map("type", "whiteout"));
        check(!titleLogged(send(league, fight("g1.elite4"))), "une équipe K.O. entre deux : le Conseil 4 recommence");
        send(league, fight("g1.elite1"));
        send(league, fight("g1.elite2"));
        check(titleLogged(send(league, fight("g1.elite3"))) && titles.owns("joueur", "g1.elite"), "les quatre d'une traite : le Conseil 4");
        check(!titles.owns("joueur", "g1.champion"), "pas encore le Maître");
        send(league, Json.map("type", "champion"));
        check(titles.owns("joueur", "g1.champion"), "le Maître");
        Room lost = started(true);
        send(lost, badges(8, 0xFF));
        send(lost, fight("g1.elite1"));
        send(lost, Json.map("type", "milestone", "id", "champion"));
        check(!lost.members.get(0).fights.contains("champion"), "la fin de la Ligue ne se déclare pas comme un combat");
    }

    private static void check(boolean ok, String what) {
        if (!ok) {
            failed++;
            System.out.println("  " + what);
        }
    }
}
