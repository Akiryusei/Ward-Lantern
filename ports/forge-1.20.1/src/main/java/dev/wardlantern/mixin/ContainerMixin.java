package dev.wardlantern.mixin;
import dev.wardlantern.WardLantern;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.network.ServerGamePacketListenerImpl;
import org.spongepowered.asm.mixin.*;
import org.spongepowered.asm.mixin.injection.*;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
@Mixin(ServerGamePacketListenerImpl.class)
abstract class ContainerMixin {
 @Shadow public ServerPlayer player;
 @Inject(method={"handleContainerClick","handleSetCreativeModeSlot"},at=@At("HEAD"))
 private void wardlantern$checkpoint(CallbackInfo ci){if(player.server.isSameThread())WardLantern.inventoryClick(player,true);}
 @Inject(method={"handleContainerClick","handleSetCreativeModeSlot"},at=@At("RETURN"))
 private void wardlantern$after(CallbackInfo ci){if(player.server.isSameThread())WardLantern.inventoryClick(player,false);}
}
