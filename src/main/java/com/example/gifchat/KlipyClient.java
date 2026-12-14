package com.example.gifchat;

import com.google.gson.*;
import java.net.URI;
import java.net.URLEncoder;
import java.net.http.*;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.util.*;

public final class KlipyClient {
    /** gifUrl = what gets sent in chat (medium), previewUrl = small one for the grid. */
    public record Result(String title, String gifUrl, String previewUrl) {}

    private static final HttpClient HTTP = HttpClient.newBuilder()
            .connectTimeout(Duration.ofSeconds(8)).followRedirects(HttpClient.Redirect.NORMAL).build();

    public static List<Result> search(String query, int page, int perPage) throws Exception {
        perPage = Math.max(8, Math.min(50, perPage));
        String base = "https://api.klipy.com/api/v1/" + GifConfig.klipyApiKey + "/gifs/";
        String q = "?per_page=" + perPage + "&page=" + page + "&rating=" + GifConfig.rating
                + "&customer_id=" + GifConfig.customerId;
        boolean trending = query == null || query.isBlank() || query.equalsIgnoreCase("trending");
        String url = trending ? base + "trending" + q
                : base + "search" + q + "&q=" + URLEncoder.encode(query, StandardCharsets.UTF_8);
        HttpResponse<String> r = HTTP.send(HttpRequest.newBuilder(URI.create(url))
                .timeout(Duration.ofSeconds(10)).GET().build(), HttpResponse.BodyHandlers.ofString());
        if (r.statusCode() != 200) throw new RuntimeException("KLIPY HTTP " + r.statusCode()
                + (r.statusCode() == 401 || r.statusCode() == 403 ? " (API key galat?)" : ""));
        JsonObject root = JsonParser.parseString(r.body()).getAsJsonObject();
        JsonArray arr = root.getAsJsonObject("data").getAsJsonArray("data");
        List<Result> out = new ArrayList<>();
        for (JsonElement e : arr) {
            JsonObject o = e.getAsJsonObject();
            if (!o.has("files")) continue; // ad slots etc.
            Map<String, String> found = new LinkedHashMap<>();
            walk("", o.get("files"), found);
            String send = pick(found, "md", "medium", "sm", "small");
            String prev = pick(found, "sm", "small", "xs", "tiny", "nano", "md");
            if (send == null) continue;
            if (prev == null) prev = send;
            if (!GifMessage.isAllowed(send) || GifMessage.encode(send).length() > 250) continue;
            String title = o.has("title") && !o.get("title").isJsonNull() ? o.get("title").getAsString() : "GIF";
            out.add(new Result(title.isBlank() ? "GIF" : title, send, GifMessage.isAllowed(prev) ? prev : send));
        }
        return out;
    }

    /** "files" layout is not hard-coded: all .gif URLs are collected and matched by size name. */
    private static String pick(Map<String, String> found, String... prefs) {
        for (String pref : prefs)
            for (var en : found.entrySet())
                for (String seg : en.getKey().toLowerCase().split("/"))
                    if (seg.equals(pref)) return en.getValue();
        return found.isEmpty() ? null : found.values().iterator().next();
    }

    private static void walk(String path, JsonElement e, Map<String, String> out) {
        if (e.isJsonObject()) e.getAsJsonObject().entrySet().forEach(en -> walk(path + "/" + en.getKey(), en.getValue(), out));
        else if (e.isJsonPrimitive() && e.getAsJsonPrimitive().isString()) {
            String s = e.getAsString();
            if (s.startsWith("https://") && s.toLowerCase().contains(".gif")) out.put(path, s);
        }
    }
}
