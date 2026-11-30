package cableclub.player.track;

import cableclub.Json;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;

/**
 * Which badges the tracker tells: the event carries the mask, also when another badge keeps the same count, and a game
 * reopened with the same badges tells nothing again. The readers themselves read the game's memory: checked in game.
 */
public final class BadgeMaskTest {

    private static int failed;

    /** Gives the snapshot the test asks for: the engine only knows this interface. */
    private static final class FakeReader implements GameReader {
        Snapshot next;

        @Override
        public long[][] areas() {
            return new long[0][];
        }

        @Override
        public Snapshot read(Mem m) {
            return next;
        }

        @Override
        public Boolean stored(Mem m, long uid) {
            return null;
        }

        @Override
        public int structSize() {
            return 0;
        }

        @Override
        public Patch zeroHp(byte[] live, Mon mon) {
            return null;
        }
    }

    private static Snapshot snapshot(int mask) {
        return new Snapshot(List.of(), mask < 0 ? 3 : Integer.bitCount(mask), -1, -1, List.of(), -1, -1, null, -1, -1, List.of(), mask);
    }

    /** The badges events one more reading gives. */
    private static List<Map<String, Object>> read(TrackerEngine engine, FakeReader reader, List<Map<String, Object>> events, Snapshot s) {
        events.clear();
        reader.next = s;
        engine.update(null);
        return events.stream().filter(e -> "badges".equals(Json.str(e, "type"))).toList();
    }

    private static Snapshot fights(String... ids) {
        return new Snapshot(List.of(), -1, 42, -1, List.of(), -1, -1, null, -1, -1, List.of(), -1, java.util.Set.of(ids));
    }

    /** The milestones the next reading gives. */
    private static List<Map<String, Object>> won(TrackerEngine engine, FakeReader reader, List<Map<String, Object>> events, Snapshot s) {
        events.clear();
        reader.next = s;
        engine.update(null);
        return events.stream().filter(e -> "milestone".equals(Json.str(e, "type"))).toList();
    }

    /** A major fight: told when its flag goes up during the game, one at a time, and not again after a restart. */
    private static void milestones(GameInfo info, Path state) throws IOException {
        Files.deleteIfExists(state);
        FakeReader reader = new FakeReader();
        List<Map<String, Object>> events = new ArrayList<>();
        TrackerEngine engine = new TrackerEngine(reader, info, state, events::add);
        check(won(engine, reader, events, fights("g1.gym1")).isEmpty(), "ce que trouve la première lecture ne compte pas");
        List<Map<String, Object>> got = won(engine, reader, events, fights("g1.gym1", "g1.gym2"));
        check(got.size() == 1 && "g1.gym2".equals(Json.str(got.get(0), "id")) && Json.num(got.get(0), "map", -1) == 42, "un drapeau se lève : l'événement, avec la carte");
        check(won(engine, reader, events, fights("g1.gym1", "g1.gym2")).isEmpty(), "même lecture : rien");
        check(won(engine, reader, events, fights("g1.gym1", "g1.gym2", "g1.gym3", "g1.gym4")).isEmpty(), "deux d'un coup : une sauvegarde relue, rien");
        check(won(engine, reader, events, fights("g1.gym1", "g1.gym2", "g1.gym3")).isEmpty(), "un drapeau baisse : rien");
        check(won(engine, reader, events, fights("g1.gym1", "g1.gym2", "g1.gym3", "g1.gym4")).size() == 1, "il se relève : l'événement");
        TrackerEngine again = new TrackerEngine(reader, info, state, events::add);
        check(won(again, reader, events, fights("g1.gym1", "g1.gym2", "g1.gym3", "g1.gym4")).isEmpty(), "partie rouverte : rien de nouveau");
        check(won(again, reader, events, fights("g1.gym1", "g1.gym2", "g1.gym3", "g1.gym4", "g1.gym5")).size() == 1, "partie rouverte : le combat suivant");
        check(won(again, reader, events, snapshot(0)).isEmpty(), "un jeu qui ne sait pas lire ses combats : rien");
    }

    public static void main(String[] args) throws IOException {
        Path dir = Files.createTempDirectory("cableclub-badges-test");
        Path state = dir.resolve("suivi.json");
        try {
            FakeReader reader = new FakeReader();
            List<Map<String, Object>> events = new ArrayList<>();
            GameInfo info = GameInfo.bare("crystal", 2);
            TrackerEngine engine = new TrackerEngine(reader, info, state, events::add);

            List<Map<String, Object>> got = read(engine, reader, events, snapshot(0));
            check(got.size() == 1 && Json.num(got.get(0), "count", -1) == 0 && Json.num(got.get(0), "mask", -1) == 0,
                    "aucun badge à la première lecture : le masque part, pour reconnaître une nouvelle partie");
            check(read(engine, reader, events, snapshot(0)).isEmpty(), "toujours aucun badge : rien");
            TrackerEngine unknown = new TrackerEngine(reader, info, null, events::add);
            check(read(unknown, reader, events, new Snapshot(List.of(), 0, -1, -1, List.of(), -1, -1)).isEmpty(),
                    "aucun badge, masque inconnu, à la première lecture : rien");
            got = read(engine, reader, events, snapshot(1));
            check(got.size() == 1 && Json.num(got.get(0), "count", 0) == 1 && Json.num(got.get(0), "mask", -1) == 1, "premier badge : nombre et masque");
            check(read(engine, reader, events, snapshot(1)).isEmpty(), "même lecture : rien");
            got = read(engine, reader, events, snapshot(2));
            check(got.size() == 1 && Json.num(got.get(0), "count", 0) == 1 && Json.num(got.get(0), "mask", -1) == 2, "autre badge, même nombre : le masque part");
            got = read(engine, reader, events, snapshot(0x1FF));
            check(got.size() == 1 && Json.num(got.get(0), "count", 0) == 9 && Json.num(got.get(0), "mask", -1) == 0x1FF, "Johto et Kanto dans le même masque");
            got = read(engine, reader, events, snapshot(-1));
            check(got.size() == 1 && Json.num(got.get(0), "count", 0) == 3 && !got.get(0).containsKey("mask"), "masque inconnu : le nombre seul");

            // a game reopened: the mask comes back with the state
            read(engine, reader, events, snapshot(0x1FF));
            TrackerEngine again = new TrackerEngine(reader, info, state, events::add);
            check(read(again, reader, events, snapshot(0x1FF)).isEmpty(), "partie rouverte, mêmes badges : rien");
            check(read(again, reader, events, snapshot(0x3FF)).size() == 1, "partie rouverte, nouveau badge : l'événement part");

            // a state saved by an older version: the count is known, not the mask
            Files.writeString(state, Json.stringify(Json.map("version", 2L, "game", "crystal", "badges", 2L, "cleared", 0L)));
            TrackerEngine older = new TrackerEngine(reader, info, state, events::add);
            got = read(older, reader, events, snapshot(3));
            check(got.size() == 1 && Json.num(got.get(0), "mask", -1) == 3, "état d'une ancienne version : le masque est envoyé une fois");

            milestones(info, state);
        } finally {
            Files.deleteIfExists(state);
            Files.deleteIfExists(state.resolveSibling(state.getFileName() + ".tmp"));
            Files.deleteIfExists(dir);
        }
        System.out.println(failed == 0 ? "ok     masque des badges (suivi)" : "ÉCHEC  masque des badges : " + failed + " cas");
        System.exit(failed == 0 ? 0 : 1);
    }

    private static void check(boolean ok, String what) {
        if (!ok) {
            failed++;
            System.out.println("  " + what);
        }
    }
}
