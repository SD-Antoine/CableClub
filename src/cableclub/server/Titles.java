package cableclub.server;

import cableclub.Http;
import cableclub.Json;
import cableclub.Log;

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
 * account earned, once each, kept in titres.json. {@link Room} says when a title is won, this class only keeps it. A title
 * won again in a remake is its v2 (variant "v2"): kept as soon as it is won, shown once the account holds the title itself.
 */
final class Titles {

    private static volatile List<Map<String, Object>> catalogue;
    /** The generations whose League titles open the secret access, one each. */
    static final int SECRET_GENERATIONS = 5;
    /** The sequels: their League title is not one of an original game, it does not open the secret access. */
    private static final Set<String> SEQUELS = Set.of("black2", "white2");

    private final Path file;
    /** The words of the secret access: a file of the server's data, never in the repository (none: nothing to show). */
    private final Path secretFile;
    private final Map<String, List<Map<String, Object>>> byUser = new LinkedHashMap<>();

    Titles(Path base) {
        this.file = base.resolve("titres.json");
        this.secretFile = base.resolve("secret.txt");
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

    /** The variant a title is won as in this game: "v2" in a remake of its games, "base" otherwise. */
    static String variant(Map<String, Object> title, String gameId) {
        List<Object> v2 = title == null ? null : Json.arr(title.get("v2"));
        return v2 != null && v2.contains(gameId) ? "v2" : "base";
    }

    /**
     * The titles of this game (or of a remake of it) this run has won: its fights (all those of « needs », one of those of « anyOf »: a
     * character fought twice), the badges seen being won, the badges it holds. A game may order the badges otherwise (a
     * remake, a sequel): « badgeIn » then gives the badge of the title there. In the games of « badgeOnly », the badge alone
     * gives the title (Black 2 / White 2: the gym leaders raise no trainer flag). A title without « games » is one of every
     * game; those of « count » are won by the account's counters ({@link #counted}), not here.
     */
    static List<Map<String, Object>> won(String gameId, Set<String> fights, long liveBadges, long badgeMask) {
        List<Map<String, Object>> out = new ArrayList<>();
        for (Map<String, Object> t : catalogue()) {
            if (t.get("count") != null) {
                continue;
            }
            List<Object> games = Json.arr(t.get("games"));
            List<Object> v2 = Json.arr(t.get("v2"));
            List<Object> needs = Json.arr(t.get("needs"));
            List<Object> any = Json.arr(t.get("anyOf"));
            boolean fought = (needs != null && !needs.isEmpty() && fights.containsAll(needs))
                    || (needs == null && any != null && any.stream().anyMatch(fights::contains));
            boolean remake = v2 != null && v2.contains(gameId);
            Map<String, Object> in = Json.obj(t.get("badgeIn"));
            long badge = in != null && in.get(gameId) != null ? Json.num(in, gameId, -1) : Json.num(t, "badge", -1);
            // a game that never tells this fight: the badge seen being won stands for it
            List<Object> badgeOnly = Json.arr(t.get("badgeOnly"));
            fought |= badge >= 0 && badgeOnly != null && badgeOnly.contains(gameId);
            if ((games == null || games.contains(gameId) || remake) && fought
                    && (badge < 0 || (liveBadges & (1L << badge)) != 0)
                    && Long.bitCount(Math.max(badgeMask, 0)) >= Json.num(t, "minBadges", 0)) {
                out.add(t);
            }
        }
        return out;
    }

    /** The titles of « count » this counter of an account reaches with this total (« atLeast »), in every game. */
    static List<Map<String, Object>> counted(String key, long total) {
        List<Map<String, Object>> out = new ArrayList<>();
        for (Map<String, Object> t : catalogue()) {
            if (key != null && key.equals(t.get("count")) && total >= Json.num(t, "atLeast", Long.MAX_VALUE)) {
                out.add(t);
            }
        }
        return out;
    }

    // --------------------------------------------------------------- the accounts

    /**
     * The account earns this title, as its variant in this game (its v2 in a remake): false when it already has it (a
     * title is earned once, its v2 once too). A v2 won before the title itself is kept, and shown once that one is won.
     */
    synchronized boolean grant(String userId, String titleId, String gameId, String roomId) {
        String variant = variant(byId(titleId), gameId);
        if (owns(userId, titleId, variant)) {
            return false;
        }
        boolean wasUnlocked = unlocked(userId);
        byUser.computeIfAbsent(userId, k -> new ArrayList<>()).add(Json.map("id", titleId, "variant", variant, "game", gameId,
                "room", roomId, "at", System.currentTimeMillis()));
        save();
        Log.info("Serveur : titre " + titleId + ("v2".equals(variant) ? " (v2)" : "") + " pour " + userId + " (salle " + roomId + ")");
        if (!wasUnlocked && unlocked(userId)) {
            Log.info("Serveur : accès secret ouvert pour " + userId);
        }
        return true;
    }

    /** A League title of an original game (not a sequel's), the kind that opens the secret access. */
    static boolean originalLeague(Map<String, Object> title) {
        List<Object> games = title == null ? null : Json.arr(title.get("games"));
        return title != null && Json.bool(title, "league", false) && games != null && !games.isEmpty()
                && games.stream().noneMatch(SEQUELS::contains);
    }

    /**
     * Whether the account opened the secret access: it holds a League title of an original game for each generation, the
     * title itself (a v2 does not count). Worked out from its titles each time: a title taken back closes it again.
     */
    synchronized boolean unlocked(String userId) {
        Set<Long> gens = new java.util.HashSet<>();
        for (Map<String, Object> e : byUser.getOrDefault(userId, List.of())) {
            Map<String, Object> t = byId(Json.str(e, "id"));
            if (originalLeague(t) && !"v2".equals(e.get("variant"))) {
                gens.add(Json.num(t, "gen", 0));
            }
        }
        for (long g = 1; g <= SECRET_GENERATIONS; g++) {
            if (!gens.contains(g)) {
                return false;
            }
        }
        return true;
    }

    /** The words of the secret access for this account, or null: not opened, or no words on this server. */
    String secret(String userId) {
        if (!unlocked(userId) || !Files.isRegularFile(secretFile)) {
            return null;
        }
        try {
            String text = Files.readString(secretFile, StandardCharsets.UTF_8).strip();
            return text.isEmpty() ? null : text;
        } catch (IOException e) {
            Log.warn("Serveur : texte de l'accès secret illisible : " + e.getMessage());
            return null;
        }
    }

    /** Whether the account holds this title itself (won in one of its games, not in a remake). */
    synchronized boolean owns(String userId, String titleId) {
        return owns(userId, titleId, "base");
    }

    synchronized boolean owns(String userId, String titleId, String variant) {
        for (Map<String, Object> e : byUser.getOrDefault(userId, List.of())) {
            if (titleId.equals(Json.str(e, "id")) && variant.equals(e.get("variant") == null ? "base" : Json.str(e, "variant"))) {
                return true;
            }
        }
        return false;
    }

    /** The titles of an account, as anybody may see them: with their words, without the room; a v2 once the title is held. */
    synchronized List<Object> of(String userId) {
        return of(userId, 0);
    }

    /**
     * The same, with the mode each was won in (the Vanilla rooms alone give titles so far) and, given the number of
     * accounts of the server, the share of them that hold the title itself (0 to 100, rounded).
     */
    synchronized List<Object> of(String userId, long accounts) {
        List<Object> out = new ArrayList<>();
        for (Map<String, Object> e : byUser.getOrDefault(userId, List.of())) {
            Map<String, Object> t = byId(Json.str(e, "id"));
            if (t != null && (!"v2".equals(e.get("variant")) || owns(userId, Json.str(e, "id")))) {
                Map<String, Object> m = Json.map("id", t.get("id"), "kind", t.get("kind"), "gen", t.get("gen"), "name", t.get("name"),
                        "text", t.get("text"), "variant", e.get("variant"), "game", e.get("game"), "at", e.get("at"),
                        "mode", e.get("mode") == null ? "vanilla" : e.get("mode"));
                if (accounts > 0) {
                    m.put("share", Math.round(100.0 * holders(Json.str(e, "id")) / accounts));
                }
                out.add(m);
            }
        }
        return out;
    }

    /** How many accounts hold this title itself. */
    synchronized long holders(String titleId) {
        long n = 0;
        for (String user : byUser.keySet()) {
            if (owns(user, titleId)) {
                n++;
            }
        }
        return n;
    }

    /**
     * Every title an account holds, for the moderators: its v2 not shown yet included, with the game, the room and the
     * date of each.
     */
    synchronized List<Object> forModeration(String userId) {
        List<Object> out = new ArrayList<>();
        for (Map<String, Object> e : byUser.getOrDefault(userId, List.of())) {
            Map<String, Object> t = byId(Json.str(e, "id"));
            out.add(Json.map("id", e.get("id"), "variant", e.get("variant") == null ? "base" : e.get("variant"),
                    "name", t == null ? e.get("id") : t.get("name"), "kind", t == null ? null : t.get("kind"),
                    "game", e.get("game"), "room", e.get("room"), "at", e.get("at")));
        }
        return out;
    }

    /**
     * A moderator takes a title back (the title itself, « base », or its v2): false when the account does not hold it.
     * What depended on it goes with it (the secret access is worked out from the titles).
     */
    synchronized boolean revoke(String userId, String titleId, String variant, String by) {
        String v = variant == null || variant.isEmpty() ? "base" : variant;
        List<Map<String, Object>> earned = byUser.get(userId);
        if (earned == null || titleId == null || !earned.removeIf(e -> titleId.equals(Json.str(e, "id"))
                && v.equals(e.get("variant") == null ? "base" : Json.str(e, "variant")))) {
            return false;
        }
        save();
        Log.info("Serveur : titre " + titleId + ("v2".equals(v) ? " (v2)" : "") + " retiré à " + userId + " par " + by);
        return true;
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
