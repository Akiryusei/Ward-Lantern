package dev.wardlantern.mixin;
import dev.wardlantern.InkImpact;
import net.minecraft.client.renderer.GameRenderer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.*;
import org.spongepowered.asm.mixin.injection.invoke.arg.Args;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(GameRenderer.class)
abstract class InkWorldMixin {
    @ModifyArgs(method="renderLevel",at=@At(value="INVOKE",target="Lnet/minecraft/client/renderer/LevelRenderer;renderLevel(Lcom/mojang/blaze3d/vertex/PoseStack;FJZLnet/minecraft/client/Camera;Lnet/minecraft/client/renderer/GameRenderer;Lnet/minecraft/client/renderer/LightTexture;Lorg/joml/Matrix4f;)V"))
    private void wardCaptureWorld(Args args){com.mojang.blaze3d.vertex.PoseStack stack=args.get(0);InkImpact.capture(args.get(4),stack.last().pose(),args.get(7));}
    @Inject(method="render",at=@At(value="INVOKE",target="Lnet/minecraft/client/renderer/GameRenderer;renderLevel(FJLcom/mojang/blaze3d/vertex/PoseStack;)V",shift=At.Shift.AFTER))
    private void wardAfterWorld(CallbackInfo ci){InkImpact.render();}
    @Inject(method={"reloadShaders","close"},at=@At("HEAD"))
    private void wardReleaseShader(CallbackInfo ci){InkImpact.reset();}
}
