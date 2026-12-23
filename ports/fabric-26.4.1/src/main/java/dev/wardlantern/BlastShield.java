package dev.wardlantern;

import java.util.ArrayList;
import java.util.IdentityHashMap;
import java.util.List;
import java.util.Set;
import java.util.function.BiConsumer;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.ServerExplosion;
import net.minecraft.world.phys.Vec3;
import static dev.wardlantern.WardLantern.WARDS;

/** One server explosion has one immutable field snapshot and one billing ledger.
 * Outside the protected volume every vanilla target decision is untouched. */
public final class BlastShield {
    static final int IMPACT_COST = 6;
    record Cover<T>(Zone zone, T ward) {}

    /** One claim per ward in one explosion, with no global or cross-tick state. */
    static final class Scope<T> {
        final Vec3 center;
        final List<Cover<T>> fields;
        final Set<T> charged = java.util.Collections.newSetFromMap(new IdentityHashMap<>());
        final BiConsumer<T,Vec3> impact;

        Scope(Vec3 center, List<Cover<T>> fields, BiConsumer<T,Vec3> impact) {
            this.center = center;
            this.fields = fields.stream().filter(f -> !f.zone.contains(center)).toList();
            this.impact = impact;
        }

        boolean protects(Vec3 target) {
            double nearest = 1;
            Cover<T> selected = null;
            for (var field : fields) {
                if (!field.zone.contains(target)) continue;
                double t = field.zone.entry(center,target);
                if (t >= nearest) continue;
                nearest = t;
                selected = field;
            }
            if (selected == null) return false;
            if (charged.add(selected.ward)) {
                Vec3 crossing = center.lerp(target, nearest);
                Vec3 normal = crossing.subtract(selected.zone.center()).normalize();
                impact.accept(selected.ward,normal);
            }
            // Even the breaking blow is intercepted for this explosion alone.
            // A new explosion takes a fresh snapshot of still-present fields.
            return true;
        }
    }

    private final ServerExplosion blast;
    private final Scope<Wards.Field> scope;

    private BlastShield(ServerExplosion blast, Scope<Wards.Field> scope) {
        this.blast = blast;
        this.scope = scope;
    }

    public static BlastShield begin(ServerExplosion blast) {
        List<Cover<Wards.Field>> active = new ArrayList<>();
        if (blast.radius() > 0) {
            ServerLevel world = blast.level();
            for (var field : WARDS.live) {
                if (!field.present(world)) continue;
                active.add(new Cover<>(field.zone(),field));
            }
        }
        return new BlastShield(blast, new Scope<>(blast.center(), active,
                (field,normal) -> field.impact(normal,IMPACT_COST)));
    }

    public List<BlockPos> blocks(List<BlockPos> original) {
        if (scope.fields.isEmpty() || original.isEmpty()) return original;
        // The input is the actual vanilla blast ray result, including fire
        // candidates. Remove only protected cell centers, never alter rays,
        // block resistance, block interaction policy or outside destruction.
        List<BlockPos> remaining = new ArrayList<>(original.size());
        for (BlockPos pos : original)
            if (!scope.protects(Vec3.atCenterOf(pos))) remaining.add(pos);
        return remaining;
    }

    public boolean protects(Entity entity) {
        if (scope.fields.isEmpty()) return false;
        double reach = 2.0 * blast.radius();
        // Vanilla calls ignoreExplosion before checking spherical range.
        // Match that range before charging the field; the broad AABB
        // entity query contains out-of-range candidates.
        if (entity.distanceToSqr(scope.center) > reach*reach) return false;
        return scope.protects(entity.getBoundingBox().getCenter());
    }
}
