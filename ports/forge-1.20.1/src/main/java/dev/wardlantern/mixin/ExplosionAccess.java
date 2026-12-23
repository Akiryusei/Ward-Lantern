package dev.wardlantern.mixin;
import net.minecraft.world.level.Explosion;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;
@Mixin(Explosion.class)
public interface ExplosionAccess { @Accessor("radius") float wardlantern$radius(); }
