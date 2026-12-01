package cableclub.server;

import cableclub.Http;
import cableclub.Json;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.stream.Stream;

/**
 * The mode Vanilla: the original game on a recognized copy, checked when the room is created, changed and launched;
 * save states allowed during the run end its titles. The other modes store and show nothing more (the golden
 * references stay).
 */
public final class TitleRunTest {

    private static final String RED_FR = "337FCE11";

    private static int failed;

    public static void main(String[] args) throws IOException {
        Path dir = Files.createTempDirectory("cableclub-vanilla-test");
        try {
            run(dir);
        } finally {
            try (Stream<Path> files = Files.walk(dir)) {
                files.sorted(Comparator.reverseOrder()).forEach(p -> p.toFile().delete());
            }
        }
        System.out.println(failed == 0 ? "ok     mode Vanilla" : "ÉCHEC  mode Vanilla : " + failed + " cas");
        System.exit(failed == 0 ? 0 : 1);
    }

    private static Map<String, Object> body(String mode, String crc, boolean randomized, Map<String, Object> rules) {
        return Json.map("name", "Test", "mode", mode, "maxPlayers", 1L,
                "game", Json.map("gameId", "red", "name", "Rouge", "gen", 1L, "platform", "gb", "lang", "fr", "crc", crc),
                "rules", rules, "rando", Json.map("enabled", randomized, "shinyNum", 8L));
    }

    private static Map<String, Object> rom(String crc, String sourceCrc, String client) {
        return Json.map("status", "ready", "crc", crc, "sourceCrc", sourceCrc, "lang", "fr", "gameId", "red", "client", client);
    }

