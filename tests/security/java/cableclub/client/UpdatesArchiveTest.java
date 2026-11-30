package cableclub.client;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Comparator;
import java.util.stream.Stream;

/**
 * Which downloaded archive the updater takes as a whole Cable Club: CableClub.exe, runtime\ and the program's jar in
 * app\, under its name until now (slt.jar) or its coming name (cableclub.jar), so that a later version can rename it.
 */
public final class UpdatesArchiveTest {

    private static int failed;

    public static void main(String[] args) throws Exception {
        Path dir = Files.createTempDirectory("cableclub-maj");
        try {
            check(!Updates.complete(folder(dir.resolve("vide"), null, true, true)), "un dossier sans programme n'est pas une archive complète");
            check(Updates.complete(folder(dir.resolve("ancien"), "slt.jar", true, true)), "slt.jar dans app (le nom jusqu'ici)");
            check(Updates.complete(folder(dir.resolve("nouveau"), "cableclub.jar", true, true)), "cableclub.jar dans app (le nom à venir)");
            check(!Updates.complete(folder(dir.resolve("autre"), "autre.jar", true, true)), "un autre jar n'est pas le programme");
            check(!Updates.complete(folder(dir.resolve("sans-exe"), "cableclub.jar", false, true)), "sans CableClub.exe");
            check(!Updates.complete(folder(dir.resolve("sans-runtime"), "cableclub.jar", true, false)), "sans runtime");
        } finally {
            try (Stream<Path> files = Files.walk(dir)) {
                files.sorted(Comparator.reverseOrder()).forEach(p -> p.toFile().delete());
            }
        }
        System.out.println(failed == 0 ? "ok     archive d'une mise à jour (slt.jar ou cableclub.jar)" : "ÉCHEC  archive d'une mise à jour : " + failed + " cas");
        System.exit(failed == 0 ? 0 : 1);
    }

    private static Path folder(Path dir, String jar, boolean exe, boolean runtime) throws Exception {
        Files.createDirectories(dir.resolve("app"));
        if (jar != null) {
            Files.writeString(dir.resolve("app").resolve(jar), "");
        }
        if (exe) {
            Files.writeString(dir.resolve("CableClub.exe"), "");
        }
        if (runtime) {
            Files.createDirectories(dir.resolve("runtime"));
        }
        return dir;
    }

    private static void check(boolean ok, String what) {
        if (!ok) {
            failed++;
            System.out.println("  échec : " + what);
        }
    }
}
