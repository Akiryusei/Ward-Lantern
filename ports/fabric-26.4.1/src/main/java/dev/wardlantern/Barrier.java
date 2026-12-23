package dev.wardlantern;

import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.*;
import net.minecraft.world.phys.*;
import net.minecraft.world.entity.projectile.Projectile;
import net.minecraft.world.entity.projectile.arrow.AbstractArrow;
import net.minecraft.world.entity.projectile.throwableitemprojectile.AbstractThrownPotion;
import net.minecraft.core.component.DataComponents;
import net.minecraft.world.item.alchemy.PotionContents;
import net.minecraft.world.effect.MobEffectCategory;
import static dev.wardlantern.WardLantern.WARDS;

/** One server volume for movement, spawn admission and correction after a source moves. */
public final class Barrier {
    private static final double GAP = .08;
    private static final double[] ROUTES = {0, 30, -30, 60, -60, 85, -85};
    private Barrier() {}

    public static void follow(net.minecraft.server.level.ServerPlayer player) {
        WARDS.follow(player);
    }

    static boolean hostile(Projectile shot) {
        if (!shot.isAlive() || !(shot.getOwner() instanceof Mob mob) || !Wards.target(mob)) return false;
        // These are vanilla hostile projectile types; never turn a player's
        // projectile, unknown owner, harmless water or beneficial potion into a hostile shot.
        var type = shot.getType();
        if (shot instanceof AbstractThrownPotion potion &&
                (type == EntityTypes.SPLASH_POTION || type == EntityTypes.LINGERING_POTION)) {
            var effects = potion.getItem().getOrDefault(DataComponents.POTION_CONTENTS, PotionContents.EMPTY);
            boolean harmful = false;
            for (var effect : effects.getAllEffects()) {
                if (effect.getEffect().value().getCategory() != MobEffectCategory.HARMFUL)
                    return false; // mixed potion: use the individual-effect guard instead
                harmful = true;
            }
            return harmful;
        }
        // Keep ordinary arrows under the original no-physics rule. Shulker
        // bullets are deliberately no-physics in vanilla, so don't apply that to them.
        if (type == EntityTypes.ARROW || type == EntityTypes.SPECTRAL_ARROW || type == EntityTypes.TRIDENT)
            return shot instanceof AbstractArrow arrow && !arrow.isNoPhysics();
        return type == EntityTypes.SHULKER_BULLET || type == EntityTypes.FIREBALL ||
                type == EntityTypes.SMALL_FIREBALL || type == EntityTypes.WITHER_SKULL ||
                type == EntityTypes.DRAGON_FIREBALL || type == EntityTypes.BREEZE_WIND_CHARGE ||
                type == EntityTypes.LLAMA_SPIT;
    }

    static int projectileCost(Projectile shot) {
        var type = shot.getType();
        if (type == EntityTypes.WITHER_SKULL || type == EntityTypes.DRAGON_FIREBALL) return 6;
        if (type == EntityTypes.FIREBALL || type == EntityTypes.BREEZE_WIND_CHARGE) return 4;
        return 2;
    }

    public static boolean interceptStep(Projectile shot, HitResult vanillaHit) {
        if (!(shot.level() instanceof ServerLevel) || WARDS.live.isEmpty() || !hostile(shot)) return false;
        Vec3 end = vanillaHit.getType() == HitResult.Type.MISS ?
                shot.position().add(shot.getDeltaMovement()) : vanillaHit.getLocation();
        return intercept(shot, end);
    }

    public static boolean intercept(Projectile shot, Vec3 end) {
        if (!(shot.level() instanceof ServerLevel world) || WARDS.live.isEmpty() || !hostile(shot))
            return false;
        Vec3 start = shot.position();
        double nearest = 1;
        Wards.Field first = null;
        for (var field : WARDS.live) {
            if (!field.present(world)) continue;
            double entry = field.zone().entry(start, end);
            if (entry < nearest) {
                nearest = entry;
                first = field;
            }
        }
        if (first == null) return false;
        Vec3 hit = start.lerp(end, nearest);
        shot.setPos(hit);
        shot.discard();
        first.impact(hit.subtract(first.origin()).normalize(), projectileCost(shot));
        return true;
    }

    public static boolean blocked(ServerLevel world, Mob mob) {
        if (WARDS.live.isEmpty() || !Wards.target(mob)) return false;
        for (var field : WARDS.live) {
            if (field.present(world) && field.overlaps(mob.getBoundingBox())) return true;
        }
        return false;
    }

