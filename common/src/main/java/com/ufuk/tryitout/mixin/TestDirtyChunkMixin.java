package com.ufuk.tryitout.mixin;

import com.ufuk.tryitout.testworld.TestDirtyChunks;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.chunk.LevelChunk;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** Every block change in the test dimension marks its chunk for the next reset / exit cleanup. */
@Mixin(LevelChunk.class)
public abstract class TestDirtyChunkMixin {
    @Inject(method = "setBlockState", at = @At("HEAD"))
    private void tryitout$markChanged(BlockPos pos, BlockState state, boolean moved,
            CallbackInfoReturnable<BlockState> cir) {
        TestDirtyChunks.mark(((LevelChunk) (Object) this).getLevel(), pos);
    }
}
