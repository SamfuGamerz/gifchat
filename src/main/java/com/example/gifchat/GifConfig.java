package com.example.gifchat;

import com.google.gson.*;
import net.fabricmc.loader.api.FabricLoader;
import java.nio.file.*;
import java.util.*;

/** config/gifchat.json */
public final class GifConfig {
    public static String klipyApiKey = "";
    public static String rating = "pg-13";
    public static int displaySeconds = 10;
    public static int resultsPerPage = 15;
    public static String customerId = UUID.randomUUID().toString();
    /** Extra hosts you trust (for /gifurl links), e.g. "i.imgur.com". */
    public static List<String> extraAllowedHosts = new ArrayList<>(List.of(
            "cdn.discordapp.com", "media.discordapp.net", "i.imgur.com", "media.tenor.com"));
    /** DANGEROUS: lets ANY https link load. A griefer can then see your IP. Keep false. */
    public static boolean allowAnyHost = false;

    private static Path path() { return FabricLoader.getInstance().getConfigDir().resolve("gifchat.json"); }

    public static void load() {
        try {
            Path p = path();
            if (Files.exists(p)) {
                JsonObject o = JsonParser.parseString(Files.readString(p)).getAsJsonObject();
                if (o.has("klipyApiKey")) klipyApiKey = o.get("klipyApiKey").getAsString();
                if (o.has("rating")) rating = o.get("rating").getAsString();
                if (o.has("displaySeconds")) displaySeconds = o.get("displaySeconds").getAsInt();
                if (o.has("resultsPerPage")) resultsPerPage = Math.max(8, Math.min(30, o.get("resultsPerPage").getAsInt()));
                if (o.has("customerId")) customerId = o.get("customerId").getAsString();
                if (o.has("allowAnyHost")) allowAnyHost = o.get("allowAnyHost").getAsBoolean();
                if (o.has("extraAllowedHosts")) {
                    extraAllowedHosts = new ArrayList<>();
                    o.getAsJsonArray("extraAllowedHosts").forEach(e -> extraAllowedHosts.add(e.getAsString().toLowerCase()));
                }
            }
            save();
        } catch (Exception e) { GifChatMod.LOG.error("config load failed", e); }
    }

    private static void save() throws Exception {
        JsonObject o = new JsonObject();
        o.addProperty("klipyApiKey", klipyApiKey);
        o.addProperty("rating", rating);
        o.addProperty("displaySeconds", displaySeconds);
        o.addProperty("resultsPerPage", resultsPerPage);
        o.addProperty("customerId", customerId);
        o.addProperty("allowAnyHost", allowAnyHost);
        JsonArray a = new JsonArray(); extraAllowedHosts.forEach(a::add);
        o.add("extraAllowedHosts", a);
        Files.writeString(path(), new GsonBuilder().setPrettyPrinting().create().toJson(o));
    }
}
