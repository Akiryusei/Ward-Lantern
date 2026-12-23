package dev.wardlantern.mixin;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import dev.wardlantern.WardClient;
import dev.wardlantern.WardLantern;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.AbstractClientPlayer;
import net.minecraft.client.renderer.ItemInHandRenderer;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.entity.player.PlayerRenderer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.HumanoidArm;
import net.minecraft.world.item.ItemStack;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(ItemInHandRenderer.class)
abstract class GripMixin {
    @Inject(method="renderArmWithItem",at=@At("HEAD"))
    private void wardlantern$begin(AbstractClientPlayer player,float partial,float pitch,InteractionHand hand,float swing,ItemStack stack,float equip,
                                  PoseStack pose,MultiBufferSource out,int light,CallbackInfo ci){
        WardClient.beginHand(player,hand==InteractionHand.MAIN_HAND?player.getMainArm():player.getMainArm().getOpposite());
    }
    @Inject(method="renderArmWithItem",at=@At("RETURN"))
    private void wardlantern$end(AbstractClientPlayer player,float partial,float pitch,InteractionHand hand,float swing,ItemStack stack,float equip,
                                  PoseStack pose,MultiBufferSource out,int light,CallbackInfo ci){WardClient.endHand();}
    @Inject(method="renderArmWithItem",at=@At(value="INVOKE",shift=At.Shift.AFTER,
            target="Lnet/minecraft/client/renderer/ItemInHandRenderer;renderItem(Lnet/minecraft/world/entity/LivingEntity;Lnet/minecraft/world/item/ItemStack;Lnet/minecraft/world/item/ItemDisplayContext;ZLcom/mojang/blaze3d/vertex/PoseStack;Lnet/minecraft/client/renderer/MultiBufferSource;I)V"))
    private void wardlantern$grip(AbstractClientPlayer player,float partial,float pitch,InteractionHand hand,float swing,ItemStack stack,float equip,
                                  PoseStack pose,MultiBufferSource out,int light,CallbackInfo ci) {
        if (!WardClient.volume || !WardClient.grip || !(stack.getItem() instanceof WardLantern.Lamp)) return;
        HumanoidArm arm=hand==InteractionHand.MAIN_HAND?player.getMainArm():player.getMainArm().getOpposite();
        int side=arm==HumanoidArm.RIGHT?1:-1;
        if (!(Minecraft.getInstance().getEntityRenderDispatcher().getRenderer(player) instanceof PlayerRenderer renderer)) return;
        pose.pushPose();
        pose.translate(-.042f*side,.449f,0);
        pose.mulPose(Axis.YP.rotationDegrees(48*side));
        pose.mulPose(Axis.XP.rotationDegrees(-73));
        pose.scale(.61f,.61f,.61f);
        pose.translate(.082f*side,-.596f,.115f);
        pose.mulPose(Axis.ZP.rotationDegrees(-5.72958f*side));
        pose.translate(.3125f*side,-.125f,0);
        if(arm==HumanoidArm.RIGHT)renderer.renderRightHand(pose,out,light,player);
        else renderer.renderLeftHand(pose,out,light,player);
        pose.popPose();
    }
}
