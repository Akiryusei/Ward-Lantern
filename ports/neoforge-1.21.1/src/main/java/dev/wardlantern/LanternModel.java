package dev.wardlantern;

import dev.wardlantern.mixin.ItemPropertiesAccessor;
import java.util.function.Supplier;
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraft.world.entity.HumanoidArm;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.entity.LivingEntity;

public final class LanternModel {
    // The hand renderer can retain the previous stack for a frame after a
    // slot packet. Resolve only the model predicate against the live hand.
    // Inventory icons, dynamic lights and gameplay retain their normal stack.
    private static final ThreadLocal<ItemStack> HAND = new ThreadLocal<>();

    public static <T> T inHand(LivingEntity owner, ItemDisplayContext context, Supplier<T> select) {
        ItemStack previous = HAND.get();
        HumanoidArm arm = switch (context) {
            case FIRST_PERSON_LEFT_HAND, THIRD_PERSON_LEFT_HAND -> HumanoidArm.LEFT;
            case FIRST_PERSON_RIGHT_HAND, THIRD_PERSON_RIGHT_HAND -> HumanoidArm.RIGHT;
            default -> null;
        };
        if (owner == null || arm == null) HAND.remove();
        else HAND.set(arm == owner.getMainArm() ? owner.getMainHandItem() : owner.getOffhandItem());
        try {
            return select.get();
        } finally {
            if (previous == null) HAND.remove();
            else HAND.set(previous);
        }
    }

    private static boolean lit(ItemStack rendered) {
        ItemStack equipped = HAND.get();
        if (equipped == null) return WardClient.lit(rendered);
        return equipped.is(rendered.getItem()) && WardClient.lit(equipped);
    }

    static void register() {
        for (var item : new WardLantern.Lamp[]{WardLantern.BASE,WardLantern.GOLD,WardLantern.DIAMOND,WardLantern.NETHERITE,WardLantern.CREATIVE}) {
            ItemPropertiesAccessor.wardlantern$register(item,WardLantern.id("volume"),(stack,world,owner,seed)->WardClient.volume ? 1f : 0f);
            ItemPropertiesAccessor.wardlantern$register(item,WardLantern.id("lit"),(stack,world,owner,seed)->lit(stack) ? 1f : 0f);
        }
    }
}
