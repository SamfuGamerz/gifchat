package com.example.gifchat;

import javax.imageio.*;
import javax.imageio.metadata.*;
import javax.imageio.stream.ImageInputStream;
import java.awt.*;
import java.awt.image.BufferedImage;
import java.io.ByteArrayInputStream;
import java.util.*;
import java.util.List;
import org.w3c.dom.*;

/** Decodes a GIF into fully composed ARGB frames (handles disposal modes). */
public final class GifDecoder {
    public record Decoded(int width, int height, List<int[]> frames, List<Integer> delaysMs) {}

    public static Decoded decode(byte[] data) throws Exception {
        ImageReader reader = ImageIO.getImageReadersByFormatName("gif").next();
        try (ImageInputStream in = ImageIO.createImageInputStream(new ByteArrayInputStream(data))) {
            reader.setInput(in, false);
            int n = Math.min(reader.getNumImages(true), 150);
            int w = 0, h = 0;
            Node sroot = reader.getStreamMetadata().getAsTree("javax_imageio_gif_stream_1.0");
            for (Node c = sroot.getFirstChild(); c != null; c = c.getNextSibling())
                if (c.getNodeName().equals("LogicalScreenDescriptor")) {
                    w = Integer.parseInt(c.getAttributes().getNamedItem("logicalScreenWidth").getNodeValue());
                    h = Integer.parseInt(c.getAttributes().getNamedItem("logicalScreenHeight").getNodeValue());
                }
            if (w <= 0 || h <= 0 || w > 1000 || h > 1000) throw new IllegalArgumentException("bad gif size");

            BufferedImage canvas = new BufferedImage(w, h, BufferedImage.TYPE_INT_ARGB);
            List<int[]> frames = new ArrayList<>();
            List<Integer> delays = new ArrayList<>();
            for (int i = 0; i < n; i++) {
                BufferedImage img = reader.read(i);
                int x = 0, y = 0, delay = 10; String disposal = "none";
                Node root = reader.getImageMetadata(i).getAsTree("javax_imageio_gif_image_1.0");
                for (Node c = root.getFirstChild(); c != null; c = c.getNextSibling()) {
                    NamedNodeMap a = c.getAttributes();
                    if (c.getNodeName().equals("ImageDescriptor")) {
                        x = Integer.parseInt(a.getNamedItem("imageLeftPosition").getNodeValue());
                        y = Integer.parseInt(a.getNamedItem("imageTopPosition").getNodeValue());
                    } else if (c.getNodeName().equals("GraphicControlExtension")) {
                        delay = Integer.parseInt(a.getNamedItem("delayTime").getNodeValue());
                        disposal = a.getNamedItem("disposalMethod").getNodeValue();
                    }
                }
                BufferedImage backup = disposal.equals("restoreToPrevious") ? copy(canvas) : null;
                Graphics2D g = canvas.createGraphics();
                g.drawImage(img, x, y, null);
                g.dispose();
                frames.add(canvas.getRGB(0, 0, w, h, null, 0, w));
                delays.add(Math.max(delay, 2) * 10);
                if (disposal.equals("restoreToBackgroundColor")) {
                    Graphics2D g2 = canvas.createGraphics();
                    g2.setComposite(AlphaComposite.Clear);
                    g2.fillRect(x, y, img.getWidth(), img.getHeight());
                    g2.dispose();
                } else if (backup != null) canvas = backup;
            }
            return new Decoded(w, h, frames, delays);
        } finally { reader.dispose(); }
    }

    private static BufferedImage copy(BufferedImage s) {
        BufferedImage c = new BufferedImage(s.getWidth(), s.getHeight(), BufferedImage.TYPE_INT_ARGB);
        Graphics2D g = c.createGraphics(); g.drawImage(s, 0, 0, null); g.dispose();
        return c;
    }
}
