package com.ufuk.tryitout.neoforge.mixin;

import com.llamalad7.mixinextras.injector.wrapmethod.WrapMethod;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.ufuk.tryitout.testworld.TestBoundary;
import net.minecraft.world.level.Level;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.Shadow;

/** Ars Nouveau 5.14.0 (optional): a delayed spell goes off in the server tick, maybe after its caster has left the test
 * world. It still belongs to the test world: what it picks up stays there. */
@Pseudo
@Mixin(targets = "com.hollingsworth.arsnouveau.api.event.DelayedSpellEvent", remap = false)
public abstract class ArsDelayedSpellMixin {
    @Shadow
    @Final
    public Level world;

    @WrapMethod(method = "tick(Z)V", require = 0)
    private void tryitout$inOwnWorld(boolean serverSide, Operation<Void> original) {
        TestBoundary.enterTest(this.world);
        try {
            original.call(serverSide);
        } finally {
            TestBoundary.leaveTest(this.world);
        }
    }
}
