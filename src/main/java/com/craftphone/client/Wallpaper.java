package com.craftphone.client;

import com.craftphone.Net;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.resources.ResourceLocation;

/** Фоны: простые тёмные узоры или фото, обрезанное по форме экрана. */
final class Wallpaper {
    private static final int[][] COLORS = {
            {0xFF151A24, 0xFF1F2634}, {0xFF1A1524, 0xFF2A2038}, {0xFF101F1C, 0xFF2A453F}, {0xFF22171A, 0xFF34232A}};

    static void draw(GuiGraphics g, int x, int y, int w, int h) {
        int id = ClientState.data.wallPhoto();
        ResourceLocation texture = id == 0 ? null : ClientState.photo(id);
        if (texture == null) {
            pattern(g, ClientState.data.pattern(), x, y, w, h);
            return;
        }
        int cw = Math.min(Net.PHOTO_W, Net.PHOTO_H * w / h), ch = Math.min(Net.PHOTO_H, Net.PHOTO_W * h / w);
        g.blit(texture, x, y, w, h, (Net.PHOTO_W - cw) / 2f, (Net.PHOTO_H - ch) / 2f,
                cw, ch, Net.PHOTO_W, Net.PHOTO_H);
    }

    static void pattern(GuiGraphics g, int type, int x, int y, int w, int h) {
        int base = COLORS[type][0], accent = COLORS[type][1];
        g.fill(x, y, x + w, y + h, base);
        g.enableScissor(x, y, x + w, y + h);
        for (int row = 0; row * 10 < h; row++) {
            for (int col = 0; col * 10 < w + 20; col++) {
                int px = x + col * 10, py = y + row * 10;
                switch (type) {
                    case 0 -> { if ((row + col) % 2 == 0) g.fill(px, py, px + 10, py + 10, accent); }
                    case 1 -> { if ((row + col) % 3 == 0) g.fill(px, py, px + 10, py + 10, accent); }
                    case 2 -> g.fill(px + 4, py + 4, px + 6, py + 6, accent);
                    default -> {
                        int bx = px - (row % 2) * 10;
                        g.fill(bx, py + 9, bx + 10, py + 10, accent);
                        if (col % 2 == 0) g.fill(bx, py, bx + 1, py + 10, accent);
                    }
                }
            }
        }
        g.disableScissor();
    }
}
