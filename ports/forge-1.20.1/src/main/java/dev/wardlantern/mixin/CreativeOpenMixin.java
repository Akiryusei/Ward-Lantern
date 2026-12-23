package dev.wardlantern.mixin;

import org.spongepowered.asm.mixin.injection.Redirect;
import dev.wardlantern.WardClient;
import net.minecraft.client.gui.screens.inventory.CreativeModeInventoryScreen;
import net.minecraft.world.inventory.ContainerListener;
import net.minecraft.world.inventory.InventoryMenu;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

@Mixin(CreativeModeInventoryScreen.class)
abstract class CreativeOpenMixin {
    // Registration synchronously broadcasts all changes since the last menu.
    @Redirect(method = "init", at = @At(value = "INVOKE",
            target = "Lnet/minecraft/world/inventory/InventoryMenu;addSlotListener(Lnet/minecraft/world/inventory/ContainerListener;)V"))
    private void wardlantern$initial(InventoryMenu menu, ContainerListener listener) {
        WardClient.passiveSlotSync(() -> menu.addSlotListener(listener));
    }
}
