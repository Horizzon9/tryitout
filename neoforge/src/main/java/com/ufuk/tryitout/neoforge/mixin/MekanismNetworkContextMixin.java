package com.ufuk.tryitout.neoforge.mixin;

import com.llamalad7.mixinextras.injector.wrapmethod.WrapMethod;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.ufuk.tryitout.neoforge.ModLevels;
import com.ufuk.tryitout.testworld.TestBoundary;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;

/** Mekanism 10.7.19 (optional): cable, pipe, tube and heat networks move their contents in the server tick, which belongs
 * to no world. A network in the test world works for the test world. */
@Pseudo
@Mixin(targets = {
        "mekanism.common.content.network.EnergyNetwork",
        "mekanism.common.content.network.FluidNetwork",
        "mekanism.common.content.network.ChemicalNetwork",
        "mekanism.common.content.network.HeatNetwork"
}, remap = false)
public abstract class MekanismNetworkContextMixin {
    @WrapMethod(method = "onUpdate()V", require = 0)
    private void tryitout$inOwnWorld(Operation<Void> original) {
        TestBoundary.follow(ModLevels.of(this, "getWorld"), original::call);
    }
}
