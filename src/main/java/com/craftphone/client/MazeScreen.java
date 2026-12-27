package com.craftphone.client;

import com.mojang.blaze3d.platform.InputConstants;
import java.util.*;
import net.minecraft.client.gui.GuiGraphics;

/** Шутер от первого лица по лабиринту. */
public class MazeScreen extends GameScreen {
    private static final String[] MAP = {
            "################", "#......#.......#", "#.##...#..###..#", "#.#.......#....#",
            "#.#..##...#..#.#", "#....#.......#.#", "###..#..###..#.#", "#.......#......#",
            "#..###..#..##..#", "#....#.....#...#", "#.#..#..#..#.#.#", "#.#.....#....#.#",
            "#.####..####.#.#", "#..........#...#", "#...##.........#", "################"};
    private static final int VW = 288, VH = 164, COLS = VW / 2;

    private static final class Enemy {
        double x, y;
        int hp = 2;
        Enemy(double x, double y) { this.x = x; this.y = y; }
    }

    private final List<Enemy> enemies = new ArrayList<>();
    private final Random random = new Random();
    private final double[] depth = new double[COLS];
    private double px, py, angle;
    private int health, kills, wave, flash;

    public MazeScreen() {
        super("Лабиринт Ада", 300, 230);
        restart();
    }

    @Override
    protected void restart() {
        px = py = 1.5;
        angle = 0.7;
        health = 100;
        kills = wave = 0;
        enemies.clear();
        nextWave();
    }

    private void nextWave() {
        wave++;
        // Выбираем только свободные клетки заранее: старый бесконечный while мог
        // застрять, если случайные координаты постоянно попадали в стены/рядом с игроком.
        List<double[]> spawn = new ArrayList<>();
        for (int y = 1; y < 15; y++) {
            for (int x = 1; x < 15; x++) {
                double sx = x + 0.5, sy = y + 0.5;
                if (!wall(sx, sy) && Math.hypot(sx - px, sy - py) > 4.5) {
                    spawn.add(new double[] {sx, sy});
                }
            }
        }
        java.util.Collections.shuffle(spawn, random);
        int count = Math.min(2 + wave, spawn.size());
        for (int i = 0; i < count; i++) enemies.add(new Enemy(spawn.get(i)[0], spawn.get(i)[1]));
    }

    private boolean wall(double x, double y) {
        int cx = (int) x, cy = (int) y;
        return cx < 0 || cy < 0 || cx >= 16 || cy >= 16 || MAP[cy].charAt(cx) == '#';
    }

    private double ray(double a) {
        double dx = Math.cos(a) * 0.02, dy = Math.sin(a) * 0.02, x = px, y = py;
        int steps = 0;
        while (!wall(x, y) && steps < 1200) {
            x += dx;
            y += dy;
            steps++;
        }
        return steps * 0.02;
    }

    private boolean down(int key) {
        return InputConstants.isKeyDown(minecraft.getWindow().getWindow(), key);
    }

    /** Угол до врага относительно взгляда, от -PI до PI. */
    private double bearing(Enemy e) {
        double a = Math.atan2(e.y - py, e.x - px) - angle;
        return Math.atan2(Math.sin(a), Math.cos(a));
    }

    private boolean visible(Enemy e) {
        return Math.hypot(e.x - px, e.y - py) < ray(Math.atan2(e.y - py, e.x - px));
    }

    @Override
    public void tick() {
        if (health <= 0) return;
        if (flash > 0) flash--;
        if (down(65) || down(263)) angle -= 0.12;
        if (down(68) || down(262)) angle += 0.12;
        double move = (down(87) || down(265) ? 0.14 : 0) - (down(83) || down(264) ? 0.14 : 0);
        double nx = px + Math.cos(angle) * move, ny = py + Math.sin(angle) * move;
        if (!wall(nx, py)) px = nx;
        if (!wall(px, ny)) py = ny;
        int[][] way = distances();
        for (Enemy e : enemies) {
            double d = Math.hypot(e.x - px, e.y - py);
            if (d > 0.8) { // идёт по коридорам, даже если не видит тебя
                int cx = (int) e.x, cy = (int) e.y;
                double tx = px, ty = py;
                if (way[cy][cx] > 1) {
                    int[][] near = {{cx + 1, cy}, {cx - 1, cy}, {cx, cy + 1}, {cx, cy - 1}};
                    for (int[] n : near) {
                        if (!wall(n[0], n[1]) && way[n[1]][n[0]] < way[cy][cx]) {
                            tx = n[0] + 0.5;
                            ty = n[1] + 0.5;
                            break;
                        }
                    }
                }
                double length = Math.hypot(tx - e.x, ty - e.y);
                if (length > 0.001) {
                    double step = Math.min(0.045, length);
                    e.x += (tx - e.x) / length * step;
                    e.y += (ty - e.y) / length * step;
                }
            } else if (visible(e) && random.nextInt(8) == 0) health -= 6;
        }
        // Проверяем пустую волну каждый тик, а не только в обработчике выстрела:
        // это исключает зависание между волнами при одновременном удалении врага.
        if (enemies.isEmpty()) {
            health = Math.min(100, health + 30);
            nextWave();
        }
    }

