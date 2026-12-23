package dev.wardlantern.mixin;
import com.mojang.blaze3d.vertex.PoseStack;
import dev.wardlantern.WardClient;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.entity.layers.ItemInHandLayer;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.HumanoidArm;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.ItemDisplayContext;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
@Mixin(ItemInHandLayer.class)
abstract class HeldLayerMixin {
    @Inject(method="renderArmWithItem",at=@At("HEAD"))
    private void wardlantern$begin(LivingEntity owner,ItemStack stack,ItemDisplayContext context,HumanoidArm arm,PoseStack pose,MultiBufferSource out,int light,CallbackInfo ci){WardClient.beginHand(owner,arm);}
    @Inject(method="renderArmWithItem",at=@At("RETURN"))
    private void wardlantern$end(LivingEntity owner,ItemStack stack,ItemDisplayContext context,HumanoidArm arm,PoseStack pose,MultiBufferSource out,int light,CallbackInfo ci){WardClient.endHand();}
}
