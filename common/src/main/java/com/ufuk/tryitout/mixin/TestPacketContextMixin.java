package com.ufuk.tryitout.mixin;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.llamalad7.mixinextras.sugar.Local;
import com.ufuk.tryitout.testworld.TestBoundary;
import net.minecraft.network.PacketListener;
import net.minecraft.network.protocol.PacketUtils;
import net.minecraft.server.network.ServerGamePacketListenerImpl;
import net.minecraft.util.thread.BlockableEventLoop;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

/** What a player's packet does on the server (clicks, menus, block use) runs for the world that player is in. */
@Mixin(PacketUtils.class)
public abstract class TestPacketContextMixin {
    @WrapOperation(method = "ensureRunningOnSameThread(Lnet/minecraft/network/protocol/Packet;Lnet/minecraft/network/PacketListener;Lnet/minecraft/util/thread/BlockableEventLoop;)V",
            at = @At(value = "INVOKE",
                    target = "Lnet/minecraft/util/thread/BlockableEventLoop;executeIfPossible(Ljava/lang/Runnable;)V"))
    private static void tryitout$inPlayersWorld(BlockableEventLoop<?> loop, Runnable task, Operation<Void> original,
            @Local(argsOnly = true) PacketListener listener) {
        original.call(loop, listener instanceof ServerGamePacketListenerImpl game
                ? TestBoundary.forPlayer(game.player, task) : task);
    }
}
