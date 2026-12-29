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
        Sounds.blip(350, 700, 0.12);
    }

    @Override
    public void tick() {
        if (!started || over) return;
        speed += 0.7f;
        y += speed;
        pipeX -= 3;
        if (pipeX + PIPE < 0) newPipe();
        if (pipeX + PIPE < BIRD_X && pipeX + PIPE + 3 >= BIRD_X) {
            score++;
            Sounds.blip(1000, 1500, 0.12);
        }
        boolean atPipe = pipeX < BIRD_X + 8 && pipeX + PIPE > BIRD_X;
        if (y < 0 || y + 8 > SIZE || atPipe && (y < gapY || y + 8 > gapY + GAP)) {
            over = true;
            Sounds.lose();
        }
    }

    @Override
    protected void content(GuiGraphics g, int mx, int my) {
        int ox = left + (W - SIZE) / 2, oy = top + 24;
        for (int i = 0; i < 8; i++) g.fill(ox, oy + i * 20, ox + SIZE, oy + i * 20 + 20, Pix.shade(0xFF4A98D8, 0.75 + i * 0.07));
        Pix.cloud(g, ox + 14, oy + 18);
        Pix.cloud(g, ox + 100, oy + 50);
        int x1 = ox + Math.max(0, pipeX), x2 = ox + Math.min(SIZE, pipeX + PIPE);
        if (x2 - x1 > 3) {
            Pix.block(g, x1, oy, x2 - x1, gapY, 0xFF4CA838);
            Pix.block(g, x1, oy + gapY - 8, x2 - x1, 8, 0xFF62C048);
            Pix.block(g, x1, oy + gapY + GAP, x2 - x1, SIZE - gapY - GAP, 0xFF4CA838);
            Pix.block(g, x1, oy + gapY + GAP, x2 - x1, 8, 0xFF62C048);
        }
        int by = oy + Math.max(0, Math.min(SIZE - 8, (int) y));
        Pix.art(g, new String[] {"...kkk...", ".kyyywwk.", "kyyyywkk.", speed < 0 ? "kwwyyyyoo" : "kyyyyyyoo",
                speed < 0 ? "kyyyyyooo" : "kwwyyyooo", ".kyyyyk..", "..kkkk..."}, ox + BIRD_X, by, 1);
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
