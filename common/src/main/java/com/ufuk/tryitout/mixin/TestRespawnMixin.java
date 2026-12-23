package com.ufuk.tryitout.mixin;

import com.ufuk.tryitout.testworld.TestSessions;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.portal.DimensionTransition;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** A death in the test world respawns there directly: the real spawn point (a respawn anchor's charge) stays unused. */
@Mixin(ServerPlayer.class)
public abstract class TestRespawnMixin {
    @Inject(method = "findRespawnPositionAndUseSpawnBlock", at = @At("HEAD"), cancellable = true)
    private void tryitout$respawnInTest(boolean keepInventory, DimensionTransition.PostDimensionTransition after,
            CallbackInfoReturnable<DimensionTransition> cir) {
        DimensionTransition inTest = TestSessions.testRespawn((ServerPlayer) (Object) this, after);
        if (inTest != null) {
            cir.setReturnValue(inTest);
        }
    }
}
