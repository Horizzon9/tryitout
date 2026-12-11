package com.ufuk.tryitout.neoforge.mixin;

import com.ufuk.tryitout.testworld.TestBoundary;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.neoforge.capabilities.BlockCapability;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * Layer 1 border: a block capability looked up across the test world border during a level tick is absent.
 * Every block capability lookup ends here: {@code Level#getCapability} (ILevelExtension) and a fresh
 * {@code BlockCapabilityCache} both call this method. Signature and both callers read
 * from the NeoForge 1.21.1 branch source (commit 2ffbdab; C erases to Object); not yet checked with javap
 * against the 21.1.251 jar.
 */
@Mixin(value = BlockCapability.class, remap = false)
public abstract class BlockCapabilityBorderMixin {
    @Inject(method = "getCapability(Lnet/minecraft/world/level/Level;Lnet/minecraft/core/BlockPos;"
            + "Lnet/minecraft/world/level/block/state/BlockState;"
            + "Lnet/minecraft/world/level/block/entity/BlockEntity;Ljava/lang/Object;)Ljava/lang/Object;",
            at = @At("HEAD"), cancellable = true)
    private void tryitout$border(Level level, BlockPos pos, BlockState state, BlockEntity blockEntity,
            Object context, CallbackInfoReturnable<Object> cir) {
        if (TestBoundary.cutsBlock(level)) {
            cir.setReturnValue(null);
        }
    }
}
