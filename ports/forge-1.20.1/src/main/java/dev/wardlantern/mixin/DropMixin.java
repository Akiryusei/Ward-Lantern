package dev.wardlantern.mixin;
import dev.wardlantern.WardLantern;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.damagesource.DamageSource;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.*;
import org.spongepowered.asm.mixin.injection.callback.*;
@Mixin(ServerPlayer.class)
abstract class DropMixin {
 @Inject(method="drop(Z)Z",at=@At("HEAD"))
 private void ward$dropBefore(boolean all,CallbackInfoReturnable<Boolean> ci){WardLantern.inventoryClick((ServerPlayer)(Object)this,true);}
 @Inject(method="drop(Z)Z",at=@At("RETURN"))
 private void ward$dropAfter(boolean all,CallbackInfoReturnable<Boolean> ci){WardLantern.inventoryClick((ServerPlayer)(Object)this,false);}
 @Inject(method="die",at=@At("HEAD"))
 private void ward$dieBefore(DamageSource source,CallbackInfo ci){WardLantern.inventoryClick((ServerPlayer)(Object)this,true);}
 @Inject(method="die",at=@At("RETURN"))
 private void ward$dieAfter(DamageSource source,CallbackInfo ci){WardLantern.inventoryClick((ServerPlayer)(Object)this,false);}
}
