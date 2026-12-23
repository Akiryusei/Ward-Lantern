package dev.wardlantern;

/** Pure timing and trigger policy for the temporary integrity readout. */
final class IntegrityNotice {
    static final int HOLD = 40, FADE = 12, DURATION = HOLD + FADE;
    static String label(String cue, int prior, int value) {
        return switch(cue) {
            case "HIT" -> "Ward integrity";
            case "BREAK" -> "Ward broken";
            case "REFILL" -> "Amethyst refilled";
            case "SYNC" -> prior >= 0 && value > prior ? "Ward repaired" : null;
            default -> null;
        };
    }
    static int opacity(int now, int expiry) {
        return Math.max(0,Math.min(255,255*(expiry-now)/FADE));
    }
    static int tint(int argb, int opacity) {
        return (argb & 0x00ffffff) | (((argb >>> 24)*opacity/255)<<24);
    }
}
