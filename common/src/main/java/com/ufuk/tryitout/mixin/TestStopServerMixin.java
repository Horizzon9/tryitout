package com.ufuk.tryitout.mixin;

import net.minecraft.Util;
import net.minecraft.server.MinecraftServer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * The other half of {@link ChunkUnloadRoundMixin}: a closing round leaves chunk loading one millisecond, counted from
 * the round's start. A round that took longer left nothing, so the millisecond starts after the round's own work.
 */
@Mixin(MinecraftServer.class)
public abstract class TestStopServerMixin {
    @Shadow
    protected long nextTickTimeNanos;

    @Inject(method = "stopServer", at = @At(value = "INVOKE",
            target = "Lnet/minecraft/server/MinecraftServer;waitUntilNextTick()V"), require = 0)
    private void tryitout$timeForChunks(CallbackInfo ci) {
        this.nextTickTimeNanos = Util.getNanos() + 1_000_000L;
    }
}
