package com.craftphone.client;

import com.mojang.blaze3d.platform.InputConstants;
import java.util.*;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.network.chat.Component;

/** Шутер в духе Doom: три уровня и финальный босс. */
public class MazeScreen extends GameScreen {
    private static final String[][] MAPS = {
            {"################", "#......#.......#", "#.##...#..###..#", "#.#.......#....#", "#.#..##...#..#.#", "#....#.......#.#",
             "###..#..###..#.#", "#.......#......#", "#..###..#..##..#", "#....#.....#...#", "#.#..#..#..#.#.#", "#.#.....#....#.#",
             "#.####..####.#.#", "#..........#...#", "#...##.........#", "################"},
            {"################", "#..............#", "#.###.####.###.#", "#.#..........#.#", "#.#.##.##.##.#.#", "#...#......#...#",
             "#.#.#.####.#.#.#", "#.#...#..#...#.#", "#.#...#..#...#.#", "#.#.#.#..#.#.#.#", "#...#......#...#", "#.#.##.##.##.#.#",
             "#.#..........#.#", "#.###.####.###.#", "#..............#", "################"},
            {"################", "#.....#........#", "#.....#..##....#", "#..#.....##..#.#", "#..#..#......#.#", "####..#..###...#",
             "#.....#....#...#", "#..####....#.###", "#.....#..###...#", "#.##..#........#", "#.##.....##..#.#", "#.....#..##..#.#",
             "###.###........#", "#.....#..#..####", "#.....#........#", "################"},
            {"################", "#..............#", "#..............#", "#..##......##..#", "#..##......##..#", "#..............#",
             "#..............#", "#......##......#", "#......##......#", "#..............#", "#..............#", "#..##......##..#",
             "#..##......##..#", "#..............#", "#..............#", "################"}};
    private static final String[] STORY = {
            "Марсианская база молчит. Ты единственный десантник, кто выжил при высадке. Зачисти ангар.",
            "Реактор вскрыт, и из него лезет нечисть. Демоны с рогами бегут быстро, держи дистанцию.",
            "Ты спустился в катакомбы под базой. Где-то внизу бьётся сердце вторжения.",
            "Архидемон ждёт тебя. Уклоняйся от огненных шаров и не жалей дробовик (Q).",
            "Архидемон рухнул, и портал схлопнулся за его спиной. Эвакуационный шаттл забирает тебя на Землю. Ты победил. КОНЕЦ."};
    private static final int VW = 288, VH = 164, SW = VW * 2, SH = VH * 2, S = 64;
    private static final int IMP = 0, DEMON = 1, BOSS = 2, FIRE = 3, MED = 4, SHELLS = 5;
    private static final int[][] SPRITES = {monster(0xFF9A5A30, 0xFFFFE040), monster(0xFFC0485A, 0xFF60FF60),
            monster(0xFF7A1818, 0xFFFFFF40), ball(), box(0xFFE8E8E8, 0xFFD02020), box(0xFF6A5030, 0xFFE8C040)};

    private static final class Thing {
        double x, y, dx, dy;
        int hp, kind, hurt;
        Thing(double x, double y, int kind, int hp) { this.x = x; this.y = y; this.kind = kind; this.hp = hp; }
    }

    private final PixelCanvas canvas = new PixelCanvas(SW, SH);
    private final List<Thing> things = new ArrayList<>();
    private final Random random = new Random();
    private final double[] depth = new double[SW];
    private double px, py, angle, bob;
    private int health, shells, kills, level, flash, time, gun;
    private boolean talking, summoned;

    public MazeScreen() {
        super("Лабиринт Ада", 300, 230);
        restart();
    }

    @Override
    protected void restart() {
        level = kills = 0;
        load();
    }

    private void load() {
        px = py = 1.5;
        angle = 0.7;
        health = 100;
        shells = 16;
        gun = flash = 0;
        summoned = false;
        talking = true;
        things.clear();
        if (level >= MAPS.length) return;
        if (level == 3) things.add(new Thing(12.5, 10.5, BOSS, 60));
        else for (int i = 0; i < 5 + level * 2; i++) place(i % 3 < level ? DEMON : IMP, i % 3 < level ? 5 : 3);
        for (int i = 0; i < 3; i++) {
            place(MED, 1);
            place(SHELLS, 1);
        }
    }

