package slt.server;

import slt.Http;
import slt.Json;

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
 * The titles: the catalogue holds together, an account earns a title once and keeps it, a room gives one only for a
 * badge seen being won in a partie à titres that started without any and that no check flagged.
 */
public final class TitlesTest {

    private static final Set<String> KINDS = Set.of("gym", "elite", "champion", "boss", "postgame", "region");

    private static int failed;

    public static void main(String[] args) throws IOException {
        Path dir = Files.createTempDirectory("cableclub-titres-comptes");
        try {
            catalogue();
            accounts(dir);
            rooms(dir);
        } finally {
            Room.checks = List.of();
            Room.titleGrant = (userId, titleId, gameId, roomId) -> true;
            try (Stream<Path> files = Files.walk(dir)) {
                files.sorted(Comparator.reverseOrder()).forEach(p -> p.toFile().delete());
            }
        }
        System.out.println(failed == 0 ? "ok     titres" : "ÉCHEC  titres : " + failed + " cas");
        System.exit(failed == 0 ? 0 : 1);
    }

    private static void catalogue() {
        List<Map<String, Object>> all = Titles.catalogue();
        check(all.size() >= 8, "les titres de Rouge sont au catalogue");
        Set<String> ids = new HashSet<>();
        Set<String> names = new HashSet<>();
        for (Map<String, Object> t : all) {
            String id = String.valueOf(t.get("id"));
            check(id.matches("g[1-5]\\.[a-z]+[0-9]*"), id + " : identifiant neutre");
            check(ids.add(id), id + " : en double");
            check(names.add(String.valueOf(t.get("name"))), id + " : nom en double");
            check(KINDS.contains(Json.str(t, "kind")), id + " : sorte inconnue");
            check(Json.str(t, "name") != null && !Json.str(t, "name").isBlank() && Json.str(t, "text") != null, id + " : sans texte");
            check(Json.arr(t.get("games")) != null && !Json.arr(t.get("games")).isEmpty(), id + " : sans jeu");
            check(!t.containsKey("proof"), id + " : ce qui prouve un titre n'est pas dans le dépôt public");
        }
        Map<String, Object> first = Titles.forNewBadge("red", 0, 1);
        check(first != null && "g1.gym1".equals(first.get("id")), "premier badge de Rouge");
        Map<String, Object> last = Titles.forNewBadge("yellow", 0x7F, 0xFF);
        check(last != null && "g1.gym8".equals(last.get("id")), "même titre dans un autre jeu de la génération");
        check(Titles.forNewBadge("red", 1, 1) == null, "aucun nouveau badge");
        check(Titles.forNewBadge("red", 1, 0) == null, "un badge perdu");
        check(Titles.forNewBadge("red", 0, 3) == null, "deux badges d'un coup");
        check(Titles.forNewBadge("emerald", 0, 1) == null, "un jeu sans titres pour l'instant");
        check(Titles.forNewBadge("red", 0xFF, 0x1FF) == null, "un bit sans badge");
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

        titles.forget("u1");
        check(titles.of("u1").isEmpty() && !new Titles(dir).owns("u1", "g1.gym1"), "compte supprimé : titres effacés");
        check(titles.owns("u2", "g1.gym1"), "les autres comptes gardent les leurs");
    }

    private static Map<String, Object> badges(long count, long mask) {
        return Json.map("type", "badges", "count", count, "mask", mask);
    }

    private static Room room(boolean titled) {
        Room r = new Room();
        r.id = "salle-titres";
        r.name = "Test";
        r.mode = "nuzlocke";
        r.game = Json.map("gameId", "red", "name", "Pokémon Rouge", "gen", 1L);
        r.rules = r.spec().defaults();
        r.state = "running";
        r.titled = titled;
        Room.Member m = new Room.Member();
        m.userId = "joueur";
        m.name = "Alice";
        r.members.add(m);
        return r;
    }

    private static Map<String, Object> team(long... levels) {
        List<Object> mons = new java.util.ArrayList<>();
        for (long level : levels) {
            mons.add(Json.map("uid", "m" + mons.size(), "species", 4L, "level", level));
        }
        return Json.map("type", "team", "mons", mons);
    }

    /** A new game: its first team, then the readings of its badges. */
    private static void play(Room r, long... masks) {
        r.event(r.members.get(0), team(5), new Room.Out());
        for (long mask : masks) {
            r.event(r.members.get(0), badges(Long.bitCount(mask), mask), new Room.Out());
        }
    }

