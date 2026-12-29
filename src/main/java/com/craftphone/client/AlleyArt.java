package com.craftphone.client;

/** Текстуры и спрайты «Тёмного квартала»: всё рисуется кодом. */
final class AlleyArt {
    static final int S = 64;
    static final int BRICK = 0, WINDOW = 1, SHUTTER = 2, GRAFFITI = 3, METAL = 4, CRATE = 5, SHELF = 6,
            PANEL = 7, CABINET = 8, PAPER = 9, BOOKS = 10, STONE = 11, DOOR = 12,
            ASPHALT = 13, CONCRETE = 14, CARPET = 15, PARQUET = 16, TILES = 17, CEIL = 18, BEAMS = 19;

    static int[][] textures() {
        int[][] out = new int[20][S * S];
        for (int t = 0; t < out.length; t++) {
            for (int v = 0; v < S; v++) {
                for (int u = 0; u < S; u++) out[t][v * S + u] = PixelCanvas.shade(texel(t, u, v), 0.9 + PixelCanvas.noise(u + t * 90, v) % 8 * 0.028);
            }
        }
        return out;
    }

    private static int texel(int t, int u, int v) {
        int c;
        switch (t) {
            case BRICK, WINDOW, GRAFFITI -> {
                int row = v / 8, b = u + (row % 2) * 8;
                c = v % 8 == 0 || b % 16 == 0 ? 0xFF4C4844 : t == GRAFFITI ? 0xFF5A6070 : 0xFF82402F;
                if (v % 8 == 1 && b % 16 != 0) c = PixelCanvas.shade(c, 1.25);
                if (PixelCanvas.noise(b / 16 + t, row) > 190) c = PixelCanvas.shade(c, 0.72);
                if (t == WINDOW && u > 13 && u < 51 && v > 9 && v < 41) {
                    c = u < 17 || u > 47 || v < 13 || v > 37 || Math.abs(u - 32) < 2 || Math.abs(v - 24) < 2 ? 0xFF241C16 : v % 5 == 0 ? 0xFFB88038 : 0xFFF0B858;
                }
                if (t == WINDOW && u > 11 && u < 53 && v >= 41 && v < 44) c = 0xFF9A948C;
                if (t == GRAFFITI && v > 20 && v < 48) {
                    double w = Math.sin(u / 4.0) * 7 + 33;
                    if (Math.abs(v - w) < 2.5) c = 0xFFE03890;
                    if (Math.abs(v - w - 6) < 1.5 && u % 13 > 3) c = 0xFF30D8C8;
                }
                if (v > 55) c = PixelCanvas.shade(c, 0.6);
            }
            case SHUTTER, METAL -> {
                int k = t == METAL ? u % 8 : v % 6;
                c = PixelCanvas.shade(t == METAL ? 0xFF5C6C74 : 0xFF6A7078, 0.6 + (k < 4 ? k : 7 - k) * 0.16);
                if (PixelCanvas.noise(u / 4, v / 5 + t) > 222) c = 0xFF8A4822;
                if (t == METAL && (v == 6 || v == 58) && u % 8 == 3) c = 0xFFD0D4D8;
            }
            case CRATE -> {
                int e = Math.min(Math.min(u % 32, 31 - u % 32), Math.min(v % 32, 31 - v % 32));
                c = v % 8 == 0 ? 0xFF4A3018 : 0xFF9A6C38;
                if (e < 4 || Math.abs(u % 32 - v % 32) < 3) c = 0xFF7A5028;
                if (e == 4 || e == 0) c = 0xFF3A2410;
                if (e == 2 && (u % 32 == 2 || u % 32 == 29)) c = 0xFFB8BCC0;
            }
            case SHELF -> {
                c = 0xFF17191E;
                int cell = u / 13 + v / 21 * 7, h = 8 + PixelCanvas.noise(cell, 3) % 9;
                if (v % 21 > 19 - h && u % 13 > 1) c = new int[] {0xFF8A6A42, 0xFF4A6A8A, 0xFF7A3A34, 0xFF5A7A4A}[PixelCanvas.noise(cell, 9) % 4];
                if (v % 21 == 14 && u % 13 > 3 && u % 13 < 10) c = 0xFFD8D0B8;
                if (v % 21 > 18 || u < 3 || u > 60) c = 0xFF7A8088;
            }
            case PANEL -> {
                c = v > 40 ? 0xFF4A5A66 : 0xFF9CA6A4;
                if (u % 32 == 0 || v == 40 || v == 41) c = 0xFF2C343A;
                if (u > 38 && u < 58 && v > 10 && v < 28) c = v % 4 == 0 && u % 17 > 3 ? 0xFF505860 : 0xFFE4E2D8;
            }
            case CABINET -> {
                c = u % 32 < 2 || v % 16 == 0 ? 0xFF15181C : 0xFF4C545E;
                if (v % 16 > 6 && v % 16 < 10 && u % 32 > 11 && u % 32 < 21) c = 0xFFC8CCD0;
                if (v % 16 == 4 && u % 32 == 27) c = PixelCanvas.noise(u, v) > 120 ? 0xFF40FF70 : 0xFFFF4040;
            }
            case PAPER -> {
                c = u % 16 < 8 ? 0xFF6E2E3C : 0xFF7C3846;
                if (Math.abs(u % 16 - 8) + Math.abs(v % 20 - 10) < 4) c = 0xFFB08848;
                if (v > 42) c = v < 45 ? 0xFFC0A060 : u % 16 < 2 ? 0xFF2A1810 : 0xFF54341E;
                if (u > 20 && u < 46 && v > 10 && v < 30) c = u < 23 || u > 43 || v < 13 || v > 27 ? 0xFFC09840 : v > 21 ? 0xFF284028 : 0xFF506888;
            }
            case BOOKS -> {
                int book = u / 5 + v / 16 * 13;
                c = v % 16 < 2 || u < 2 || u > 61 ? 0xFF5A3A20 : u % 5 == 0 || v % 16 < 2 + PixelCanvas.noise(book, 1) % 5 ? 0xFF1C100A
                        : new int[] {0xFF8A2C28, 0xFF2C5070, 0xFF306038, 0xFF9A8450, 0xFF583868}[PixelCanvas.noise(book, 5) % 5];
                if (v % 16 == 9 && u % 5 != 0 && c != 0xFF1C100A) c = 0xFFD0B860;
            }
            case STONE -> {
                int b = u + (v / 12 % 2) * 12;
                c = v % 12 == 0 || b % 24 == 0 ? 0xFF1C201C : PixelCanvas.shade(0xFF5C605A, 0.75 + PixelCanvas.noise(b / 24, v / 12) % 5 * 0.09);
                if (PixelCanvas.noise(u / 3, v / 3) + v * 2 > 290) c = 0xFF34502C;
                if (v > 14 && v < 20) c = PixelCanvas.shade(0xFF7A4830, 1.4 - Math.abs(v - 17) * 0.25);
            }
            case DOOR -> {
                c = u % 16 == 0 ? 0xFF2A1608 : 0xFF70441F;
                if (u > 8 && u < 56 && (v > 6 && v < 28 || v > 36 && v < 58)) c = u < 11 || v == 7 || v == 37 ? 0xFF3A200C : 0xFF855428;
                if (Math.hypot(u - 52, v - 33) < 3) c = 0xFFE8C850;
                if (u < 3 || u > 60 || v < 2) c = 0xFF1A0E06;
            }
            case ASPHALT -> {
                int n = PixelCanvas.noise(u, v);
                c = n > 235 ? 0xFF6A6C76 : (u % 32 == 0 || v % 32 == 0) ? 0xFF222428 : 0xFF44464E;
                if (PixelCanvas.noise(u / 3 + v / 7, v / 2) > 244) c = 0xFF18191C;
            }
            case CONCRETE -> {
                c = u == 0 || v == 0 ? 0xFF2A2A28 : PixelCanvas.shade(0xFF66645E, 0.85 + PixelCanvas.noise(u / 6, v / 6) % 4 * 0.07);
                if (v > 28 && v < 34) c = (u + v) % 16 < 8 ? 0xFFC8A020 : 0xFF222220;
            }
            case CARPET -> {
                c = (u + v) % 2 == 0 ? 0xFF34465A : 0xFF2C3C4E;
                if (u % 32 < 2 || v % 32 < 2) c = 0xFF1E2A38;
            }
            case PARQUET -> {
                boolean turn = (u / 16 + v / 16) % 2 == 0;
                int a = turn ? u : v, b = turn ? v : u;
                c = b % 5 == 0 || a % 16 == 0 ? 0xFF2E1A0C : PixelCanvas.shade(0xFF8A5A30, 0.8 + PixelCanvas.noise(b / 5, a / 16) % 4 * 0.1);
            }
            case TILES -> {
                c = u % 16 == 0 || v % 16 == 0 ? 0xFF181C1A : (u / 16 + v / 16) % 2 == 0 ? 0xFF525A52 : 0xFF3E463E;
                if (PixelCanvas.noise(u / 4, v / 4) > 225) c = 0xFF2A3420;
            }
            case CEIL -> c = u % 32 == 0 || v % 32 == 0 ? 0xFF404448 : PixelCanvas.noise(u, v) > 200 ? 0xFF8C9090 : 0xFFA4A8A6;
            default -> c = u % 32 < 6 ? (u % 32 == 0 ? 0xFF181008 : 0xFF5A3C22) : v % 16 == 0 ? 0xFF1C140C : 0xFF3A2C1E;
        }
        return c;
    }

