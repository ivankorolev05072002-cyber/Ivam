package com.craftphone.client;

import net.minecraft.client.gui.GuiGraphics;

public class BreakoutScreen extends ArcadeScreen {
    private static final int SW = 160, SH = 160, PAD = 32;
    private final boolean[] bricks = new boolean[40];
    private float x, y, vx, vy;
    private int pad, lives, score, left40;

    public BreakoutScreen() {
        super("Арканоид", 176, 230);
        restart();
    }

    @Override
    protected void restart() {
        lives = 3;
        score = 0;
        pad = (SW - PAD) / 2;
        wall();
        serve();
    }

    private void wall() {
        java.util.Arrays.fill(bricks, true);
        left40 = bricks.length;
    }

    private void serve() {
        x = SW / 2f;
        y = SH - 40;
        vx = 2.5f;
        vy = -3.5f;
    }

    @Override
    public void tick() {
        if (lives <= 0) return;
        if (held(65, 263)) pad -= 7;
        if (held(68, 262)) pad += 7;
        pad = Math.max(0, Math.min(SW - PAD, pad));
        x += vx;
        y += vy;
        if (x < 0 || x > SW - 4) vx = -vx;
        if (y < 0) vy = -vy;
        int col = (int) x / 20, row = ((int) y - 10) / 10, i = row * 8 + col;
        if (y >= 10 && col >= 0 && col < 8 && row < 5 && bricks[i]) {
            bricks[i] = false;
            vy = -vy;
            score += 10;
            Sounds.blip(600 + row * 150, 900 + row * 150, 0.12);
            if (--left40 == 0) wall();
        }
        if (vy > 0 && y >= SH - 12 && y < SH - 6 && x + 4 >= pad && x <= pad + PAD) {
            vy = -vy;
            vx = (x - pad - PAD / 2f) / 4;
            Sounds.blip(350, 450, 0.12);
        }
        if (y > SH) {
            lives--;
            Sounds.lose();
            serve();
        }
    }

    @Override
    protected void content(GuiGraphics g, int mx, int my) {
        int ox = left + 8, oy = top + 24;
        g.fill(ox, oy, ox + SW, oy + SH, 0xFF10151F);
        for (int i = 0; i < bricks.length; i++) {
            if (!bricks[i]) continue;
            int bx = ox + i % 8 * 20, by = oy + 10 + i / 8 * 10;
            Pix.block(g, bx, by, 20, 10, 0xFFD84848 + (i / 8) * 0x002800);
        }
        Pix.block(g, ox + pad, oy + SH - 9, PAD, 6, 0xFFB0B8C8);
        if (y < SH - 4) Pix.art(g, new String[] {".yy.", "ywyo", "yyoo", ".oo."}, ox + (int) x, oy + (int) y, 1);
        footer(g, mx, my, (lives <= 0 ? "Конец! " : "Жизни: " + lives + "  ") + "Очки: " + score,
                lives <= 0 ? "Мой счёт в Арканоиде: " + score : null);
    }
}
