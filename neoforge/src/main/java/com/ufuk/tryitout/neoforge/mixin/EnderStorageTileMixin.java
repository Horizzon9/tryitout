package com.ufuk.tryitout.neoforge.mixin;

import com.ufuk.tryitout.testworld.TestBoundary;
import net.minecraft.world.level.block.entity.BlockEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** EnderStorage 2.13 and EnderRF 1.1.3 (optional): whoever asks a chest, tank, battery or flask in the test world for its
 * contents, at whatever moment, gets the test world's storage. */
@Pseudo
@Mixin(targets = {
        "codechicken.enderstorage.tile.TileEnderChest",
        "codechicken.enderstorage.tile.TileEnderTank",
        "com.benbenlaw.enderrf.block.entity.TileEnderBattery",
        "com.benbenlaw.enderrf.block.entity.TileEnderFlask"
}, remap = false)
public abstract class EnderStorageTileMixin {
    @Inject(method = "getStorage", at = @At("HEAD"), require = 0)
    private void tryitout$enterOwnWorld(CallbackInfoReturnable<?> cir) {
        TestBoundary.enterTest(((BlockEntity) (Object) this).getLevel());
    }

    @Inject(method = "getStorage", at = @At("RETURN"), require = 0)
    private void tryitout$leaveOwnWorld(CallbackInfoReturnable<?> cir) {
        TestBoundary.leaveTest(((BlockEntity) (Object) this).getLevel());
    }
}
