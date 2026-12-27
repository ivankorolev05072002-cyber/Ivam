package com.craftphone.client;

import net.minecraft.client.gui.GuiGraphics;

import java.util.Random;

/** Лети между трубами: пробел или клик по полю. */
public class BirdScreen extends GameScreen {
    private static final int SIZE = 160, BIRD_X = 30, GAP = 52, PIPE = 20;
    private final Random random = new Random();
    private float y, speed;
    private int pipeX, gapY, score;
    private boolean started, over;

    public BirdScreen() {
        super("Птичка");
        restart();
    }

    @Override
    protected void restart() {
        y = SIZE / 2f;
        speed = 0;
        score = 0;
        started = over = false;
        newPipe();
    }

    private void newPipe() {
        pipeX = SIZE;
        gapY = 15 + random.nextInt(SIZE - GAP - 30);
    }

    private void flap() {
        if (over) return;
        started = true;
        speed = -4.2f;
    }

    @Override
    public void tick() {
        if (!started || over) return;
        speed += 0.7f;
        y += speed;
        pipeX -= 3;
        if (pipeX + PIPE < 0) newPipe();
        if (pipeX + PIPE < BIRD_X && pipeX + PIPE + 3 >= BIRD_X) score++;
        boolean atPipe = pipeX < BIRD_X + 8 && pipeX + PIPE > BIRD_X;
        if (y < 0 || y + 8 > SIZE || atPipe && (y < gapY || y + 8 > gapY + GAP)) over = true;
    }

    @Override
    protected void content(GuiGraphics g, int mx, int my) {
        int ox = left + (W - SIZE) / 2, oy = top + 24;
        g.fill(ox, oy, ox + SIZE, oy + SIZE, 0xFF12314A);
        int x1 = ox + Math.max(0, pipeX), x2 = ox + Math.min(SIZE, pipeX + PIPE);
        if (x2 > x1) {
            g.fill(x1, oy, x2, oy + gapY, 0xFF5DAA3C);
            g.fill(x1, oy + gapY + GAP, x2, oy + SIZE, 0xFF5DAA3C);
        }
        int by = oy + Math.max(0, Math.min(SIZE - 8, (int) y));
        g.fill(ox + BIRD_X, by, ox + BIRD_X + 8, by + 8, 0xFFFFD84A);
        hit(ox, oy, SIZE, SIZE, this::flap, null);
        if (!started) g.drawCenteredString(font, "Пробел или клик", left + W / 2, oy + 40, 0xFFFFFF);
        footer(g, mx, my, (over ? "Конец игры! " : "") + "Счёт: " + score,
                over ? "Мой счёт в Птичке: " + score : null);
    }

    @Override
    public boolean keyPressed(int key, int scan, int mods) {
        if (key != 32) return super.keyPressed(key, scan, mods);
        flap();
        return true;
    }
}
