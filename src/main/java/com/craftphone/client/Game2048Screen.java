package com.craftphone.client;

import net.minecraft.client.gui.GuiGraphics;

import java.util.Random;

public class Game2048Screen extends GameScreen {
    private final int[] board = new int[16];
    private final Random random = new Random();
    private int score;

    public Game2048Screen() {
        super("2048");
        restart();
    }

    @Override
    protected void restart() {
        java.util.Arrays.fill(board, 0);
        score = 0;
        spawn();
        spawn();
    }

    private void spawn() {
        int empty = 0;
        for (int v : board) if (v == 0) empty++;
        if (empty == 0) return;
        int pick = random.nextInt(empty);
        for (int i = 0; i < 16; i++) {
            if (board[i] == 0 && pick-- == 0) {
                board[i] = random.nextInt(10) == 0 ? 4 : 2;
                return;
            }
        }
    }

    /** Индекс k-й клетки ряда, считая от стены, к которой двигаем. */
    private static int index(int dir, int line, int k) {
        return switch (dir) {
            case 0 -> k * 4 + line;
            case 1 -> line * 4 + 3 - k;
            case 2 -> (3 - k) * 4 + line;
            default -> line * 4 + k;
        };
    }

    private void move(int dir) {
        boolean changed = false;
        int before = score;
        for (int line = 0; line < 4; line++) {
            int[] out = new int[4];
            int n = 0;
            boolean merged = false;
            for (int k = 0; k < 4; k++) {
                int v = board[index(dir, line, k)];
                if (v == 0) continue;
                if (n > 0 && !merged && out[n - 1] == v) {
                    out[n - 1] = v * 2;
                    score += v * 2;
                    merged = true;
                } else {
                    out[n++] = v;
                    merged = false;
                }
            }
            for (int k = 0; k < 4; k++) {
                int i = index(dir, line, k);
                if (board[i] != out[k]) changed = true;
                board[i] = out[k];
            }
        }
        if (changed) {
            Sounds.blip(score > before ? 500 : 260, score > before ? 900 : 200, 0.12);
            spawn();
        }
    }

    private boolean over() {
        for (int i = 0; i < 16; i++) {
            if (board[i] == 0) return false;
            if (i % 4 < 3 && board[i] == board[i + 1]) return false;
            if (i < 12 && board[i] == board[i + 4]) return false;
        }
        return true;
    }

    @Override
    protected void content(GuiGraphics g, int mx, int my) {
        for (int i = 0; i < 16; i++) {
            int x = left + 9 + (i % 4) * 40, y = top + 24 + (i / 4) * 40;
            int v = board[i];
            int color = v == 0 ? 0xFF2A3142
                    : 0xFF000000 | java.awt.Color.HSBtoRGB(0.12f - Integer.numberOfTrailingZeros(v) * 0.035f, 0.65f, 0.75f);
            Pix.block(g, x, y, 38, 38, color);
            if (v != 0) g.drawCenteredString(font, String.valueOf(v), x + 19, y + 15, 0xFFFFFF);
        }
        boolean over = over();
        footer(g, mx, my, (over ? "Ходов нет! " : "") + "Счёт: " + score,
                score > 0 ? "Мой счёт в 2048: " + score : null);
    }

    @Override
    public boolean keyPressed(int key, int scan, int mods) {
        int d = direction(key);
        if (d < 0) return super.keyPressed(key, scan, mods);
        move(d);
        return true;
    }
}
