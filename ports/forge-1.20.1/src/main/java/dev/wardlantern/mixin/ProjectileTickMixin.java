package dev.wardlantern.mixin;
import dev.wardlantern.Barrier;
import net.minecraft.world.entity.projectile.*;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.*;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
@Mixin({AbstractArrow.class,ThrowableProjectile.class,AbstractHurtingProjectile.class})
abstract class ProjectileTickMixin {
 @Inject(method="tick",at=@At("HEAD"),cancellable=true)
 private void wardlantern$surface(CallbackInfo ci){
   Projectile p=(Projectile)(Object)this;
   if(p.level().isClientSide)return;
   if(Barrier.interceptStep(p,ProjectileUtil.getHitResultOnMoveVector(p,((ProjectileAccess)p)::wardlantern$canHit)))ci.cancel();
 }
}
