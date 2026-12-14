package com.example.gifchat;

import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.input.KeyEvent;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.client.renderer.RenderPipelines;
import net.minecraft.network.chat.Component;

import java.util.List;

/** YouTube-style GIF browser: search bar, category chips, animated grid, pages, paste-URL mode. */
public class GifScreen extends Screen {
    private static final String[] CHIPS = {"Trending", "Funny", "Meme", "Reaction", "Cat", "Dog", "Anime",
            "Gaming", "Love", "Happy", "Sad", "Dance", "Wow", "Angry"};
    private static final int M = 12, GAP = 6;
    private static final net.minecraft.resources.Identifier LOGO =
            net.minecraft.resources.Identifier.fromNamespaceAndPath("gifchat", "textures/gui/logo.png");

    private enum Mode { SEARCH, URL }
    private Mode mode;
    private String query;
    private int page = 1;
    private int perPage = 12;
    private volatile List<KlipyClient.Result> results = List.of();
    private volatile boolean loading;
    private volatile String status = "";
    private String keepText = "";
    private boolean firstInit = true;
    private long lastScroll;

    private EditBox box;
    private Button modeBtn;
    private int cols, rows, cellW, cellH, gridX, gridY;

    public GifScreen(String initialQuery, boolean urlMode) {
        super(Component.literal("GIF"));
        this.query = initialQuery == null || initialQuery.isBlank() ? "trending" : initialQuery;
        this.mode = urlMode ? Mode.URL : Mode.SEARCH;
        if (!query.equals("trending") && !urlMode) keepText = query;
    }

    @Override
    protected void init() {
        if (box != null) keepText = box.getValue();
        int right = width - M;
        // ---- top bar
        int xBtnW = 20, modeW = 70, searchW = 60;
        int boxX = M + 34, boxW = right - xBtnW - modeW - searchW - boxX - GAP * 3;
        box = new EditBox(font, boxX, 10, Math.max(80, boxW), 20, Component.literal("search"));
        box.setMaxLength(240);
        box.setValue(keepText);
        addRenderableWidget(box);
        setInitialFocus(box);
        int x = boxX + box.getWidth() + GAP;
        addRenderableWidget(Button.builder(Component.literal(mode == Mode.URL ? "Send" : "Search"), b -> submit())
                .bounds(x, 10, searchW, 20).build());
        x += searchW + GAP;
        modeBtn = Button.builder(Component.literal(mode == Mode.URL ? "Mode: URL" : "Mode: Search"), b -> toggleMode())
                .bounds(x, 10, modeW, 20).build();
        addRenderableWidget(modeBtn);
        x += modeW + GAP;
        addRenderableWidget(Button.builder(Component.literal("X"), b -> onClose()).bounds(x, 10, xBtnW, 20).build());
        updateHint();

        // ---- category chips (like YouTube)
        int cx = M, cy = 36;
        for (String chip : CHIPS) {
            int w = font.width(chip) + 14;
            if (cx + w > right) break;
            addRenderableWidget(Button.builder(Component.literal(chip), b -> {
                mode = Mode.SEARCH; modeBtn.setMessage(Component.literal("Mode: Search"));
                box.setValue(chip.equals("Trending") ? "" : chip);
                startSearch(chip.equals("Trending") ? "trending" : chip, 1);
            }).bounds(cx, cy, w, 18).build());
            cx += w + 4;
        }

        // ---- page buttons
        int by = height - 26;
        addRenderableWidget(Button.builder(Component.literal("< Prev"), b -> { if (page > 1) startSearch(query, page - 1); })
                .bounds(width / 2 - 100, by, 60, 20).build());
        addRenderableWidget(Button.builder(Component.literal("Next >"), b -> startSearch(query, page + 1))
                .bounds(width / 2 + 40, by, 60, 20).build());

        // ---- grid layout
        gridX = M; gridY = 62;
        int areaW = width - 2 * M, areaH = height - gridY - 32;
        cols = Math.max(2, areaW / 170);
        cellW = (areaW - (cols - 1) * GAP) / cols;
        cellH = (int) (cellW * 0.62);
        rows = Math.max(1, (areaH + GAP) / (cellH + GAP));
        if (firstInit) {
            firstInit = false;
            perPage = cols * rows;
            if (mode == Mode.SEARCH) startSearch(query, 1);
            else status = "Direct .gif link paste karo aur Enter dabao.";
        }
    }

    private void updateHint() {
        box.setHint(Component.literal(mode == Mode.URL ? "Paste direct .gif link here..." : "Search GIFs..."));
    }

    private void toggleMode() {
        mode = mode == Mode.SEARCH ? Mode.URL : Mode.SEARCH;
        modeBtn.setMessage(Component.literal(mode == Mode.URL ? "Mode: URL" : "Mode: Search"));
        box.setValue("");
        updateHint();
        rebuildWidgets();
        status = mode == Mode.URL ? "Direct .gif link paste karo aur Enter dabao." : "";
    }

