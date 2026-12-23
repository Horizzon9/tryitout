package com.ufuk.tryitout.neoforge.mixin;

import com.llamalad7.mixinextras.injector.wrapmethod.WrapMethod;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.ufuk.tryitout.neoforge.ModLevels;
import com.ufuk.tryitout.testworld.TestBoundary;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;

/** AE2 19.2.20 (optional): crafting and energy of a grid run in the server tick, which belongs to no world. A grid in the
 * test world works for the test world. */
@Pseudo
@Mixin(targets = "appeng.me.Grid", remap = false)
public abstract class Ae2GridContextMixin {
    @WrapMethod(method = "onServerStartTick()V", require = 0)
    private void tryitout$startInOwnWorld(Operation<Void> original) {
        TestBoundary.follow(ModLevels.of(this, "getPivot", "getLevel"), original::call);
    }

    @WrapMethod(method = "onServerEndTick()V", require = 0)
    private void tryitout$endInOwnWorld(Operation<Void> original) {
        TestBoundary.follow(ModLevels.of(this, "getPivot", "getLevel"), original::call);
    }
}
