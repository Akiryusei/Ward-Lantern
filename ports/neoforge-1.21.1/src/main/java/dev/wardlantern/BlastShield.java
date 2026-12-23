package dev.wardlantern;

import java.util.ArrayList;
import java.util.IdentityHashMap;
import java.util.List;
import java.util.Set;
import java.util.function.BiConsumer;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.Entity;
import net.neoforged.neoforge.event.level.ExplosionEvent;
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

    public static void detonate(ExplosionEvent.Detonate event){
        if(!(event.getLevel() instanceof ServerLevel world)) return;
        var blast=event.getExplosion();
        List<Cover<Wards.Field>> active=new ArrayList<>();
        if(blast.radius()>0) for(var field:WARDS.live)if(field.present(world))active.add(new Cover<>(field.zone(),field));
        Scope<Wards.Field> scope=new Scope<>(blast.center(),active,(field,normal)->field.impact(normal,IMPACT_COST));
        if(scope.fields.isEmpty())return;
        double reach=2d*blast.radius();
        event.getAffectedEntities().removeIf(entity->entity.distanceToSqr(scope.center)<=reach*reach&&scope.protects(entity.getBoundingBox().getCenter()));
        event.getAffectedBlocks().removeIf(pos->scope.protects(Vec3.atCenterOf(pos)));
    }
}
