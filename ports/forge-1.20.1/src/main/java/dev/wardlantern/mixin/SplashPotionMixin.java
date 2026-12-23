package dev.wardlantern.mixin;

import org.spongepowered.asm.mixin.injection.Redirect;
import dev.wardlantern.AttackGuard;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.effect.MobEffect;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.entity.projectile.ThrownPotion;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

@Mixin(ThrownPotion.class)
abstract class SplashPotionMixin {
    @Redirect(method="applySplash",at=@At(value="INVOKE",
            target="Lnet/minecraft/world/entity/LivingEntity;addEffect(Lnet/minecraft/world/effect/MobEffectInstance;Lnet/minecraft/world/entity/Entity;)Z"))
    private boolean wardlantern$splashEffect(LivingEntity target, MobEffectInstance effect, Entity source) {
        var potion = (ThrownPotion)(Object)this;
        return !AttackGuard.harmfulEffect(potion, potion.getOwner(), target, effect.getEffect())
                && target.addEffect(effect,source);
    }
    @Redirect(method="applySplash", at=@At(value="INVOKE",
            target="Lnet/minecraft/world/effect/MobEffect;applyInstantenousEffect(Lnet/minecraft/world/entity/Entity;Lnet/minecraft/world/entity/Entity;Lnet/minecraft/world/entity/LivingEntity;ID)V"))
    private void wardlantern$splashInstant(MobEffect effect, Entity source, Entity owner,
                                           LivingEntity target, int amp, double potency) {
        if (!AttackGuard.harmfulEffect(source, owner, target, effect))
            effect.applyInstantenousEffect(source,owner,target,amp,potency);
    }
}
