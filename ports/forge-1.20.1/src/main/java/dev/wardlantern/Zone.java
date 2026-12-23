package dev.wardlantern;

import net.minecraft.world.phys.*;

/** Radius is the sphere radius or the world-aligned cube half-extent.
 * Tangency is clear. A mob is inside once any part of its box enters. */
record Zone(Shape shape, Vec3 center, int radius) {
    enum Shape { DOME, CUBE }

    double distanceSquared(AABB b) {
        if (shape == Shape.DOME) return b.distanceToSqr(center);
        double x = Math.max(b.minX - center.x, center.x - b.maxX);
        double y = Math.max(b.minY - center.y, center.y - b.maxY);
        double z = Math.max(b.minZ - center.z, center.z - b.maxZ);
        double d = Math.max(0, Math.max(x, Math.max(y, z)));
        return d * d;
    }

    boolean overlaps(AABB b) { return distanceSquared(b) < radius * radius; }

    boolean contains(Vec3 point) {
        Vec3 v = point.subtract(center);
        return shape == Shape.CUBE ? maxAxis(v) < radius : v.lengthSqr() < radius * radius;
    }

    // Fraction of this swept segment at first entry. The open interior
    // excludes tangents, hits from within and travel along a Cube face.
    double entry(Vec3 from, Vec3 end) {
        if (contains(from)) return 1;
        Vec3 motion = end.subtract(from);
        if (shape == Shape.CUBE) return cubeEntry(new AABB(from, from), motion, 0);
        Vec3 offset = from.subtract(center);
        double b = offset.dot(motion);
        double c = offset.lengthSqr() - radius * radius;
        double disc = b*b - motion.lengthSqr()*c;
        if (b >= 0 || disc <= 0) return 1;
        return Math.min(1, c / (Math.sqrt(disc) - b));
    }

    // Half-width at a terrain surface, in local coordinates.
    double section(double h) {
        if (Math.abs(h) > radius) return 0;
        return shape == Shape.CUBE ? radius : Math.sqrt(radius * radius - h * h);
    }

    static double maxAxis(Vec3 v) {
        return Math.max(Math.abs(v.x), Math.max(Math.abs(v.y), Math.abs(v.z)));
    }

    Vec3 surface(Vec3 direction) {
        double d = shape == Shape.CUBE ? maxAxis(direction) : direction.length();
        return d == 0 ? Vec3.ZERO : direction.scale(radius / d);
    }

    // Intersect the three open time intervals for overlap along each axis.
    // Includes fast crossings with both endpoints outside and excludes grazes.
    double cubeEntry(AABB b, Vec3 motion) {
        return cubeEntry(b, motion, 1e-8);
    }

    private double cubeEntry(AABB b, Vec3 motion, double margin) {
        double enter = 0, exit = 1;
        for (var axis : net.minecraft.core.Direction.Axis.values()) {
            double v = motion.get(axis);
            double near = center.get(axis) - radius - b.max(axis);
            double far = center.get(axis) + radius - b.min(axis);
            if (v == 0) {
                if (near >= 0 || far <= 0) return 1;
            } else {
                enter = Math.max(enter, (v > 0 ? near : far) / v);
                exit = Math.min(exit, (v > 0 ? far : near) / v);
            }
            if (enter >= exit) return 1;
        }
        return Math.max(0, enter - margin);
    }
}
