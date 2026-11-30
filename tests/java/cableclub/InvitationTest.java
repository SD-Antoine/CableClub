package cableclub;

import java.nio.charset.StandardCharsets;
import java.util.Base64;
import java.util.List;

/**
 * The invitation code of a server: written with the prefix of now (CC1-), and a code of an older version (SLT1-)
 * still read, whatever its case and the spaces pasted with it.
 */
public final class InvitationTest {

    private static int failed;

    public static void main(String[] args) {
        String fp = "ab".repeat(32);
        String code = Invitation.encode("Chez moi", List.of("https://192.168.1.20:47330", "https://[2a01::1]:47330"), fp);
        Invitation.Code c = Invitation.decode(code);
        check(code.startsWith("CC1-") && c != null && "Chez moi".equals(c.name()) && c.urls().size() == 2
                && fp.toUpperCase().equals(c.fingerprint()), "un code d'aujourd'hui (CC1-), relu");

        String old = "SLT1-" + code.substring("CC1-".length());
        Invitation.Code o = Invitation.decode("  " + old.toLowerCase().substring(0, 5) + old.substring(5) + " \n");
        check(Invitation.looksLike(old) && o != null && "Chez moi".equals(o.name()) && o.urls().equals(c.urls()),
                "un code d'une version d'avant (SLT1-), relu");

        String odd = "CC1-" + Base64.getUrlEncoder().withoutPadding()
                .encodeToString("{\"n\":\"x\",\"u\":[\"file:///etc\",\"javascript:alert(1)\"]}".getBytes(StandardCharsets.UTF_8));
        Invitation.Code bad = Invitation.decode(odd);
        check(bad == null || bad.urls().isEmpty(), "une adresse qui n'est pas http(s) : écartée");
        check(Invitation.decode("CC1-%%%") == null && Invitation.decode("192.168.1.20") == null && !Invitation.looksLike(null),
                "ni un code abîmé, ni une adresse");

        System.out.println(failed == 0 ? "ok     codes d'invitation (CC1-, et SLT1- d'avant)" : "ÉCHEC  codes d'invitation : " + failed + " cas");
        System.exit(failed == 0 ? 0 : 1);
    }

    private static void check(boolean ok, String what) {
        if (!ok) {
            failed++;
            System.out.println("  " + what);
        }
    }
}
