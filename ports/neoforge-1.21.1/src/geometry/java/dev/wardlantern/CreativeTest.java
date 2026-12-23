package dev.wardlantern;

/** Verify the complete Creative authorization truth table without game or network. */
final class CreativeTest {
    static void run() {
        for (int mask=0;mask<8;mask++) {
            boolean current=(mask&1)!=0, eligible=(mask&2)!=0, mode=(mask&4)!=0;
            if (RequestRules.mayUseInfinite(current, eligible, mode)!=(mask==7))
                throw new AssertionError("Infinite authority mask "+mask);
        }
        System.out.println("PASS: creative authority requires connected, eligible Creative player (8 combinations)");
    }
}
