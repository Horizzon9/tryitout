package com.ufuk.tryitout.mixin;

import com.llamalad7.mixinextras.injector.wrapmethod.WrapMethod;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.mojang.brigadier.ParseResults;
import com.ufuk.tryitout.testworld.TestBoundary;
import com.ufuk.tryitout.testworld.TestSessions;
import com.ufuk.tryitout.testworld.TestWorld;
import net.minecraft.ChatFormatting;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * Commands typed by a player in the test world (free unless the server restricts them), and every command run from
 * there (command blocks too) runs for the test world: it cannot change blocks, entities or inventories elsewhere.
 */
@Mixin(Commands.class)
public abstract class TestCommandsMixin {
    @Inject(method = "performCommand", at = @At("HEAD"), cancellable = true)
    private void tryitout$testCommands(ParseResults<CommandSourceStack> parse, String command, CallbackInfo ci) {
        ServerPlayer player = parse.getContext().getSource().getPlayer();
        if (player == null || !TestWorld.isTestWorld(player.level())) {
            return;
        }
        if (TestSessions.quickGameMode(player, command)) {
            ci.cancel();
            return;
        }
        String refusal = TestSessions.commandRefusal(player, command);
        if (refusal != null) {
            player.sendSystemMessage(Component.translatable(refusal).withStyle(ChatFormatting.RED));
            ci.cancel();
        }
    }

    @WrapMethod(method = "performCommand")
    private void tryitout$inSourceWorld(ParseResults<CommandSourceStack> parse, String command,
            Operation<Void> original) {
        ServerLevel level = parse.getContext().getSource().getLevel();
        if (!TestWorld.isTestWorld(level)) {
            original.call(parse, command);
            return;
        }
        TestBoundary.enter(level);
        try {
            original.call(parse, command);
        } finally {
            TestBoundary.leave(level);
        }
    }
}
