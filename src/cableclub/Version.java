package cableclub;

/** Version of Cable Club (application, player and server share it). */
public final class Version {

    public static final String VERSION = "0.11.2";

    /**
     * The header that carries the application's version on each request to a server (from 0.12): a server can then
     * refuse the versions it no longer accepts (CableClubServer --min-version). The versions before send nothing.
     */
    public static final String HEADER = "X-CableClub-Version";

    private Version() {
    }

    /** Compares two versions number by number ("0.11.2" &lt; "0.12"); what follows a number in a part is ignored. */
    public static int compare(String a, String b) {
        String[] x = a.split("[.-]");
        String[] y = b.split("[.-]");
        for (int i = 0; i < Math.max(x.length, y.length); i++) {
            int u = i < x.length ? leadingInt(x[i]) : 0;
            int v = i < y.length ? leadingInt(y[i]) : 0;
            if (u != v) {
                return Integer.compare(u, v);
            }
        }
        return 0;
    }

    private static int leadingInt(String s) {
        int n = 0;
        for (int i = 0; i < s.length() && i < 9 && Character.isDigit(s.charAt(i)); i++) {
            n = n * 10 + (s.charAt(i) - '0');
        }
        return n;
    }
}
