package com.ufuk.tryitout.neoforge.mixin;

import com.ufuk.tryitout.testworld.TestBoundary;
import net.minecraft.core.GlobalPos;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Coerce;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** PneumaticCraft 8.2.24 (optional): an offer of another player is not bought from the test world (the seller would be paid
 * with test items). The built-in offers work. */
@Pseudo
@Mixin(targets = "me.desht.pneumaticcraft.common.inventory.AmadronMenu", remap = false)
public abstract class AmadronOrderMixin {
    @Inject(method = "retrieveOrder", at = @At("HEAD"), cancellable = true, require = 0)
    private static void tryitout$noPlayerOffer(String playerName, @Coerce Object offer, int units, GlobalPos items,
            GlobalPos fluids, CallbackInfoReturnable<?> cir) {
        if (TestBoundary.inTest() && offer.getClass().getSimpleName().equals("AmadronPlayerOffer")) {
            cir.setReturnValue(null);
        }
    }
}
