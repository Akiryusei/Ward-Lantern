package dev.wardlantern.mixin;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import dev.wardlantern.AttackGuard;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.behavior.warden.SonicBoom;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

@Mixin(SonicBoom.class)
abstract class SonicBoomMixin {
    @com.llamalad7.mixinextras.injector.ModifyExpressionValue(method="lambda$tick$2",
      at=@At(value="INVOKE",target="Lnet/minecraft/util/Mth;floor(D)I"))
    private static int wardlantern$limitRings(int length,net.minecraft.world.entity.monster.warden.Warden warden,
                                              ServerLevel level,LivingEntity victim){
        return AttackGuard.sonicVisualFloor(length,warden,level,victim);
    }
    @WrapOperation(method="lambda$tick$2", at=@At(value="INVOKE",
            target="Lnet/minecraft/world/entity/LivingEntity;hurtServer(Lnet/minecraft/server/level/ServerLevel;Lnet/minecraft/world/damagesource/DamageSource;F)Z"))
    private static boolean wardlantern$sonic(LivingEntity target, ServerLevel level, DamageSource source, float amount, Operation<Boolean> original) {
        if (AttackGuard.sonic(level, source.getEntity(), target)) return false;
        return original.call(target, level, source, amount);
    }
}
