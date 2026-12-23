package dev.wardlantern.mixin;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import com.llamalad7.mixinextras.sugar.Local;
import org.spongepowered.asm.mixin.injection.ModifyArg;
import dev.wardlantern.WardClient;
import dev.wardlantern.WardLantern;
import net.minecraft.client.renderer.FirstPersonHandsAndItemsRenderer;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.state.level.FirstPersonHandsAndItemsRenderState;
import net.minecraft.client.renderer.state.level.PlayerRenderState;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.HumanoidArm;
import net.minecraft.world.item.ItemStack;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(FirstPersonHandsAndItemsRenderer.class)
abstract class GripMixin {
    @Shadow private void submitPlayerHand(PoseStack pose, SubmitNodeCollector out, int light,
                                          HumanoidArm arm, PlayerRenderState player) { throw new AssertionError(); }

    // A standard tool swings through 80 degrees and exposes the cut end
    // of an attached sleeve. Keep the attack timing but use a short reach.
    @ModifyArg(method = "submitArmWithItem", index = 1, require = 0, at = @At(value = "INVOKE",
            target = "Lnet/minecraft/client/renderer/FirstPersonHandsAndItemsRenderer;applyItemSwingAnimation(Lnet/minecraft/world/InteractionHand;FLcom/mojang/blaze3d/vertex/PoseStack;Lnet/minecraft/world/entity/LivingEntity$SwingDescription;ILnet/minecraft/world/entity/HumanoidArm;)V"))
    private float wardlantern$toolSwing(float swing, @Local(argsOnly = true) ItemStack stack,
                                        @Local(argsOnly = true) PlayerRenderState player) {
        return WardClient.grip && WardClient.volume && stack.getItem() instanceof WardLantern.Lamp
                && !player.avatarRenderState.isInvisible ? 0 : swing;
    }

    // Work in the final held-item frame. Vanilla has already chosen the hand,
    // applied bob, equip and swing, and will pop this frame after item submission.
    @Inject(method = "submitArmWithItem", require = 0, at = @At(value = "INVOKE",
            target = "Lnet/minecraft/client/renderer/item/ItemStackRenderState;submit(Lcom/mojang/blaze3d/vertex/PoseStack;Lnet/minecraft/client/renderer/SubmitNodeCollector;III)V"))
    private void wardlantern$grip(PlayerRenderState player, FirstPersonHandsAndItemsRenderState hands,
            float partial, float pitch, InteractionHand slot, float swing, ItemStack stack, float equip,
            PoseStack pose, SubmitNodeCollector out, int light, CallbackInfo ci) {
        if (!WardClient.grip || !WardClient.volume || !(stack.getItem() instanceof WardLantern.Lamp)) return;
        var avatar = player.avatarRenderState;
        if (avatar == null || avatar.isInvisible) return;
        var arm = slot == InteractionHand.MAIN_HAND ? avatar.mainArm : avatar.mainArm.getOpposite();
        int side = arm == HumanoidArm.RIGHT ? 1 : -1;
        float reach = (float)Math.sin(swing * Math.PI);
        pose.translate(-(.075f + .06f * reach) * side, -.055f + .045f * reach, -.10f * reach);
        pose.pushPose();
        // Handle top = 6.85/16 + 3 * .43/16, in the shared frame model.
        pose.translate(-.042f * side, .509f, 0);
        pose.rotateDegrees(Axis.YP, 48 * side);
        pose.rotateDegrees(Axis.XP, -73);
        pose.scale(.61f, .61f, .61f);
        pose.translate(.082f * side, -.596f, .115f);
        pose.rotateDegrees(Axis.ZP, -5.72958f * side);
        pose.translate(.3125f * side, -.125f, 0);
        submitPlayerHand(pose, out, light, arm, player);
        pose.popPose();
    }
}
