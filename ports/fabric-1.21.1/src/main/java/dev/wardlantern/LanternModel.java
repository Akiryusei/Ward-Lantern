package dev.wardlantern;

import dev.wardlantern.mixin.ItemPropertiesAccessor;
import net.minecraft.client.Minecraft;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.entity.LivingEntity;

final class LanternModel {
    static void register() {
        for (var item : new WardLantern.Lamp[]{WardLantern.BASE,WardLantern.GOLD,WardLantern.DIAMOND,WardLantern.NETHERITE,WardLantern.CREATIVE}) {
            ItemPropertiesAccessor.wardlantern$register(item,WardLantern.id("volume"),(stack,world,owner,seed)->WardClient.volume ? 1f : 0f);
            ItemPropertiesAccessor.wardlantern$register(item,WardLantern.id("lit"),(stack,world,owner,seed)->WardClient.lit(stack) ? 1f : 0f);
        }
    }
}
