package dev.wardlantern.mixin;
import dev.wardlantern.AttackGuard;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.Mth;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.monster.warden.Warden;
import net.minecraft.world.entity.ai.behavior.warden.SonicBoom;
import org.spongepowered.asm.mixin.*;
import org.spongepowered.asm.mixin.injection.*;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(SonicBoom.class)
abstract class SonicBoomMixin {
    @Unique private static final ThreadLocal<Boolean> wardlantern$blocked=ThreadLocal.withInitial(()->false);
    @Redirect(method="lambda$tick$2",at=@At(value="INVOKE",target="Lnet/minecraft/util/Mth;floor(D)I"))
    private static int wardlantern$rings(double length,Warden owner,ServerLevel level,LivingEntity victim){
        wardlantern$blocked.set(false);
        return AttackGuard.sonicVisualFloor(Mth.floor(length),owner,level,victim);
    }
    @Redirect(method="lambda$tick$2",at=@At(value="INVOKE",target="Lnet/minecraft/world/entity/LivingEntity;hurt(Lnet/minecraft/world/damagesource/DamageSource;F)Z"))
    private static boolean wardlantern$hurt(LivingEntity victim,DamageSource source,float amount,Warden owner,ServerLevel level,LivingEntity target){
        boolean blocked=AttackGuard.sonic(level,owner,victim);wardlantern$blocked.set(blocked);
        return !blocked&&victim.hurt(source,amount);
    }
    @Redirect(method="lambda$tick$2",at=@At(value="INVOKE",target="Lnet/minecraft/world/entity/LivingEntity;push(DDD)V"))
    private static void wardlantern$push(LivingEntity victim,double x,double y,double z){
        if(!wardlantern$blocked.get())victim.push(x,y,z);
        wardlantern$blocked.remove();
    }
}
