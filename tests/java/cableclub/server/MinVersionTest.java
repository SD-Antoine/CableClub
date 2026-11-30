package cableclub.server;

import cableclub.Json;
import cableclub.Version;

import java.io.IOException;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Comparator;
import java.util.Map;
import java.util.stream.Stream;

/**
 * The oldest application a server accepts (--min-version), on a real server: an application that sends no version
 * (the versions before 0.12) or an older one is refused with a message to show, a recent one goes on; the server's
 * name and the public routes stay open; without a minimum, nothing changes. Also how versions compare.
 */
public final class MinVersionTest {

    private static int failed;

    public static void main(String[] args) throws Exception {
        compare();
        Path dir = Files.createTempDirectory("cableclub-version-min");
        try {
            run(dir);
        } finally {
            try (Stream<Path> files = Files.walk(dir)) {
                files.sorted(Comparator.reverseOrder()).forEach(p -> p.toFile().delete());
            }
        }
        System.out.println(failed == 0 ? "ok     version minimale des applications" : "ÉCHEC  version minimale : " + failed + " cas");
        System.exit(failed == 0 ? 0 : 1);
    }

    private static void compare() {
        check(Version.compare("0.11.2", "0.12") < 0, "0.11.2 avant 0.12");
        check(Version.compare("0.12", "0.12.0") == 0, "0.12 égale 0.12.0");
        check(Version.compare("0.12.1", "0.12") > 0, "0.12.1 après 0.12");
        check(Version.compare("1.0", "0.99.9") > 0, "1.0 après 0.99.9");
        check(Version.compare("0.10.0", "0.9.5") > 0, "nombre par nombre, pas en texte");
        check(Version.compare("99999999999999", "0.12") > 0, "un nombre trop long ne déborde pas");
    }

    private static void run(Path dir) throws Exception {
        CableClubServer server = new CableClubServer(dir, "test");
        try {
            server.start("127.0.0.1", 0, null, null);
            String base = "http://127.0.0.1:" + server.port();
            HttpClient http = HttpClient.newHttpClient();

            // no minimum: an application without a version is served as before
            check(status(http, base, "GET", "/api/me", null, null) == 401, "sans minimum : rien ne change");
            String[] reg = call(http, base, "POST", "/api/auth/register", Json.map("username", "alice",
                    "password", "mot-de-passe-de-test", "name", "alice", "terms", true), null);
            check("200".equals(reg[0]), "sans minimum : inscription d'une application sans version");
            String token = Json.str(Json.parseObject(reg[1]), "token");

            server.minVersion = "0.12";
            String[] old = call(http, base, "GET", "/api/me", null, token);
            check("426".equals(old[0]) && String.valueOf(Json.str(Json.parseObject(old[1]), "error")).contains("Mise à jour"),
                    "sans version (0.11 et avant) : refusée, avec le message à afficher");
            check(status(http, base, "GET", "/api/me", "0.11.2", token) == 426, "0.11.2 refusée");
            check(status(http, base, "GET", "/api/me", "0.12.0", token) == 200, "0.12.0 acceptée");
            check(status(http, base, "GET", "/api/me", "0.13", token) == 200, "0.13 acceptée");
            check(status(http, base, "GET", "/api/me", "n'importe quoi", token) == 426, "une version illisible est refusée");
            check(status(http, base, "GET", "/api/me", "0.12." + "1".repeat(40), token) == 426, "une version trop longue est refusée");
            check(status(http, base, "GET", "/api/stream", null, token) == 426, "le flux d'une application trop ancienne est refusé");
            check(status(http, base, "POST", "/api/auth/login", null, null) == 426, "la connexion d'une application trop ancienne est refusée");

            // still open: the server's name (an old application finds it, then reads the message) and the public routes
            String[] info = call(http, base, "GET", "/api/server", null, null);
            check("200".equals(info[0]) && Json.str(Json.parseObject(info[1]), "app") != null, "le nom du serveur reste lisible");
            check(status(http, base, "GET", "/api/public/players/personne", null, null) == 404, "les routes publiques restent ouvertes");
            check(status(http, base, "GET", "/confidentialite", null, null) == 200, "les pages publiques restent ouvertes");
        } finally {
            server.stop();
        }
    }

    private static int status(HttpClient http, String base, String method, String path, String version, String token)
            throws IOException, InterruptedException {
        HttpRequest.Builder b = HttpRequest.newBuilder(URI.create(base + path));
        if (version != null) {
            b.header(Version.HEADER, version);
        }
        if (token != null) {
            b.header("Authorization", "Bearer " + token);
        }
        if ("/api/stream".equals(path)) {
            // the stream stays open: only its status is read
            return http.send(b.GET().build(), HttpResponse.BodyHandlers.discarding()).statusCode();
        }
        b.method(method, "GET".equals(method) ? HttpRequest.BodyPublishers.noBody() : HttpRequest.BodyPublishers.ofString("{}"));
        return http.send(b.build(), HttpResponse.BodyHandlers.ofString()).statusCode();
    }

    private static String[] call(HttpClient http, String base, String method, String path, Map<String, Object> body, String token)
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
        HttpResponse<String> r = http.send(b.build(), HttpResponse.BodyHandlers.ofString());
        return new String[] { String.valueOf(r.statusCode()), r.body() };
    }

    private static void check(boolean ok, String what) {
        if (!ok) {
            failed++;
            System.out.println("  échec : " + what);
        }
    }
}
