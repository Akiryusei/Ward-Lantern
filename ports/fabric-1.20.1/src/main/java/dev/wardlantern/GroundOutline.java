package dev.wardlantern;

import java.util.*;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.core.BlockPos;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

/** Walk the outside of the supported footprint. All coordinates are local to the ward. */
final class GroundOutline {
    record Edge(Vec3 a, Vec3 b, double start, double end) {}
    private static final double LIFT = .012, FACE = .004, EPS = 1e-8;
    private Zone previous;
    private List<Edge> edges = List.of();
    private int refresh;
    private ClientLevel sampledLevel;
    private BlockPos sampledMin, sampledMax;
    private List<AABB> sampledBoxes = List.of();
    private int sampleUntil;

    private static boolean contained(BlockPos min, BlockPos max, BlockPos outerMin, BlockPos outerMax) {
        return min.getX() >= outerMin.getX() && min.getY() >= outerMin.getY()
                && min.getZ() >= outerMin.getZ() && max.getX() <= outerMax.getX()
                && max.getY() <= outerMax.getY() && max.getZ() <= outerMax.getZ();
    }

    List<Edge> sample(ClientLevel level, Zone zone, int tick) {
        if (level == sampledLevel && zone.equals(previous) && tick < refresh) return edges;
        Vec3 c = zone.center();
        double r = zone.radius() + FACE;
        var min = BlockPos.containing(c.x - r, c.y - r - 1, c.z - r);
        var max = BlockPos.containing(c.x + r, c.y + r, c.z + r);
        // Keep a small world-space collision cache rather than rescan every frame
        // as the interpolated carrier position changes. Never reuse stale world data.
        if (sampledLevel != level || tick >= sampleUntil || sampledMin == null
                || !contained(min,max,sampledMin,sampledMax)) {
            sampledLevel = level;
            sampledMin = min.offset(-1,-1,-1);
            sampledMax = max.offset(1,1,1);
            sampleUntil = tick + 5;
            List<AABB> worldBoxes = new ArrayList<>();
            for (BlockPos pos : BlockPos.betweenClosed(sampledMin, sampledMax)) {
                if (!level.hasChunkAt(pos)) continue;
                var state = level.getBlockState(pos);
                if (state.isAir()) continue;
                double x = pos.getX(), y = pos.getY(), z = pos.getZ();
                state.getCollisionShape(level, pos).forAllBoxes((x0, y0, z0, x1, y1, z1) ->
                        worldBoxes.add(new AABB(x+x0, y+y0, z+z0, x+x1, y+y1, z+z1)));
            }
            sampledBoxes = List.copyOf(worldBoxes);
        }
        List<AABB> boxes = new ArrayList<>();
        for (var b : sampledBoxes) {
            if (b.maxX < c.x-r || b.minX > c.x+r || b.maxZ < c.z-r || b.minZ > c.z+r
                    || b.maxY < c.y-r-1 || b.minY > c.y+r) continue;
            boxes.add(b.move(-c.x,-c.y,-c.z));
        }
        previous = zone;
        refresh = sampleUntil;
        return edges = build(zone, boxes);
    }

    static double width(Zone zone, double h) {
        return Math.min(zone.section(h), zone.section(h + LIFT));
    }

