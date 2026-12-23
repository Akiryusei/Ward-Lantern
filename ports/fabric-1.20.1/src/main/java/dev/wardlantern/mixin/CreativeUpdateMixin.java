package dev.wardlantern.mixin;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import dev.wardlantern.WardClient;
import net.minecraft.client.multiplayer.ClientPacketListener;
import net.minecraft.client.Minecraft;
import net.minecraft.world.inventory.InventoryMenu;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.item.ItemStack;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
@Mixin(ClientPacketListener.class)
abstract class CreativeUpdateMixin {
    // The old packet handler updates a slot, without broadcasting immediately.
    // Reconcile changes under the passive guard so the next Creative screen tick
    // cannot echo the authoritative stack as a player edit.
    @WrapOperation(method="handleContainerSetSlot",at=@At(value="INVOKE",
      target="Lnet/minecraft/world/inventory/InventoryMenu;setItem(IILnet/minecraft/world/item/ItemStack;)V"))
    private void ward$slot(InventoryMenu menu,int index,int revision,ItemStack item,Operation<Void> original){
        WardClient.passiveSlotSync(()->{original.call(menu,index,revision,item);menu.broadcastChanges();});
    }
    @WrapOperation(method="handleContainerSetSlot",at=@At(value="INVOKE",
      target="Lnet/minecraft/world/entity/player/Inventory;setItem(ILnet/minecraft/world/item/ItemStack;)V"))
    private void ward$inventory(Inventory inventory,int index,ItemStack item,Operation<Void> original){
        WardClient.passiveSlotSync(()->{
            original.call(inventory,index,item);
            if(Minecraft.getInstance().player!=null)Minecraft.getInstance().player.inventoryMenu.broadcastChanges();
        });
    }
}
