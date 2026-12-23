package dev.wardlantern.mixin;

import com.llamalad7.mixinextras.injector.wrapoperation.*;
import dev.wardlantern.Barrier;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.level.*;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

@Mixin(net.minecraft.world.level.block.entity.trialspawner.TrialSpawner.class)
abstract class TrialSpawnMixin {
    // Includes spawners with custom light rules. Reject before insertion, preserving
    // the vanilla attempt loop and all command and egg spawn paths.
    @WrapOperation(method = "spawnMob", at = @At(value = "INVOKE",
            target = "Lnet/minecraft/world/entity/Mob;checkSpawnObstruction(Lnet/minecraft/world/level/LevelReader;)Z"))
    private boolean wardlantern$trial(Mob mob, LevelReader world, Operation<Boolean> original) {
        return (!(world instanceof ServerLevel level) || !Barrier.blocked(level, mob))
                && original.call(mob, world);
    }
}
