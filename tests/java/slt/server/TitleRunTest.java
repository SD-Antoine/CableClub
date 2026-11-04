package slt.server;

import slt.Http;
import slt.Json;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.stream.Stream;

/**
 * A « partie à titres »: what the server asks of the room and of each player's copy, when the room is created, changed
 * and launched. A room that is not one stores and shows nothing more (the golden references stay).
 */
public final class TitleRunTest {

    private static final String RED_FR = "337FCE11";

    private static int failed;

    public static void main(String[] args) throws IOException {
        Path dir = Files.createTempDirectory("cableclub-titres-test");
        try {
            run(dir);
        } finally {
            try (Stream<Path> files = Files.walk(dir)) {
                files.sorted(Comparator.reverseOrder()).forEach(p -> p.toFile().delete());
            }
        }
        System.out.println(failed == 0 ? "ok     parties à titres" : "ÉCHEC  parties à titres : " + failed + " cas");
        System.exit(failed == 0 ? 0 : 1);
    }

    private static Map<String, Object> body(boolean titled, boolean randomized, Map<String, Object> rules) {
        Map<String, Object> b = Json.map("name", "Test", "mode", "nuzlocke", "maxPlayers", 1L,
                "game", Json.map("gameId", "red", "name", "Rouge", "gen", 1L, "platform", "gb", "lang", "fr", "crc", RED_FR),
                "rules", rules, "rando", Json.map("enabled", randomized));
        if (titled) {
            b.put("titled", true);
        }
        return b;
    }

    private static Map<String, Object> rom(String crc, String sourceCrc, String client) {
        return Json.map("status", "ready", "crc", crc, "sourceCrc", sourceCrc, "lang", "fr", "gameId", "red", "client", client);
    }