    private void submit() {
        String text = box.getValue().trim();
        if (mode == Mode.URL) {
            if (text.isEmpty()) return;
            GifSender.sendChecked(text, s -> status = s, this::onClose);
        } else startSearch(text.isEmpty() ? "trending" : text, 1);
    }

    private void startSearch(String q, int p) {
        if (GifConfig.klipyApiKey.isBlank()) {
            status = "config/gifchat.json mein klipyApiKey daalo (klipy.com/developers). URL mode abhi bhi chalta hai.";
            return;
        }
        query = q; page = p; loading = true; status = "";
        final int pp = perPage;
        Thread t = new Thread(() -> {
            try {
                List<KlipyClient.Result> r = KlipyClient.search(q, p, pp);
                results = r;
                status = r.isEmpty() ? "Kuch nahi mila." : "";
            } catch (Exception e) {
                GifChatMod.LOG.error("search failed", e);
                status = "Error: " + e.getMessage();
            } finally { loading = false; }
        }, "gifchat-search");
        t.setDaemon(true); t.start();
    }

    // ------------------------------------------------------------------ rendering
    @Override
    public void extractRenderState(GuiGraphicsExtractor g, int mouseX, int mouseY, float delta) {
        super.extractRenderState(g, mouseX, mouseY, delta);
        g.blit(RenderPipelines.GUI_TEXTURED, LOGO, M, 8, 0, 0, 24, 24, 128, 128, 128, 128);

        List<KlipyClient.Result> list = results;
        int shown = Math.min(list.size(), cols * rows);
        for (int i = 0; i < shown; i++) {
            int x = gridX + (i % cols) * (cellW + GAP);
            int y = gridY + (i / cols) * (cellH + GAP);
            KlipyClient.Result r = list.get(i);
            boolean hover = mouseX >= x && mouseX < x + cellW && mouseY >= y && mouseY < y + cellH;
            g.fill(x, y, x + cellW, y + cellH, 0xFF1B1B1B);
            GifCache.Gif gif = GifCache.get(r.previewUrl());
            if (GifCache.tick(gif)) {
                float sc = Math.min((float) cellW / gif.width(), (float) cellH / gif.height());
                int w = Math.max(1, (int) (gif.width() * sc)), h = Math.max(1, (int) (gif.height() * sc));
                g.blit(RenderPipelines.GUI_TEXTURED, gif.id(), x + (cellW - w) / 2, y + (cellH - h) / 2,
                        0, 0, w, h, gif.width(), gif.height(), gif.width(), gif.height());
            } else {
                g.text(font, gif.isFailed() ? "x" : "...", x + cellW / 2 - 4, y + cellH / 2 - 4, 0xFF888888, false);
            }
            if (hover) {
                g.outline(x, y, cellW, cellH, 0xFFFFFFFF);
                String t = r.title().length() > 38 ? r.title().substring(0, 37) + "…" : r.title();
                g.fill(x, y + cellH - 12, x + cellW, y + cellH, 0xAA000000);
                g.text(font, t, x + 3, y + cellH - 10, 0xFFFFFFFF, false);
            }
        }
        if (loading) g.text(font, "Loading...", gridX, gridY + 4, 0xFFAAAAAA, true);
        g.text(font, "Page " + page, width / 2 - font.width("Page " + page) / 2, height - 21, 0xFFFFFFFF, true);
        String st = status;
        if (!st.isEmpty()) g.text(font, st, M, height - 21, 0xFFFFD27F, true);
    }

    // ------------------------------------------------------------------ input
    @Override
    public boolean mouseClicked(MouseButtonEvent event, boolean doubleClick) {
        if (super.mouseClicked(event, doubleClick)) return true;
        double mx = event.x(), my = event.y();
        List<KlipyClient.Result> list = results;
        int shown = Math.min(list.size(), cols * rows);
        for (int i = 0; i < shown; i++) {
            int x = gridX + (i % cols) * (cellW + GAP);
            int y = gridY + (i / cols) * (cellH + GAP);
            if (mx >= x && mx < x + cellW && my >= y && my < y + cellH) {
                if (GifSender.send(list.get(i).gifUrl())) onClose();
                else status = "Ye GIF bhej nahi sakte (link allowed/lamba).";
                return true;
            }
        }
        return false;
    }

    @Override
    public boolean keyPressed(KeyEvent event) {
        int k = event.key();
        if ((k == 257 || k == 335) && box != null && box.isFocused()) { submit(); return true; } // Enter
        return super.keyPressed(event);
    }

    @Override
    public boolean mouseScrolled(double mx, double my, double sx, double sy) {
        long now = System.currentTimeMillis();
        if (now - lastScroll > 350 && !loading && mode == Mode.SEARCH) {
            if (sy < 0) { lastScroll = now; startSearch(query, page + 1); return true; }
            if (sy > 0 && page > 1) { lastScroll = now; startSearch(query, page - 1); return true; }
        }
        return super.mouseScrolled(mx, my, sx, sy);
    }

    @Override public boolean isPauseScreen() { return false; }
    @Override public void onClose() { this.minecraft.gui.setScreen(null); }
}
