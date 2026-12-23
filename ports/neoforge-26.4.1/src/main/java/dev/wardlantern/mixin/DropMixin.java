package dev.wardlantern.mixin;

import dev.wardlantern.WardLantern;
import net.minecraft.server.level.ServerPlayer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(ServerPlayer.class)
abstract class DropMixin {
    // Drop can split a copy out of the selected slot before the next field tick.
    @Inject(method = {"drop(Z)V", "die"}, at = @At("HEAD"))
    private void wardlantern$beforeDrop(CallbackInfo ci) {
        WardLantern.inventoryClick((ServerPlayer)(Object)this, true);
    }
    @Inject(method = {"drop(Z)V", "die"}, at = @At("RETURN"))
    private void wardlantern$afterDrop(CallbackInfo ci) {
        WardLantern.inventoryClick((ServerPlayer)(Object)this, false);
    }
}
