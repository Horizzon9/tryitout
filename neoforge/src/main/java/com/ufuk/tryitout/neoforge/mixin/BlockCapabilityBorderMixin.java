package com.ufuk.tryitout.neoforge.mixin;

import com.ufuk.tryitout.testworld.TestBoundary;
import net.minecraft.world.level.Level;
import net.neoforged.neoforge.capabilities.BlockCapability;
import com.llamalad7.mixinextras.injector.ModifyReturnValue;
import com.llamalad7.mixinextras.sugar.Local;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

/**
 * Layer 1 border: a block capability looked up across the test world border during a level tick is absent.
 * Every block capability lookup ends here: {@code Level#getCapability} (ILevelExtension) and a fresh
 * {@code BlockCapabilityCache} both call this method. Signature and both callers read
 * from the NeoForge 1.21.1 branch source (commit 2ffbdab; C erases to Object); not yet checked with javap
 * against the 21.1.251 jar.
 */
@Mixin(value = BlockCapability.class, remap = false)
public abstract class BlockCapabilityBorderMixin {
    // Hot path (every block capability lookup on the server): RETURN instead of a cancellable HEAD inject, so no
    // CallbackInfoReturnable is allocated per call. The rare cross-border lookup still runs and is then dropped.
    @ModifyReturnValue(method = "getCapability(Lnet/minecraft/world/level/Level;Lnet/minecraft/core/BlockPos;"
            + "Lnet/minecraft/world/level/block/state/BlockState;"
            + "Lnet/minecraft/world/level/block/entity/BlockEntity;Ljava/lang/Object;)Ljava/lang/Object;",
            at = @At("RETURN"))
    private Object tryitout$border(Object original, @Local(argsOnly = true) Level level) {
        return original != null && TestBoundary.cutsBlock(level) ? null : original;
    }
}
