package dev.wardlantern.mixin;
import com.llamalad7.mixinextras.sugar.Local;
import dev.wardlantern.Barrier;
import net.minecraft.world.entity.projectile.AbstractArrow;
import net.minecraft.world.phys.*;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.*;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
@Mixin(AbstractArrow.class)
abstract class ArrowMixin {
    // At search return the intended endpoint has already been block-clipped.
    // The branch below now also knows if another entity lies before the boundary.
    @Inject(method="tick",at=@At(value="INVOKE_ASSIGN",target="Lnet/minecraft/world/entity/projectile/AbstractArrow;findHitEntity(Lnet/minecraft/world/phys/Vec3;Lnet/minecraft/world/phys/Vec3;)Lnet/minecraft/world/phys/EntityHitResult;"),cancellable=true)
    private void wardBeforeArrowHit(CallbackInfo ci,@Local EntityHitResult entity,@Local HitResult block){
        var arrow=(AbstractArrow)(Object)this;
        Vec3 end=entity!=null?entity.getLocation():block!=null?block.getLocation():arrow.position().add(arrow.getDeltaMovement());
        if(Barrier.intercept(arrow,end))ci.cancel();
    }
}
