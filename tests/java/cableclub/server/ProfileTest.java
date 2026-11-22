package cableclub.server;

import cableclub.Json;

import java.io.IOException;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.stream.Stream;

/**
 * The profile, on a real server: the favourite modes and versions (three each, ranked, read again after a restart;
 * the favourite game of before becomes the first version), a player's history by mode and version, the share of the
 * players who hold each title.
 */
public final class ProfileTest {

    private static int failed;

    public static void main(String[] args) throws Exception {
        Path dir = Files.createTempDirectory("cableclub-profil");
        try {
            run(dir);
        } finally {
            Room.checks = List.of();
            Room.titleGrant = (userId, titleId, gameId, roomId) -> true;
            Room.titleHeld = (userId, titleId) -> true;
            try (Stream<Path> files = Files.walk(dir)) {
                files.sorted(Comparator.reverseOrder()).forEach(p -> p.toFile().delete());
            }
        }
        System.out.println(failed == 0 ? "ok     profil (préférés, temps de jeu, historique, titres, confidentialité, lien partagé)" : "ÉCHEC  profil : " + failed + " cas");
        System.exit(failed == 0 ? 0 : 1);
    }

    private static void run(Path dir) throws Exception {
        CableClubServer server = new CableClubServer(dir, "test");
        try {
            server.start("127.0.0.1", 0, null, null);
            String base = "http://127.0.0.1:" + server.port();
            HttpClient http = HttpClient.newHttpClient();
            String alice = register(http, base, "alice");
            String bob = register(http, base, "bob");
            String aliceId = Json.str(Json.parseObject(call(http, base, "GET", "/api/me", alice, null)[1]), "id");
            String bobId = Json.str(Json.parseObject(call(http, base, "GET", "/api/me", bob, null)[1]), "id");

            // three favourite modes and versions, ranked, each once
            String[] saved = call(http, base, "POST", "/api/me/profile", alice,
                    Json.map("favModes", List.of("nuzlocke", "soullink", "nuzlocke"), "favGames", List.of("emerald", "platinum", "crystal")));
            Map<String, Object> seen = Json.parseObject(call(http, base, "GET", "/api/users/" + aliceId, bob, null)[1]);
            check("200".equals(saved[0]) && List.of("nuzlocke", "soullink").equals(Json.arr(seen.get("favModes")))
                    && List.of("emerald", "platinum", "crystal").equals(Json.arr(seen.get("favGames"))), "les préférés, dans leur ordre, chacun une fois");
            check("emerald".equals(Json.str(seen, "favGame")), "le jeu favori d'avant : la première version");
            check("400".equals(call(http, base, "POST", "/api/me/profile", alice,
                    Json.map("favGames", List.of("red", "blue", "gold", "silver")))[0]), "quatre versions : refusé");
            check("400".equals(call(http, base, "POST", "/api/me/profile", alice, Json.map("favModes", List.of("Mon mode !")))[0]),
                    "un identifiant mal formé : refusé");
            call(http, base, "POST", "/api/me/profile", bob, Json.map("favGame", "red"));
            Map<String, Object> bobSeen = Json.parseObject(call(http, base, "GET", "/api/users/" + bobId, alice, null)[1]);
            check(List.of("red").equals(Json.arr(bobSeen.get("favGames"))), "un ancien client (un seul jeu favori) : une version préférée");

            // the history: nothing launched yet
            String[] history = call(http, base, "GET", "/api/users/" + aliceId + "/history", bob, null);
            check("200".equals(history[0]) && Json.obj(Json.parseObject(history[1]).get("modes")).isEmpty(), "l'historique d'un joueur sans partie : vide");

            // the time played: the total on the profile, by mode and version in the history, rooms gone or not
            server.playTimes.add(aliceId, "nuzlocke", "emerald", 90_000);
            server.playTimes.add(aliceId, "nuzlocke", "emerald", 30_000);
            server.playTimes.add(aliceId, "vanilla", "red", 60_000);
            Map<String, Object> timed = Json.parseObject(call(http, base, "GET", "/api/users/" + aliceId, bob, null)[1]);
            Map<String, Object> modes = Json.obj(Json.parseObject(call(http, base, "GET", "/api/users/" + aliceId + "/history", bob, null)[1]).get("modes"));
            Map<String, Object> emerald = Json.obj(Json.obj(modes.get("nuzlocke")).get("emerald"));
            check(Json.num(timed, "playTime", -1) == 180_000, "le temps de jeu total sur le profil");
            check(Json.num(emerald, "time", -1) == 120_000 && Json.num(emerald, "played", -1) == 0
                    && Json.num(Json.obj(Json.obj(modes.get("vanilla")).get("red")), "time", -1) == 60_000, "le temps par mode et par version, même sans salle");
            check(Json.num(Json.parseObject(call(http, base, "GET", "/api/me", alice, null)[1]), "playTime", -1) == 180_000, "son propre temps de jeu");

            // the share of the players who hold a title (1 of the 2 accounts), the mode it was won in
            server.titles.grant(aliceId, "g1.gym1", "red", "salle");
            List<Object> titles = Json.arr(Json.parseObject(call(http, base, "GET", "/api/users/" + aliceId + "/titles", bob, null)[1]).get("titles"));
            Map<String, Object> t = Json.obj(titles.get(0));
            check(Json.num(t, "share", -1) == 50 && "vanilla".equals(Json.str(t, "mode")), "la part des joueurs qui ont le titre, et son mode");

            // privacy: the right column of the profile (public, friends, private) and the list of the runs (all, friends, none)
            String profile = "/api/users/" + aliceId;
            Map<String, Object> asBob = Json.parseObject(call(http, base, "GET", profile, bob, null)[1]);
            check(!Json.bool(asBob, "restricted", true) && !Json.bool(asBob, "runsVisible", true)
                    && "403".equals(call(http, base, "GET", profile + "/runs?mode=nuzlocke", bob, null)[0]),
                    "par défaut : profil public, parties réservées aux amis");
            call(http, base, "POST", "/api/me/profile", alice, Json.map("historyVisibility", "all"));
            String[] runs = call(http, base, "GET", profile + "/runs?mode=nuzlocke", bob, null);
            check("200".equals(runs[0]) && Json.arr(Json.parseObject(runs[1]).get("runs")).isEmpty(), "parties montrées à tout le monde");
            call(http, base, "POST", "/api/me/profile", alice, Json.map("profileVisibility", "friends"));
            asBob = Json.parseObject(call(http, base, "GET", profile, bob, null)[1]);
            Map<String, Object> hiddenTitles = Json.parseObject(call(http, base, "GET", profile + "/titles", bob, null)[1]);
            Map<String, Object> hiddenHistory = Json.parseObject(call(http, base, "GET", profile + "/history", bob, null)[1]);
            check(Json.bool(asBob, "restricted", false) && !Json.bool(asBob, "runsVisible", true)
                    && Json.arr(hiddenTitles.get("titles")).isEmpty() && Json.bool(hiddenTitles, "restricted", false)
                    && Json.obj(hiddenHistory.get("modes")).isEmpty() && "403".equals(call(http, base, "GET", profile + "/runs", bob, null)[0]),
                    "profil réservé aux amis : le serveur n'envoie rien à un autre joueur, pas même ses parties");
            call(http, base, "POST", "/api/friends/request", bob, Json.map("username", "alice"));
            call(http, base, "POST", "/api/friends/" + bobId + "/accept", alice, Json.map());
            asBob = Json.parseObject(call(http, base, "GET", profile, bob, null)[1]);
            check(!Json.bool(asBob, "restricted", true) && Json.bool(asBob, "runsVisible", false)
                    && !Json.arr(Json.parseObject(call(http, base, "GET", profile + "/titles", bob, null)[1]).get("titles")).isEmpty(), "un ami le voit");
            call(http, base, "POST", "/api/me/profile", alice, Json.map("profileVisibility", "private"));
            check(Json.bool(Json.parseObject(call(http, base, "GET", profile, bob, null)[1]), "restricted", false)
                    && !Json.arr(Json.parseObject(call(http, base, "GET", profile + "/titles", alice, null)[1]).get("titles")).isEmpty(),
                    "profil privé : personne, pas même un ami ; la joueuse voit le sien");
            String modo = register(http, base, "modo");
            Files.writeString(dir.resolve("admins.txt"), "modo\n");
            check(!Json.bool(Json.parseObject(call(http, base, "GET", profile, modo, null)[1]), "restricted", true), "un modérateur voit tout");
            check("400".equals(call(http, base, "POST", "/api/me/profile", alice, Json.map("profileVisibility", "secret"))[0]), "une valeur inconnue : refusée");

            // the profile shared as a link, read without an account: public profiles only, the runs when shown to everyone
            String shared = "/api/public/players/alice";
            String[] closed = call(http, base, "GET", shared, null, null);
            String[] nobody = call(http, base, "GET", "/api/public/players/personne", null, null);
            check("404".equals(closed[0]) && closed[1].equals(nobody[1]) && !closed[1].contains("Alice") && !closed[1].contains("alice"),
                    "profil privé : rien sur le web, la même réponse qu'un identifiant que personne n'a");
            call(http, base, "POST", "/api/me/profile", alice, Json.map("profileVisibility", "friends"));
            check("404".equals(call(http, base, "GET", shared, null, null)[0]), "profil réservé aux amis : rien sur le web");
            call(http, base, "POST", "/api/me/profile", alice, Json.map("profileVisibility", "public", "bio", "Ma bio"));
            String[] open = call(http, base, "GET", shared, null, null);
            Map<String, Object> pub = Json.parseObject(open[1]);
            check("200".equals(open[0]) && "Ma bio".equals(Json.str(pub, "bio")) && Json.num(pub, "playTime", -1) == 180_000
                    && !Json.arr(pub.get("titles")).isEmpty() && Json.obj(pub.get("history")).containsKey("nuzlocke")
                    && Json.arr(pub.get("runs")) != null && !pub.containsKey("id") && !open[1].contains(aliceId),
                    "profil public : sur le web, sans l'identifiant interne ; parties montrées à tout le monde");
            check("200".equals(call(http, base, "GET", "/api/public/players/ALICE", null, null)[0]), "l'identifiant, sans tenir compte des majuscules");
            call(http, base, "POST", "/api/me/profile", alice, Json.map("historyVisibility", "friends"));
            check(!Json.parseObject(call(http, base, "GET", shared, null, null)[1]).containsKey("runs"), "parties réservées aux amis : pas sur le web");
            check("404".equals(call(http, base, "GET", shared + "/avatar", null, null)[0]), "pas de photo");
            call(http, base, "POST", "/api/me/avatar", alice, Json.map("data", png()));
            String[] pic = call(http, base, "GET", shared + "/avatar", null, null);
            call(http, base, "POST", "/api/me/profile", alice, Json.map("profileVisibility", "private"));
            check("200".equals(pic[0]) && "404".equals(call(http, base, "GET", shared + "/avatar", null, null)[0]),
                    "la photo d'un profil public seulement");
            String[] page = call(http, base, "GET", "/joueur/alice", null, null);
            String[] script = call(http, base, "GET", "/legal/profil.js", null, null);
            check("200".equals(page[0]) && page[1].contains("/legal/profil.js") && !page[1].contains("Alice")
                    && "200".equals(script[0]) && script[1].contains("/api/public/players/"), "la page du lien, la même pour tous les profils");
            check("200".equals(call(http, base, "GET", "/joueur/quelqu-un", null, null)[0]) && !call(http, base, "GET", "/joueur/a/b", null, null)[1].contains("profil.js"),
                    "la page : un identifiant seulement");
        } finally {
            server.stop();
        }

        // the time played, written when the server stops, read again
        check(new PlayTimes(dir).total("personne") == 0 && totalOf(dir, "alice") == 180_000, "le temps de jeu relu au redémarrage");

        // read again after a restart; an account saved before the favourite versions
        Accounts accounts = new Accounts(dir);
        Accounts.User alice = accounts.byUsername("alice");
        check(alice != null && List.of("nuzlocke", "soullink").equals(alice.favModes) && alice.favGames.size() == 3
                && "private".equals(alice.profileVisibility) && "friends".equals(alice.historyVisibility), "relus au redémarrage");
        Map<String, Object> old = Json.map("id", "ancien", "username", "ancien", "display", "Ancien", "createdAt", 1L, "favGame", "gold");
        Accounts.User former = Accounts.User.fromJson(old);
        check(List.of("gold").equals(former.favGames) && former.favModes.isEmpty(), "un compte d'avant : son jeu favori devient sa version préférée");
    }

