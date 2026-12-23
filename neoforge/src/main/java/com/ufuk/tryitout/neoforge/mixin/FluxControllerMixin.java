package com.ufuk.tryitout.neoforge.mixin;

import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import com.ufuk.tryitout.testworld.TestBoundary;
import com.ufuk.tryitout.testworld.TestWorld;
import net.minecraft.server.level.ServerPlayer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;

/** Flux Networks 8.0.0 (optional): a controller charges the items of its members only on its own side of the border. */
@Pseudo
@Mixin(targets = "sonar.fluxnetworks.common.device.FluxControllerHandler", remap = false)
public abstract class FluxControllerMixin {
    @ModifyExpressionValue(method = "updatePlayers", at = @At(value = "INVOKE",
            target = "Lnet/minecraft/server/players/PlayerList;getPlayer(Ljava/util/UUID;)Lnet/minecraft/server/level/ServerPlayer;"),
            require = 0)
    private ServerPlayer tryitout$notAcrossBorder(ServerPlayer player) {
        return player != null && TestWorld.isTestWorld(player.level()) != TestBoundary.inTest() ? null : player;
    }
}
