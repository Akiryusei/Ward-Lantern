package dev.wardlantern.mixin;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.mojang.blaze3d.vertex.PoseStack;
import dev.wardlantern.LanternModel;
import dev.wardlantern.WardLantern;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.entity.ItemRenderer;
import net.minecraft.client.resources.model.BakedModel;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
@Mixin(ItemRenderer.class)
abstract class LanternRenderMixin {
    @WrapOperation(method="renderStatic(Lnet/minecraft/world/entity/LivingEntity;Lnet/minecraft/world/item/ItemStack;Lnet/minecraft/world/item/ItemDisplayContext;ZLcom/mojang/blaze3d/vertex/PoseStack;Lnet/minecraft/client/renderer/MultiBufferSource;Lnet/minecraft/world/level/Level;III)V",at=@At(value="INVOKE",target="Lnet/minecraft/client/renderer/entity/ItemRenderer;getModel(Lnet/minecraft/world/item/ItemStack;Lnet/minecraft/world/level/Level;Lnet/minecraft/world/entity/LivingEntity;I)Lnet/minecraft/client/resources/model/BakedModel;"))
    private BakedModel wardlantern$model(ItemRenderer renderer,ItemStack stack,Level world,LivingEntity owner,int seed,Operation<BakedModel> original,
        LivingEntity actualOwner,ItemStack actualStack,ItemDisplayContext context,boolean left,PoseStack pose,MultiBufferSource out,Level actualWorld,int light,int overlay,int actualSeed) {
        if (!(stack.getItem() instanceof WardLantern.Lamp)) {
            return original.call(renderer, stack, world, owner, seed);
        }
        return LanternModel.inHand(owner, context, () -> original.call(renderer, stack, world, owner, seed));
    }
}
