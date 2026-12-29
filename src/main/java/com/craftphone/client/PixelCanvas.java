package com.craftphone.client;

import com.mojang.blaze3d.platform.NativeImage;
import java.util.Arrays;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.renderer.texture.DynamicTexture;
import net.minecraft.resources.ResourceLocation;

/** Свой пиксельный экран: рисуем в массив, потом одной текстурой на телефон. */
final class PixelCanvas {
    final int w, h;
    final int[] data; // ARGB
    private DynamicTexture texture;
    private ResourceLocation id;

    PixelCanvas(int w, int h) {
        this.w = w;
        this.h = h;
        data = new int[w * h];
    }

    void set(int x, int y, int c) {
        if (x >= 0 && y >= 0 && x < w && y < h) data[y * w + x] = c;
    }

    void rect(int x, int y, int rw, int rh, int c) {
        int x0 = Math.max(0, x), x1 = Math.min(w, x + rw);
        if (x0 >= x1) return;
        for (int j = Math.max(0, y); j < Math.min(h, y + rh); j++) Arrays.fill(data, j * w + x0, j * w + x1, c);
    }

    static int shade(int c, double k) {
        int r = Math.min(255, (int) ((c >> 16 & 255) * k));
        int g = Math.min(255, (int) ((c >> 8 & 255) * k));
        int b = Math.min(255, (int) ((c & 255) * k));
        return 0xFF000000 | r << 16 | g << 8 | b;
    }

    /** Постоянный «шум» для зернистых текстур. */
    static int noise(int x, int y) {
        int n = x * 374761393 + y * 668265263;
        n = (n ^ n >>> 13) * 1274126177;
        return (n ^ n >>> 16) & 255;
    }

    /** Спрайт из строк, повёрнутый на angle. Буква выбирает цвет из keys/colors, точка прозрачна. */
    void rotated(double cx, double cy, double angle, String[] art, String keys, int[] colors, double scale) {
        int sw = art[0].length(), sh = art.length;
        int r = (int) (Math.hypot(sw, sh) * scale / 2) + 1;
        double cos = Math.cos(angle), sin = Math.sin(angle);
        for (int y = -r; y <= r; y++) {
            for (int x = -r; x <= r; x++) {
                int u = (int) Math.floor((x * cos + y * sin) / scale + sw / 2.0);
                int v = (int) Math.floor((y * cos - x * sin) / scale + sh / 2.0);
                if (u < 0 || v < 0 || u >= sw || v >= sh) continue;
                int k = keys.indexOf(art[v].charAt(u));
                if (k >= 0) set((int) cx + x, (int) cy + y, colors[k]);
            }
        }
    }

    /** Затемняет прямоугольник: тени и подложки интерфейса. */
    void darken(int x, int y, int rw, int rh) {
        for (int j = Math.max(0, y); j < Math.min(h, y + rh); j++) {
            for (int i = Math.max(0, x); i < Math.min(w, x + rw); i++) dim(i, j);
        }
    }

    private void dim(int x, int y) {
        int c = data[y * w + x];
        data[y * w + x] = 0xFF000000 | (c >> 1 & 0x7F7F7F);
    }

    /** Тень повёрнутого спрайта. */
    void shadow(double cx, double cy, double angle, String[] art, double scale) {
        int sw = art[0].length(), sh = art.length;
        int r = (int) (Math.hypot(sw, sh) * scale / 2) + 1;
        double cos = Math.cos(angle), sin = Math.sin(angle);
        for (int y = -r; y <= r; y++) {
            for (int x = -r; x <= r; x++) {
                int u = (int) Math.floor((x * cos + y * sin) / scale + sw / 2.0);
                int v = (int) Math.floor((y * cos - x * sin) / scale + sh / 2.0);
                int px = (int) cx + x, py = (int) cy + y;
                if (u >= 0 && v >= 0 && u < sw && v < sh && art[v].charAt(u) != '.'
                        && px >= 0 && py >= 0 && px < w && py < h) dim(px, py);
            }
        }
    }

    /** Клуб дыма: половина пикселей круга серые, поэтому сквозь него видно. */
    void smoke(int cx, int cy, int r) {
        for (int y = -r; y <= r; y++) {
            for (int x = -r; x <= r; x++) {
                if (x * x + y * y <= r * r && (cx + x + cy + y & 1) == 0) set(cx + x, cy + y, 0xFF707078);
            }
        }
    }

    void draw(GuiGraphics g, int x, int y, int dw, int dh) {
        if (texture == null) {
            texture = new DynamicTexture(new NativeImage(w, h, false));
            id = Minecraft.getInstance().getTextureManager().register("craftphone_pixels", texture);
        }
        NativeImage image = texture.getPixels();
        for (int j = 0; j < h; j++) {
            for (int i = 0; i < w; i++) {
                int c = data[j * w + i]; // NativeImage хранит ABGR
                image.setPixelRGBA(i, j, c & 0xFF00FF00 | (c & 0xFF) << 16 | (c >> 16 & 0xFF));
            }
        }
        texture.upload();
        g.blit(id, x, y, dw, dh, 0f, 0f, w, h, w, h);
    }

    void close() {
        if (id != null) Minecraft.getInstance().getTextureManager().release(id);
        id = null;
        texture = null;
    }
}
