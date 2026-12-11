package com.ufuk.tryitout.mixin;

import com.mojang.datafixers.util.Either;
import com.ufuk.tryitout.testworld.TestWorld;
import dev.architectury.event.EventResult;
import net.minecraft.core.BlockPos;
import net.minecraft.world.Container;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.item.ItemStack;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * FTB Quests (optional, no compile dependency): nothing done in the test world counts for quests. Kills, block /
 * entity interactions, crafting, smelting, the per-tick checks (location, dimension, biome, structure, observation,
 * XP, auto-submitted items) and container item detection are skipped there. Targets FTB Quests 2101.1.x; when the
 * mod is missing or its code differs these injections are simply not applied.
 */
@Pseudo
@Mixin(targets = "dev.ftb.mods.ftbquests.FTBQuestsEventHandler", remap = false)
public abstract class FtbQuestsEventsMixin {
    @Inject(method = "playerKill", at = @At("HEAD"), cancellable = true, require = 0)
    private void tryitout$noTestKills(LivingEntity entity, DamageSource source, CallbackInfoReturnable<EventResult> cir) {
        if (TestWorld.blocksProgress(entity)) {
            cir.setReturnValue(EventResult.pass());
        }
    }

    @Inject(method = "playerInteract", at = @At("HEAD"), cancellable = true, require = 0)
    private void tryitout$noTestInteract(Player player, Either<BlockPos, Entity> target,
            CallbackInfoReturnable<EventResult> cir) {
        if (TestWorld.blocksProgress(player)) {
            cir.setReturnValue(EventResult.pass());
        }
    }

    @Inject(method = "playerTick", at = @At("HEAD"), cancellable = true, require = 0)
    private void tryitout$noTestTick(Player player, CallbackInfo ci) {
        if (TestWorld.blocksProgress(player)) {
            ci.cancel();
        }
    }

    @Inject(method = "itemCrafted", at = @At("HEAD"), cancellable = true, require = 0)
    private void tryitout$noTestCrafting(Player player, ItemStack stack, Container grid, CallbackInfo ci) {
        if (TestWorld.blocksProgress(player)) {
            ci.cancel();
        }
    }

    @Inject(method = "itemSmelted", at = @At("HEAD"), cancellable = true, require = 0)
    private void tryitout$noTestSmelting(Player player, ItemStack stack, CallbackInfo ci) {
        if (TestWorld.blocksProgress(player)) {
            ci.cancel();
        }
    }

    @Inject(method = "containerOpened", at = @At("HEAD"), cancellable = true, require = 0)
    private void tryitout$noTestContainers(Player player, AbstractContainerMenu menu, CallbackInfo ci) {
        if (TestWorld.blocksProgress(player)) {
            ci.cancel();
        }
    }
}
