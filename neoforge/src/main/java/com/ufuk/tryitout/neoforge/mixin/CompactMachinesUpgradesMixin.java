package com.ufuk.tryitout.neoforge.mixin;

import com.llamalad7.mixinextras.injector.ModifyReturnValue;
import com.ufuk.tryitout.testworld.TestWorld;
import net.minecraft.world.entity.player.Player;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;

/** Compact Machines 7.0.81 (optional): the rooms lie in a dimension that counts as the real world. Their upgrade slots
 * cannot be used from the test world. */
@Pseudo
@Mixin(targets = "dev.compactmods.machines.room.ui.upgrades.RoomUpgradeMenu", remap = false)
public abstract class CompactMachinesUpgradesMixin {
    @ModifyReturnValue(method = "stillValid", at = @At("RETURN"), require = 0)
    private boolean tryitout$notFromTest(boolean valid, Player player) {
        return valid && !TestWorld.isTestWorld(player.level());
    }
}
