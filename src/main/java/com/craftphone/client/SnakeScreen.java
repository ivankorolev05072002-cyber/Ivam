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
            Sounds.lose();
            return;
        }
        body.addFirst(head);
        if (eat) {
            score++;
            Sounds.blip(500, 1300, 0.12);
            if (body.size() < N * N) placeFood(); else over = true;
        }
    }

    @Override
    protected void content(GuiGraphics g, int mx, int my) {
        int ox = left + 8, oy = top + 24;
        for (int i = 0; i < N * N; i++) { // трава в клетку
            int x = ox + i % N * CELL, y = oy + i / N * CELL;
            g.fill(x, y, x + CELL, y + CELL, (i % N + i / N) % 2 == 0 ? 0xFF1C3A20 : 0xFF21442A);
        }
        Pix.art(g, new String[] {"....n.g...", "....ngg...", "..rrnrr...", ".rwrrrrr..", ".rwrrrrr..",
                ".rrrrrrr..", "..rrrrr...", "...r.r...."}, ox + food % N * CELL, oy + food / N * CELL + 1, 1);
        for (int c : body) {
            int x = ox + c % N * CELL, y = oy + c / N * CELL;
            Pix.block(g, x, y, CELL, CELL, c == body.peekFirst() ? 0xFF9BE36A : 0xFF4E9A34);
            if (c == body.peekFirst()) {
                g.fill(x + 2, y + 2, x + 4, y + 4, 0xFF101014);
                g.fill(x + 6, y + 2, x + 8, y + 4, 0xFF101014);
            }
        }
        footer(g, mx, my, (over ? "Конец игры! " : "") + "Счёт: " + score,
                over ? "Мой счёт в Змейке: " + score : null);
    }

    @Override
    public boolean keyPressed(int key, int scan, int mods) {
        int d = direction(key);
        if (d < 0) return super.keyPressed(key, scan, mods);
        if ((d + 2) % 4 != dir) nextDir = d; // нельзя развернуться на 180°
        return true;
    }
}