    record Art(int[] px, int w, int h) {
        void dot(int x, int y, int c) {
            if (x >= 0 && y >= 0 && x < w && y < h) px[y * w + x] = c;
        }

        /** Овал с объёмом: левый край светлее, правый темнее. */
        void oval(double cx, double cy, double rx, double ry, int c) {
            for (int y = (int) (cy - ry); y <= cy + ry; y++) {
                for (int x = (int) (cx - rx); x <= cx + rx; x++) {
                    double a = (x - cx) / rx, b = (y - cy) / ry;
                    if (a * a + b * b <= 1) dot(x, y, PixelCanvas.shade(c, 1.05 - a * 0.35));
                }
            }
        }

        void box(int x0, int y0, int bw, int bh, int c) {
            for (int y = y0; y < y0 + bh; y++) {
                for (int x = x0; x < x0 + bw; x++) dot(x, y, PixelCanvas.shade(c, 1.2 - 0.45 * (x - x0) / bw));
            }
        }
    }

    static Art art(String... lines) {
        Art a = new Art(new int[lines[0].length() * lines.length], lines[0].length(), lines.length);
        for (int y = 0; y < lines.length; y++) {
            for (int x = 0; x < a.w; x++) a.px[y * a.w + x] = Pix.color(lines[y].charAt(x));
        }
        return a;
    }

