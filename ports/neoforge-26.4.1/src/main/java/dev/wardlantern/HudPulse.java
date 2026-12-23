package dev.wardlantern;

/** Cosmetic client-only pulse: full opacity for 40 ticks, linear fade for 12. */
final class HudPulse {
    enum Mode { AUTO, ALWAYS, OFF;
        static Mode parse(String value) {
            try { return valueOf(value); } catch (IllegalArgumentException ignored) { return AUTO; }
        }
    }
    static final int HOLD = 40, FADE = 12;
    private int start;
    private boolean present;
    void show(int tick) { start = tick; present = true; }
    void reset() { present = false; }
    float alpha(int tick) {
        if (!present) return 0;
        int age = tick - start;
        if (age < 0 || age >= HOLD + FADE) return 0;
        return age < HOLD ? 1f : (HOLD + FADE - age)/(float)FADE;
    }
    static int tint(int argb, float alpha) {
        return argb & 0x00ffffff | (Math.round((argb >>> 24) * Math.max(0, Math.min(1, alpha))) << 24);
    }
}
