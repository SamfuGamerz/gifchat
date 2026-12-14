package com.example.gifchat;

import com.mojang.blaze3d.platform.NativeImage;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.texture.DynamicTexture;
import net.minecraft.resources.Identifier;

import java.io.InputStream;
import java.net.URI;
import java.net.http.*;
import java.time.Duration;
import java.util.*;
import java.util.concurrent.*;

/** Downloads + decodes GIFs off-thread, owns one DynamicTexture per GIF, animates it on the render thread. */
public final class GifCache {
    public static final class Gif {
        final String url;
        volatile GifDecoder.Decoded data;   // null until loaded
        volatile boolean failed;
        boolean evicted;
        DynamicTexture texture;
        Identifier id;
        int frame = -1;
        long nextAt;
        public boolean ready() { return texture != null && !evicted; }
        public boolean isFailed() { return failed; }
        public boolean isLoaded() { return data != null; }
        public int width() { return data.width(); }
        public int height() { return data.height(); }
        public Identifier id() { return id; }
        Gif(String url) { this.url = url; }
    }

    private static final Map<String, Gif> CACHE = new LinkedHashMap<>(64, 0.75f, true); // LRU
    private static final ExecutorService POOL = Executors.newFixedThreadPool(2, r -> {
        Thread t = new Thread(r, "gifchat-loader"); t.setDaemon(true); return t; });
    private static final HttpClient HTTP = HttpClient.newBuilder()
            .connectTimeout(Duration.ofSeconds(8)).followRedirects(HttpClient.Redirect.NORMAL).build();
    private static final int MAX_BYTES = 8 * 1024 * 1024;
    private static int counter = 0;

    public static Gif get(String url) {
        Gif g = CACHE.get(url);
        if (g != null) return g;
        if (CACHE.size() > 80) evictOne();
        g = new Gif(url);
        CACHE.put(url, g);
        final Gif fg = g;
        POOL.submit(() -> {
            try {
                HttpResponse<InputStream> r = HTTP.send(HttpRequest.newBuilder(URI.create(url))
                        .timeout(Duration.ofSeconds(15)).GET().build(), HttpResponse.BodyHandlers.ofInputStream());
                if (r.statusCode() != 200) throw new RuntimeException("HTTP " + r.statusCode());
                byte[] bytes = r.body().readNBytes(MAX_BYTES + 1);
                if (bytes.length > MAX_BYTES) throw new RuntimeException("gif too big");
                fg.data = GifDecoder.decode(bytes);
            } catch (Exception e) { GifChatMod.LOG.warn("GIF load failed {}: {}", url, e.toString()); fg.failed = true; }
        });
        return g;
    }

    /** Call every frame from the render thread before drawing. Returns true if drawable. */
    public static boolean tick(Gif g) {
        if (g.failed || g.data == null || g.evicted) return false;
        GifDecoder.Decoded d = g.data;
        if (g.texture == null) {
            NativeImage img = new NativeImage(d.width(), d.height(), true);
            g.texture = new DynamicTexture(() -> "gifchat", img);
            g.id = Identifier.fromNamespaceAndPath("gifchat", "gif/" + (counter++));
            Minecraft.getInstance().getTextureManager().register(g.id, g.texture);
        }
        long now = System.currentTimeMillis();
        if (g.frame < 0 || now >= g.nextAt) {
            g.frame = (g.frame + 1) % d.frames().size();
            g.nextAt = now + d.delaysMs().get(g.frame);
            int[] px = d.frames().get(g.frame);
            NativeImage img = g.texture.getPixels();
            for (int y = 0; y < d.height(); y++)
                for (int x = 0; x < d.width(); x++)
                    img.setPixel(x, y, px[y * d.width() + x]); // ARGB
            g.texture.upload();
        }
        return true;
    }

    private static void evictOne() {
        Iterator<Map.Entry<String, Gif>> it = CACHE.entrySet().iterator();
        if (!it.hasNext()) return;
        Gif g = it.next().getValue(); it.remove(); g.evicted = true;
        if (g.texture != null) { Minecraft.getInstance().getTextureManager().release(g.id); g.texture.close(); }
    }
}
