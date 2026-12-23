package dev.wardlantern.mixin;

import com.llamalad7.mixinextras.sugar.Local;
import dev.wardlantern.Barrier;
import net.minecraft.world.entity.projectile.hurtingprojectile.AbstractHurtingProjectile;
import net.minecraft.world.phys.HitResult;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(AbstractHurtingProjectile.class)
abstract class HurtingProjectileMixin {
    @Inject(method="tick", cancellable=true, at=@At(value="INVOKE_ASSIGN",
            target="Lnet/minecraft/world/entity/projectile/ProjectileUtil;getHitResultOnMoveVector(Lnet/minecraft/world/entity/Entity;Ljava/util/function/Predicate;Lnet/minecraft/world/level/ClipContext$Block;)Lnet/minecraft/world/phys/HitResult;"))
    private void wardlantern$hostileCrossing(CallbackInfo ci, @Local HitResult hit) {
        if (Barrier.interceptStep((AbstractHurtingProjectile)(Object)this, hit)) ci.cancel();
    }
}
