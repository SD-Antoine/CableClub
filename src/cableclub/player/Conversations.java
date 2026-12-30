package cableclub.player;

/**
 * The conversations of the player, counted from the presence in the game (status « dialogue »: a text box over the map,
 * people, signs and objects alike). One conversation is one stretch of dialogue: the boxes of one talk, and a box that
 * goes away for less than {@link #GAP_FRAMES} images (the next box, a picture that misses one reading) are the same
 * conversation. Counted in images of the game, not in real time: fast-forward does not merge two talks. Sent to the
 * server with the time played (event « tally »).
 */
final class Conversations {

    /** A dialogue that comes back within this many images (a second of the game) is the same conversation. */
    static final long GAP_FRAMES = 60;

    /** The image a text box was last seen on, Long.MIN_VALUE: never. */
    private long lastDialogue = Long.MIN_VALUE;
    private long counted;

    /** One reading of the presence on image {@code frame} of the game ({@code status} null: unknown). */
    synchronized void feed(String status, long frame) {
        if (!"dialogue".equals(status)) {
            return;
        }
        if (lastDialogue == Long.MIN_VALUE || frame - lastDialogue > GAP_FRAMES) {
            counted++;
        }
        lastDialogue = frame;
    }

    /** The conversations counted since the last call. */
    synchronized long take() {
        long n = counted;
        counted = 0;
        return n;
    }
}
