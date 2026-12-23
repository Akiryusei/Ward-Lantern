package dev.wardlantern;

import java.util.ArrayList;
import java.util.List;
import java.util.WeakHashMap;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.effect.MobEffect;
import net.minecraft.world.effect.MobEffectCategory;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.phys.Vec3;
import static dev.wardlantern.WardLantern.WARDS;

/** Narrow vanilla attack guards. No generic damage/status cancellation. */
public final class AttackGuard {
    private AttackGuard() {}
    private record Cross(Wards.Field field, Zone zone, double time) {}
    private static Vec3 protectedPoint(ServerPlayer player) { return WardLantern.center(player.position()); }
    private static boolean eligible(LivingEntity victim, Entity owner) {
        return victim instanceof ServerPlayer player && Wards.eligible(player)
                && owner instanceof Mob mob && Wards.target(mob);
    }

    private static Cross crossing(ServerLevel level, Vec3 from, Vec3 to) {
        Cross best = null;
        for (var field : WARDS.live) {
            if (!field.present(level)) continue;
            Zone zone = field.zone();
            if (!zone.contains(to)) continue;
            double t = zone.entry(from, to);
            if (t < 1 && (best == null || t < best.time)) best = new Cross(field, zone, t);
        }
        return best;
    }

    /** Vanilla draws one sonic ring per block and adds 7 to floor(range).
     * For an intercepted beam retain only rings strictly before the first boundary.
     * This preview never charges a second time. A particle's sprite may straddle its origin. */
    public static int sonicVisualFloor(int original,net.minecraft.world.entity.monster.warden.Warden owner,
                                       ServerLevel level,LivingEntity target){
        if(!eligible(target,owner))return original;
        Vec3 from=owner.position().add(owner.getAttachments().get(net.minecraft.world.entity.EntityAttachment.WARDEN_CHEST,0,owner.getYRot()));
        Vec3 to=target.getEyePosition();
        Cross c=crossing(level,from,protectedPoint((ServerPlayer)target));
        if(c==null)return original;
        double entry=c.zone.entry(from,to);
        double range=entry<1 ? entry*from.distanceTo(to) : c.time*from.distanceTo(protectedPoint((ServerPlayer)target));
        return Math.min(original,(int)Math.ceil(range)-7);
    }

    // Sonic Boom's vanilla knockback is conditional on successful hurtServer.
    // The Warden's particles, targeting, timing and attack cooldown are unchanged.
    public static boolean sonic(ServerLevel level, Entity owner, LivingEntity victim) {
        if (!eligible(victim, owner)) return false;
        Vec3 from = owner.getEyePosition(), to = protectedPoint((ServerPlayer)victim);
        Cross c = crossing(level, from, to);
        if (c == null) return false;
        c.field.impact(from.lerp(to, c.time).subtract(c.zone.center()).normalize(), 6);
        return true;
    }

    // A single splash or cloud application phase can touch several players and
    // have several harmful effects. Do not charge per potion component. Store
    // the zones intercepted during this source's current tick; a breaking hit
    // protects that same pulse, not future ticks. Weak keys permit entity GC.
    private record Pulse(long tick, List<Zone> stopped) {}
    private static final WeakHashMap<Entity, Pulse> pulses = new WeakHashMap<>();

    public static boolean harmfulEffect(Entity source, Entity owner, LivingEntity victim, MobEffect effect) {
        if (effect.getCategory() != MobEffectCategory.HARMFUL ||
                !(source.level() instanceof ServerLevel level) || !eligible(victim, owner)) return false;
        Vec3 from = source.position(), to = protectedPoint((ServerPlayer)victim);
        // Clouds and splash centers already inside a ward are not external attacks.
        // Friendly and beneficial effects never enter this guard.
        return pulse(source,level,from,to,2);
    }

    /** Additional vanilla directed attacks. No cancellation of anonymous/environmental/PvP damage.
     * Guardian's beam has two vanilla damage components in the same tick; one interaction. */
    static boolean allowDirected(LivingEntity victim, net.minecraft.world.damagesource.DamageSource damage, float amount) {
        if(amount<=0 || !(victim.level() instanceof ServerLevel level) || !eligible(victim,damage.getEntity()))return true;
        Entity owner=damage.getEntity(), direct=damage.getDirectEntity();
        if(direct==null)return true;
        boolean melee=direct==owner && (damage.is(net.minecraft.world.damagesource.DamageTypes.MOB_ATTACK)
                || damage.is(net.minecraft.world.damagesource.DamageTypes.MOB_ATTACK_NO_AGGRO));
        boolean guardian=owner instanceof net.minecraft.world.entity.monster.Guardian && direct==owner
                && damage.is(net.minecraft.world.damagesource.DamageTypes.INDIRECT_MAGIC);
        boolean fang=direct instanceof net.minecraft.world.entity.projectile.EvokerFangs
                && damage.is(net.minecraft.world.damagesource.DamageTypes.INDIRECT_MAGIC);
        if(!melee&&!guardian&&!fang)return true;
        Vec3 from=direct==owner ? owner.getEyePosition() : direct.position();
        return !pulse(direct,level,from,protectedPoint((ServerPlayer)victim),owner instanceof net.minecraft.world.entity.monster.Guardian || fang?4:2);
    }

    private static boolean pulse(Entity source,ServerLevel level,Vec3 from,Vec3 to,int cost) {
        long now = level.getGameTime();
        Pulse pulse = pulses.get(source);
        if (pulse == null || pulse.tick != now) {
            pulse = new Pulse(now, new ArrayList<>());
            pulses.put(source, pulse);
        }
        for (Zone z : pulse.stopped) {
            if (z.contains(to) && z.entry(from, to) < 1) return true;
        }
        Cross c = crossing(level, from, to);
        if (c == null) return false;
        pulse.stopped.add(c.zone);
        c.field.impact(from.lerp(to, c.time).subtract(c.zone.center()).normalize(), cost);
        return true;
    }
}
