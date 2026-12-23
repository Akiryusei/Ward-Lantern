package dev.wardlantern;

/** Repair credit is consumed at most once per server tick per physical stack.
 * The countdown is the existing active-mode credit count, not elapsed wall time.
 */
final class Repair {
    private Repair() {}
    record Progress(int wear, int remaining) {}
    static Progress tick(int wear, int remaining, int interval, boolean active) {
        if (wear <= 0) return new Progress(0,0);
        int credit = active ? 1 : 2;
        remaining = Math.max(1, remaining);
        interval = Math.max(1, interval);
        while (credit >= remaining) {
            credit -= remaining;
            if (--wear == 0) return new Progress(0, 0);
            remaining = interval;
        }
        return new Progress(wear,remaining-credit);
    }

    static boolean permitted(long now, long last, boolean broken, long deadline) {
        return now != last && (!broken || now >= deadline);
    }
}
