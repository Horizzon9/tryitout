package com.ufuk.tryitout.mixin;

import com.llamalad7.mixinextras.injector.wrapmethod.WrapMethod;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.ufuk.tryitout.testworld.TestBoundary;
import net.minecraft.server.level.ServerChunkCache;
import net.minecraft.world.level.Level;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Chunk work (block entities loading and unloading) runs between ticks too: set the chunk's own world. */
@Mixin(targets = "net.minecraft.server.level.ServerChunkCache$MainThreadExecutor")
public abstract class TestChunkContextMixin {
    @Unique
    private Level tryitout$level;

    @Inject(method = "<init>", at = @At("RETURN"))
    private void tryitout$rememberLevel(ServerChunkCache cache, Level level, CallbackInfo ci) {
        this.tryitout$level = level;
    }

    @WrapMethod(method = "doRunTask")
    private void tryitout$inChunksWorld(Runnable task, Operation<Void> original) {
        Level level = this.tryitout$level;
        TestBoundary.enter(level);
        try {
            original.call(task);
        } finally {
            TestBoundary.leave(level);
        }
    }
}
