package com.ufuk.tryitout.mixin;

import com.llamalad7.mixinextras.injector.wrapmethod.WrapMethod;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.ufuk.tryitout.testworld.TestBoundary;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.players.PlayerList;
import org.spongepowered.asm.mixin.Mixin;

/** What happens when a player leaves the server (open menus close, items on the cursor drop) stays in their world. */
@Mixin(PlayerList.class)
public abstract class TestPlayerRemoveMixin {
    @WrapMethod(method = "remove")
    private void tryitout$inPlayersWorld(ServerPlayer player, Operation<Void> original) {
        ServerLevel level = player.serverLevel();
        TestBoundary.enter(level);
        try {
            original.call(player);
        } finally {
            TestBoundary.leave(level);
        }
    }
}
