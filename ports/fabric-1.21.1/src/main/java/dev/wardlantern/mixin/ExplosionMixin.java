package dev.wardlantern.mixin;
import com.llamalad7.mixinextras.injector.wrapoperation.*;
import dev.wardlantern.BlastShield;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.Explosion;
import net.minecraft.world.level.Level;
import org.spongepowered.asm.mixin.*;
import org.spongepowered.asm.mixin.injection.*;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
@Mixin(Explosion.class)
abstract class ExplosionMixin {
    @Shadow @Final private float radius;
    @Shadow @Final private Level level;
    @Unique private BlastShield wardlantern$blast;
    @Inject(method="explode",at=@At("HEAD"))
    private void wardStart(CallbackInfo ci) {
        if(level instanceof ServerLevel sl) wardlantern$blast=BlastShield.begin(sl,((Explosion)(Object)this).center(),radius);
    }
    @WrapOperation(method="explode",at=@At(value="INVOKE",target="Lnet/minecraft/world/entity/Entity;ignoreExplosion(Lnet/minecraft/world/level/Explosion;)Z"))
    private boolean wardProtect(Entity e,Explosion exp,Operation<Boolean> original){return original.call(e,exp)||(wardlantern$blast!=null&&wardlantern$blast.protects(e));}
    @Inject(method="explode",at=@At("RETURN"))
    private void wardBlocks(CallbackInfo ci){
        if(wardlantern$blast==null)return;
        var list=((Explosion)(Object)this).getToBlow();
        var remaining=wardlantern$blast.blocks(list);
        if(remaining!=list){list.clear();list.addAll(remaining);}
        wardlantern$blast=null;
    }
}
