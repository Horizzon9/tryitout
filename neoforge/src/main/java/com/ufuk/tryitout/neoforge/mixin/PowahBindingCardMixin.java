package com.ufuk.tryitout.neoforge.mixin;

import com.llamalad7.mixinextras.injector.ModifyReturnValue;
import com.ufuk.tryitout.testworld.TestLinks;
import java.util.Optional;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.ItemStack;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;

/** Powah 6.2.10 (optional): a player transmitter does not reach its player across the border of the test world. */
@Pseudo
@Mixin(targets = "owmii.powah.item.BindingCardItem", remap = false)
public abstract class PowahBindingCardMixin {
    @ModifyReturnValue(method = "getPlayer", at = @At("RETURN"), require = 0)
    private Optional<ServerPlayer> tryitout$notAcrossBorder(Optional<ServerPlayer> player, ServerLevel level,
            ItemStack card) {
        return player.isPresent() && TestLinks.crosses(level, player.get()) ? Optional.empty() : player;
    }
}