    // Before vanilla collision resolution, shorten inward moves. The regular collision solver
    // still gets the final say on blocks, steps and floors. No client prediction of ward state.
    public static Vec3 limit(Entity entity, Vec3 motion) {
        if (!(entity instanceof Mob mob) || !(entity.level() instanceof ServerLevel world)
                || WARDS.live.isEmpty() || WARDS.adjusting || !Wards.target(mob)) return motion;
        AABB box = mob.getBoundingBox();
        for (int i = WARDS.live.size() - 1; i >= 0; --i) {
            var field = WARDS.live.get(i);
            if (!field.present(world)) continue;
            Zone zone = field.zone();
            if (!zone.overlaps(box.expandTowards(motion))) continue;
            Vec3 center = zone.center();
            Vec3 n = normal(box, center);
            double inward = motion.dot(n);
            if (zone.overlaps(box)) {
                if (inward < 0) motion = motion.subtract(n.scale(inward));
                continue;
            }
            double stop;
            if (zone.shape() == Zone.Shape.CUBE) {
                stop = zone.cubeEntry(box, motion);
                n = normal(box.move(motion.scale(stop)), center);
            } else {
                if (inward >= -1e-8) continue;
                stop = contact(box, center, zone.radius() * zone.radius(), motion);
            }
            if (stop >= 1 || !field.contact(mob, n)) continue;
            motion = motion.scale(stop);
        }
        return motion;
    }

    private static Vec3 normal(AABB box, Vec3 c) {
        Vec3 nearest = new Vec3(Math.clamp(c.x, box.minX, box.maxX), Math.clamp(c.y, box.minY, box.maxY),
                Math.clamp(c.z, box.minZ, box.maxZ)).subtract(c);
        return nearest.lengthSqr() > 1e-10 ? nearest.normalize() : box.getCenter().subtract(c).normalize();
    }

    // Squared distance to a translating box is convex. A fast step can cross the entire
    // sphere with both endpoints outside, so find its minimum before bisecting entry.
    private static double contact(AABB box, Vec3 c, double r2, Vec3 motion) {
        double lo = 0, hi = 1;
        if (box.move(motion).distanceToSqr(c) >= r2) {
            for (int i = 0; i < 22; i++) {
                double mid = (lo + hi) / 2;
                if (normal(box.move(motion.scale(mid)), c).dot(motion) < 0) lo = mid;
                else hi = mid;
            }
            if (box.move(motion.scale(hi)).distanceToSqr(c) >= r2) return 1;
            lo = 0;
        }
        for (int i = 0; i < 18; ++i) {
            double mid = (lo + hi) / 2;
            if (box.move(motion.scale(mid)).distanceToSqr(c) < r2) hi = mid;
            else lo = mid;
        }
        return lo;
    }

    static void separate(Mob mob, Zone zone) {
        Vec3 center = zone.center();
        Vec3 delta = mob.getBoundingBox().getCenter().subtract(center);
        Vec3 outward = new Vec3(delta.x, 0, delta.z).normalize();
        if (outward.lengthSqr() == 0) outward = new Vec3(0, 0, 1);
        // A single sweep uses small collision-tested steps. Try glancing routes when the
        // radial route is obstructed, never teleport to an unchecked point beyond a wall.
        WARDS.adjusting = true;
        try {
            double goal = zone.radius() + GAP;
            for (int step = 0; step < 48; step++) {
                AABB box = mob.getBoundingBox();
                double before = zone.distanceSquared(box);
                if (before >= goal * goal) break;
                double length = Math.min(.25, Math.max(.035, goal - Math.sqrt(before)));
                Vec3 away = box.getCenter().subtract(center).multiply(1, 0, 1).normalize();
                if (away.lengthSqr() == 0) away = outward;
                boolean moved = false;
                for (double angle : ROUTES) {
                    Vec3 move = away.yRot((float)Math.toRadians(angle)).scale(length);
                    if (mob.noPhysics)
                        move = Entity.collideBoundingBox(mob, move, box, mob.level(), java.util.List.of());
                    Vec3 from = mob.position();
                    mob.move(MoverType.SELF, move);
                    if (mob.position().distanceToSqr(from) > 1e-8) {
                        moved = true;
                        break;
                    }
                }
                if (!moved) break;
            }
            Vec3 v = mob.getDeltaMovement();
            if (v.dot(outward) < 0) mob.setDeltaMovement(v.subtract(outward.scale(v.dot(outward))));
            mob.syncVelocity = true;
        } finally {
            WARDS.adjusting = false;
        }
    }
}
