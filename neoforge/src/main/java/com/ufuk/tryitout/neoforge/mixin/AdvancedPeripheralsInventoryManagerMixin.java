package com.ufuk.tryitout.neoforge.mixin;

import com.ufuk.tryitout.testworld.TestLinks;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.block.entity.BlockEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * Advanced Peripherals (optional, no compile dependency), layer 2 type B: an inventory manager does not reach its
 * bound player on the other side of the test world border. It finds the player by UUID in any dimension, so a
 * computer in the real world could pull a test character's items into a real chest. Read from the
 * AdvancedPeripherals dev/0.8-1.21.1 branch (commit fd4f01b, 0.8.2a): every inventory call of
 * {@code InventoryManagerPeripheral} reaches the player only through {@code InventoryManagerEntity#getOwnerPlayer()}
 * (via {@code InventoryManagerOwner#getOwner}). With null the computer gets the mod's own "not bound" error.
 * Not yet checked with javap or tried in game.
 */
@Pseudo
@Mixin(targets = "de.srendi.advancedperipherals.common.blocks.blockentities.InventoryManagerEntity", remap = false)
public abstract class AdvancedPeripheralsInventoryManagerMixin {
    @Inject(method = "getOwnerPlayer", at = @At("RETURN"), cancellable = true, require = 0)
    private void tryitout$noBorderPlayer(CallbackInfoReturnable<ServerPlayer> cir) {
        if (TestLinks.crosses(((BlockEntity) (Object) this).getLevel(), cir.getReturnValue())) {
            cir.setReturnValue(null);
        }
    }
}
