package com.ufuk.tryitout.mixin;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.ufuk.tryitout.testworld.TestSessions;
import net.minecraft.client.server.IntegratedPlayerList;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerPlayer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

/** Same as {@link TestPlayerSaveMixin} for the single player owner, whose profile is also kept in level.dat. */
@Mixin(IntegratedPlayerList.class)
public abstract class TestIntegratedSaveMixin {
    @WrapOperation(method = "save", at = @At(value = "INVOKE",
            target = "Lnet/minecraft/server/level/ServerPlayer;saveWithoutId(Lnet/minecraft/nbt/CompoundTag;)Lnet/minecraft/nbt/CompoundTag;"))
    private CompoundTag tryitout$saveRealProfile(ServerPlayer player, CompoundTag into,
            Operation<CompoundTag> original) {
        CompoundTag real = TestSessions.realProfileToSave(player);
        return real != null ? real : original.call(player, into);
    }
}
