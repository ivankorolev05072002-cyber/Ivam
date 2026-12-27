package com.craftphone.client;

import net.minecraft.client.gui.GuiGraphics;

import java.util.Random;

public class MinesScreen extends GameScreen {
    private static final int N = 9, MINES = 10, CELL = 17;
    private final boolean[] mine = new boolean[N * N];
    private final boolean[] open = new boolean[N * N];
    private final boolean[] flag = new boolean[N * N];
    private boolean placed, lost, won;
    private int ticks, opened;

    public MinesScreen() { super("Крипер-сапёр"); }

    @Override
    protected void restart() {
        for (int i = 0; i < N * N; i++) mine[i] = open[i] = flag[i] = false;
        placed = lost = won = false;
        ticks = opened = 0;
    }

    @Override
    public void tick() {
        if (placed && !lost && !won) ticks++;
    }

    private boolean near(int a, int b) {
        return Math.abs(a % N - b % N) <= 1 && Math.abs(a / N - b / N) <= 1;
    }

    private int around(int c) {
        int n = 0;
        for (int i = 0; i < N * N; i++) if (mine[i] && near(c, i)) n++;
        return n;
    }

    private void dig(int c) {
        if (lost || won || flag[c] || open[c]) return;
        if (!placed) { // первый клик всегда безопасен
            Random r = new Random();
            for (int n = 0; n < MINES; ) {
                int i = r.nextInt(N * N);
                if (!mine[i] && !near(c, i)) { mine[i] = true; n++; }
            }
            placed = true;
        }
        if (mine[c]) { lost = true; return; }
        reveal(c);
        won = opened == N * N - MINES;
    }

    private void reveal(int c) {
        if (open[c]) return;
        open[c] = true;
        flag[c] = false;
        opened++;
        if (around(c) != 0) return;
        for (int i = 0; i < N * N; i++) if (near(c, i) && !mine[i]) reveal(i);
    }

    @Override
    protected void content(GuiGraphics g, int mx, int my) {
        for (int i = 0; i < N * N; i++) {
            int c = i;
            int x = left + 11 + (i % N) * CELL, y = top + 24 + (i / N) * CELL;
            boolean boom = lost && mine[i];
            g.fill(x, y, x + CELL - 1, y + CELL - 1, boom ? 0xFF3FA34D : open[i] ? 0xFF10151F : 0xFF4A5570);
            String s = boom ? "☠" : flag[i] ? "⚑" : open[i] && around(i) > 0 ? String.valueOf(around(i)) : "";
            g.drawCenteredString(font, s, x + CELL / 2, y + 4, flag[i] ? 0xFF6666 : 0xFFFFFF);
            hit(x, y, CELL, CELL, () -> dig(c), () -> { if (!open[c] && !lost && !won) flag[c] = !flag[c]; });
        }
        String status = lost ? "Ssss... БУМ!" : won ? "Победа за " + ticks / 20 + " с!" : "ПКМ: флажок. " + ticks / 20 + " с";
        footer(g, mx, my, status, won ? "Обезвредил всех криперов за " + ticks / 20 + " с!" : null);
    }
}
