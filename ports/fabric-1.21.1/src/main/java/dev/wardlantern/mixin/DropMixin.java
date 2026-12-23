package dev.wardlantern.mixin;

import dev.wardlantern.WardLantern;
import net.minecraft.server.level.ServerPlayer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(ServerPlayer.class)
abstract class DropMixin {
    @Inject(method="drop(Z)Z",at=@At("HEAD"))
    private void wardlantern$beforeDrop(boolean all, CallbackInfoReturnable<Boolean> ci) {
        WardLantern.inventoryClick((ServerPlayer)(Object)this,true);
    }
    @Inject(method="drop(Z)Z",at=@At("RETURN"))
    private void wardlantern$afterDrop(boolean all,CallbackInfoReturnable<Boolean> ci) {
        WardLantern.inventoryClick((ServerPlayer)(Object)this,false);
    }
    @Inject(method="die",at=@At("HEAD"))
    private void wardlantern$beforeDeath(CallbackInfo ci) {
        WardLantern.inventoryClick((ServerPlayer)(Object)this,true);
    }
    @Inject(method="die",at=@At("RETURN"))
    private void wardlantern$afterDeath(CallbackInfo ci) {
        WardLantern.inventoryClick((ServerPlayer)(Object)this,false);
    }
}
