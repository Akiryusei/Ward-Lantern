package dev.wardlantern;

import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import static dev.wardlantern.Zone.Shape.*;

public final class ZoneTest {
    private static void check(boolean ok) {
        if (!ok) throw new AssertionError();
    }
    private static AABB zombie(double x, double z) {
        return new AABB(x - .3, 6, z - .3, x + .3, 7.95, z + .3);
    }

    private static void contour(Zone zone, java.util.List<AABB> terrain, int minimumSteps) {
        var edges = GroundOutline.build(zone, terrain);
        check(!edges.isEmpty());
        int steps = 0;
        var last = edges.get(edges.size()-1).b();
        double progress = 0;
        for (var edge : edges) {
            var a = edge.a();
            var b = edge.b();
            check(last.distanceTo(a) < 1e-6 && edge.start() == progress && edge.end() > progress);
            if (Math.abs(a.y-b.y) > 1e-7) {
                check(Math.hypot(a.x-b.x, a.z-b.z) < 1e-6);
                steps++;
            }
            for (int i=0; i<=10; ++i) {
                var point = a.lerp(b, i/10.0);
                check((zone.shape() == CUBE ? Zone.maxAxis(point) : point.length()) <= zone.radius()+1e-7);
                for (var box : terrain) check(!box.contains(point));
            }
            last = b;
            progress = edge.end();
        }
        check(Math.abs(progress-1) < 1e-6 && steps >= minimumSteps);
    }

    public static void main(String[] args) {
        PreferencesTest.run();
        GroundOutlineTest.run();
        BlastTest.run();
        CreativeTest.run();
        RepairTest.run();
        StabilityTest.run();
        Vec3 center = new Vec3(.5, 7, .5);
        var dome = new Zone(DOME, center, 3);
        var cube = new Zone(CUBE, center, 3);
        check(!dome.overlaps(zombie(3.2, 3.2)));
        check(cube.overlaps(zombie(3.2, 3.2)));
        for (Zone z : new Zone[]{dome, cube}) {
            var floor = new AABB(-6,-2,-6,6,-1,6);
            contour(z, java.util.List.of(floor), 0);
            var beam = new AABB(-4, .5, -.5, 4, 1.5, .5);
            check(GroundOutline.build(z, java.util.List.of(floor,beam)).stream()
                    .allMatch(e -> e.a().y < -.98 && e.b().y < -.98));
            // A partial platform must show only genuine field/ground intersections.
            GroundOutlineTest.partial(z);
            check(GroundOutline.build(z, java.util.List.of(new AABB(-5,-6,-5,5,-4,5))).isEmpty());
            for (int n=-24; n<=24; ++n) {
                double offset = n/32.0;
                contour(z, java.util.List.of(floor,
                        new AABB(offset,-1,-5,5,-.5,5),
                        new AABB(offset+.5,-.5,-5,5,0,5),
                        new AABB(offset+1,0,-5,5,1,5)), 6);
                contour(z, java.util.List.of(floor, new AABB(1,-1,1,4,0,4)), 2);
            }
            check(z.overlaps(zombie(.5, 3.65)));
            check(!z.overlaps(zombie(.5, 4.1)));
            check(z.section(-3.01) == 0 && z.section(3.01) == 0);
            check(!z.overlaps(zombie(.5, .5).move(0, 4, 0)));
            check(!z.overlaps(zombie(.5, .5).move(0, -4, 0)));
            check(z.overlaps(zombie(.5, .5).move(0, 3.99, 0)));
        }
        check(Math.abs(dome.section(-1) - Math.sqrt(8)) < 1e-8);
        check(cube.section(-1) == 3 && cube.section(-3) == 3);
        var fast = new Vec3(-12, 0, 0);
        check(cube.cubeEntry(zombie(5, 4.1), fast) == 1);
        for (int i = 0; i < 100; ++i) {
            AABB box = zombie(5, -2.7 + .064 * i);
            double t = cube.cubeEntry(box, fast);
            check(t < 1 && !cube.overlaps(box.move(fast.scale(t))));
            check(cube.overlaps(box.move(fast.scale(t + .00001))));
        }
        check(cube.cubeEntry(zombie(5, 5), new Vec3(-6, 0, -6)) < 1);
        check(cube.cubeEntry(zombie(5, 5), new Vec3(-6, 0, 6)) == 1);
        for (Tier tier : Tier.values()) {
            for (int tick = 0; tick < tier.period; tick++) {
                check(tier.encode(tick) < 200);
                check(tier.decode(tier.encode(tick)) == tick);
            }
            for (int old = 0; old < 200; old++) {
                int ticks = tier.decode(old);
                check(ticks >= 0 && ticks < tier.period);
                check(Math.abs(ticks - old * tier.period / 200.0) < 1);
            }
            for (var shape : Zone.Shape.values()) {
                var zone = new Zone(shape, center, tier.radius);
                for (int i = -600; i <= 600; i++) {
                    double y = i / 100.0;
                    double w = GroundOutline.width(zone, y);
                    if (Math.abs(y) > tier.radius || y + .012 > tier.radius) check(w == 0);
                    if (w > 0) check(w <= zone.section(y) && w <= zone.section(y + .012));
                }
            }
        }
        check(Tier.NETHERITE.strength >= 2 * Tier.BASE.strength);
        System.out.println("Zone, terrain and fuel migration checks passed");
    }
}
