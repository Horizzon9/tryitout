package com.ufuk.tryitout.mixin;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.ufuk.tryitout.testworld.TestSessions;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.storage.PlayerDataStorage;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

/**
 * The player file never holds the test character: while a player is in the test world, their real profile is written
 * instead. Whenever the server dies, the next start finds the real player where they really stood.
 */
@Mixin(PlayerDataStorage.class)
public abstract class TestPlayerSaveMixin {
    @WrapOperation(method = "save", at = @At(value = "INVOKE",
            target = "Lnet/minecraft/world/entity/player/Player;saveWithoutId(Lnet/minecraft/nbt/CompoundTag;)Lnet/minecraft/nbt/CompoundTag;"))
    private CompoundTag tryitout$saveRealProfile(Player player, CompoundTag into, Operation<CompoundTag> original) {
        CompoundTag real = TestSessions.realProfileToSave(player);
        return real != null ? real : original.call(player, into);
    }
}
