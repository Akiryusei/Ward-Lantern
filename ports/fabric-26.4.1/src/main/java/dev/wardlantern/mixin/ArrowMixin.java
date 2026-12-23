package dev.wardlantern.mixin;

import com.llamalad7.mixinextras.sugar.Local;
import dev.wardlantern.Barrier;
import net.minecraft.world.entity.projectile.arrow.AbstractArrow;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(AbstractArrow.class)
abstract class ArrowMixin {
    // Vanilla has already shortened this step to the next entity or block.
    // Run before it can apply on-hit damage or create an embedded arrow.
    @Inject(method = "stepMoveAndHit", cancellable = true, at = @At(value = "INVOKE",
            target = "Lnet/minecraft/world/entity/projectile/arrow/AbstractArrow;setPos(Lnet/minecraft/world/phys/Vec3;)V"))
    private void wardlantern$crossing(BlockHitResult block, CallbackInfo ci, @Local(ordinal = 1) Vec3 end) {
        if (Barrier.intercept((AbstractArrow)(Object)this, end)) ci.cancel();
    }
}
