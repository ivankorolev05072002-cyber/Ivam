package com.craftphone.client;

import java.awt.Font;
import java.awt.Graphics2D;
import java.awt.RenderingHints;
import java.awt.image.BufferedImage;

/** Впечатывает текст прямо в снимок (RGB565), чтобы он был виден везде, где видно фото. */
final class PhotoText {
    static byte[] apply(byte[] photo, int width, int height, String text, int position, int color) {
        if (text.isBlank()) return photo;
        BufferedImage image = new BufferedImage(width, height, BufferedImage.TYPE_INT_RGB);
        for (int i = 0; i < width * height; i++) {
            int v = (photo[i * 2] & 255) << 8 | (photo[i * 2 + 1] & 255);
            int r = v >> 11 & 31, g = v >> 5 & 63, b = v & 31;
            image.setRGB(i % width, i / width, (r << 3 | r >> 2) << 16 | (g << 2 | g >> 4) << 8 | (b << 3 | b >> 2));
        }
        Graphics2D g = image.createGraphics();
        g.setRenderingHint(RenderingHints.KEY_TEXT_ANTIALIASING, RenderingHints.VALUE_TEXT_ANTIALIAS_OFF);
        int size = 13;
        do {
            g.setFont(new Font(Font.SANS_SERIF, Font.BOLD, size--));
        } while (size >= 8 && g.getFontMetrics().stringWidth(text) > width - 4);
        int x = Math.max(2, (width - g.getFontMetrics().stringWidth(text)) / 2);
        int y = position == 0 ? 14 : position == 1 ? height / 2 + 4 : height - 6;
        g.setColor(java.awt.Color.BLACK); // обводка, чтобы текст читался на любом фоне
        for (int dx = -1; dx <= 1; dx++) {
            for (int dy = -1; dy <= 1; dy++) g.drawString(text, x + dx, y + dy);
        }
        g.setColor(new java.awt.Color(color));
        g.drawString(text, x, y);
        g.dispose();

        byte[] out = new byte[photo.length];
        for (int i = 0; i < width * height; i++) {
            int p = image.getRGB(i % width, i / width);
            int v = (p >> 19 & 31) << 11 | (p >> 10 & 63) << 5 | (p >> 3 & 31);
            out[i * 2] = (byte) (v >> 8);
            out[i * 2 + 1] = (byte) v;
        }
        return out;
    }
}
