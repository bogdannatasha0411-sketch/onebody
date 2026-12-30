package dev.onebody;

import com.mojang.blaze3d.platform.GlStateManager;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayConnectionEvents;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.network.PlayerListEntry;
import net.minecraft.client.texture.NativeImage;
import net.minecraft.client.texture.NativeImageBackedTexture;
import net.minecraft.client.util.SkinTextures;
import net.minecraft.util.Identifier;

import java.util.UUID;

/** Склеивает один скин из трех: голова, тело с руками, ноги */
public final class SkinMix {
    private static final Identifier TEXTURE = Identifier.of("onebody", "mixed_skin");
    private static Payloads.Skin parts;
    private static SkinTextures mixed;
    private static int ticks;

    static void init() {
        ClientPlayNetworking.registerGlobalReceiver(Payloads.Skin.ID, (payload, context) -> {
            parts = payload.on() ? payload : null;
            mixed = null;
            ticks = 0;
        });
        ClientPlayConnectionEvents.DISCONNECT.register((handler, client) -> {
            parts = null;
            mixed = null;
        });
        // Скины могут догружаться, поэтому пересобираем раз в две секунды
        ClientTickEvents.END_CLIENT_TICK.register(client -> {
            if (parts != null && ticks++ % 40 == 0) rebuild(client);
        });
    }

    /** null - этому игроку скин не меняем */
    public static SkinTextures get(UUID player) {
        return parts != null && parts.body().equals(player) ? mixed : null;
    }

    private static void rebuild(MinecraftClient client) {
        if (client.getNetworkHandler() == null) return;
        PlayerListEntry head = client.getNetworkHandler().getPlayerListEntry(parts.head());
        PlayerListEntry torso = client.getNetworkHandler().getPlayerListEntry(parts.torso());
        PlayerListEntry legs = client.getNetworkHandler().getPlayerListEntry(parts.legs());
        if (head == null || torso == null || legs == null) return;

        NativeImage result = new NativeImage(64, 64, true);
        try (NativeImage h = read(client, head.getSkinTextures().texture());
             NativeImage t = read(client, torso.getSkinTextures().texture());
             NativeImage l = read(client, legs.getSkinTextures().texture())) {
            for (int x = 0; x < 64; x++) {
                for (int y = 0; y < 64; y++) {
                    boolean isHead = y < 16;
                    boolean isLegs = !isHead && (x < 16 || (x < 32 && y >= 48));
                    NativeImage src = isHead ? h : isLegs ? l : t;
                    result.setColor(x, y, src.getColor(x * src.getWidth() / 64, y * src.getHeight() / 64));
                }
            }
        }
        client.getTextureManager().registerTexture(TEXTURE, new NativeImageBackedTexture(result));
        SkinTextures base = torso.getSkinTextures();  // руки и их ширина - от тела
        mixed = new SkinTextures(TEXTURE, null, base.capeTexture(), base.elytraTexture(), base.model(), base.secure());
    }

    /** Забирает уже загруженную текстуру скина из видеопамяти */
    private static NativeImage read(MinecraftClient client, Identifier id) {
        client.getTextureManager().getTexture(id).bindTexture();
        int width = GlStateManager._getTexLevelParameter(3553, 0, 4096);
        int height = GlStateManager._getTexLevelParameter(3553, 0, 4097);
        NativeImage image = new NativeImage(width, height, false);
        image.loadFromTextureImage(0, false);
        return image;
    }
}
