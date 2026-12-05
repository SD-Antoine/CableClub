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
 * What each account did over all its runs that give titles, counted for the titles of « count » (titles.json): the
 * conversations (event « tally ») and the money spent in shops (event « items »). {@link Room} says what to add and when
 * a run counts; kept in compteurs.json, written at most once a minute ({@link #flush}, by the server's timer), like the
 * time played. Never shown: a title shows once it is won, never how far an account is from it.
 */
final class Tallies {

    private final Path file;
    /** Account -> counter -> total. */
    private final Map<String, Map<String, Long>> byUser = new LinkedHashMap<>();
    private boolean dirty;

    Tallies(Path base) {
        this.file = base.resolve("compteurs.json");
        if (Files.isRegularFile(file)) {
            try {
                Map<String, Object> users = Json.obj(Json.parseObject(Files.readString(file, StandardCharsets.UTF_8)).get("users"));
                if (users != null) {
                    users.forEach((user, counters) -> {
                        Map<String, Object> c = Json.obj(counters);
                        if (c != null) {
                            c.forEach((key, n) -> {
                                if (n instanceof Number v && v.longValue() > 0) {
                                    byUser.computeIfAbsent(user, k -> new LinkedHashMap<>()).put(key, v.longValue());
                                }
                            });
                        }
                    });
                }
            } catch (IOException | RuntimeException e) {
                Log.warn("Serveur : compteurs illisibles : " + e.getMessage());
            }
        }
    }

    /** Adds {@code n} to the account's counter: its new total. */
    synchronized long add(String userId, String key, long n) {
        if (userId == null || key == null || n <= 0) {
            return userId == null || key == null ? 0 : total(userId, key);
        }
        dirty = true;
        return byUser.computeIfAbsent(userId, k -> new LinkedHashMap<>()).merge(key, n, Long::sum);
    }

    synchronized long total(String userId, String key) {
        return byUser.getOrDefault(userId, Map.of()).getOrDefault(key, 0L);
    }

    /** An account is deleted: its counters go too. */
    synchronized void forget(String userId) {
        if (byUser.remove(userId) != null) {
            dirty = true;
        }
    }

    /** Writes the counters when they changed (called about every minute, and when the server stops). */
    synchronized void flush() {
        if (!dirty) {
            return;
        }
        dirty = false;
        Accounts.write(file, Json.stringify(Json.map("version", 1L, "users", new LinkedHashMap<String, Object>(byUser))));
    }
}
