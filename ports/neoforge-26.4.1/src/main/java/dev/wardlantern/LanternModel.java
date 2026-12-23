package dev.wardlantern;

import com.mojang.serialization.MapCodec;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.renderer.item.properties.conditional.ConditionalItemModelProperty;
import net.minecraft.world.item.*;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.HumanoidArm;

enum LanternModel implements ConditionalItemModelProperty {
    VOLUME, LIT;
    private final MapCodec<LanternModel> codec = MapCodec.unit(this);
    @Override public MapCodec<LanternModel> type() { return codec; }

    @Override public boolean get(ItemStack stack, ClientLevel world, LivingEntity owner, int seed,
                                 ItemDisplayContext context) {
        if (this == VOLUME) return WardClient.volume;
        if (context.firstPerson() || context == ItemDisplayContext.THIRD_PERSON_LEFT_HAND
                || context == ItemDisplayContext.THIRD_PERSON_RIGHT_HAND)
            return WardClient.handLit(owner, context.leftHand() ? HumanoidArm.LEFT : HumanoidArm.RIGHT, stack);
        return WardClient.lit(stack);
    }
}
