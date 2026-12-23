package dev.wardlantern.mixin;

import dev.wardlantern.Barrier;
import dev.wardlantern.WardLantern;
import net.minecraft.network.protocol.game.ServerboundMovePlayerPacket;
import net.minecraft.server.network.ServerGamePacketListenerImpl;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(ServerGamePacketListenerImpl.class)
abstract class CarrierMixin {
    @Inject(method = "handleContainerClick", at = @At(value = "INVOKE",
            target = "Lnet/minecraft/world/inventory/AbstractContainerMenu;clicked(IILnet/minecraft/world/inventory/ContainerInput;Lnet/minecraft/world/entity/player/Player;)V"))
    private void wardlantern$checkpoint(CallbackInfo ci) {
        WardLantern.inventoryClick(((ServerGamePacketListenerImpl)(Object)this).player, true);
    }

    @Inject(method = {"handleContainerClick", "handleSetCreativeModeSlot"}, at = @At("RETURN"))
    private void wardlantern$checkHands(CallbackInfo ci) {
        WardLantern.inventoryClick(((ServerGamePacketListenerImpl)(Object)this).player, false);
    }

    // Movement packets can be processed after the end-of-tick correction.
    @Inject(method = "handleMovePlayer", at = @At("RETURN"))
    private void wardlantern$follow(ServerboundMovePlayerPacket packet, CallbackInfo ci) {
        if (packet.hasPosition()) Barrier.follow(((ServerGamePacketListenerImpl)(Object)this).player);
    }
}