    private void place(int kind, int hp) {
        double x, y;
        do {
            x = 1.5 + random.nextInt(14);
            y = 1.5 + random.nextInt(14);
        } while (wall(x, y) || Math.hypot(x - px, y - py) < 5);
        things.add(new Thing(x, y, kind, hp));
    }

    private boolean wall(double x, double y) {
        int cx = (int) x, cy = (int) y;
        return cx < 0 || cy < 0 || cx >= 16 || cy >= 16 || MAPS[Math.min(level, 3)][cy].charAt(cx) == '#';
    }

    private boolean sees(Thing t) {
        double d = Math.hypot(t.x - px, t.y - py);
        for (double s = 0; s < d; s += 0.05) {
            if (wall(px + (t.x - px) * s / d, py + (t.y - py) * s / d)) return false;
        }
        return true;
    }

    private static boolean enemy(Thing t) { return t.kind <= BOSS; }

    private boolean down(int key) {
        return InputConstants.isKeyDown(minecraft.getWindow().getWindow(), key);
    }

    private void walk(Thing t, double tx, double ty, double step) {
        double d = Math.hypot(tx - t.x, ty - t.y);
        if (d < 0.001) return;
        double nx = t.x + (tx - t.x) / d * step, ny = t.y + (ty - t.y) / d * step;
        if (!wall(nx, t.y)) t.x = nx;
        if (!wall(t.x, ny)) t.y = ny;
    }

