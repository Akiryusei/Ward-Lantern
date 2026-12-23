package dev.wardlantern;

import java.util.ArrayList;
import java.util.List;
import java.util.Random;
import net.minecraft.world.phys.Vec3;

/** Precomputed, nested fracture paths in unit surface coordinates. */
final class Fractures {
    record Edge(Vec3 a, Vec3 b, int stage, boolean accent, boolean branch) {}
    private static final List<Edge> ROUND = build(Zone.Shape.DOME);
    private static final List<Edge> SQUARE = build(Zone.Shape.CUBE);

    static List<Edge> mesh(Zone.Shape shape) { return shape == Zone.Shape.DOME ? ROUND : SQUARE; }

    static int stage(int remaining, int total) {
        if (total <= 0 || remaining <= 0 || 4*remaining > 3*total) return 0;
        if (2*remaining > total) return 1;
        return 4*remaining >= total ? 2 : 3;
    }

    private static List<Edge> build(Zone.Shape shape) {
        var edges = new ArrayList<Edge>();
        var random = new Random(4605);
        var zone = new Zone(shape, Vec3.ZERO, 1);
        for (int face=0; face<6; face++) {
            for (int i=0; i<3; i++) {
                double x = (i-1)*.62 + random.nextDouble(-.09,.09);
                double y = (i == 1 ? .26 : i == 0 ? .08 : .48) + random.nextDouble(-.14,.14);
                double a = random.nextDouble(.65, 2.5);
                boolean accent = i == 1;
                // The first scratch remains part of the main split through every stage.
                var tree = new Path(edges, zone, face, random, accent);
                tree.stroke(x, y, a, .19, 1, false);
                tree.stroke(x, y, a + 3.36, .12, 1, false);
                tree.stroke(x, y, a - 1.2, .28, 2, true);
                tree.stroke(x, y, a + 2.8, .42, 2, false);
                tree.stroke(x, y, a + 1.17, .45, 3, true);
                tree.stroke(x, y, a + 3.49, .85, 3, false);
                tree.stroke(x, y, a + .15, .55, 3, false);
            }
        }
        return List.copyOf(edges);
    }

    private record Path(List<Edge> edges, Zone zone, int face, Random random, boolean accent) {
        Vec3 point(double x, double y) {
            Vec3 v = switch (face) {
                case 0 -> new Vec3(1,y,x);
                case 1 -> new Vec3(-1,y,-x);
                case 2 -> new Vec3(-x,y,1);
                case 3 -> new Vec3(x,y,-1);
                case 4 -> new Vec3(x,1,y);
                default -> new Vec3(x,-1,y);
            };
            return zone.surface(v);
        }

        void stroke(double x, double y, double angle, double length, int stage, boolean branch) {
            int steps = Math.max(3, (int)Math.ceil(length/.085));
            Vec3 last = point(x,y);
            for (int j=0; j<steps; j++) {
                double heading = angle + (j%2 == 0 ? 1 : -1)*random.nextDouble(.19,.71);
                x += Math.cos(heading)*length/steps;
                y += Math.sin(heading)*length/steps;
                if (Math.max(Math.abs(x),Math.abs(y)) > 1) return;
                Vec3 next = point(x,y);
                edges.add(new Edge(last,next,stage,accent,branch));
                last = next;
                if (!branch && j == steps/2 && stage == 3)
                    stroke(x,y,angle-1.1,.19,3,true);
            }
        }
    }
}
