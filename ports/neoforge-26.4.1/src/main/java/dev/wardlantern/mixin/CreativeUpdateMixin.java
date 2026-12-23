package dev.wardlantern.mixin;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import dev.wardlantern.WardClient;
import net.minecraft.client.multiplayer.ClientPacketListener;
import net.minecraft.world.inventory.InventoryMenu;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

@Mixin(ClientPacketListener.class)
abstract class CreativeUpdateMixin {
    // Fuel and damage packets also broadcast while Creative inventory is open.
    @WrapOperation(method = "handleContainerSetSlot", at = @At(value = "INVOKE",
            target = "Lnet/minecraft/world/inventory/InventoryMenu;broadcastChanges()V"))
    private void wardlantern$refresh(InventoryMenu menu, Operation<Void> broadcast) {
        WardClient.passiveSlotSync(() -> broadcast.call(menu));
    }
}
