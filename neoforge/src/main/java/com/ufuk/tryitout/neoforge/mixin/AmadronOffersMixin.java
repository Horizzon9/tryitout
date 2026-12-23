package com.ufuk.tryitout.neoforge.mixin;

import com.ufuk.tryitout.testworld.TestBoundary;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** PneumaticCraft 8.2.24 (optional): offers players make to each other are world-wide. The test world neither adds nor
 * removes one. */
@Pseudo
@Mixin(targets = "me.desht.pneumaticcraft.common.amadron.AmadronOfferManager", remap = false)
public abstract class AmadronOffersMixin {
    @Inject(method = {"addPlayerOffer", "removePlayerOffer"}, at = @At("HEAD"), cancellable = true, require = 0)
    private void tryitout$notFromTest(CallbackInfoReturnable<Boolean> cir) {
        if (TestBoundary.inTest()) {
            cir.setReturnValue(false);
        }
    }
}
