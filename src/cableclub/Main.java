package cableclub;

import java.util.Arrays;

/**
 * Cable Club. One executable, three roles:
 * <ul>
 *   <li>{@code CableClub.exe}: the application of a player (interface, library, game);</li>
 *   <li>{@code CableClub.exe --server}: the Cable Club server alone (accounts, friends, rooms);</li>
 *   <li>{@code CableClub.exe --player …}: the game player, started by the application.</li>
 * </ul>
 */
public final class Main {

    private Main() {
    }

    public static void main(String[] args) throws Exception {
        // before any HTTP server, the local API of the application included (it is created before the hosted server)
        cableclub.server.CableClubServer.tuneHttp();
        if (Arrays.asList(args).contains("--player")) {
            cableclub.player.PlayerMain.main(args);
        } else if (Arrays.asList(args).contains("--server")) {
            cableclub.server.CableClubServer.main(args);
        } else {
            cableclub.client.ClientApp.main(args);
        }
    }
}