    /** A small PNG, in base64, as the app sends a profile picture. */
    private static String png() throws IOException {
        java.awt.image.BufferedImage img = new java.awt.image.BufferedImage(8, 8, java.awt.image.BufferedImage.TYPE_INT_RGB);
        java.io.ByteArrayOutputStream out = new java.io.ByteArrayOutputStream();
        javax.imageio.ImageIO.write(img, "png", out);
        return java.util.Base64.getEncoder().encodeToString(out.toByteArray());
    }

    private static long totalOf(Path dir, String username) throws IOException {
        Accounts.User u = new Accounts(dir).byUsername(username);
        return u == null ? -1 : new PlayTimes(dir).total(u.id);
    }

    private static String register(HttpClient http, String base, String name) throws IOException, InterruptedException {
        String[] r = call(http, base, "POST", "/api/auth/register", null,
                Json.map("username", name, "password", "mot-de-passe-de-test", "name", name, "terms", true));
        return Json.str(Json.parseObject(r[1]), "token");
    }

    private static String[] call(HttpClient http, String base, String method, String path, String token, Map<String, Object> body)
            throws IOException, InterruptedException {
        HttpRequest.Builder b = HttpRequest.newBuilder(URI.create(base + path));
        if (token != null) {
            b.header("Authorization", "Bearer " + token);
        }
        if (body != null) {
            b.header("Content-Type", "application/json").method(method, HttpRequest.BodyPublishers.ofString(Json.stringify(body)));
        } else {
            b.method(method, HttpRequest.BodyPublishers.noBody());
        }
        HttpResponse<String> res = http.send(b.build(), HttpResponse.BodyHandlers.ofString());
        return new String[]{String.valueOf(res.statusCode()), res.body()};
    }

    private static void check(boolean ok, String what) {
        if (!ok) {
            failed++;
            System.out.println("  " + what);
        }
    }
}
