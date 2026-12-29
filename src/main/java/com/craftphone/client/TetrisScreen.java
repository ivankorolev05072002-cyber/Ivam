package com.craftphone.client;

import net.minecraft.client.gui.GuiGraphics;

import java.util.Random;

public class TetrisScreen extends GameScreen {
    private static final int COLS = 10, ROWS = 18, CELL = 9;
    private static final int[][][] SHAPES = { // клетки фигур: x, y
            {{-1, 0}, {0, 0}, {1, 0}, {2, 0}}, {{0, 0}, {1, 0}, {0, 1}, {1, 1}},
            {{-1, 0}, {0, 0}, {1, 0}, {0, 1}}, {{-1, 0}, {0, 0}, {1, 0}, {1, 1}},
            {{-1, 0}, {0, 0}, {1, 0}, {-1, 1}}, {{-1, 0}, {0, 0}, {0, 1}, {1, 1}},
            {{0, 0}, {1, 0}, {-1, 1}, {0, 1}}};
    private static final int[] COLORS = {
            0xFF4FD0E0, 0xFFE8D44A, 0xFFB060D0, 0xFFE89A3C, 0xFF4A70E0, 0xFFE05050, 0xFF5CC060};

    private final int[][] field = new int[ROWS][COLS]; // 0 пусто, иначе цвет
    private final Random random = new Random();
    private final int[][] piece = new int[4][2];
    private int kind, px, py, ticks, score;
    private boolean over;

    public TetrisScreen() {
        super("Тетрис");
        restart();
    }

    @Override
    protected void restart() {
        for (int[] row : field) java.util.Arrays.fill(row, 0);
        score = ticks = 0;
        over = false;
        spawn();
    }

    private void spawn() {
        kind = random.nextInt(SHAPES.length);
        for (int i = 0; i < 4; i++) piece[i] = SHAPES[kind][i].clone();
        px = COLS / 2 - 1;
        py = 0;
        over = !fits(piece, px, py);
        if (over) Sounds.lose();
    }

    private boolean fits(int[][] cells, int x, int y) {
        for (int[] c : cells) {
            int cx = x + c[0], cy = y + c[1];
            if (cx < 0 || cx >= COLS || cy >= ROWS || cy >= 0 && field[cy][cx] != 0) return false;
        }
        return true;
    }

    private boolean move(int dx, int dy) {
        if (!fits(piece, px + dx, py + dy)) return false;
        px += dx;
        py += dy;
        return true;
    }

    private void rotate() {
        if (kind == 1) return; // квадрат не крутится
        int[][] turned = new int[4][];
        for (int i = 0; i < 4; i++) turned[i] = new int[] {-piece[i][1], piece[i][0]};
        for (int shift : new int[] {0, -1, 1, -2, 2}) { // отодвигаем от стены
            if (fits(turned, px + shift, py)) {
                for (int i = 0; i < 4; i++) piece[i] = turned[i];
                px += shift;
                Sounds.blip(600, 800, 0.12);
                return;
            }
        }
    }

    private void drop() {
        if (move(0, 1)) return;
        for (int[] c : piece) if (py + c[1] >= 0) field[py + c[1]][px + c[0]] = COLORS[kind];
        int lines = 0;
        for (int y = ROWS - 1; y >= 0; y--) {
            boolean full = true;
            for (int v : field[y]) full &= v != 0;
            if (!full) continue;
            for (int k = y; k > 0; k--) field[k] = field[k - 1].clone();
            field[0] = new int[COLS];
            lines++;
            y++; // эту строку проверяем ещё раз
        }
        score += lines * lines * 100;
        if (lines > 0) Sounds.win(); else Sounds.thud();
        spawn();
    }

    @Override
    public void tick() {
        if (!over && ++ticks % Math.max(3, 10 - score / 1000) == 0) drop();
    }

    @Override
    protected void content(GuiGraphics g, int mx, int my) {
        int ox = left + (W - COLS * CELL) / 2, oy = top + 22;
        g.fill(ox, oy, ox + COLS * CELL, oy + ROWS * CELL, 0xFF10151F);
        for (int x = 1; x < COLS; x++) g.fill(ox + x * CELL, oy, ox + x * CELL + 1, oy + ROWS * CELL, 0xFF1C2434);
        for (int y = 0; y < ROWS; y++) {
            for (int x = 0; x < COLS; x++) if (field[y][x] != 0) cell(g, ox, oy, x, y, field[y][x]);
        }
        if (!over) for (int[] c : piece) if (py + c[1] >= 0) cell(g, ox, oy, px + c[0], py + c[1], COLORS[kind]);
        footer(g, mx, my, (over ? "Конец игры! " : "") + "Счёт: " + score,
                over ? "Мой счёт в Тетрисе: " + score : null);
    }

    private void cell(GuiGraphics g, int ox, int oy, int x, int y, int color) {
        Pix.block(g, ox + x * CELL, oy + y * CELL, CELL, CELL, color);
    }

    @Override
    public boolean keyPressed(int key, int scan, int mods) {
        int d = direction(key);
        if (d < 0 && key != 32) return super.keyPressed(key, scan, mods);
        if (over) return true;
        if (key == 32) { // пробел: уронить сразу
            while (move(0, 1)) { }
            drop();
        } else if (d == 0) rotate();
        else if (d == 1) move(1, 0);
        else if (d == 2) drop();
        else move(-1, 0);
        return true;
    }
}
