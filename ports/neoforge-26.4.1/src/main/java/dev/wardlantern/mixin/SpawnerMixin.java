package dev.wardlantern.mixin;

import com.llamalad7.mixinextras.injector.wrapoperation.*;
import dev.wardlantern.Barrier;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.level.*;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

@Mixin(BaseSpawner.class)
abstract class SpawnerMixin {
    // Includes spawners with custom light rules. Reject before insertion, preserving
    // the vanilla attempt loop and all command and egg spawn paths.
    @WrapOperation(method = "serverTick", at = @At(value = "INVOKE",
            target = "Lnet/neoforged/neoforge/event/EventHooks;checkSpawnPositionSpawner(Lnet/minecraft/world/entity/Mob;Lnet/minecraft/world/level/ServerLevelAccessor;Lnet/minecraft/world/entity/EntitySpawnReason;Lnet/minecraft/world/level/SpawnData;Lnet/minecraft/world/level/BaseSpawner;)Z"))
    private boolean wardlantern$spawner(Mob mob, ServerLevelAccessor world, EntitySpawnReason reason, SpawnData data, BaseSpawner spawner, Operation<Boolean> original) {
        return (!(world instanceof ServerLevel level) || !Barrier.blocked(level, mob))
                && original.call(mob, world, reason, data, spawner);
    }
}
