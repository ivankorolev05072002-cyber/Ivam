package com.craftphone.client;

import net.minecraft.client.gui.GuiGraphics;

import java.util.ArrayDeque;
import java.util.Deque;
import java.util.Random;

public class SnakeScreen extends GameScreen {
    private static final int N = 16, CELL = 10;
    private final Deque<Integer> body = new ArrayDeque<>(); // первая = голова
    private final Random random = new Random();
    private int dir, nextDir, food, ticks, score;
    private boolean over;

    public SnakeScreen() {
        super("Змейка");
        restart();
    }

    @Override
    protected void restart() {
        body.clear();
        body.add(8 * N + 5);
        body.add(8 * N + 4);
        body.add(8 * N + 3);
        dir = nextDir = 1;
        score = ticks = 0;
        over = false;
        placeFood();
    }

    private void placeFood() {
        do { food = random.nextInt(N * N); } while (body.contains(food));
    }

    @Override
    public void tick() {
        if (over || ++ticks % 3 != 0) return;
        dir = nextDir;
        int x = body.peekFirst() % N, y = body.peekFirst() / N;
        if (dir == 0) y--; else if (dir == 1) x++; else if (dir == 2) y++; else x--;
        int head = y * N + x;
        boolean eat = head == food;
        if (!eat) body.removeLast();
        if (x < 0 || y < 0 || x >= N || y >= N || body.contains(head)) {
            over = true;
            return;
        }
        body.addFirst(head);
        if (eat) {
            score++;
            if (body.size() < N * N) placeFood(); else over = true;
        }
    }

    @Override
    protected void content(GuiGraphics g, int mx, int my) {
        int ox = left + 8, oy = top + 24;
        g.fill(ox, oy, ox + N * CELL, oy + N * CELL, 0xFF10151F);
        cell(g, ox, oy, food, 0xFFE04B4B);
        for (int c : body) cell(g, ox, oy, c, c == body.peekFirst() ? 0xFF9BE36A : 0xFF5DAA3C);
        footer(g, mx, my, (over ? "Конец игры! " : "") + "Счёт: " + score,
                over ? "Мой счёт в Змейке: " + score : null);
    }

    private void cell(GuiGraphics g, int ox, int oy, int c, int color) {
        int x = ox + (c % N) * CELL, y = oy + (c / N) * CELL;
        g.fill(x + 1, y + 1, x + CELL, y + CELL, color);
    }

    @Override
    public boolean keyPressed(int key, int scan, int mods) {
        int d = direction(key);
        if (d < 0) return super.keyPressed(key, scan, mods);
        if ((d + 2) % 4 != dir) nextDir = d; // нельзя развернуться на 180°
        return true;
    }
}
