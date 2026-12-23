package dev.wardlantern.mixin;
import dev.wardlantern.Barrier;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.phys.Vec3;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyVariable;
@Mixin(Entity.class)
abstract class MovementMixin {
 @ModifyVariable(method="move",at=@At("HEAD"),argsOnly=true)
 private Vec3 wardlantern$move(Vec3 delta){return Barrier.limit((Entity)(Object)this,delta);}
}
