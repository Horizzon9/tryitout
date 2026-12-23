package com.ufuk.tryitout.mixin;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.llamalad7.mixinextras.sugar.Share;
import com.llamalad7.mixinextras.sugar.ref.LocalIntRef;
import java.util.Queue;
import net.minecraft.server.level.ChunkMap;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

/**
 * Leaving the game inside the test world puts the player back into the real one, whose chunks are just being unloaded:
 * they load again. An unload that has to wait for that loading puts itself back into the queue the game is emptying,
 * without a time limit while it closes. The loading is work for the same thread and never got its turn: "Saving world"
 * did not end. Every entry gets one try per round; what comes back waits for the next one.
 */
@Mixin(ChunkMap.class)
public abstract class ChunkUnloadRoundMixin {
    @WrapOperation(method = "processUnloads", at = @At(value = "INVOKE",
            target = "Ljava/util/Queue;poll()Ljava/lang/Object;"), require = 0)
    private Object tryitout$oncePerRound(Queue<?> queue, Operation<Object> original, @Share("left") LocalIntRef left) {
        if (left.get() == 0) {
            left.set(queue.size() + 1); // first poll of this round
        }
        if (left.get() == 1) {
            return null;
        }
        left.set(left.get() - 1);
        return original.call(queue);
    }
}
