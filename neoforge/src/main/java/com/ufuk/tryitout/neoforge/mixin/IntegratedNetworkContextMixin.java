package com.ufuk.tryitout.neoforge.mixin;

import com.llamalad7.mixinextras.injector.wrapmethod.WrapMethod;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.ufuk.tryitout.neoforge.ModLevels;
import com.ufuk.tryitout.testworld.TestBoundary;
import net.minecraft.world.level.Level;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.Unique;

/** Integrated Dynamics 1.39.3 (optional): every network is updated in the server tick, which belongs to no world. A network
 * in the test world works for the test world. */
@Pseudo
@Mixin(targets = "org.cyclops.integrateddynamics.core.network.Network", remap = false)
public abstract class IntegratedNetworkContextMixin {
    @Unique
    private Level tryitout$level;

    @WrapMethod(method = "update()V", require = 0)
    private void tryitout$updateInOwnWorld(Operation<Void> original) {
        TestBoundary.follow(this.tryitout$ownLevel(), original::call);
    }

    @WrapMethod(method = "updateGuaranteed()V", require = 0)
    private void tryitout$updateGuaranteedInOwnWorld(Operation<Void> original) {
        TestBoundary.follow(this.tryitout$ownLevel(), original::call);
    }

    /** A network never changes its dimension: asked once. */
    @Unique
    private Level tryitout$ownLevel() {
        if (this.tryitout$level == null) {
            this.tryitout$level = ModLevels.ofIntegratedNetwork(this);
        }
        return this.tryitout$level;
    }
}
