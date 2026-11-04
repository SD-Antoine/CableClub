package slt.server;

import slt.Json;
import slt.Log;
import slt.ShinyOdds;

import java.util.List;
import java.util.Map;

/**
 * What a « partie à titres » asks for: the conditions a player reads before choosing it (an official mode, the original
 * game, no save states…), so they are public, unlike the checks of the runs ({@link RunCheck}). The checksums and the
 * version come from the player's client: this turns away a modified ROM or an old client, not a modified client.
 */
final class TitleRun {

    /**
     * The oldest client that may play one. Clients before this class never send their version, so they are refused
     * whatever this says; raise it when a released client turns out to read the games wrongly.
     */
    static final String MIN_CLIENT = "0.11.2";

    /** The highest level in the first team of a new game: every game of these generations gives a starter at level 5. */
    static final int MAX_START_LEVEL = 10;

    private static volatile Map<String, Object> known;

    private TitleRun() {
    }

    /** Whether the first team seen is the one of a new game: one Pokémon, of a low level. */
    static boolean newGameTeam(List<Object> mons) {
        if (mons.size() > 1) {
            return false;
        }
        for (Object o : mons) {
            if (Json.num(Json.obj(o), "level", 0) > MAX_START_LEVEL) {
                return false;
            }
        }
        return true;
    }

    /** Why a room with these settings cannot be a partie à titres, or null. */
    static String refusal(boolean officialMode, Map<String, Object> rules, Map<String, Object> rando) {
        if (!officialMode) {
            return "Une partie à titres se joue avec un mode officiel.";
        }
        if (Json.bool(rando, "enabled", true)) {
            return "Une partie à titres se joue sur le jeu original, sans randomisation.";
        }
        if (ShinyOdds.numerator(rando) > 1) {
            return "Une partie à titres garde le taux de chromatiques du jeu.";
        }
        if (Json.bool(rules, "saveStates", false)) {
            return "Une partie à titres se joue sans sauvegardes d'état.";
        }
        if (Json.bool(rules, "honorNoEvolution", false)) {
            return "Une partie à titres se joue sans la règle « Pas d'évolution », écrite dans la ROM.";
        }
        return null;
    }

    /** Why this player's copy cannot play the room's partie à titres, or null. */
    static String refusal(Room r, Room.Member m) {
        if (!atLeast(Json.str(m.rom, "client"), MIN_CLIENT)) {
            return m.name + " : mettez Cable Club à jour pour jouer une partie à titres.";
        }
        String crc = Json.str(m.rom, "crc");
        String source = Json.str(m.rom, "sourceCrc");
        if (crc == null || !crc.equalsIgnoreCase(source)) {
            return m.name + " : une partie à titres se joue sur le jeu sans aucune modification.";
        }
        if (!known(Json.str(r.game, "gameId"), Json.str(m.rom, "lang"), source)) {
            return m.name + " : cette copie du jeu n'est pas reconnue pour une partie à titres.";
        }
        return null;
    }

    /** Whether this checksum is an official copy of the game in this language (known-roms.json). */
    static boolean known(String gameId, String lang, String crc) {
        Map<String, Object> game = Json.obj(data().get(String.valueOf(gameId)));
        List<Object> crcs = game == null ? null : Json.arr(game.get(String.valueOf(lang)));
        if (crcs != null && crc != null) {
            for (Object c : crcs) {
                if (crc.equalsIgnoreCase(String.valueOf(c))) {
                    return true;
                }
            }
        }
        return false;
    }

    /** Whether a version (« 0.11.2 ») is this one or a later one; an unreadable or missing one is not. */
    static boolean atLeast(String version, String min) {
        if (version == null || !version.matches("\\d{1,6}(\\.\\d{1,6})*")) {
            return false;
        }
        String[] a = version.split("\\.");
        String[] b = min.split("\\.");
        for (int i = 0; i < Math.max(a.length, b.length); i++) {
            int x = i < a.length ? Integer.parseInt(a[i]) : 0;
            int y = i < b.length ? Integer.parseInt(b[i]) : 0;
            if (x != y) {
                return x > y;
            }
        }
        return true;
    }

    private static Map<String, Object> data() {
        Map<String, Object> d = known;
        if (d == null) {
            String text = Capabilities.dataFile("known-roms.json");
            if (text == null) {
                Log.warn("Liste des copies reconnues introuvable : aucune partie à titres ne peut être lancée.");
            }
            Map<String, Object> games = text == null ? null : Json.obj(Json.parseObject(text).get("games"));
            d = games == null ? Map.of() : games;
            known = d;
        }
        return d;
    }
}
