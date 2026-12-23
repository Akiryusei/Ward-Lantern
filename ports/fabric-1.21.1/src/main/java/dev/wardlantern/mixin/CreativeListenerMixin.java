package dev.wardlantern.mixin;

import dev.wardlantern.WardClient;
import dev.wardlantern.WardLantern;
import net.minecraft.client.gui.screens.inventory.CreativeInventoryListener;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.item.ItemStack;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(CreativeInventoryListener.class)
abstract class CreativeListenerMixin {
    // Echoing the server's own lamp back as a Creative edit replaces the
    // authoritative stack. Real clicks, including empty slots, still go through.
    @Inject(method = "slotChanged", at = @At("HEAD"), cancellable = true)
    private void wardlantern$skipEcho(AbstractContainerMenu menu, int slot, ItemStack item, CallbackInfo ci) {
        if (item.getItem() instanceof WardLantern.Lamp && WardClient.isPassiveSlotSync()) ci.cancel();
    }
}