    /** Охранник 32×60: куртка по варианту, спереди или со спины, два кадра шага. */
    static Art guard(int variant, boolean front, int step) {
        Art a = new Art(new int[32 * 60], 32, 60);
        int coat = new int[] {0xFF2A3450, 0xFF4A2A24, 0xFF2E3C28}[variant], legs = 0xFF23252C, skin = 0xFFD8A47C;
        a.box(9, 36, 6, step == 0 ? 21 : 19, legs);
        a.box(17, 36, 6, step == 0 ? 19 : 21, legs);
        a.box(8, step == 0 ? 55 : 53, 8, 4, 0xFF101014);
        a.box(16, step == 0 ? 53 : 55, 8, 4, 0xFF101014);
        a.oval(16, 22, 10, 8, coat);
        a.box(8, 21, 16, 17, coat);
        a.box(4, 19, 5, 17, coat);
        a.box(23, 19, 5, 17, coat);
        a.oval(6, 37, 2.5, 2.5, skin);
        a.oval(26, 37, 2.5, 2.5, skin);
        a.box(8, 34, 16, 3, 0xFF15100C);
        a.oval(16, 9, 6.5, 7.5, front ? skin : 0xFF3A2818);
        a.oval(16, 4, 7.5, 3.5, 0xFF1A1C22);
        a.box(front ? 8 : 12, 6, front ? 16 : 8, 2, 0xFF101014);
        if (front) {
            a.box(12, 9, 3, 2, 0xFF101014);
            a.box(18, 9, 3, 2, 0xFF101014);
            a.box(13, 13, 7, 2, 0xFF5A3428);
            a.box(14, 17, 4, 17, 0xFF8A8C94);
            a.box(15, 34, 3, 3, 0xFFC8A848);
            a.box(25, 34, 3, 16, 0xFF6A6E78);
        } else {
            a.box(11, 24, 10, 6, 0xFFB0B4BC);
            a.box(13, 26, 6, 2, coat);
            a.box(3, 34, 3, 16, 0xFF6A6E78);
        }
        return a;
    }

    /** Лежащий 60×18. */
    static Art body(int variant) {
        Art a = new Art(new int[60 * 18], 60, 18);
        int coat = new int[] {0xFF2A3450, 0xFF4A2A24, 0xFF2E3C28}[variant];
        a.oval(9, 11, 6, 5, 0xFFD8A47C);
        a.oval(7, 8, 6, 3, 0xFF1A1C22);
        a.oval(25, 11, 12, 6, coat);
        a.box(34, 8, 18, 5, 0xFF23252C);
        a.box(32, 13, 18, 4, 0xFF23252C);
        a.box(51, 7, 7, 6, 0xFF101014);
        a.box(18, 15, 14, 3, coat);
        return a;
    }
}