    private static void run(Path dir) throws IOException {
        Accounts accounts = new Accounts(dir);
        Accounts.User alice = accounts.register("test_titres_a", "mot-de-passe-de-test", "Alice", true);
        Rooms rooms = new Rooms(dir, accounts, new Hub());

        // the settings of the room
        check(TitleRun.refusal(true, Map.of(), Json.map("enabled", false)) == null, "jeu original, mode officiel : accepté");
        check(TitleRun.refusal(false, Map.of(), Json.map("enabled", false)) != null, "mode importé : refusé");
        check(TitleRun.refusal(true, Map.of(), Json.map("enabled", true)) != null, "randomisation : refusée");
        check(TitleRun.refusal(true, Map.of(), Map.of()) != null, "randomisation non précisée (active par défaut) : refusée");
        check(TitleRun.refusal(true, Map.of(), Json.map("enabled", false, "shinyNum", 8L)) != null, "taux de chromatiques changé : refusé");
        check(TitleRun.refusal(true, Map.of(), Json.map("enabled", false, "shinyRate", 512L)) != null, "ancien format du taux : refusé");
        check(TitleRun.refusal(true, Json.map("saveStates", true), Json.map("enabled", false)) != null, "sauvegardes d'état : refusées");
        check(TitleRun.refusal(true, Json.map("honorNoEvolution", true), Json.map("enabled", false)) != null, "« Pas d'évolution » : refusée");

        // the versions and the copies
        check(TitleRun.atLeast("0.11.2", "0.11.2") && TitleRun.atLeast("0.12", "0.11.2") && TitleRun.atLeast("1.0.0", "0.11.2"), "versions égales ou plus récentes");
        check(!TitleRun.atLeast("0.11.1", "0.11.2") && !TitleRun.atLeast("0.9.9", "0.11.2"), "versions plus anciennes");
        check(!TitleRun.atLeast(null, "0.11.2") && !TitleRun.atLeast("dev", "0.11.2") && !TitleRun.atLeast("99999999.0", "0.11.2"), "version absente ou illisible");
        check(TitleRun.known("red", "fr", RED_FR) && TitleRun.known("red", "fr", RED_FR.toLowerCase()), "copie reconnue");
        check(!TitleRun.known("red", "en", RED_FR) && !TitleRun.known("blue", "fr", RED_FR) && !TitleRun.known("red", "fr", "00000000")
                && !TitleRun.known(null, null, null), "autre langue, autre jeu, autre copie");

        // created
        expectRefused(() -> rooms.create(alice, body(true, true, Map.of())), "création avec randomisation refusée");
        expectRefused(() -> rooms.create(alice, body(true, false, Json.map("saveStates", true))), "création avec sauvegardes d'état refusée");
        Map<String, Object> plainBody = body(false, true, Map.of());
        Room plain = rooms.get(Json.str(rooms.create(alice, plainBody), "id"));
        check(!plain.titled && !Json.stringify(plain.toStore()).contains("titled") && !Json.stringify(plain.view(new Hub(), true)).contains("titled"),
                "une salle ordinaire ne stocke ni ne montre rien de plus");
        rooms.delete(plain.id, alice);

        Room r = rooms.get(Json.str(rooms.create(alice, body(true, false, Map.of())), "id"));
        check(r.titled && Json.bool(r.view(new Hub(), false), "titled", false), "la salle est une partie à titres et le montre");
        check(Room.fromStore(Json.parseObject(Json.stringify(r.toStore()))).titled, "relue avec la salle");

        // changed: refused, and nothing else of the request is applied
        String name = r.name;
        expectRefused(() -> rooms.settings(r.id, alice, Json.map("name", "Autre", "rando", Json.map("enabled", true))), "randomisation refusée ensuite");
        check(name.equals(r.name) && !Json.bool(r.rando, "enabled", true), "un changement refusé ne change rien");
        expectRefused(() -> rooms.settings(r.id, alice, Json.map("rules", Json.map("saveStates", true))), "sauvegardes d'état refusées ensuite");
        check(!r.rule("saveStates"), "les sauvegardes d'état restent coupées");
        rooms.settings(r.id, alice, Json.map("name", "Autre"));
        check("Autre".equals(r.name), "le reste peut changer");

        // the player's copy, when they are ready
        rooms.rom(r.id, alice, rom("12345678", RED_FR, slt.Version.VERSION));
        expectRefused(() -> rooms.ready(r.id, alice, true), "ROM modifiée refusée");
        rooms.rom(r.id, alice, rom("12345678", "12345678", slt.Version.VERSION));
        expectRefused(() -> rooms.ready(r.id, alice, true), "copie inconnue refusée");
        rooms.rom(r.id, alice, rom(RED_FR, RED_FR, null));
        expectRefused(() -> rooms.ready(r.id, alice, true), "client sans version refusé");
        rooms.rom(r.id, alice, rom(RED_FR, RED_FR, "0.1.0"));
        expectRefused(() -> rooms.ready(r.id, alice, true), "client trop ancien refusé");
        rooms.rom(r.id, alice, rom(RED_FR, RED_FR, slt.Version.VERSION));
        rooms.ready(r.id, alice, true);
        check(r.members.get(0).ready, "copie reconnue, intacte, client à jour : prêt");

        // launched: the ROM was prepared again since
        r.members.get(0).rom = new LinkedHashMap<>(rom("12345678", RED_FR, slt.Version.VERSION));
        expectRefused(() -> rooms.launch(r.id, alice), "lancement refusé si la ROM a changé");
        check("lobby".equals(r.state), "la salle n'est pas lancée");
        r.members.get(0).rom = new LinkedHashMap<>(rom(RED_FR, RED_FR, slt.Version.VERSION));
        rooms.launch(r.id, alice);
        check("running".equals(r.state), "lancement accepté");
        expectRefused(() -> rooms.settings(r.id, alice, Json.map("rules", Json.map("saveStates", true))), "pas de sauvegardes d'état en cours de partie");
        expectRefused(() -> r.offerTrade(r.members.get(0), "x", "1", new Room.Out()), "pas d'échanges");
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
