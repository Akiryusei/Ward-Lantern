package dev.wardlantern.mixin;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import dev.wardlantern.AttackGuard;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.behavior.warden.SonicBoom;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.At;

@Mixin(SonicBoom.class)
abstract class SonicBoomMixin {
    @Unique private static final ThreadLocal<Boolean> ward$blocked=ThreadLocal.withInitial(()->false);
    @Inject(method="method_43265",at=@At("HEAD"))
    private static void ward$begin(net.minecraft.world.entity.monster.warden.Warden owner,ServerLevel world,LivingEntity victim,CallbackInfo ci){ward$blocked.set(false);}
    @Inject(method="method_43265",at=@At("RETURN"))
    private static void ward$end(net.minecraft.world.entity.monster.warden.Warden owner,ServerLevel world,LivingEntity victim,CallbackInfo ci){ward$blocked.remove();}
    @WrapOperation(method="method_43265",at=@At(value="INVOKE",target="Lnet/minecraft/world/entity/LivingEntity;push(DDD)V"))
    private static void ward$push(LivingEntity victim,double x,double y,double z,Operation<Void> original){if(!ward$blocked.get())original.call(victim,x,y,z);}

    @com.llamalad7.mixinextras.injector.ModifyExpressionValue(method="method_43265",
      at=@At(value="INVOKE",target="Lnet/minecraft/util/Mth;floor(D)I"))
    private static int wardlantern$limitRings(int length,net.minecraft.world.entity.monster.warden.Warden warden,
                                              ServerLevel level,LivingEntity victim){
        return AttackGuard.sonicVisualFloor(length,warden,level,victim);
    }
    @WrapOperation(method="method_43265", at=@At(value="INVOKE",
            target="Lnet/minecraft/world/entity/LivingEntity;hurt(Lnet/minecraft/world/damagesource/DamageSource;F)Z"))
    private static boolean wardlantern$sonic(LivingEntity target, DamageSource source, float amount, Operation<Boolean> original) {
        if (target.level() instanceof ServerLevel level && AttackGuard.sonic(level, source.getEntity(), target)){ward$blocked.set(true);return false;}
        return original.call(target, source, amount);
    }
}