    /** Сколько клеток от каждой клетки до игрока. */
    private int[][] distances() {
        int[][] way = new int[16][16];
        for (int[] row : way) Arrays.fill(row, 999);
        ArrayDeque<int[]> queue = new ArrayDeque<>();
        way[(int) py][(int) px] = 0;
        queue.add(new int[] {(int) px, (int) py});
        while (!queue.isEmpty()) {
            int[] c = queue.poll();
            int[][] near = {{c[0] + 1, c[1]}, {c[0] - 1, c[1]}, {c[0], c[1] + 1}, {c[0], c[1] - 1}};
            for (int[] n : near) {
                if (wall(n[0], n[1]) || way[n[1]][n[0]] <= way[c[1]][c[0]] + 1) continue;
                way[n[1]][n[0]] = way[c[1]][c[0]] + 1;
                queue.add(n);
            }
        }
        return way;
    }

    private void shoot() {
        if (health <= 0 || flash > 0) return;
        flash = 5;
        Enemy target = null;
        double best = 99;
        for (Enemy e : enemies) {
            double d = Math.hypot(e.x - px, e.y - py);
            if (d < best && Math.abs(bearing(e)) < 0.3 / Math.max(1, d) + 0.04 && visible(e)) {
                best = d;
                target = e;
            }
        }
        if (target != null && --target.hp == 0) {
            enemies.remove(target);
            kills++;
        }
    }

    @Override
    protected void content(GuiGraphics g, int mx, int my) {
        int ox = left + 6, oy = top + 22, mid = oy + VH / 2;
        g.fill(ox, oy, ox + VW, mid, 0xFF2A1416);
        g.fill(ox, mid, ox + VW, oy + VH, 0xFF3A3434);
        for (int c = 0; c < COLS; c++) {
            double off = Math.atan((c - COLS / 2.0) / (COLS * 0.75));
            double d = ray(angle + off) * Math.cos(off);
            depth[c] = d;
            int h = (int) Math.min(VH, VH / Math.max(0.1, d));
            int shade = (int) Math.max(40, 200 - d * 18);
            g.fill(ox + c * 2, mid - h / 2, ox + c * 2 + 2, mid + h / 2, 0xFF000000 | shade << 16 | shade / 3 << 8 | shade / 4);
        }
        // дальние враги рисуются первыми
        enemies.stream().sorted(Comparator.comparingDouble(e -> -Math.hypot(e.x - px, e.y - py))).forEach(e -> {
            double a = bearing(e), d = Math.hypot(e.x - px, e.y - py) * Math.cos(a);
            if (Math.abs(a) > 1 || d < 0.2) return;
            int cx = (int) (COLS / 2 + Math.tan(a) * COLS * 0.75);
            int h = (int) Math.min(VH, VH * 0.7 / d), w = h / 4;
            for (int c = cx - w / 2; c <= cx + w / 2; c++) {
                if (c < 0 || c >= COLS || depth[c] < d) continue;
                g.fill(ox + c * 2, mid - h / 2, ox + c * 2 + 2, mid + h / 2, e.hp > 1 ? 0xFF3FA040 : 0xFF9A9A30);
                if (Math.abs(c - cx) < w / 4 + 1) {
                    g.fill(ox + c * 2, mid - h / 3, ox + c * 2 + 2, mid - h / 4, 0xFFFF3030);
                }
            }
        });
        g.fill(ox + VW / 2 - 1, mid - 4, ox + VW / 2 + 1, mid + 4, 0xFFFFFFFF);
        g.fill(ox + VW / 2 - 8, oy + VH - 34, ox + VW / 2 + 8, oy + VH, 0xFF555B66);
        if (flash > 3) g.fill(ox + VW / 2 - 7, oy + VH - 48, ox + VW / 2 + 7, oy + VH - 34, 0xFFFFD040);
        hit(ox, oy, VW, VH, this::shoot, null);
        // карта: стены, ты (белый) и монстры (красные)
        for (int y = 0; y < 16; y++) {
            for (int x = 0; x < 16; x++) {
                g.fill(ox + x * 3, oy + y * 3, ox + x * 3 + 3, oy + y * 3 + 3, wall(x, y) ? 0xFF808080 : 0xFF101010);
            }
        }
        for (Enemy e : enemies) dot(g, ox + (int) (e.x * 3), oy + (int) (e.y * 3), 0xFFFF3030);
        dot(g, ox + (int) (px * 3), oy + (int) (py * 3), 0xFFFFFFFF);
        g.drawString(font, "Осталось: " + enemies.size(), ox + VW - 66, oy + 3, 0xFFFFFF);
        String status = (health <= 0 ? "Ты погиб! " : "Здоровье: " + health + "  ") + "Волна " + wave + "  Убито: " + kills;
        footer(g, mx, my, status, health <= 0 ? "Мой счёт в Лабиринте Ада: " + kills : null);
    }

    private void dot(GuiGraphics g, int x, int y, int color) { g.fill(x - 1, y - 1, x + 1, y + 1, color); }

    @Override
    public boolean keyPressed(int key, int scan, int mods) {
        if (key == 32) {
            shoot();
            return true;
        }
        return direction(key) >= 0 || super.keyPressed(key, scan, mods);
    }
}
