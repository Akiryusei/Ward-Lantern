package dev.wardlantern;

import java.util.*;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

final class GroundOutlineTest {
    private static void check(boolean ok, String what) {
        if (!ok) throw new AssertionError(what);
    }
    private static final double TOL = 1e-6;
    private static final AABB FLOOR = new AABB(-6,-2,-6,6,-1,6);
    static void partial(Zone zone) {
        var platform = new AABB(-6,-2,-6,1,-1,6);
        var edges = GroundOutline.build(zone,List.of(platform));
        check(!edges.isEmpty(), "partial floor disappears");
        for (var edge : edges) {
            for (var p : new Vec3[]{edge.a(),edge.b()}) {
                check(p.x <= 1.004+TOL,"line exceeds support");
                check(surface(zone,p), "invented inward edge on a partial floor");
            }
        }
        check(edges.get(edges.size()-1).b().distanceTo(edges.get(0).a())>TOL, "expected open contour on partial floor");
    }

    private static boolean surface(Zone zone,Vec3 p) {
        double radial = zone.shape()==Zone.Shape.CUBE ? Math.max(Math.abs(p.x), Math.abs(p.z)) : Math.hypot(p.x,p.z);
        double width = GroundOutline.width(zone,p.y-.012);
        return Math.abs(radial-width)<TOL;
    }

    static void run() {
        for (var shape : Zone.Shape.values()) {
            var zone = new Zone(shape,Vec3.ZERO,3);
            // Wall reaches beyond the top of the protected volume and crosses
            // two outer faces. No actual ward boundary exists along the inner wall.
            var wall = new AABB(1,-1,1,6,6,2);
            var corner = new AABB(2,-1,-6,6,6,-2);
            for (var obstacle : List.of(wall,corner)) {
                var terrain = List.of(FLOOR,obstacle);
                var edges=GroundOutline.build(zone,terrain);
                check(!edges.isEmpty(),"wall erases all boundary");
                for (var edge:edges) {
                    check(surface(zone,edge.a())&&surface(zone,edge.b()),"phantom inward U at tall wall");
                    for(int i=0;i<=5;i++) {
                        Vec3 v=edge.a().lerp(edge.b(),i*.2);
                        check(!obstacle.contains(v),"line inside opaque wall");
                    }
                }
            }
            partial(zone);
            // Moving-center regression: steps, slab lips, high corner and
            // unoccupied region crossing sub-block and exact block boundaries.
            Random rng = new Random(4808);
            for(int n=0;n<240;n++) {
                double x=(n%32)*.0625, y=rng.nextInt(9)*.0625, z=rng.nextDouble()*.31;
                var terrain=List.of(FLOOR.move(-x,-y,-z),
                        new AABB(1,-1,1,2,-.5,4).move(-x,-y,-z),
                        new AABB(2,-1,1,3,6,4).move(-x,-y,-z));
                var edges=GroundOutline.build(zone,terrain);
                check(!edges.isEmpty(),"visible contour disappears as center moves");
                for(var edge:edges) for(int i=0;i<=4;i++) {
                    var p=edge.a().lerp(edge.b(),i*.25);
                    check((shape==Zone.Shape.CUBE?Zone.maxAxis(p):p.length())<=zone.radius()+TOL,"line outside ward");
                    for(var b:terrain) check(!b.contains(p),"line occluded inside a collision box");
                    if(shape==Zone.Shape.CUBE)
                        check(Math.abs(Math.max(Math.abs(p.x),Math.abs(p.z))-zone.radius())<TOL,
                            "cube floor line deviates inward at step or corner");
                }
            }
        }
        System.out.println("PASS: outer field intersections, open wall/pit gaps, moving sub-block corners, supported treads (480 paths)");
    }
}
