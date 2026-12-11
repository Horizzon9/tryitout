package com.ufuk.tryitout.mixin;

import com.ufuk.tryitout.testworld.TestWorld;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.ItemStack;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Coerce;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * FTB Quests (optional): a player in the test world submits no task, neither by picking items up (inventory
 * detection, see FtbQuestsInventoryMixin) nor with the quest book's submit button: the test character's items are not real.
 */
@Pseudo
@Mixin(targets = {
        // submitTask is overridden by these task types (FTB Quests 2101.1.39), so each needs its own check.
        "dev.ftb.mods.ftbquests.quest.task.Task", "dev.ftb.mods.ftbquests.quest.task.AbstractBooleanTask",
        "dev.ftb.mods.ftbquests.quest.task.CustomTask", "dev.ftb.mods.ftbquests.quest.task.ItemTask",
        "dev.ftb.mods.ftbquests.quest.task.StatTask", "dev.ftb.mods.ftbquests.quest.task.XPTask"}, remap = false)
public abstract class FtbQuestsProgressMixin {
    @Inject(method = "submitTask(Ldev/ftb/mods/ftbquests/quest/TeamData;Lnet/minecraft/server/level/ServerPlayer;"
            + "Lnet/minecraft/world/item/ItemStack;)V", at = @At("HEAD"), cancellable = true, require = 0)
    private void tryitout$noTestSubmit(@Coerce Object teamData, ServerPlayer player, ItemStack stack, CallbackInfo ci) {
        if (TestWorld.blocksProgress(player)) {
            ci.cancel();
        }
    }
}
