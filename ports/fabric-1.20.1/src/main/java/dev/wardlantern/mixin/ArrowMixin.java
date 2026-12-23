package dev.wardlantern.mixin;
import dev.wardlantern.Barrier;
import net.minecraft.world.entity.projectile.AbstractArrow;
import net.minecraft.world.entity.projectile.ProjectileUtil;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
@Mixin(AbstractArrow.class)
abstract class ArrowMixin {
 @Inject(method="tick",at=@At("HEAD"),cancellable=true)
 private void ward$intercept(CallbackInfo ci){
   var arrow=(AbstractArrow)(Object)this;
   if(!arrow.level().isClientSide&&Barrier.interceptStep(arrow,ProjectileUtil.getHitResultOnMoveVector(arrow,((ProjectileAccess)arrow)::ward$canHit)))ci.cancel();
 }
}