    // Split at actual collision bounds (including stair treads). A small
    // horizontal clearance keeps the riser on the exposed side of the face.
    static List<Edge> build(Zone zone, List<AABB> boxes) {
        double r = zone.radius();
        var xs = new TreeSet<>(List.of(-r, r));
        var zs = new TreeSet<>(List.of(-r, r));
        for (var b : boxes) {
            xs.add(Compat.clamp(b.minX - FACE, -r, r)); xs.add(Compat.clamp(b.maxX + FACE, -r, r));
            zs.add(Compat.clamp(b.minZ - FACE, -r, r)); zs.add(Compat.clamp(b.maxZ + FACE, -r, r));
        }
        double[] x = xs.stream().mapToDouble(Double::doubleValue).toArray();
        double[] z = zs.stream().mapToDouble(Double::doubleValue).toArray();
        double[][] top = new double[x.length+1][z.length+1];
        for (var row : top) Arrays.fill(row, Double.NEGATIVE_INFINITY);
        // Follow the floor under an overhead ceiling, but climb connected steps.
        boxes = new ArrayList<>(boxes);
        boxes.sort(Comparator.comparingDouble(b -> b.minY));
        for (var b : boxes) {
            int i0 = Arrays.binarySearch(x, Compat.clamp(b.minX - FACE, -r, r));
            int i1 = Arrays.binarySearch(x, Compat.clamp(b.maxX + FACE, -r, r));
            int j0 = Arrays.binarySearch(z, Compat.clamp(b.minZ - FACE, -r, r));
            int j1 = Arrays.binarySearch(z, Compat.clamp(b.maxZ + FACE, -r, r));
            for (int i = i0+1; i <= i1; i++) for (int j = j0+1; j <= j1; j++) {
                double floor = top[i][j];
                if (b.minY > (Double.isFinite(floor) ? floor + .5 : 0)) continue;
                top[i][j] = Math.max(top[i][j], b.maxY);
            }
        }
        List<Segment> boundary = new ArrayList<>();
        var heights = new HashSet<Double>();
        for (int i = 1; i <= x.length; i++) for (int j = 1; j <= z.length; j++) {
            double h = top[i][j];
            if (width(zone, h) > 0) heights.add(h);
            if (zone.shape() == Zone.Shape.DOME && j < z.length && h != top[i-1][j])
                seam(boundary, zone, true, x[i-1], z[j-1], z[j], top[i-1][j], h);
            if (zone.shape() == Zone.Shape.DOME && i < x.length && h != top[i][j-1])
                seam(boundary, zone, false, z[j-1], x[i-1], x[i], h, top[i][j-1]);
        }
        if (zone.shape() == Zone.Shape.DOME)
            for (double h : heights) arcs(boundary, width(zone, h), h, x, z, top);
        else cube(boundary, zone, x, z, top);
        return walk(boundary);
    }

    // Trace only the true cube face/terrain intersections. A wall or a pit
    // inside the cube is not another ward boundary, even when it interrupts
    // support at the edge. Gaps remain gaps instead of forming inward U turns.
    private static void cube(List<Segment> out, Zone zone, double[] x, double[] z, double[][] top) {
        double r = zone.radius();
        for (int j=1; j<z.length; j++) {
            double left = top[1][j], right = top[x.length-1][j];
            if (width(zone,left)>0) out.add(new Segment(new Vec3(-r,left+LIFT,z[j]),new Vec3(-r,left+LIFT,z[j-1])));
            if (width(zone,right)>0) out.add(new Segment(new Vec3(r,right+LIFT,z[j-1]),new Vec3(r,right+LIFT,z[j])));
        }
        for (int i=1; i<x.length; i++) {
            double near = top[i][1], far = top[i][z.length-1];
            if (width(zone,near)>0) out.add(new Segment(new Vec3(x[i-1],near+LIFT,-r),new Vec3(x[i],near+LIFT,-r)));
            if (width(zone,far)>0) out.add(new Segment(new Vec3(x[i],far+LIFT,r),new Vec3(x[i-1],far+LIFT,r)));
        }
    }

    // A dome has a different reach on each tread. Keep only the difference
    // along the shared edge, so no internal grid or diagonal bridge survives.
    private static double reach(Zone zone, double h, double offset) {
        double w = width(zone, h);
        return zone.shape() == Zone.Shape.CUBE ? w : Math.sqrt(Math.max(0, w*w - offset*offset));
    }

    private static void seam(List<Segment> out, Zone zone, boolean alongZ, double at,
                             double lo, double hi, double left, double right) {
        // An unsupported or wall-occluded cell has no valid intersection.
        // Never fake a detour around that cell along an interior grid edge.
        if (width(zone,left) <= 0 || width(zone,right) <= 0) return;
        double a = reach(zone, left, at), b = reach(zone, right, at);
        if (Math.abs(a-b) < EPS) return;
        double outer = Math.max(a,b), inner = Math.min(a,b);
        double y = (a > b ? left : right) + LIFT;
        for (int sign : new int[]{-1, 1}) {
            double u = Math.max(lo, sign < 0 ? -outer : inner);
            double v = Math.min(hi, sign < 0 ? -inner : outer);
            if (v-u < EPS) continue;
            Vec3 p = alongZ ? new Vec3(at,y,u) : new Vec3(u,y,at);
            Vec3 q = alongZ ? new Vec3(at,y,v) : new Vec3(v,y,at);
            out.add(a > b ? new Segment(p,q) : new Segment(q,p));
        }
    }

