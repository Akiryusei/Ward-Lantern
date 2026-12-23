package dev.wardlantern.mixin;

import dev.wardlantern.WardClient;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.inventory.CreativeModeInventoryScreen;
import net.minecraft.client.multiplayer.ClientPacketListener;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(ClientPacketListener.class)
abstract class CreativeUpdateMixin {
    // Older versions update slots before broadcasting the listener changes on a
    // later call. Flush server-origin updates under the passive guard immediately.
    @Inject(method={"handleContainerSetSlot","handleContainerContent"},at=@At("RETURN"))
    private void wardlantern$refresh(CallbackInfo ci) {
        var mc=Minecraft.getInstance();
        if (mc.player!=null && mc.screen instanceof CreativeModeInventoryScreen)
            WardClient.passiveSlotSync(mc.player.inventoryMenu::broadcastChanges);
    }
}
