package com.example.gifchat;

import java.net.URI;
import java.util.List;
import java.util.Optional;
import java.util.regex.*;

/** Chat wire format: "[gif:https://host/path.gif]"  (plain text -> works on every server). */
public final class GifMessage {
    private static final Pattern P = Pattern.compile("\\[gif:(https://[^\\]\\s]{5,230})\\]");
    // Built-in trusted hosts. More can be added in config (extraAllowedHosts).
    private static final List<String> BUILTIN = List.of("klipy.com", "klipy.co", "giphy.com");

    public static String encode(String url) { return "[gif:" + url + "]"; }

    public static Optional<String> parse(String chatText) {
        Matcher m = P.matcher(chatText);
        if (!m.find()) return Optional.empty();
        String url = m.group(1);
        return isAllowed(url) ? Optional.of(url) : Optional.empty();
    }

    public static boolean isAllowed(String url) {
        try {
            URI u = URI.create(url);
            if (!"https".equals(u.getScheme()) || u.getHost() == null) return false;
            if (GifConfig.allowAnyHost) return true;
            String h = u.getHost().toLowerCase();
            for (String a : BUILTIN) if (h.equals(a) || h.endsWith("." + a)) return true;
            for (String a : GifConfig.extraAllowedHosts) if (h.equals(a) || h.endsWith("." + a)) return true;
        } catch (Exception ignored) {}
        return false;
    }
}
