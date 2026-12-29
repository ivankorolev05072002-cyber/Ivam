package com.craftphone.client;

import net.minecraft.client.gui.GuiGraphics;

/** Пиксельные картинки и объёмные блоки для мини-игр. */
final class Pix {
    static int color(char c) {
        return switch (c) {
            case 'k' -> 0xFF101014;
            case 'w' -> 0xFFF4F4F4;
            case 'r' -> 0xFFE03838;
            case 'R' -> 0xFF8A1C1C;
            case 'g' -> 0xFF58C048;
            case 'G' -> 0xFF2C702C;
            case 'b' -> 0xFF4A90E8;
            case 'B' -> 0xFF24408A;
            case 'y' -> 0xFFFFE048;
            case 'o' -> 0xFFF09028;
            case 'n' -> 0xFF9A6434;
            case 'a' -> 0xFFB0B4BC;
            case 'A' -> 0xFF606470;
            case 'p' -> 0xFFD060D0;
            case 's' -> 0xFFEBB890;
            default -> 0;
        };
    }

    /** Рисунок из строк; одинаковые пиксели подряд заливаются одним прямоугольником. */
    static void art(GuiGraphics g, String[] art, int x, int y, int scale) {
        for (int j = 0; j < art.length; j++) {
            for (int i = 0; i < art[j].length(); ) {
                char c = art[j].charAt(i);
                int end = i + 1;
                while (end < art[j].length() && art[j].charAt(end) == c) end++;
                if (color(c) != 0) g.fill(x + i * scale, y + j * scale, x + end * scale, y + (j + 1) * scale, color(c));
                i = end;
            }
        }
    }

    static int shade(int color, double k) {
        int r = Math.min(255, (int) ((color >> 16 & 255) * k));
        int g = Math.min(255, (int) ((color >> 8 & 255) * k));
        int b = Math.min(255, (int) ((color & 255) * k));
        return 0xFF000000 | r << 16 | g << 8 | b;
    }

    /** Блок со светлым верхом и тёмным низом. */
    static void block(GuiGraphics g, int x, int y, int w, int h, int color) {
        g.fill(x, y, x + w, y + h, shade(color, 0.6));
        g.fill(x, y, x + w - 1, y + h - 1, shade(color, 1.35));
        g.fill(x + 1, y + 1, x + w - 1, y + h - 1, color);
        if (w > 6 && h > 6) g.fill(x + 2, y + 2, x + 4, y + 4, shade(color, 1.6));
    }

    static void cloud(GuiGraphics g, int x, int y) {
        art(g, new String[] {"....wwww....", "..wwwwwwww..", ".wwwwwwwwwww", "wwwwwwwwwww."}, x, y, 2);
    }
}
