package dev.wardlantern.mixin;

import dev.wardlantern.WardClient;
import dev.wardlantern.WardLantern;
import net.minecraft.world.item.ItemStack;
import org.spongepowered.asm.mixin.*;
import org.spongepowered.asm.mixin.injection.*;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

// A static item rule cannot tell a raised lamp apart from an identical spare.
// This target exists only when LambDynamicLights is installed.
@Pseudo
@Mixin(targets = "dev.lambdaurora.lambdynlights.resource.item.ItemLightSources", remap = false)
abstract class OptionalLightMixin {
    @Inject(method = "getLuminance", at = @At("HEAD"), cancellable = true, require = 0)
    private void wardlantern$light(ItemStack stack, boolean submerged, CallbackInfoReturnable<Integer> result) {
        if (stack.getItem() instanceof WardLantern.Lamp)
            result.setReturnValue(WardClient.lit(stack) ? 9 : 0);
    }
}
