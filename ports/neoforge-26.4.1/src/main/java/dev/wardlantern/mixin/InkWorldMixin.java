package dev.wardlantern.mixin;
import com.mojang.blaze3d.resource.CrossFrameResourcePool;
import dev.wardlantern.InkImpact;
import net.minecraft.client.renderer.GameRenderer;
import org.spongepowered.asm.mixin.*;
import org.spongepowered.asm.mixin.injection.*;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(GameRenderer.class)
abstract class InkWorldMixin {
    @Shadow @Final private CrossFrameResourcePool resourcePool;
    @Inject(method="render",at=@At(value="INVOKE",target="Lnet/minecraft/client/renderer/GameRenderer;renderLevel()V",shift=At.Shift.AFTER))
    private void wardInkAfterWorld(CallbackInfo ci){ InkImpact.render((GameRenderer)(Object)this,resourcePool); }
}
