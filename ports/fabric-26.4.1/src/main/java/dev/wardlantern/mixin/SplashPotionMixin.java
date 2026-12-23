package dev.wardlantern.mixin;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import dev.wardlantern.AttackGuard;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.effect.MobEffect;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.entity.projectile.throwableitemprojectile.ThrownSplashPotion;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

@Mixin(ThrownSplashPotion.class)
abstract class SplashPotionMixin {
    @WrapOperation(method="onHitAsPotion",at=@At(value="INVOKE",
            target="Lnet/minecraft/world/entity/LivingEntity;addEffect(Lnet/minecraft/world/effect/MobEffectInstance;Lnet/minecraft/world/entity/Entity;)Z"))
    private boolean wardlantern$splashEffect(LivingEntity target, MobEffectInstance effect, Entity source, Operation<Boolean> original) {
        var potion = (ThrownSplashPotion)(Object)this;
        return !AttackGuard.harmfulEffect(potion, potion.getOwner(), target, effect.getEffect().value())
                && original.call(target, effect, source);
    }
    @WrapOperation(method="onHitAsPotion", at=@At(value="INVOKE",
            target="Lnet/minecraft/world/effect/MobEffect;applyInstantaneousEffect(Lnet/minecraft/server/level/ServerLevel;Lnet/minecraft/world/entity/Entity;Lnet/minecraft/world/entity/Entity;Lnet/minecraft/world/entity/LivingEntity;ID)V"))
    private void wardlantern$splashInstant(MobEffect effect, ServerLevel level, Entity source, Entity owner,
                                           LivingEntity target, int amp, double potency, Operation<Void> original) {
        if (!AttackGuard.harmfulEffect(source, owner, target, effect))
            original.call(effect, level, source, owner, target, amp, potency);
    }
}
