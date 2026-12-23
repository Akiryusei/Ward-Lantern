package dev.wardlantern.mixin;
import com.llamalad7.mixinextras.injector.wrapoperation.*;
import dev.wardlantern.BlastShield;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.*;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.phys.Vec3;
import org.spongepowered.asm.mixin.*;
import org.spongepowered.asm.mixin.injection.*;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
@Mixin(Explosion.class)
abstract class ExplosionMixin {
 @Shadow @Final private Level level;
 @Shadow @Final private double x,y,z;
 @Shadow @Final private float radius;
 @Unique private BlastShield ward$blast;
 @Inject(method="explode",at=@At("HEAD"))
 private void ward$begin(CallbackInfo ci){if(level instanceof ServerLevel sw)ward$blast=BlastShield.begin(sw,new Vec3(x,y,z),radius);}
 @WrapOperation(method="explode",at=@At(value="INVOKE",target="Lnet/minecraft/world/entity/Entity;ignoreExplosion()Z"))
 private boolean ward$protect(Entity entity,Operation<Boolean> original){return original.call(entity)||ward$blast!=null&&ward$blast.protects(entity);}
 @Inject(method="explode",at=@At("RETURN"))
 private void ward$blocks(CallbackInfo ci){
   if(ward$blast==null)return;
   var list=((Explosion)(Object)this).getToBlow();
   var filtered=ward$blast.blocks(list);
   if(filtered!=list){list.clear();list.addAll(filtered);}ward$blast=null;
 }
}
