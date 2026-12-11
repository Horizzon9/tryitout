package com.ufuk.tryitout.mixin;

import com.ufuk.tryitout.testworld.TestWorld;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.ItemStack;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** FTB Quests (optional): items a test character picks up or gets are not detected for item tasks. */
@Pseudo
@Mixin(targets = "dev.ftb.mods.ftbquests.util.FTBQuestsInventoryListener", remap = false)
public abstract class FtbQuestsInventoryMixin {
    @Inject(method = "detect", at = @At("HEAD"), cancellable = true, require = 0)
    private static void tryitout$noTestDetect(ServerPlayer player, ItemStack stack, long sourceTask, CallbackInfo ci) {
        if (TestWorld.blocksProgress(player)) {
            ci.cancel();
        }
    }
}
