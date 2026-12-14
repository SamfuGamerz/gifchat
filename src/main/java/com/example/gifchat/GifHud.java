package com.example.gifchat;

import net.fabricmc.fabric.api.client.rendering.v1.hud.*;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.ChatScreen;
import net.minecraft.client.renderer.RenderPipelines;
import net.minecraft.resources.Identifier;

import java.util.*;

/** Shows incoming GIFs in a stack just above the chat box (bottom-left). */
public final class GifHud {
    private record Active(String url, String sender, long expiresAt) {}
    private static final List<Active> ACTIVE = new ArrayList<>();
    private static final int MAX_SHOWN = 3, TARGET_H = 90;

    public static void show(String url, String sender) {
        GifCache.get(url); // start loading now
        ACTIVE.add(new Active(url, sender, System.currentTimeMillis() + GifConfig.displaySeconds * 1000L));
        while (ACTIVE.size() > MAX_SHOWN) ACTIVE.remove(0);
    }

    public static void register() {
        HudElementRegistry.attachElementAfter(VanillaHudElements.CHAT,
                Identifier.fromNamespaceAndPath("gifchat", "gif_overlay"), GifHud::render);
    }

    private static void render(GuiGraphicsExtractor g, net.minecraft.client.DeltaTracker dt) {
        Minecraft mc = Minecraft.getInstance();
        long now = System.currentTimeMillis();
        boolean chatOpen = mc.gui.screen() instanceof ChatScreen;
        ACTIVE.removeIf(a -> !chatOpen && now > a.expiresAt());
        int y = mc.getWindow().getGuiScaledHeight() - 48;
        for (int i = ACTIVE.size() - 1; i >= 0; i--) {
            Active a = ACTIVE.get(i);
            GifCache.Gif gif = GifCache.get(a.url());
            if (!GifCache.tick(gif)) continue;
            int h = Math.min(TARGET_H, gif.height());
            int w = Math.max(1, gif.width() * h / gif.height());
            y -= h + 4;
            g.blit(RenderPipelines.GUI_TEXTURED, gif.id(), 6, y, 0, 0, w, h,
                    gif.width(), gif.height(), gif.width(), gif.height());
            g.text(mc.font, a.sender(), 8, y - 10, 0xFFFFFFFF, true);
            y -= 10;
        }
    }
}
