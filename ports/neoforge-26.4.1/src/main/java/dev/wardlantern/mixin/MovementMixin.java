package dev.wardlantern.mixin;

import dev.wardlantern.Barrier;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.phys.Vec3;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.*;

@Mixin(Entity.class)
abstract class MovementMixin {
    @ModifyVariable(method = "move", at = @At("HEAD"), argsOnly = true)
    private Vec3 wardlantern$limit(Vec3 motion) {
        return Barrier.limit((Entity)(Object)this, motion);
    }
}
