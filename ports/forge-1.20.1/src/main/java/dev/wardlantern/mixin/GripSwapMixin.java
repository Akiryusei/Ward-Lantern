package dev.wardlantern.mixin;

import dev.wardlantern.WardLantern;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.ItemInHandRenderer;
import net.minecraft.world.item.ItemStack;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(ItemInHandRenderer.class)
abstract class GripSwapMixin {
    @Shadow private ItemStack mainHandItem;
    @Shadow private ItemStack offHandItem;
    @Shadow private float mainHandHeight;
    @Shadow private float offHandHeight;
    @Inject(method="tick",at=@At("HEAD"))
    private void wardlantern$swap(CallbackInfo ci) {
        var player=Minecraft.getInstance().player;
        if (player==null) return;
        var main=player.getMainHandItem();var off=player.getOffhandItem();
        if (main.getItem() instanceof WardLantern.Lamp || mainHandItem.getItem() instanceof WardLantern.Lamp) {
            if(main.getItem() instanceof WardLantern.Lamp && mainHandItem.getItem()==main.getItem()) mainHandItem=main;
        }
        if (off.getItem() instanceof WardLantern.Lamp || offHandItem.getItem() instanceof WardLantern.Lamp) {
            if(off.getItem() instanceof WardLantern.Lamp && offHandItem.getItem()==off.getItem()) offHandItem=off;
        }
    }
}
