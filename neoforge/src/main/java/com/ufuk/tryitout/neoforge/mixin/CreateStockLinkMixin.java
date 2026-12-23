package com.ufuk.tryitout.neoforge.mixin;

import com.ufuk.tryitout.neoforge.ModLevels;
import com.ufuk.tryitout.testworld.TestBoundary;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Coerce;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** Create 6.0.10 (optional): stock links find each other by network id in every dimension. A link on the other side of the
 * border does not count. */
@Pseudo
@Mixin(targets = "com.simibubi.create.content.logistics.packagerLink.LogisticallyLinkedBehaviour", remap = false)
public abstract class CreateStockLinkMixin {
    @Inject(method = "isValidLink", at = @At("HEAD"), cancellable = true, require = 0)
    private static void tryitout$notAcrossBorder(@Coerce Object link, CallbackInfoReturnable<Boolean> cir) {
        if (link != null && TestBoundary.cutsReach(ModLevels.of(link, "getWorld"))) {
            cir.setReturnValue(false);
        }
    }
}
