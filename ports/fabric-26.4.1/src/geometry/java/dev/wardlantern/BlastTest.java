package dev.wardlantern;

import java.util.*;
import net.minecraft.world.phys.Vec3;

final class BlastTest {
    private static void check(boolean ok) {
        if (!ok) throw new AssertionError("blast scope");
    }

    static void run() {
        for (Zone.Shape shape : Zone.Shape.values()) {
            var a = new Object();
            var b = new Object();
            List<BlastShield.Cover<Object>> both = List.of(
                    new BlastShield.Cover<>(new Zone(shape,new Vec3(0,0,0),3),a),
                    new BlastShield.Cover<>(new Zone(shape,new Vec3(2,0,0),3),b));
            List<Object> charged = new ArrayList<>();
            var scope = new BlastShield.Scope<>(new Vec3(-6,0,0),both,(ward,n) -> {
                check(n.x < -.999);
                charged.add(ward);
            });
            // Blocks, victims and fire candidates all share the same explosion ledger.
            check(!scope.protects(new Vec3(-4,0,0)));
            check(!scope.protects(new Vec3(-3,0,0)));
            for (int i=0;i<1000;i++) check(scope.protects(new Vec3(0,0,0)));
            check(charged.equals(List.of(a)));
            // Target is outside A but inside B; A does not block the outside.
            for (int i=0;i<1000;i++) check(scope.protects(new Vec3(4,0,0)));
            check(charged.equals(List.of(a,b)));
            check(!scope.protects(new Vec3(9,0,0)));
            // New blast: fresh ledger, source inside A; A cannot contain its own blast.
            charged.clear();
            var inside = new BlastShield.Scope<>(new Vec3(-2,0,0),both,(ward,n) -> charged.add(ward));
            check(!inside.protects(new Vec3(-1.5,0,0)));
            check(inside.protects(new Vec3(2,0,0)));
            check(charged.equals(List.of(b)));
            // Removed, disabled or broken ward omitted from the next snapshot.
            var stopped = new BlastShield.Scope<Object>(new Vec3(-6,0,0),List.of(),(ward,n) -> {
                throw new AssertionError("no live ward");
            });
            check(!stopped.protects(Vec3.ZERO));
            // An explosion that starts within every applicable ward is vanilla.
            var internal = new BlastShield.Scope<>(Vec3.ZERO,both,(ward,n) -> {
                throw new AssertionError("origin inside");
            });
            check(!internal.protects(new Vec3(1,0,0)));
        }
        var diagonal = new Vec3(2.5,0,2.5);
        var source = new Vec3(9,0,9);
        for (Zone.Shape shape: Zone.Shape.values()) {
            var field = new BlastShield.Cover<>(new Zone(shape,Vec3.ZERO,3),new Object());
            var scope = new BlastShield.Scope<>(source,List.of(field),(ward,n)->{});
            check(scope.protects(diagonal)==(shape==Zone.Shape.CUBE));
        }
        System.out.println("PASS: external blast, strict block/entity center, once per ward, overlap, off and inside origin");
    }
}
