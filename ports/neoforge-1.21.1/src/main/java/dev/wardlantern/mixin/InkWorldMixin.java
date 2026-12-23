package dev.wardlantern.mixin;
import dev.wardlantern.InkImpact;
import net.minecraft.client.renderer.GameRenderer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.*;
import org.spongepowered.asm.mixin.injection.invoke.arg.Args;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(GameRenderer.class)
abstract class InkWorldMixin {
    @ModifyArgs(method="renderLevel",at=@At(value="INVOKE",target="Lnet/minecraft/client/renderer/LevelRenderer;renderLevel(Lnet/minecraft/client/DeltaTracker;ZLnet/minecraft/client/Camera;Lnet/minecraft/client/renderer/GameRenderer;Lnet/minecraft/client/renderer/LightTexture;Lorg/joml/Matrix4f;Lorg/joml/Matrix4f;)V"))
    private void wardCaptureWorld(Args args){InkImpact.capture(args.get(2),args.get(5),args.get(6));}
    @Inject(method="render",at=@At(value="INVOKE",target="Lnet/minecraft/client/renderer/GameRenderer;renderLevel(Lnet/minecraft/client/DeltaTracker;)V",shift=At.Shift.AFTER))
    private void wardAfterWorld(CallbackInfo ci){InkImpact.render();}
    @Inject(method={"reloadShaders","close"},at=@At("HEAD"))
    private void wardReleaseShader(CallbackInfo ci){InkImpact.reset();}
}
