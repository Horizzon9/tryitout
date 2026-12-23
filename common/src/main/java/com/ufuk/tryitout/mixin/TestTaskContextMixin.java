package com.ufuk.tryitout.mixin;

import com.ufuk.tryitout.testworld.TestBoundary;
import net.minecraft.server.MinecraftServer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.ModifyVariable;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Which world the server works for, where that is not the level that ticks: work put off, and a crash. */
@Mixin(MinecraftServer.class)
public abstract class TestTaskContextMixin {
    /** What code in the test world wants done "next tick" still belongs to the test world. */
    @ModifyVariable(method = "wrapRunnable(Ljava/lang/Runnable;)Lnet/minecraft/server/TickTask;", at = @At("HEAD"),
            argsOnly = true)
    private Runnable tryitout$keepWorld(Runnable task) {
        return TestBoundary.inTest() ? TestBoundary.keepContext(task) : task;
    }

    /**
     * A crash in the test world's tick comes here straight from there. The real world must not be saved as if test
     * world code reached into it: its chests would be written without their contents.
     */
    @Inject(method = "stopServer", at = @At("HEAD"))
    private void tryitout$endTick(CallbackInfo ci) {
        TestBoundary.closeAll();
    }
}
