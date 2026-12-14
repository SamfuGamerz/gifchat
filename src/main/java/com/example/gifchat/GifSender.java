package com.example.gifchat;

import net.minecraft.client.Minecraft;
import java.util.concurrent.CompletableFuture;
import java.util.function.Consumer;

public final class GifSender {
    /** Sends "[gif:url]" as a normal chat message. Call on the main thread (or it re-schedules itself). */
    public static boolean send(String url) {
        if (!GifMessage.isAllowed(url)) return false;
        String msg = GifMessage.encode(url);
        if (msg.length() > 256) return false;
        Minecraft mc = Minecraft.getInstance();
        mc.execute(() -> { if (mc.player != null) mc.player.connection.sendChat(msg); });
        return true;
    }

    /** For pasted links: validate host, download+decode to be sure it is a real GIF, then send. */
    public static void sendChecked(String url, Consumer<String> status, Runnable onSent) {
        url = url.trim();
        final String u = url;
        if (!u.startsWith("https://")) { status.accept("Link https:// se shuru hona chahiye."); return; }
        if (u.contains("tenor.com/view") || u.contains("giphy.com/gifs/") || u.contains("klipy.com/gifs/")) {
            status.accept("Ye website page hai. Direct .gif link chahiye (GIF par right-click > Copy image address)."); return;
        }
        if (!GifMessage.isAllowed(u)) {
            status.accept("Ye site allowed nahi. config/gifchat.json > extraAllowedHosts mein domain daalo."); return;
        }
        if (GifMessage.encode(u).length() > 256) { status.accept("Link bahut lamba hai (chat limit 256)."); return; }
        status.accept("Link check ho raha hai ...");
        CompletableFuture<GifCache.Gif> fut = new CompletableFuture<>();
        Minecraft.getInstance().execute(() -> fut.complete(GifCache.get(u)));
        Thread t = new Thread(() -> {
            try {
                GifCache.Gif g = fut.get();
                long end = System.currentTimeMillis() + 15000;
                while (!g.isLoaded() && !g.isFailed() && System.currentTimeMillis() < end) Thread.sleep(100);
                if (!g.isLoaded()) { status.accept("Ye link GIF ki tarah load nahi hua (direct .gif link do)."); return; }
                if (send(u)) { status.accept("Bhej diya!"); Minecraft.getInstance().execute(onSent); }
                else status.accept("Bhej nahi paye (link/length).");
            } catch (Exception e) { status.accept("Error: " + e.getMessage()); }
        }, "gifchat-url");
        t.setDaemon(true); t.start();
    }
}
