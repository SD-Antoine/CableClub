package cableclub.server;

import cableclub.Json;
import cableclub.Log;
import cableclub.ShinyOdds;

import java.util.List;
import java.util.Map;

/**
 * What the mode Vanilla asks for: the original game, unmodified, on a copy the server recognizes, with a recent client;
 * and what makes its runs give titles (a new game). These conditions are public, since a player reads them before
 * choosing the mode, unlike the checks of the runs ({@link RunCheck}). The checksums and the version come from the
 * player's client: this turns away a modified ROM or an old client, not a modified client.
 */
final class TitleRun {

    /**
     * The oldest client that may play one. Clients before this class never send their version, so they are refused
     * whatever this says; raise it when a released client turns out to read the games wrongly. 0.12.0: the 0.11.2
     * released never tells a fight won (event « milestone »), so it could play a room that gives no title at all.
     */
    static final String MIN_CLIENT = "0.12.0";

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

    /** Said when a copy of the game is not in known-roms.json. */
    static final String UNKNOWN_COPY = "Le mode Vanilla se joue sur une copie reconnue du jeu : celle-ci ne l'est pas (encore).";

    /** Why this randomization does not suit the mode Vanilla, or null. */
    static String randoRefusal(Map<String, Object> rando) {
        if (Json.bool(rando, "enabled", true)) {
            return "Le mode Vanilla se joue sur le jeu original, sans randomisation.";
        }
        if (ShinyOdds.numerator(rando) > 1) {
            return "Le mode Vanilla garde le taux de chromatiques du jeu.";
        }
        return null;
    }

    /** Why this player's copy cannot play the room's mode Vanilla, or null. */
    static String refusal(Room r, Room.Member m) {
        if (!atLeast(m.rom.client(), MIN_CLIENT)) {
            return m.name + " : mettez Cable Club à jour pour jouer en mode Vanilla.";
        }
        String crc = m.rom.crc();
        String source = m.rom.sourceCrc();
        if (crc == null || !crc.equalsIgnoreCase(source)) {
            return m.name + " : le mode Vanilla se joue sur le jeu sans aucune modification.";
        }
        if (!known(r.game.gameId(), m.rom.lang(), source)) {
            return m.name + " : " + UNKNOWN_COPY;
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
                Log.warn("Liste des copies reconnues introuvable : aucune salle Vanilla ne peut être créée.");
            }
            Map<String, Object> games = text == null ? null : Json.obj(Json.parseObject(text).get("games"));
            d = games == null ? Map.of() : games;
            known = d;
        }
        return d;
    }
}
