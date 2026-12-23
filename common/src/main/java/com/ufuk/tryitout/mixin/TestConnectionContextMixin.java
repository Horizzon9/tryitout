package com.ufuk.tryitout.mixin;

import com.llamalad7.mixinextras.injector.wrapmethod.WrapMethod;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.ufuk.tryitout.testworld.TestBoundary;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.network.ServerGamePacketListenerImpl;
import net.minecraft.world.level.Level;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;

/** The player's own tick (inventory items, open menu, worn items) runs outside the level tick: set its world here. */
@Mixin(ServerGamePacketListenerImpl.class)
public abstract class TestConnectionContextMixin {
    @Shadow
    public ServerPlayer player;

    @WrapMethod(method = "tick")
    private void tryitout$inPlayersWorld(Operation<Void> original) {
        Level level = this.player.level();
        TestBoundary.enter(level);
        try {
            original.call();
        } finally {
            TestBoundary.leave(level);
        }
    }
}