    // Cut at every cell crossing before tessellating. Each chord lies in
    // one convex support rectangle and inside the true spherical section.
    private static void arcs(List<Segment> out, double w, double h, double[] x, double[] z, double[][] top) {
        var cuts = new TreeSet<Double>();
        int count = Math.max(32, (int)Math.ceil(w*42));
        for (int i=0; i<=count; i++) cuts.add(2*Math.PI*i/count);
        for (double v : x) if (Math.abs(v) < w) {
            double a = Math.acos(v/w);
            cuts.add(a); cuts.add(2*Math.PI-a);
        }
        for (double v : z) if (Math.abs(v) < w) {
            double a = Math.asin(v/w);
            cuts.add(a < 0 ? a + 2*Math.PI : a); cuts.add(Math.PI-a);
        }
        double prev = 0;
        for (double a : cuts) {
            if (a-prev < EPS) continue;
            double mid = (prev+a)/2;
            int i = -1-Arrays.binarySearch(x, w*Math.cos(mid));
            int j = -1-Arrays.binarySearch(z, w*Math.sin(mid));
            if (i >= 0 && j >= 0 && top[i][j] == h)
                out.add(new Segment(new Vec3(w*Math.cos(prev),h+LIFT,w*Math.sin(prev)),
                                    new Vec3(w*Math.cos(a),h+LIFT,w*Math.sin(a))));
            prev = a;
        }
    }

    private record Segment(Vec3 a, Vec3 b) {}
    private record Point(long x, long z) {
        Point(Vec3 p) { this(Math.round(p.x/EPS), Math.round(p.z/EPS)); }
    }

    // Join only coincident plan endpoints. Partial paths are legitimate on
    // ledges/walls/holes. Discarding non-closed paths makes the entire outline
    // vanish intermittently whenever one terrain section becomes unavailable.
    private static List<Edge> walk(List<Segment> segments) {
        Map<Point,Deque<Segment>> next = new HashMap<>();
        Map<Point,Point> keys = new HashMap<>();
        Map<Segment,Point> starts = new HashMap<>(), ends = new HashMap<>();
        Map<Point,Integer> incoming = new HashMap<>();
        for (var s : segments) {
            var a = canonical(keys,s.a);
            var b = canonical(keys,s.b);
            if (a.equals(b)) continue;
            starts.put(s,a); ends.put(s,b);
            next.computeIfAbsent(a,k -> new ArrayDeque<>()).add(s);
            incoming.merge(b,1,Integer::sum);
        }
        List<Segment> ordered = new ArrayList<>();
        // Start open chains before closed loops to avoid incorrectly breaking
        // a real riser. Keep direction clockwise as much as possible.
        var candidates = new ArrayList<>(starts.keySet());
        candidates.sort(Comparator.comparingInt((Segment s) -> incoming.getOrDefault(starts.get(s),0)==0 ? 0 : 1)
                .thenComparingDouble(s -> (Math.atan2(s.a.z,s.a.x)+2*Math.PI)%(2*Math.PI))
                .thenComparingDouble(s -> s.a.y)
                .thenComparingDouble(s -> s.a.x).thenComparingDouble(s -> s.a.z));
        for (var first : candidates) {
            if (!next.get(starts.get(first)).remove(first)) continue;
            List<Segment> chain = new ArrayList<>();
            double area = 0;
            boolean closed = false;
            Segment s = first;
            while (true) {
                chain.add(s);
                area += s.a.x*s.b.z - s.b.x*s.a.z;
                Point dest = ends.get(s);
                closed = dest.equals(starts.get(first));
                var following = next.get(dest);
                if (!closed && (following == null || following.isEmpty())) break;
                // At a shared corner prefer the continuation at the same
                // height. Across a real step connect vertically only.
                double lastY = s.b.y;
                Segment chosen = closed ? first : following.stream().min(
                        Comparator.comparingDouble(t -> Math.abs(t.a.y-lastY))).orElseThrow();
                if (s.b.distanceTo(chosen.a) > EPS) chain.add(new Segment(s.b,chosen.a));
                if (closed) break;
                following.remove(chosen);
                s = chosen;
            }
            // Clockwise exterior loops and interrupted paths are genuine
            // boundaries. A closed counterclockwise ring is an interior hole.
            if (!closed || area > EPS) ordered.addAll(chain);
        }
        double length = ordered.stream().mapToDouble(s -> s.a.distanceTo(s.b)).sum();
        if (length <= EPS) return List.of();
        List<Edge> result = new ArrayList<>(ordered.size());
        double d = 0;
        for (var s : ordered) {
            double end = d + s.a.distanceTo(s.b);
            if (end > d) result.add(new Edge(s.a,s.b,d/length,end/length));
            d = end;
        }
        return List.copyOf(result);
    }

    private static Point canonical(Map<Point,Point> keys, Vec3 point) {
        Point p = new Point(point);
        for (int dx=-1; dx<=1; ++dx) for (int dz=-1; dz<=1; ++dz) {
            Point match = keys.get(new Point(p.x+dx,p.z+dz));
            if (match != null) return match;
        }
        keys.put(p,p);
        return p;
    }
}
