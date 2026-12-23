package com.ufuk.tryitout.neoforge.mixin;

import com.ufuk.tryitout.testworld.TestBoundary;
import java.util.function.Supplier;
import net.minecraft.server.network.ServerGamePacketListenerImpl;
import net.minecraft.network.protocol.common.ServerCommonPacketListener;
import net.neoforged.neoforge.network.handling.ServerPayloadContext;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyVariable;

/** Mods' own packets (buttons, wireless terminals) are handled for the world their player is in. */
@Mixin(value = ServerPayloadContext.class, remap = false)
public abstract class PayloadContextMixin {
    @Shadow
    @Final
    private ServerCommonPacketListener listener;

    @ModifyVariable(method = "enqueueWork(Ljava/lang/Runnable;)Ljava/util/concurrent/CompletableFuture;",
            at = @At("HEAD"), argsOnly = true)
    private Runnable tryitout$inPlayersWorld(Runnable task) {
        return this.listener instanceof ServerGamePacketListenerImpl game
                ? TestBoundary.forPlayer(game.player, task) : task;
    }

    @ModifyVariable(method = "enqueueWork(Ljava/util/function/Supplier;)Ljava/util/concurrent/CompletableFuture;",
            at = @At("HEAD"), argsOnly = true)
    private <T> Supplier<T> tryitout$inPlayersWorld(Supplier<T> task) {
        return this.listener instanceof ServerGamePacketListenerImpl game
                ? TestBoundary.forPlayer(game.player, task) : task;
    }
}
