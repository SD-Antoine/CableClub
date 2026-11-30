package cableclub.server;

import cableclub.Json;
import cableclub.Log;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.LinkedHashMap;
import java.util.Map;

/**
 * The time each account played, by mode (the tab of each mode) and version: what the players' games tell (event
 * « playtime », about every minute), kept apart from the accounts in temps-de-jeu.json and written at most once a
 * minute ({@link #flush}, by the server's timer), since it changes all the time. A room deleted keeps its time here.
 */
final class PlayTimes {

    private final Path file;
    /** Account -> mode -> version -> ms. */
    private final Map<String, Map<String, Map<String, Long>>> byUser = new LinkedHashMap<>();
    private boolean dirty;

    PlayTimes(Path base) {
        this.file = base.resolve("temps-de-jeu.json");
        if (Files.isRegularFile(file)) {
            try {
                Map<String, Object> users = Json.obj(Json.parseObject(Files.readString(file, StandardCharsets.UTF_8)).get("users"));
                if (users != null) {
                    users.forEach((user, modes) -> {
                        Map<String, Object> m = Json.obj(modes);
                        if (m != null) {
                            m.forEach((mode, games) -> {
                                Map<String, Object> g = Json.obj(games);
                                if (g != null) {
                                    g.forEach((game, ms) -> {
                                        if (ms instanceof Number n && n.longValue() > 0) {
                                            byUser.computeIfAbsent(user, k -> new LinkedHashMap<>())
                                                    .computeIfAbsent(mode, k -> new LinkedHashMap<>()).put(game, n.longValue());
                                        }
                                    });
                                }
                            });
                        }
                    });
                }
            } catch (IOException | RuntimeException e) {
                Log.warn("Serveur : temps de jeu illisible : " + e.getMessage());
            }
        }
    }

    /** Time played in a room of this mode, on this version. */
    synchronized void add(String userId, String mode, String gameId, long ms) {
        if (userId == null || ms <= 0) {
            return;
        }
        byUser.computeIfAbsent(userId, k -> new LinkedHashMap<>())
                .computeIfAbsent(mode == null ? "?" : mode, k -> new LinkedHashMap<>())
                .merge(gameId == null ? "?" : gameId, ms, Long::sum);
        dirty = true;
    }

    /** The account's whole time played (ms). */
    synchronized long total(String userId) {
        long t = 0;
        for (Map<String, Long> games : byUser.getOrDefault(userId, Map.of()).values()) {
            for (long ms : games.values()) {
                t += ms;
            }
        }
        return t;
    }

    /**
     * Puts the account's time into its history ({"modes": {mode: {version: {…, time}}}}, {@link Rooms#history}): a
     * version played whose rooms are gone still shows, with its time.
     */
    synchronized Map<String, Object> intoHistory(String userId, Map<String, Object> history) {
        Map<String, Object> modes = Json.obj(history.get("modes"));
        byUser.getOrDefault(userId, Map.of()).forEach((mode, games) -> {
            Map<String, Object> m = Json.obj(modes.computeIfAbsent(mode, k -> new LinkedHashMap<String, Object>()));
            games.forEach((game, ms) -> {
                Map<String, Object> g = Json.obj(m.computeIfAbsent(game, k -> Json.map("played", 0L, "won", 0L, "running", 0L, "time", 0L)));
                g.put("time", ms);
            });
        });
        return history;
    }

    /** An account is deleted: its time goes too. */
    synchronized void forget(String userId) {
        if (byUser.remove(userId) != null) {
            dirty = true;
        }
    }

    /** Writes the times when they changed (called about every minute, and when the server stops). */
    synchronized void flush() {
        if (!dirty) {
            return;
        }
        dirty = false;
        Accounts.write(file, Json.stringify(Json.map("version", 1L, "users", new LinkedHashMap<String, Object>(byUser))));
    }
}