    private static void run(Path dir) throws IOException {
        Accounts accounts = new Accounts(dir);
        Accounts.User alice = accounts.register("test_vanilla_a", "mot-de-passe-de-test", "Alice", true);
        Rooms rooms = new Rooms(dir, accounts, new Hub());

        // the randomization a Vanilla room may be given
        check(TitleRun.randoRefusal(Json.map("enabled", false)) == null, "jeu original : accepté");
        check(TitleRun.randoRefusal(Json.map("enabled", true)) != null, "randomisation : refusée");
        check(TitleRun.randoRefusal(Map.of()) != null, "randomisation non précisée (active par défaut) : refusée");
        check(TitleRun.randoRefusal(Json.map("enabled", false, "shinyNum", 8L)) != null, "taux de chromatiques changé : refusé");
        check(TitleRun.randoRefusal(Json.map("enabled", false, "shinyRate", 512L)) != null, "ancien format du taux : refusé");

        // the versions and the copies
        check(TitleRun.atLeast("0.11.2", "0.11.2") && TitleRun.atLeast("0.12", "0.11.2") && TitleRun.atLeast("1.0.0", "0.11.2"), "versions égales ou plus récentes");
        check(!TitleRun.atLeast("0.11.1", "0.11.2") && !TitleRun.atLeast("0.9.9", "0.11.2"), "versions plus anciennes");
        check(!TitleRun.atLeast(null, "0.11.2") && !TitleRun.atLeast("dev", "0.11.2") && !TitleRun.atLeast("99999999.0", "0.11.2"), "version absente ou illisible");
        check(TitleRun.known("red", "fr", RED_FR) && TitleRun.known("red", "fr", RED_FR.toLowerCase()), "copie reconnue");
        check(!TitleRun.known("red", "en", RED_FR) && !TitleRun.known("blue", "fr", RED_FR) && !TitleRun.known("red", "fr", "00000000")
                && !TitleRun.known(null, null, null), "autre langue, autre jeu, autre copie");

        // created
        expectRefused(() -> rooms.create(alice, body("vanilla", "00000000", false, Map.of())), "copie non reconnue : refusée");
        Room other = rooms.get(Json.str(rooms.create(alice, body("nuzlocke", "00000000", true, Map.of())), "id"));
        check(!other.vanilla() && Json.bool(other.rando, "enabled", false), "un autre mode garde sa randomisation, sur n'importe quelle copie");
        check(!Json.stringify(other.toStore()).contains("noTitles") && !Json.stringify(other.view(new Hub(), true)).contains("\"titles\""),
                "et ne stocke ni ne montre rien de plus");
        rooms.delete(other.id, alice);

        Room r = rooms.get(Json.str(rooms.create(alice, body("vanilla", RED_FR, true, Map.of())), "id"));
        check(r.vanilla() && r.titled(), "salle Vanilla : elle donne des titres");
        check(!Json.bool(r.rando, "enabled", true) && cableclub.ShinyOdds.numerator(r.rando) == 0, "le jeu original, quoi qu'on demande");
        check(Json.bool(r.view(new Hub(), false), "titles", false), "elle le montre");
        check(r.rules.keySet().equals(java.util.Set.of("saveStates")), "une seule règle : les sauvegardes d'état");

        // changed: refused, and nothing else of the request is applied
        String name = r.name;
        expectRefused(() -> rooms.settings(r.id, alice, Json.map("name", "Autre", "rando", Json.map("enabled", true))), "randomisation refusée ensuite");
        check(name.equals(r.name) && !Json.bool(r.rando, "enabled", true), "un changement refusé ne change rien");
        rooms.settings(r.id, alice, Json.map("rules", Json.map("saveStates", true)));
        rooms.settings(r.id, alice, Json.map("rules", Json.map("saveStates", false)));
        check(r.titled(), "dans le salon, les sauvegardes d'état vont et viennent sans rien couper");

        // the player's copy, when they are ready
        rooms.rom(r.id, alice, rom("12345678", RED_FR, cableclub.Version.VERSION));
        expectRefused(() -> rooms.ready(r.id, alice, true), "ROM modifiée refusée");
        rooms.rom(r.id, alice, rom("12345678", "12345678", cableclub.Version.VERSION));
        expectRefused(() -> rooms.ready(r.id, alice, true), "copie inconnue refusée");
        rooms.rom(r.id, alice, rom(RED_FR, RED_FR, null));
        expectRefused(() -> rooms.ready(r.id, alice, true), "client sans version refusé");
        rooms.rom(r.id, alice, rom(RED_FR, RED_FR, "0.1.0"));
        expectRefused(() -> rooms.ready(r.id, alice, true), "client trop ancien refusé");
        rooms.rom(r.id, alice, rom(RED_FR, RED_FR, "0.11.2"));
        expectRefused(() -> rooms.ready(r.id, alice, true), "0.11.2 refusée : elle ne signale aucun combat gagné");
        rooms.rom(r.id, alice, rom(RED_FR, RED_FR, cableclub.Version.VERSION));
        rooms.ready(r.id, alice, true);
        check(r.members.get(0).ready, "copie reconnue, intacte, client à jour : prêt");

        // launched: the ROM was prepared again since
        r.members.get(0).rom = new MemberRom(new LinkedHashMap<>(rom("12345678", RED_FR, cableclub.Version.VERSION)));
        expectRefused(() -> rooms.launch(r.id, alice), "lancement refusé si la ROM a changé");
        check("lobby".equals(r.state), "la salle n'est pas lancée");
        r.members.get(0).rom = new MemberRom(new LinkedHashMap<>(rom(RED_FR, RED_FR, cableclub.Version.VERSION)));
        rooms.launch(r.id, alice);
        check("running".equals(r.state) && r.titled(), "lancement accepté, toujours des titres");
        expectRefused(() -> r.trades.offer(r.members.get(0), "x", "1", new Room.Out()), "pas d'échanges tant qu'elle donne des titres");

        // save states allowed during the run: no more titles, for good
        rooms.settings(r.id, alice, Json.map("rules", Json.map("saveStates", true)));
        check(!r.titled() && r.noTitles, "sauvegardes d'état permises en cours de partie : plus de titres");
        rooms.settings(r.id, alice, Json.map("rules", Json.map("saveStates", false)));
        check(!r.titled(), "les couper ensuite ne rend pas les titres");
        check(Room.fromStore(Json.parseObject(Json.stringify(r.toStore()))).noTitles, "relu avec la salle");
        check(!Json.bool(r.view(new Hub(), false), "titles", true), "elle le montre");

        // save states allowed at the launch: no titles from the start
        Room states = rooms.get(Json.str(rooms.create(alice, body("vanilla", RED_FR, false, Json.map("saveStates", true))), "id"));
        Room.Out out = new Room.Out();
        states.launch(out);
        check(!states.titled() && out.logs.stream().anyMatch(l -> String.valueOf(l.get("text")).contains("titres")), "lancée avec les sauvegardes d'état : pas de titres, et le journal le dit");
    }

    private static void expectRefused(Runnable action, String what) {
        try {
            action.run();
            check(false, what);
        } catch (Http.Fail e) {
            check(!e.getMessage().isBlank(), what);
        }
    }

    private static void check(boolean ok, String what) {
        if (!ok) {
            failed++;
            System.out.println("  " + what);
        }
    }
}
