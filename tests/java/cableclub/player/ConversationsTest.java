package cableclub.player;

/**
 * The conversations counted from the presence in the game (event « tally »): one stretch of dialogue is one
 * conversation, a box that comes back within a second of the game is the same one, the other states count nothing.
 */
public final class ConversationsTest {

    private static int failed;

    public static void main(String[] args) {
        Conversations c = new Conversations();
        check(c.take() == 0, "rien au départ");

        // one talk of three boxes, the presence missing a reading between two of them
        long f = 100;
        for (int i = 0; i < 90; i++) {
            c.feed(i == 40 ? "free" : "dialogue", f++);
        }
        c.feed("free", f++);
        check(c.take() == 1, "une conversation de plusieurs boîtes : une seule");
        check(c.take() == 0, "déjà envoyée");

        // the next box comes back within a second: the same talk; after a longer walk, another one
        f = f - 2 + Conversations.GAP_FRAMES; // the last box was 2 images ago
        c.feed("dialogue", f);
        check(c.take() == 0, "une boîte qui revient dans la seconde : la même conversation");
        f += Conversations.GAP_FRAMES + 1;
        c.feed("dialogue", f);
        f += 5 * Conversations.GAP_FRAMES;
        c.feed("dialogue", f);
        check(c.take() == 2, "deux conversations éloignées : deux");

        // a battle, a menu, an unknown state: no conversation
        for (String s : new String[]{"battle", "busy", "free", null}) {
            f += 1000;
            c.feed(s, f);
        }
        check(c.take() == 0, "combat, menu, carte, état inconnu : aucune conversation");

        System.out.println(failed == 0 ? "ok     conversations (présence en jeu)" : "ÉCHEC  conversations : " + failed + " cas");
        System.exit(failed == 0 ? 0 : 1);
    }

    private static void check(boolean ok, String what) {
        if (!ok) {
            failed++;
            System.out.println("  " + what);
        }
    }
}
