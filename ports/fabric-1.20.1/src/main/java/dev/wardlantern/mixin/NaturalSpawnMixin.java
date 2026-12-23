package dev.wardlantern.mixin;

import dev.wardlantern.Barrier;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.level.NaturalSpawner;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.*;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(NaturalSpawner.class)
abstract class NaturalSpawnMixin {
    @Inject(method = "isValidPositionForMob", at = @At("HEAD"), cancellable = true)
    private static void wardlantern$natural(ServerLevel level, Mob mob, double distance,
                                             CallbackInfoReturnable<Boolean> result) {
        if (Barrier.blocked(level, mob)) result.setReturnValue(false);
    }
}
