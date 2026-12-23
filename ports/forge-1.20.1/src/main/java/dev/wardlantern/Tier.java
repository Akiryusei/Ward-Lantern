package dev.wardlantern;

/** Radius in blocks, integrity points and seconds per unit at 20 TPS. */
enum Tier {
    BASE(3, 12, 4),
    GOLD(3, 16, 5),
    DIAMOND(4, 24, 6),
    NETHERITE(5, 36, 7);

    static final int SCALE = 200; // 0.4.2 elapsed is a fraction of 200 ticks
    final int radius, strength, period;

    Tier(int radius, int strength, int seconds) {
        this.radius = radius;
        this.strength = strength;
        period = seconds * 20;
        if (period <= 0 || period > SCALE) throw new IllegalArgumentException("Invalid fuel period");
    }

    // Round up on save and down on load. Every native tick round-trips,
    // even after repeated toggles, without changing the saved component format.
    int encode(int ticks) { return Compat.ceilDiv(ticks * SCALE, period); }
    int decode(int saved) { return saved * period / SCALE; }
}