    private static void rooms(Path dir) throws IOException {
        Path sub = Files.createDirectories(dir.resolve("salles"));
        Titles titles = new Titles(sub);
        Room.titleGrant = titles::grant;

        Room plain = room(false);
        play(plain, 0, 1);
        check(titles.of("joueur").isEmpty(), "une salle ordinaire ne donne aucun titre");

        Room old = room(true);
        play(old, 1, 3);
        check(old.members.get(0).notNewGame && titles.of("joueur").isEmpty(), "un jeu déjà avancé ne donne aucun titre");
        check(Room.fromStore(Json.parseObject(Json.stringify(old.toStore()))).members.get(0).notNewGame, "et s'en souvient");
        check(!Json.stringify(room(true).toStore()).contains("notNewGame"), "rien de plus dans une salle sans ce cas");

        // the first team: one Pokémon of a low level, whatever comes before or after
        check(TitleRun.newGameTeam(Json.arr(team(5).get("mons"))) && TitleRun.newGameTeam(Json.arr(team(TitleRun.MAX_START_LEVEL).get("mons"))), "un Pokémon de bas niveau");
        check(!TitleRun.newGameTeam(Json.arr(team(TitleRun.MAX_START_LEVEL + 1).get("mons"))), "un Pokémon déjà avancé");
        check(!TitleRun.newGameTeam(Json.arr(team(5, 5).get("mons"))), "plusieurs Pokémon d'emblée");
        Room strong = room(true);
        strong.event(strong.members.get(0), badges(0, 0), new Room.Out());
        strong.event(strong.members.get(0), team(50), new Room.Out());
        strong.event(strong.members.get(0), badges(1, 1), new Room.Out());
        check(strong.members.get(0).notNewGame && titles.of("joueur").isEmpty(), "aucun badge mais une équipe avancée : aucun titre");
        Room plainTeam = room(false);
        plainTeam.event(plainTeam.members.get(0), team(50), new Room.Out());
        check(!plainTeam.members.get(0).notNewGame && !Json.stringify(plainTeam.toStore()).contains("teamSeen"), "une salle ordinaire n'en garde rien");
        Room noTeam = room(true);
        noTeam.event(noTeam.members.get(0), badges(0, 0), new Room.Out());
        noTeam.event(noTeam.members.get(0), badges(1, 1), new Room.Out());
        check(titles.of("joueur").isEmpty(), "un badge sans équipe vue : aucun titre");
        Room grown = room(true);
        play(grown, 0);
        grown.event(grown.members.get(0), team(20, 15), new Room.Out());
        check(!grown.members.get(0).notNewGame, "l'équipe grandit ensuite : la partie reste nouvelle");
        check(Room.fromStore(Json.parseObject(Json.stringify(grown.toStore()))).members.get(0).teamSeen, "relu avec la salle");

        // a run a check flags gives no title, from the event that flagged it on
        Room.checks = List.of((run, ev) -> Json.num(ev, "mask", 0) == 3 ? List.of(new RunCheck.Flag("test", "test")) : List.of());
        Room flagged = room(true);
        play(flagged, 0, 1);
        check(titles.owns("joueur", "g1.gym1"), "partie à titres : le badge donne son titre");
        Room.Out out = new Room.Out();
        flagged.event(flagged.members.get(0), badges(2, 3), out);
        check(!titles.owns("joueur", "g1.gym2") && out.logs.stream().noneMatch(l -> "title".equals(l.get("type"))),
                "partie signalée par ce même événement : pas de titre");
        flagged.event(flagged.members.get(0), badges(3, 7), new Room.Out());
        check(!titles.owns("joueur", "g1.gym3"), "partie signalée : plus aucun titre ensuite");
        Room.checks = List.of();

        // the account already has it: no line in the journal
        Room again = room(true);
        play(again, 0);
        out = new Room.Out();
        again.event(again.members.get(0), badges(1, 1), out);
        check(out.logs.stream().noneMatch(l -> "title".equals(l.get("type"))) && titles.of("joueur").size() == 1,
                "titre déjà obtenu dans une autre salle : rien de plus");
    }

    private static void check(boolean ok, String what) {
        if (!ok) {
            failed++;
            System.out.println("  " + what);
        }
    }
}
