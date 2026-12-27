package com.craftphone.client;

import com.mojang.blaze3d.platform.InputConstants;
import net.minecraft.client.gui.GuiGraphics;

public class PongScreen extends GameScreen {
    private static final int SIZE = 160, PAD = 28;
    private float x, y, vx, vy;
    private int me, bot, score, lost;

    public PongScreen() {
        super("Понг");
        restart();
    }

    @Override
    protected void restart() {
        score = lost = 0;
        me = bot = (SIZE - PAD) / 2;
        serve();
    }

    private void serve() {
        x = y = SIZE / 2f;
        vx = -4;
        vy = (float) (Math.random() * 6 - 3);
    }

    private boolean down(int key) {
        return InputConstants.isKeyDown(minecraft.getWindow().getWindow(), key);
    }

    @Override
    public void tick() {
        if (lost >= 5) return;
        if (down(87) || down(265)) me -= 6;
        if (down(83) || down(264)) me += 6;
        me = Math.max(0, Math.min(SIZE - PAD, me));
        bot += (int) Math.max(-3, Math.min(3, y - bot - PAD / 2f));
        x += vx;
        y += vy;
        if (y < 0 || y > SIZE - 4) vy = -vy;
        if (vx < 0 && x < 8) {
            if (y + 4 >= me && y <= me + PAD) {
                vx = -vx * 1.05f;
                vy = (y - me - PAD / 2f) / 3;
            } else {
                lost++;
                serve();
            }
        } else if (vx > 0 && x > SIZE - 12) {
            if (y + 4 >= bot && y <= bot + PAD) vx = -vx;
            else {
                score++;
                serve();
            }
        }
    }

    @Override
    protected void content(GuiGraphics g, int mx, int my) {
        int ox = left + (W - SIZE) / 2, oy = top + 24;
        g.fill(ox, oy, ox + SIZE, oy + SIZE, 0xFF10151F);
        g.fill(ox + 4, oy + me, ox + 8, oy + me + PAD, 0xFF5DAA3C);
        g.fill(ox + SIZE - 8, oy + bot, ox + SIZE - 4, oy + bot + PAD, 0xFFE04B4B);
        g.fill(ox + (int) x, oy + (int) y, ox + (int) x + 4, oy + (int) y + 4, 0xFFFFFFFF);
        footer(g, mx, my, (lost >= 5 ? "Конец! " : "") + "Очки: " + score + "  Пропущено: " + lost + "/5",
                lost >= 5 ? "Мой счёт в Понге: " + score : null);
    }
}
