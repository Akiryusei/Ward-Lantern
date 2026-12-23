package dev.wardlantern.mixin;

import dev.wardlantern.WardClient;
import dev.wardlantern.WardLantern;
import net.minecraft.client.player.FirstPersonHandsAndItems;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.world.item.ItemStack;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(FirstPersonHandsAndItems.class)
abstract class GripSwapMixin {
    // The incoming lamp opts out of equip delay. Retire its other cached
    // first-person model on the same tick, even when swapping with a sword.
    @Inject(method = "shouldInstantlyReplaceVisibleItem", at = @At("HEAD"), cancellable = true, require = 0)
    private void wardlantern$swap(ItemStack previous, ItemStack incoming, LocalPlayer player,
                                  CallbackInfoReturnable<Boolean> result) {
        if (!WardClient.volume || !WardClient.grip || !(previous.getItem() instanceof WardLantern.Lamp)) return;
        var other = incoming == player.getMainHandItem() ? player.getOffhandItem() : player.getMainHandItem();
        if (other.is(previous.getItem())) result.setReturnValue(true);
    }
}
