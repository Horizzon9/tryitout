package com.ufuk.tryitout.mixin;

import com.ufuk.tryitout.testworld.TestWorld;
import net.minecraft.server.level.ServerPlayer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * FTB Quests (optional): rewards are not claimed in the test world. They would land in the test character's
 * inventory and be lost on leaving, while the quest would count them as claimed. Claim them back home.
 */
@Pseudo
@Mixin(targets = "dev.ftb.mods.ftbquests.quest.reward.Reward", remap = false)
public abstract class FtbQuestsRewardMixin {
    @Inject(method = "tryClaim", at = @At("HEAD"), cancellable = true, require = 0)
    private void tryitout$noTestClaim(ServerPlayer player, boolean notify, CallbackInfoReturnable<Boolean> cir) {
        if (TestWorld.blocksProgress(player)) {
            player.displayClientMessage(net.minecraft.network.chat.Component.translatable("tryitout.test.no_quest_rewards")
                    .withStyle(net.minecraft.ChatFormatting.RED), true);
            cir.setReturnValue(false);
        }
    }
}
