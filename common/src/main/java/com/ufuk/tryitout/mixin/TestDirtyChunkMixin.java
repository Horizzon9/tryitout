package com.ufuk.tryitout.mixin;

import com.llamalad7.mixinextras.injector.ModifyReturnValue;
import com.llamalad7.mixinextras.injector.wrapmethod.WrapMethod;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.ufuk.tryitout.testworld.TestBoundary;
import com.ufuk.tryitout.testworld.TestDirtyChunks;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.chunk.LevelChunk;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * Every block change in the test dimension marks its chunk for the next reset / exit cleanup. Code running for the
 * test world cannot change blocks of another world, and block entities (chests, machines) are out of reach across the
 * border in both directions.
 */
@Mixin(LevelChunk.class)
public abstract class TestDirtyChunkMixin {
    @Inject(method = "setBlockState", at = @At("HEAD"), cancellable = true)
    private void tryitout$markChanged(BlockPos pos, BlockState state, boolean moved,
            CallbackInfoReturnable<BlockState> cir) {
        Level level = ((LevelChunk) (Object) this).getLevel();
        if (TestBoundary.cutsWrite(level)) {
            TestBoundary.logRefused(level, "block");
            cir.setReturnValue(null);
            return;
        }
        TestDirtyChunks.mark(level, pos);
    }

    /** A block entity may register itself with its mod's network or storage as soon as it is there. */
    @WrapMethod(method = "setBlockEntity")
    private void tryitout$inOwnWorld(BlockEntity blockEntity, Operation<Void> original) {
        Level level = ((LevelChunk) (Object) this).getLevel();
        TestBoundary.enterTest(level);
        try {
            original.call(blockEntity);
        } finally {
            TestBoundary.leaveTest(level);
        }
    }

    // Hot path: RETURN instead of a cancellable HEAD inject, so nothing is allocated per call.
    @ModifyReturnValue(method = "getBlockEntity(Lnet/minecraft/core/BlockPos;Lnet/minecraft/world/level/chunk/LevelChunk$EntityCreationType;)Lnet/minecraft/world/level/block/entity/BlockEntity;",
            at = @At("RETURN"))
    private BlockEntity tryitout$noReachOut(BlockEntity original) {
        return original != null && TestBoundary.cutsReach(((LevelChunk) (Object) this).getLevel()) ? null : original;
    }
}
