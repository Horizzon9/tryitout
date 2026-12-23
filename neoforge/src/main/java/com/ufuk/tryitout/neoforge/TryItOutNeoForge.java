package com.ufuk.tryitout.neoforge;

import com.ufuk.tryitout.TryItOut;
import com.ufuk.tryitout.TryItOutClient;
import com.ufuk.tryitout.platform.SandboxPlatform;
import net.minecraft.resources.ResourceLocation;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.ModContainer;
import net.neoforged.fml.common.Mod;
import net.neoforged.neoforge.attachment.AttachmentType;
import net.neoforged.neoforge.registries.NeoForgeRegistries;

/** Common entry point (client and dedicated server): the server-side test world channel. */
@Mod(TryItOutClient.MOD_ID)
public final class TryItOutNeoForge {
    public TryItOutNeoForge(IEventBus modBus, ModContainer container) {
        TryItOut.init();
        NeoForgeBorderEvents.register();
        ModStorage.register();
        SandboxPlatform.installAttachmentRemover((player, id) -> {
            ResourceLocation key = ResourceLocation.tryParse(id);
            AttachmentType<?> type = key == null ? null : NeoForgeRegistries.ATTACHMENT_TYPES.get(key);
            if (type != null) {
                player.removeData(type);
            }
        });
    }
}
