package dev.wardlantern.mixin;

import com.llamalad7.mixinextras.sugar.Local;
import dev.wardlantern.Barrier;
import net.minecraft.world.entity.projectile.Projectile;
import net.minecraft.world.entity.projectile.ThrowableProjectile;
import net.minecraft.world.entity.projectile.ShulkerBullet;
import net.minecraft.world.entity.projectile.LlamaSpit;
import net.minecraft.world.phys.HitResult;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin({ThrowableProjectile.class, ShulkerBullet.class, LlamaSpit.class})
abstract class HostileProjectileMixin {
    @Inject(method="tick", cancellable=true, at=@At(value="INVOKE_ASSIGN",
            target="Lnet/minecraft/world/entity/projectile/ProjectileUtil;getHitResultOnMoveVector(Lnet/minecraft/world/entity/Entity;Ljava/util/function/Predicate;)Lnet/minecraft/world/phys/HitResult;"))
    private void wardlantern$hostileCrossing(CallbackInfo ci, @Local HitResult hit) {
        if (Barrier.interceptStep((Projectile)(Object)this, hit)) ci.cancel();
    }
}
