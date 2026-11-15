package slt.server;

import slt.Http;
import slt.Json;
import slt.Log;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * The titles of the players: the catalogue (web/js/data/titles.json, the same file the interface reads) and what each
 * account earned, once each, kept in titres.json. {@link Room} says when a title is won, this class only keeps it.
 */
final class Titles {

    private static volatile List<Map<String, Object>> catalogue;

    private final Path file;
    private final Map<String, List<Map<String, Object>>> byUser = new LinkedHashMap<>();

    Titles(Path base) {
        this.file = base.resolve("titres.json");
        if (Files.isRegularFile(file)) {
            try {
                Map<String, Object> m = Json.obj(Json.parseObject(Files.readString(file, StandardCharsets.UTF_8)).get("users"));
                if (m != null) {
                    m.forEach((user, list) -> {
                        List<Map<String, Object>> earned = new ArrayList<>();
                        for (Object o : Json.arr(list)) {
                            earned.add(Json.obj(o));
                        }
                        byUser.put(user, earned);
                    });
                }
            } catch (IOException | RuntimeException e) {
                Log.warn("Serveur : titres illisibles : " + e.getMessage());
            }
        }
    }

    // --------------------------------------------------------------- the catalogue

    static List<Map<String, Object>> catalogue() {
        List<Map<String, Object>> c = catalogue;
        if (c == null) {
            c = new ArrayList<>();
            String text = Capabilities.dataFile("titles.json");
            if (text == null) {
                Log.warn("Catalogue des titres introuvable : aucun titre ne peut être attribué.");
            } else {
                for (Object o : Json.arr(Json.parseObject(text).get("titles"))) {
                    c.add(Json.obj(o));
                }
            }
            catalogue = c;
        }
        return c;
    }

    static Map<String, Object> byId(String id) {
        for (Map<String, Object> t : catalogue()) {
            if (t.get("id").equals(id)) {
                return t;
            }
        }
        return null;
    }

    /**
     * The badge just won, as a mask, or 0. One badge at a time: several at once are not battles but a reading of a save
     * (one battle gives one badge).
     */
    static long newBadge(long before, long now) {
        long won = now & ~before;
        return Long.bitCount(won) == 1 ? won : 0;
    }

    /** Whether a game can tell this fight: only those of the catalogue are kept (« champion » is not an event of this kind). */
    static boolean knownFight(String id) {
        for (Map<String, Object> t : catalogue()) {
            List<Object> needs = Json.arr(t.get("needs"));
            List<Object> any = Json.arr(t.get("anyOf"));
            if (id != null && !"champion".equals(id) && ((needs != null && needs.contains(id)) || (any != null && any.contains(id)))) {
                return true;
            }
        }
        return false;
    }

    /** Whether losing the whole team starts this fight again: it belongs to a title won in one attempt. */
    static boolean sameAttempt(String id) {
        for (Map<String, Object> t : catalogue()) {
            List<Object> needs = Json.arr(t.get("needs"));
            if (Json.bool(t, "sameAttempt", false) && needs != null && needs.contains(id)) {
                return true;
            }
        }
        return false;
    }

    /**
     * The titles of this game this run has won: its fights (all those of « needs », one of those of « anyOf »: a
     * character fought twice), the badges seen being won, the badges it holds.
     */
    static List<Map<String, Object>> won(String gameId, Set<String> fights, long liveBadges, long badgeMask) {
        List<Map<String, Object>> out = new ArrayList<>();
        for (Map<String, Object> t : catalogue()) {
            List<Object> games = Json.arr(t.get("games"));
            List<Object> needs = Json.arr(t.get("needs"));
            List<Object> any = Json.arr(t.get("anyOf"));
            boolean fought = (needs != null && !needs.isEmpty() && fights.containsAll(needs))
                    || (needs == null && any != null && any.stream().anyMatch(fights::contains));
            long badge = Json.num(t, "badge", -1);
            if (games != null && games.contains(gameId) && fought
                    && (badge < 0 || (liveBadges & (1L << badge)) != 0)
                    && Long.bitCount(Math.max(badgeMask, 0)) >= Json.num(t, "minBadges", 0)) {
                out.add(t);
            }
        }
        return out;
    }

    // --------------------------------------------------------------- the accounts

    /** The account earns this title: false when it already has it (a title is earned once). */
    synchronized boolean grant(String userId, String titleId, String gameId, String roomId) {
        if (owns(userId, titleId)) {
            return false;
        }
        byUser.computeIfAbsent(userId, k -> new ArrayList<>()).add(Json.map("id", titleId, "variant", "base", "game", gameId,
                "room", roomId, "at", System.currentTimeMillis()));
        save();
        Log.info("Serveur : titre " + titleId + " pour " + userId + " (salle " + roomId + ")");
        return true;
    }

    synchronized boolean owns(String userId, String titleId) {
        for (Map<String, Object> e : byUser.getOrDefault(userId, List.of())) {
            if (titleId.equals(Json.str(e, "id"))) {
                return true;
            }
        }
        return false;
    }

    /** The titles of an account, as anybody may see them: with their words, without the room. */
    synchronized List<Object> of(String userId) {
        List<Object> out = new ArrayList<>();
        for (Map<String, Object> e : byUser.getOrDefault(userId, List.of())) {
            Map<String, Object> t = byId(Json.str(e, "id"));
            if (t != null) {
                out.add(Json.map("id", t.get("id"), "kind", t.get("kind"), "gen", t.get("gen"), "name", t.get("name"),
                        "text", t.get("text"), "variant", e.get("variant"), "game", e.get("game"), "at", e.get("at")));
            }
        }
        return out;
    }

    /** The title an account may show on its profile: one it earned, or nothing (null or empty). */
    synchronized void checkFeatured(String userId, String titleId) {
        if (titleId != null && !titleId.isEmpty() && !owns(userId, titleId)) {
            throw new Http.Fail(400, "Vous n'avez pas obtenu ce titre.");
        }
    }

    /** An account is deleted: its titles go too. */
    synchronized void forget(String userId) {
        if (byUser.remove(userId) != null) {
            save();
        }
    }

    private void save() {
        Accounts.write(file, Json.stringify(Json.map("version", 1L, "users", new LinkedHashMap<String, Object>(byUser))));
    }
}