    @Override
    public void tick() {
        if (talking || health <= 0 || level >= MAPS.length) return;
        time++;
        if (flash > 0) flash--;
        if (down(65) || down(263)) angle -= 0.12;
        if (down(68) || down(262)) angle += 0.12;
        double move = (down(87) || down(265) ? 0.14 : 0) - (down(83) || down(264) ? 0.14 : 0);
        double nx = px + Math.cos(angle) * move, ny = py + Math.sin(angle) * move;
        if (!wall(nx, py)) px = nx;
        if (!wall(px, ny)) py = ny;
        if (move != 0) bob += 0.5;
        int[][] way = distances();
        List<Thing> born = new ArrayList<>();
        for (Iterator<Thing> it = things.iterator(); it.hasNext(); ) {
            Thing t = it.next();
            double d = Math.hypot(t.x - px, t.y - py);
            if (t.hurt > 0) t.hurt--;
            if (t.kind == FIRE) {
                t.x += t.dx;
                t.y += t.dy;
                if (d < 0.4) health -= 10;
                if (d < 0.4 || wall(t.x, t.y)) it.remove();
            } else if (t.kind == MED) {
                if (d < 0.6 && health < 100) {
                    health = Math.min(100, health + 35);
                    it.remove();
                }
            } else if (t.kind == SHELLS) {
                if (d < 0.6) {
                    shells += 10;
                    it.remove();
                }
            } else {
                boolean seen = sees(t);
                if (d > 0.9) {
                    int cx = (int) t.x, cy = (int) t.y;
                    double tx = px, ty = py;
                    int[][] around = {{cx + 1, cy}, {cx - 1, cy}, {cx, cy + 1}, {cx, cy - 1}};
                    if (!seen) for (int[] n : around) {
                        if (!wall(n[0], n[1]) && way[n[1]][n[0]] < way[cy][cx]) {
                            tx = n[0] + 0.5;
                            ty = n[1] + 0.5;
                            break;
                        }
                    }
                    walk(t, tx, ty, t.kind == DEMON ? 0.06 : t.kind == BOSS ? 0.035 : 0.04);
                } else if (time % 15 == 0) health -= t.kind == IMP ? 6 : 12;
                boolean boss = t.kind == BOSS;
                if (seen && t.kind != DEMON && time % (boss ? (t.hp < 30 ? 22 : 34) : 60) == 0) {
                    int spread = boss ? (t.hp < 30 ? 2 : 1) : 0;
                    for (int i = -spread; i <= spread; i++) {
                        double a = Math.atan2(py - t.y, px - t.x) + i * 0.25;
                        Thing f = new Thing(t.x, t.y, FIRE, 1);
                        f.dx = Math.cos(a) * 0.14;
                        f.dy = Math.sin(a) * 0.14;
                        born.add(f);
                    }
                }
                if (boss && t.hp < 30 && !summoned) { // на половине здоровья зовёт подмогу
                    summoned = true;
                    born.add(new Thing(2.5, 13.5, IMP, 3));
                    born.add(new Thing(13.5, 2.5, DEMON, 5));
                    born.add(new Thing(7.5, 1.5, SHELLS, 1));
                }
            }
        }
        things.addAll(born);
        boolean bossDead = level == 3 && things.stream().noneMatch(t -> t.kind == BOSS);
        if (bossDead || level < 3 && things.stream().noneMatch(MazeScreen::enemy)) {
            level++;
            if (level >= MAPS.length) {
                talking = true;
                things.clear();
            } else load();
        }
    }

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
        if (talking || health <= 0 || flash > 0 || gun == 1 && shells <= 0) return;
        flash = gun == 0 ? 6 : 16;
        if (gun == 1) shells--;
        Thing target = null;
        double best = 99;
        for (Thing t : things) {
            if (!enemy(t)) continue;
            double d = Math.hypot(t.x - px, t.y - py), a = Math.atan2(t.y - py, t.x - px) - angle;
            a = Math.atan2(Math.sin(a), Math.cos(a));
            if (d < best && Math.abs(a) < (gun == 1 ? 0.18 : 0.05) + 0.3 / Math.max(1, d) && sees(t)) {
                best = d;
                target = t;
            }
        }
        if (target == null) return;
        target.hp -= gun == 0 ? 1 : best < 3 ? 6 : 3;
        target.hurt = 3;
        if (target.hp <= 0) {
            things.remove(target);
            kills++;
        }
    }

    // ---- картинки, рисуются кодом один раз ----

    private static int[] monster(int skin, int eyes) {
        int[] p = new int[S * S];
        for (int y = 0; y < S; y++) for (int x = 0; x < S; x++) {
            int sx = Math.abs(x - 32);
            boolean body = oval(sx, y - 34, 17, 15), head = oval(sx, y - 17, 11, 11);
            boolean legs = y > 44 && y < 63 && sx > 4 && sx < 14, arms = y > 25 && y < 50 && sx > 16 && sx < 24 + (y > 44 ? 2 : 0);
            boolean horns = y < 14 && sx > 6 + (14 - y) / 2 && sx < 11 + (14 - y) / 2 && y > 1;
            double light = 1.25 - y * 0.008 - sx * 0.012 + PixelCanvas.noise(x, y) % 5 * 0.05;
            if (body || head || legs || arms) p[y * S + x] = PixelCanvas.shade(skin, light);
            if (horns) p[y * S + x] = PixelCanvas.shade(0xFFE0D0B0, light);
            if (oval(sx - 5, y - 15, 3, 2)) p[y * S + x] = eyes;
            if (oval(sx, y - 23, 7, 3)) p[y * S + x] = (x / 2) % 2 == 0 && (y < 22 || y > 24) ? 0xFFFFFFF0 : 0xFF300808;
        }
        return p;
    }

    private static boolean oval(double x, double y, double a, double b) { return x * x / (a * a) + y * y / (b * b) <= 1; }

    private static int[] ball() {
        int[] p = new int[S * S];
        for (int y = 0; y < S; y++) for (int x = 0; x < S; x++) {
            double d = Math.hypot(x - 32, y - 32) + PixelCanvas.noise(x / 2, y / 2) % 6;
            if (d < 15) p[y * S + x] = d < 6 ? 0xFFFFF8C0 : d < 10 ? 0xFFFFB020 : 0xFFE04010;
        }
        return p;
    }

    private static int[] box(int body, int mark) {
        int[] p = new int[S * S];
        for (int y = 42; y < 62; y++) for (int x = 20; x < 44; x++) {
            boolean cross = Math.abs(x - 32) < 3 && y > 45 && y < 59 || Math.abs(y - 52) < 3 && x > 25 && x < 39;
            p[y * S + x] = cross ? mark : PixelCanvas.shade(body, y < 46 ? 1.1 : 0.85);
        }
        return p;
    }

    private int texel(int u, int v) {
        int n = PixelCanvas.noise(u, v) % 6;
        if (level == 1) { // металлические панели
            boolean seam = u % 32 < 2 || v % 32 < 2, lamp = u % 32 > 12 && u % 32 < 20 && v > 28 && v < 36;
            return lamp ? 0xFF50FF90 : PixelCanvas.shade(0xFF707884, (seam ? 0.5 : 1) + n * 0.03);
        }
        if (level >= 2) { // живая плоть ада
            int w = PixelCanvas.noise(u / 6, v / 6);
            return PixelCanvas.shade(level == 3 ? 0xFF602040 : 0xFF8A2820, 0.6 + w % 8 * 0.1 + n * 0.02);
        }
        boolean mortar = v % 16 < 2 || (u + (v / 16 % 2) * 16) % 32 < 2;
        return PixelCanvas.shade(mortar ? 0xFF8A847A : 0xFF9A4A30, 0.9 + n * 0.04);
    }

    private void paintWorld() {
        double dirX = Math.cos(angle), dirY = Math.sin(angle), planeX = -dirY * 0.66, planeY = dirX * 0.66;
        for (int y = SH / 2; y < SH; y++) { // пол и потолок
            double row = 0.5 * SH / (y - SH / 2 + 1), fog = Math.max(0.15, 1 - row * 0.1);
            double fx = px + row * (dirX - planeX), fy = py + row * (dirY - planeY);
            double sx = row * 2 * planeX / SW, sy = row * 2 * planeY / SW;
            for (int x = 0; x < SW; x++, fx += sx, fy += sy) {
                int u = (int) (fx * 32) & 31, v = (int) (fy * 32) & 31;
                int n = PixelCanvas.noise(u, v) % 5;
                canvas.data[y * SW + x] = PixelCanvas.shade(0xFF504844, fog * (u < 1 || v < 1 ? 0.6 : 1 + n * 0.05));
                canvas.data[(SH - 1 - y) * SW + x] = PixelCanvas.shade(level >= 2 ? 0xFF48101C : 0xFF303440, fog * (1 + n * 0.08));
            }
        }
        for (int x = 0; x < SW; x++) {
            double cam = 2.0 * x / SW - 1, rx = dirX + planeX * cam, ry = dirY + planeY * cam;
            int mx = (int) px, my = (int) py, stepX = rx < 0 ? -1 : 1, stepY = ry < 0 ? -1 : 1;
            double ddx = Math.abs(1 / rx), ddy = Math.abs(1 / ry);
            double sideX = (rx < 0 ? px - mx : mx + 1 - px) * ddx, sideY = (ry < 0 ? py - my : my + 1 - py) * ddy;
            boolean side;
            do {
                side = sideX >= sideY;
                if (side) {
                    sideY += ddy;
                    my += stepY;
                } else {
                    sideX += ddx;
                    mx += stepX;
                }
            } while (!wall(mx, my));
            double d = Math.max(0.05, side ? sideY - ddy : sideX - ddx);
            depth[x] = d;
            double hit = side ? px + d * rx : py + d * ry;
            int u = (int) ((hit - Math.floor(hit)) * S), h = (int) (SH / d);
            double fog = Math.max(0.15, 1 - d * 0.085) * (side ? 0.75 : 1);
            for (int y = Math.max(0, (SH - h) / 2); y < Math.min(SH, (SH + h) / 2); y++) {
                int v = (int) ((y - (SH - h) / 2.0) * S / h) & (S - 1);
                canvas.data[y * SW + x] = PixelCanvas.shade(texel(u, v), fog);
            }
        }
        things.sort(Comparator.comparingDouble(t -> -Math.hypot(t.x - px, t.y - py)));
        for (Thing t : things) {
            double rx = t.x - px, ry = t.y - py;
            double d = rx * dirX + ry * dirY, lateral = (ry * dirX - rx * dirY) / 0.66;
            if (d < 0.2) continue;
            double scale = t.kind == BOSS ? 1.4 : t.kind == FIRE ? 0.7 : 0.85;
            int size = (int) (SH * scale / d), cx = (int) (SW / 2.0 * (1 + lateral / d));
            int bottom = (int) (SH / 2 + SH / 2.0 / d), x0 = cx - size / 2, y0 = bottom - size;
            double fog = t.kind == FIRE ? 1 : Math.max(0.25, 1 - d * 0.07);
            for (int x = Math.max(0, x0); x < Math.min(SW, x0 + size); x++) {
                if (depth[x] < d) continue;
                for (int y = Math.max(0, y0); y < Math.min(SH, bottom); y++) {
                    int c = SPRITES[t.kind][(y - y0) * S / size * S + (x - x0) * S / size];
                    if (c != 0) canvas.data[y * SW + x] = t.hurt > 0 ? 0xFFFFFFFF : PixelCanvas.shade(c, fog);
                }
            }
        }
    }

    private void paintGun() {
        int cx = SW / 2 + (int) (Math.sin(bob * 0.5) * 12), kick = flash > (gun == 0 ? 3 : 11) ? 18 : 0;
        int top = SH - 108 + (int) Math.abs(Math.cos(bob * 0.5) * 8) + kick;
        if (kick > 0) for (int j = -30; j <= 30; j++) for (int i = -30; i <= 30; i++) {
            if (Math.abs(i) + Math.abs(j) + PixelCanvas.noise(i + time, j) % 14 < 32) {
                canvas.set(cx + i, top + j - 6, Math.abs(i) + Math.abs(j) < 14 ? 0xFFFFFFC0 : 0xFFFFA020);
            }
        }
        int barrels = gun == 0 ? 1 : 2, bw = gun == 0 ? 26 : 22;
        for (int b = 0; b < barrels; b++) {
            int bx = cx - barrels * bw / 2 + b * bw;
            for (int i = 0; i < bw; i++) canvas.rect(bx + i, top, 1, 90, PixelCanvas.shade(0xFF6A707C, 0.5 + Math.sin(Math.PI * i / bw)));
            canvas.rect(bx + 5, top + 3, bw - 10, 6, 0xFF101014);
        }
        for (int i = 0; i < 80; i++) { // руки
            canvas.rect(cx - 40 + i, top + 70 + Math.abs(i - 40) / 3, 1, 90,
                    PixelCanvas.shade(0xFFC08860, 0.6 + Math.sin(Math.PI * i / 80) * 0.5 - (i % 18 < 2 ? 0.25 : 0)));
        }
    }

    @Override
    protected void content(GuiGraphics g, int mx, int my) {
        int ox = left + 6, oy = top + 22;
        paintWorld();
        paintGun();
        canvas.rect(SW / 2 - 1, SH / 2 - 8, 2, 16, 0xFFFFFFFF);
        canvas.rect(SW / 2 - 8, SH / 2 - 1, 16, 2, 0xFFFFFFFF);
        for (int y = 0; y < 16; y++) for (int x = 0; x < 16; x++) canvas.rect(4 + x * 5, 4 + y * 5, 5, 5, wall(x, y) ? 0xFF808080 : 0xFF101010);
        for (Thing t : things) if (enemy(t)) canvas.rect(2 + (int) (t.x * 5), 2 + (int) (t.y * 5), 4, 4, 0xFFFF3030);
        canvas.rect(2 + (int) (px * 5), 2 + (int) (py * 5), 4, 4, 0xFFFFFFFF);
        for (Thing t : things) if (t.kind == BOSS) {
            canvas.rect(SW / 2 - 150, 8, 300, 12, 0xFF200808);
            canvas.rect(SW / 2 - 148, 10, 296 * t.hp / 60, 8, 0xFFE02020);
        }
        canvas.draw(g, ox, oy, VW, VH);
        hit(ox, oy, VW, VH, this::shoot, null);
        g.drawString(font, "♥ " + Math.max(0, health), ox + 3, oy + VH - 11, 0xFFFF6060);
        g.drawString(font, gun == 0 ? "Пистолет (Q)" : "Дробовик: " + shells + " (Q)", ox + VW - 100, oy + VH - 11, 0xFFFFE040);
        if (talking) {
            var lines = font.split(Component.literal(STORY[Math.min(level, 4)]), VW - 20);
            int y = oy + 40;
            g.fill(ox + 4, y, ox + VW - 4, y + lines.size() * 10 + 30, 0xF0180808);
            g.drawString(font, level < 4 ? "Уровень " + (level + 1) : "Победа!", ox + 10, y + 5, 0xFFFF6040);
            for (int i = 0; i < lines.size(); i++) g.drawString(font, lines.get(i), ox + 10, y + 18 + i * 10, 0xFFFFFF);
            if (level < 4) g.drawString(font, "Enter ▶", ox + VW - 52, y + lines.size() * 10 + 19, 0xFF80FF80);
        }
        boolean won = level >= MAPS.length;
        String status = (health <= 0 ? "Ты погиб! Enter — уровень заново  " : "") + "Убито: " + kills;
        footer(g, mx, my, status, won || health <= 0 ? (won ? "Прошёл Лабиринт Ада! Убито: " : "Мой счёт в Лабиринте Ада: ") + kills : null);
    }

    @Override
    public void removed() {
        canvas.close();
        super.removed();
    }

    @Override
    public boolean keyPressed(int key, int scan, int mods) {
        if (key == 257 || key == 335) {
            if (health <= 0) load();
            else if (level < MAPS.length) talking = false;
        } else if (key == 32) shoot();
        else if (key == 81) gun = 1 - gun;
        else return direction(key) >= 0 || super.keyPressed(key, scan, mods);
        return true;
    }
}
