package dev.wardlantern.mixin;

import java.util.List;
import com.llamalad7.mixinextras.injector.ModifyReturnValue;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import dev.wardlantern.BlastShield;
import net.minecraft.core.BlockPos;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.Explosion;
import net.minecraft.world.level.ServerExplosion;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(ServerExplosion.class)
abstract class ExplosionMixin {
    @Unique private BlastShield wardlantern$blast;

    @Inject(method = "explode", at = @At("HEAD"))
    private void wardlantern$begin(CallbackInfoReturnable<Integer> ci) {
        wardlantern$blast = BlastShield.begin((ServerExplosion)(Object)this);
    }

    @ModifyReturnValue(method = "calculateExplodedPositions", at = @At("RETURN"))
    private List<BlockPos> wardlantern$keepInsideBlocks(List<BlockPos> original) {
        return wardlantern$blast == null ? original : wardlantern$blast.blocks(original);
    }

    // Skipping the whole vanilla entity entry prevents damage, knockback,
    // motion packets and onExplosionHit/redirect effects, rather than trying
    // to undo motion or heal entities afterwards.
    @WrapOperation(method = "hurtEntities(Ljava/util/List;)V", at = @At(value = "INVOKE",
            target = "Lnet/minecraft/world/entity/Entity;ignoreExplosion(Lnet/minecraft/world/level/Explosion;)Z"))
    private boolean wardlantern$protect(Entity entity, Explosion explosion, Operation<Boolean> original) {
        return original.call(entity,explosion) || wardlantern$blast != null && wardlantern$blast.protects(entity);
    }

    @Inject(method = "explode", at = @At("RETURN"))
    private void wardlantern$complete(CallbackInfoReturnable<Integer> ci) {
        wardlantern$blast = null;
    }
}
