package com.craftphone.client;

import com.craftphone.Arena;
import com.craftphone.Net;
import java.util.*;
import net.minecraft.client.gui.GuiGraphics;

/** Объёмные танки: леса, поля, луга, озёра и деревни; деревья и дома можно сносить. Одному против ботов или по сети. */
public class TankScreen extends ArcadeScreen {
    private static final int N = 128, HALF = 64, VW = 432, VH = 246, SW = 288, SH = 164; // рисуем в полтора раза чётче, чем показываем
    private static final int HORIZON = 52;
    private static final double LOW = -0.18, HIGH = 0.35; // пределы наклона орудия, радианы
    private static final double F = 255, CAM_H = 1.7, SPEED = 0.075;
    // все появляются вокруг центра, чтобы на огромной карте быстро находить друг друга
    private static final double[][] SPAWNS = {{46.5, 46.5}, {81.5, 81.5}, {81.5, 46.5}, {46.5, 81.5},
            {63.5, 40.5}, {63.5, 87.5}, {40.5, 63.5}, {87.5, 63.5}};
    private static final int MEADOW = 0, FIELD = 1, FOREST = 2, LAKE = 3, MOUNTAIN = 4, HOUSE = 5;
    private static final double WATER = -0.3;
    private final double[][] hz = new double[2 * N + 1][2 * N + 1]; // высоты через полклетки
    // материалы: свет без рисунка, окна, камуфляж, листва, камень, черепица, гусеница, кора, свет не нужен
    private static final int PLAIN = 0, WINDOWS = 1, CAMO = 2, LEAVES = 3, ROCK = 4, ROOF = 5, TREAD = 6, BARK = 7, GLOW = 8;
    private static final double SUN_X = 0.36, SUN_Y = -0.71, SUN_Z = 0.6; // там же, где солнце на небе
    private boolean sight;            // вид из прицела стрелка
    private double focal = F;
    private int recoil;
    private long lastFrame;
    private int material, horizon = HORIZON; // горизонт уезжает вслед за орудием
    private Tank gun;                       // чьё орудие сейчас рисуется с наклоном
    private double camBack, camZ, baseX, baseY, baseZ, slopeX, slopeY;      // плоскость, на которой стоит модель

    private static final class Tank {
        double x, y, hull, aim, pitch;
        double speed, spin, rock, wantAim, wantPitch; // инерция и то, куда наводчик просит башню
        int reload, hp = 100, shots = -1, net, type; // type: 0 Т-72, 1 Abrams
    }

    private static final class Shell {
        double x, y, angle, z, rise; // rise: подъём на единицу пути
        int owner, life = 40; // 0 мой, 1 бот, 2 чужой по сети (только рисуется)
    }

    private final Random random = new Random();
    private final int[][] land = new int[N][N];
    private final Tank me = new Tank();
    private final List<Tank> enemies = new ArrayList<>();
    private final List<Shell> shells = new ArrayList<>();
    private final List<double[]> booms = new ArrayList<>(); // x, y, сколько тиков ещё
    private final PixelCanvas canvas = new PixelCanvas(VW, VH);
    private final float[] depth = new float[VW * VH]; // 1/расстояние: что ближе, то и видно
    private final MouseLook mouse = new MouseLook();
    private boolean online;
    private int score, lives, time, life, shots, beat;
    private double camX, camY, cos, sin;

    public TankScreen() {
        super("Танки 3D", 300, 230);
        restart();
    }

    /** Карта одна и та же у всех игроков. */
    private void build() {
        for (int[] row : land) Arrays.fill(row, MEADOW);
        for (int q = 0; q < 4; q++) {
        boolean flipX = (q & 1) != 0, flipY = q > 1;
        for (int[] f : new int[][] {{6, 19, 18, 27}, {42, 8, 54, 19}, {37, 46, 53, 56}, {50, 34, 60, 40}, {5, 53, 16, 58}}) {
            area(flipX ? N - 1 - f[2] : f[0], flipY ? N - 1 - f[3] : f[1], flipX ? N - 1 - f[0] : f[2],
                    flipY ? N - 1 - f[1] : f[3], FIELD);
        }
        double[][] groves = {{16, 11, 7}, {48, 29, 8}, {13, 43, 9}, {35, 53, 4}, {56, 48, 5}, {31, 9, 4}, {55, 6, 4}, {30, 41, 3}};
        for (double[] w : groves) grove(flipX ? N - 1 - (int) w[0] : (int) w[0], flipY ? N - 1 - (int) w[1] : (int) w[1], w[2]);
        lake(flipX ? N - 1 - 30 : 30, flipY ? N - 1 - 31 : 31, 8, 5.5);
        lake(flipX ? N - 1 - 19 : 19, flipY ? N - 1 - 55 : 55, 5.5, 4);
        lake(flipX ? N - 1 - 48 : 48, flipY ? N - 1 - 41 : 41, 4, 3);
        lake(flipX ? N - 1 - 55 : 55, flipY ? N - 1 - 24 : 24, 3, 4);
        for (int[] v : new int[][] {{24, 16}, {50, 51}, {9, 33}, {39, 22}}) { // четыре деревни
            for (int[] d : new int[][] {{0, 0}, {3, 0}, {6, 2}, {1, 4}, {4, 5}}) {
                int hx = v[0] + d[0], hy = v[1] + d[1];
                land[flipY ? N - 1 - hy : hy][flipX ? N - 1 - hx : hx] = HOUSE;
            }
        }
        }
        // середина и стыки четвертей: здесь всё своё, без отражения
        grove(64, 20, 6);
        grove(19, 66, 7);
        grove(108, 61, 6);
        grove(55, 70, 4);
        grove(75, 52, 4);
        lake(70, 60, 4, 3);
        lake(66, 106, 8, 5);
        lake(28, 58, 4, 5);
        area(88, 66, 100, 74, FIELD);
        for (int[] d : new int[][] {{56, 54}, {59, 52}, {54, 58}, {60, 57}, {68, 70}, {72, 68}, {70, 74}, {57, 65}}) {
            land[d[1]][d[0]] = HOUSE;
        }
        for (double[] p : SPAWNS) area((int) p[0] - 1, (int) p[1] - 1, (int) p[0] + 1, (int) p[1] + 1, MEADOW);
        for (int i = 0; i < N; i++) land[0][i] = land[N - 1][i] = land[i][0] = land[i][N - 1] = MOUNTAIN;
        relief();
    }

    /** Холмы и котлованы озёр. */
    private void relief() {
        double[][] hills = {{12, 24, 8, 1.4}, {43, 24, 7, 1.1}, {27, 47, 7, 1}, {55, 36, 5, 1.2}, {7, 52, 7, 1.5},
                {40, 7, 7, 1.3}, {20, 36, 6, 0.8}, {52, 56, 6, 0.9}, {40, 38, 5, 0.7}};
        for (int j = 0; j <= 2 * N; j++) {
            for (int i = 0; i <= 2 * N; i++) {
                double x = i / 2.0, y = j / 2.0, h = 0;
                double lx = x < HALF ? x : N - x, ly = y < HALF ? y : N - y; // холмы тоже отражаются
                for (double[] b : hills) {
                    double d = Math.hypot(lx - b[0], ly - b[1]) / b[2];
                    if (d < 1) h += b[3] * (Math.cos(Math.PI * d) + 1) / 2;
                }
                int wet = 0; // какая доля вокруг точки — озеро
                for (int a = -2; a <= 2; a++) {
                    for (int b = -2; b <= 2; b++) {
                        int tx = (int) Math.floor(x + a * 0.4), ty = (int) Math.floor(y + b * 0.4);
                        if (tx >= 0 && ty >= 0 && tx < N && ty < N && land[ty][tx] == LAKE) wet++;
                    }
                }
                double f = wet / 25.0;
                hz[j][i] = h * Math.max(0, 1 - 2 * f) - 0.9 * f;
            }
        }
    }

    private double height(double x, double y) {
        double u = Math.max(0, Math.min(2 * N - 0.001, x * 2)), v = Math.max(0, Math.min(2 * N - 0.001, y * 2));
        int i = (int) u, j = (int) v;
        double fx = u - i, fy = v - j;
        return (hz[j][i] * (1 - fx) + hz[j][i + 1] * fx) * (1 - fy) + (hz[j + 1][i] * (1 - fx) + hz[j + 1][i + 1] * fx) * fy;
    }

    private void area(int x1, int y1, int x2, int y2, int kind) {
        for (int y = y1; y <= y2; y++) for (int x = x1; x <= x2; x++) land[y][x] = kind;
    }

    /** Лес: деревья не сплошь, между ними можно пробраться. */
    private void grove(int cx, int cy, double r) {
        for (int y = 1; y < N - 1; y++) {
            for (int x = 1; x < N - 1; x++) {
                if (Math.hypot(x - cx, y - cy) <= r && PixelCanvas.noise(x, y) % 5 < 3) land[y][x] = FOREST;
            }
        }
    }

    private void lake(int cx, int cy, double rx, double ry) {
        for (int y = 1; y < N - 1; y++) {
            for (int x = 1; x < N - 1; x++) {
                if (Math.hypot((x - cx) / rx, (y - cy) / ry) <= 1) land[y][x] = LAKE;
            }
        }
    }

    @Override
    protected void restart() {
        build();
        enemies.clear();
        shells.clear();
        booms.clear();
        place(me, 3); // модель танка игрока при этом не меняется
        score = time = 0;
        lives = 3;
    }

    private void place(Tank t, int spawn) {
        t.x = SPAWNS[spawn][0];
        t.y = SPAWNS[spawn][1];
        t.hull = t.aim = Math.atan2(N / 2.0 - t.y, N / 2.0 - t.x);
        t.reload = 0;
        t.pitch = t.speed = t.spin = t.rock = t.wantPitch = 0;
        t.wantAim = t.aim;
        t.hp = 100;
    }

    private int land(double x, double y) {
        int tx = (int) Math.floor(x), ty = (int) Math.floor(y);
        return tx < 0 || ty < 0 || tx >= N || ty >= N ? MOUNTAIN : land[ty][tx];
    }

    /** Через это не проедешь: деревья, горы, дома и вода. */
    private boolean wall(double x, double y) { return land(x, y) >= FOREST; }

    /** Это останавливает снаряд и взгляд; над озером они пролетают. */
    private boolean tall(double x, double y) { return wall(x, y) && land(x, y) != LAKE; }

    private void fell(int tx, int ty) {
        if (tx >= 0 && ty >= 0 && tx < N && ty < N && (land[ty][tx] == FOREST || land[ty][tx] == HOUSE)) {
            land[ty][tx] = MEADOW;
        }
    }

    private boolean fits(Tank t, double x, double y) {
        double r = 0.33;
        if (wall(x - r, y - r) || wall(x + r, y - r) || wall(x - r, y + r) || wall(x + r, y + r)) return false;
        if (t != me && me.hp > 0 && Math.hypot(me.x - x, me.y - y) < 0.7) return false;
        for (Tank o : enemies) if (o != t && o.hp > 0 && Math.hypot(o.x - x, o.y - y) < 0.7) return false;
        return true;
    }

    private void drive(Tank t, double step) {
        double climb = height(t.x + Math.cos(t.hull) * Math.signum(step) * 0.5, t.y + Math.sin(t.hull) * Math.signum(step) * 0.5)
                - height(t.x, t.y);
        step *= Math.max(0.45, Math.min(1.3, 1 - climb * 1.6)); // в горку медленнее, с горки быстрее
        double dx = Math.cos(t.hull) * step, dy = Math.sin(t.hull) * step;
        if (fits(t, t.x + dx, t.y)) t.x += dx;
        if (fits(t, t.x, t.y + dy)) t.y += dy;
    }

    private void fire(Tank t, int owner) {
        Shell s = new Shell();
        s.x = t.x + Math.cos(t.aim) * 0.4; // от основания ствола: сквозь стену не выстрелить
        s.y = t.y + Math.sin(t.aim) * 0.4;
        s.angle = t.aim;
        s.rise = Math.tan(t.pitch);
        s.z = muzzle(t) + s.rise * 0.4;
        s.owner = owner;
        shells.add(s);
    }

    private double muzzle(Tank t) { return Math.max(height(t.x, t.y), WATER + 0.1) + 0.35; }

    /** Снаряд упёрся в землю, воду, дерево, дом или гору. */
    private boolean blocked(double x, double y, double z) {
        double ground = height(x, y);
        if (z <= Math.max(ground, WATER)) return true;
        int kind = land(x, y);
        return tall(x, y) && z < ground + (kind == MOUNTAIN ? 2.4 : kind == HOUSE ? 1.25 : 1.4);
    }

    @Override
    public void tick() {
        if (online && !netTick()) return;
        if (!online && lives <= 0) return;
        time++;
        if (me.reload > 0) me.reload--;
        if (recoil > 0) recoil--;
        if (me.hp > 0) {
            weight();
            boolean trigger = mouse.active()
                    && org.lwjgl.glfw.GLFW.glfwGetMouseButton(minecraft.getWindow().getWindow(), 0) == 1;
            if ((held(32, 32) || trigger) && me.reload == 0) shoot();
        }
        if (!online) bots();
        moveShells();
        booms.removeIf(b -> --b[2] <= 0);
    }

    private static double toward(double now, double goal, double step) {
        return now + Math.max(-step, Math.min(step, goal - now));
    }

    /** Многотонная машина: долго разгоняется, катится по инерции, зато разворачивается на месте. */
    private void weight() {
        double turn = (held(68, 68) ? 0.06 : 0) - (held(65, 65) ? 0.06 : 0);
        me.spin = toward(me.spin, turn, 0.008);
        me.hull += me.spin;
        me.aim += me.spin; // башня едет вместе с корпусом
        me.wantAim += me.spin + (held(262, 262) ? 0.05 : 0) - (held(263, 263) ? 0.05 : 0);
        me.wantPitch = Math.max(LOW, Math.min(HIGH,
                me.wantPitch + (held(82, 82) ? 0.015 : 0) - (held(70, 70) ? 0.015 : 0)));
        double goal = (held(87, 265) ? SPEED : 0) - (held(83, 264) ? SPEED * 0.6 : 0);
        double before = me.speed;
        // тормозит быстрее, чем разгоняется
        me.speed = toward(me.speed, goal, goal == 0 || goal * me.speed < 0 ? 0.005 : 0.0022);
        if (Math.abs(me.speed) > 1e-4) {
            double x = me.x, y = me.y;
            drive(me, me.speed);
            if (Math.hypot(me.x - x, me.y - y) < Math.abs(me.speed) * 0.2) me.speed = 0; // уткнулся
        }
        me.rock = me.rock * 0.82 + (me.speed - before) * 9; // корпус приседает на разгоне и клюёт на тормозах
    }

    /** Башня догоняет наводчика с ограниченной скоростью; считаем каждый кадр, чтобы было плавно. */
    private void turret() {
        long now = System.currentTimeMillis();
        double ticks = Math.min(3, (now - lastFrame) / 50.0);
        lastFrame = now;
        me.wantAim = me.aim + Math.max(-1.2, Math.min(1.2, wrap(me.wantAim - me.aim)));
        me.aim = toward(me.aim, me.wantAim, 0.045 * ticks);
        me.pitch = toward(me.pitch, me.wantPitch, 0.014 * ticks);
    }

    private void shoot() {
        if (me.hp <= 0 || me.reload > 0 || !online && lives <= 0) return;
        me.reload = 45; // тяжёлый снаряд заряжается дольше двух секунд
        recoil = 6;
        me.speed -= 0.02 * Math.cos(me.aim - me.hull); // отдача
        me.rock -= 0.06 * Math.cos(me.aim - me.hull);
        shots++;
        fire(me, 0);
        Sounds.shot(2);
    }

    private void bots() {
        if (time % 50 == 1 && enemies.size() < 7) {
            double way = random.nextDouble() * Math.PI * 2, away = 9 + random.nextDouble() * 12;
            double[] s = {me.x + Math.cos(way) * away, me.y + Math.sin(way) * away};
            if (!wall(s[0], s[1])) {
                Tank t = new Tank();
                t.x = s[0];
                t.y = s[1];
                t.hull = random.nextInt(4) * Math.PI / 2;
                t.aim = t.hull;
                t.reload = 30;
                t.type = 1 - me.type;
                if (fits(t, t.x, t.y)) enemies.add(t);
            }
        }
        enemies.removeIf(t -> Math.hypot(me.x - t.x, me.y - t.y) > 36); // отставшие не занимают место
        for (Tank t : enemies) {
            double to = Math.atan2(me.y - t.y, me.x - t.x), far = Math.hypot(me.x - t.x, me.y - t.y);
            boolean sees = far < 12;
            for (double d = 0.4; sees && d < far; d += 0.3) sees = !tall(t.x + Math.cos(to) * d, t.y + Math.sin(to) * d);
            t.pitch = Math.max(LOW, Math.min(HIGH, Math.atan2(muzzle(me) - 0.08 - muzzle(t), far)));
            t.aim += Math.max(-0.06, Math.min(0.06, wrap((sees ? to : t.hull) - t.aim)));
            double ox = t.x, oy = t.y;
            if (!sees || far > 3) drive(t, SPEED * 0.6);
            boolean stuck = (!sees || far > 3) && Math.hypot(t.x - ox, t.y - oy) < 0.01;
            if (stuck) t.hull = random.nextInt(4) * Math.PI / 2;
            else if (random.nextInt(60) == 0) t.hull = random.nextBoolean() ? to : random.nextInt(4) * Math.PI / 2;
            if (t.reload > 0) t.reload--;
            if (sees && t.reload == 0 && Math.abs(wrap(to - t.aim)) < 0.15) {
                t.reload = 70;
                fire(t, 1);
            }
        }
    }

    private static double wrap(double a) { return Math.atan2(Math.sin(a), Math.cos(a)); }

    private void moveShells() {
        for (Iterator<Shell> it = shells.iterator(); it.hasNext(); ) {
            Shell s = it.next();
            boolean stop = --s.life <= 0;
            for (int i = 0; i < 3 && !stop; i++) {
                s.x += Math.cos(s.angle) * 0.15;
                s.y += Math.sin(s.angle) * 0.15;
                s.z += s.rise * 0.15;
                if (blocked(s.x, s.y, s.z)) {
                    int tx = (int) s.x, ty = (int) s.y;
                    if (tall(s.x, s.y) && land(s.x, s.y) != MOUNTAIN) { // дерево падает, дом разваливается
                        fell(tx, ty);
                        if (online && s.owner == 0) ArenaClient.send(Arena.TOGGLE, Arena.TANKS, 0, ty * N + tx);
                        Sounds.thud();
                    }
                    stop = true;
                } else stop = hits(s);
            }
            if (stop) {
                booms.add(new double[] {s.x, s.y, 6, s.z});
                it.remove();
            }
        }
    }

    private boolean hits(Shell s) {
        if (s.owner == 1) {
            if (!touches(s, me)) return false;
            lives--;
            if (lives > 0) Sounds.hurt(); else Sounds.lose();
            return true;
        }
        for (Tank t : enemies) {
            if (t.hp <= 0 || !touches(s, t)) continue;
            if (online) {
                if (s.owner == 0) ArenaClient.send(Arena.HIT, Arena.TANKS, 34, t.net);
            } else {
                enemies.remove(t);
                score++;
                Sounds.boom();
            }
            return true;
        }
        return s.owner == 2 && me.hp > 0 && touches(s, me);
    }

    private boolean touches(Shell s, Tank t) {
        double over = s.z - muzzle(t) + 0.35; // высота над днищем танка
        return Math.hypot(t.x - s.x, t.y - s.y) < 0.45 && over > -0.05 && over < 0.65;
    }

    // ---------- по сети ----------

    private void toggleOnline() {
        online = !online;
        restart();
        me.hp = online ? 0 : 100;
        life = -1;
        if (online) ArenaClient.join(Arena.TANKS);
        else ArenaClient.leave(Arena.TANKS);
    }

    private boolean netTick() {
        Arena.State s = ArenaClient.state(Arena.TANKS);
        Arena.Player mine = ArenaClient.me(s);
        if (mine == null) return false;
        if (mine.life() != life) {
            life = mine.life();
            place(me, Math.floorMod(mine.spawn(), SPAWNS.length));
        }
        if (mine.hp() < me.hp) {
            if (mine.hp() > 0) Sounds.hurt(); else Sounds.lose();
        }
        me.hp = mine.hp();
        score = mine.score();
        for (int id : s.toggles()) {
            if (id >= 0 && id < N * N) fell(id % N, id / N);
        }
        Map<Integer, Tank> old = new HashMap<>();
        for (Tank t : enemies) old.put(t.net, t);
        enemies.clear();
        for (Arena.Player p : s.players()) {
            if (p.id() == s.me() || p.x() == 0 && p.y() == 0) continue;
            Tank t = old.get(p.id());
            if (t == null) {
                t = new Tank();
                t.net = p.id();
                t.x = p.x();
                t.y = p.y();
            }
            boolean jump = Math.hypot(p.x() - t.x, p.y() - t.y) > 2;
            t.x = jump ? p.x() : t.x + (p.x() - t.x) * 0.6;
            t.y = jump ? p.y() : t.y + (p.y() - t.y) * 0.6;
            t.hull = p.angle();
            t.aim = (p.shots() & 1023) * Math.PI / 512; // в одном числе: счётчик выстрелов, наклон и угол башни
            t.pitch = (p.shots() >> 10 & 127) / 200.0 + LOW;
            t.hp = p.hp();
            t.type = p.flags() & 1;
            int fired = p.shots() >> 17;
            if (t.shots >= 0 && fired != t.shots && t.hp > 0) {
                fire(t, 2);
                if (Math.hypot(t.x - me.x, t.y - me.y) < 10) Sounds.shot(2);
            }
            t.shots = fired;
            enemies.add(t);
        }
        if (++beat % 2 == 0) {
            int turret = (int) Math.round(me.aim / (Math.PI / 512)) & 1023;
            ArenaClient.position(Arena.TANKS, me.x, me.y, me.hull, me.type, (shots & 0x3FFF) << 17 | (int) Math.round((me.pitch - LOW) * 200) << 10 | turret);
        }
        return true;
    }

    // ---------- объёмная картинка ----------

    /** Выпуклый многоугольник. p: x, y, высота; uv != null рисует на нём окна. */
    private void polygon(double[][] p, double[][] uv, int color) {
        int n = p.length;
        double[][] cam = new double[n][]; // расстояние, вбок, вверх, u, v
        for (int i = 0; i < n; i++) {
            double dx = p[i][0] - camX, dy = p[i][1] - camY;
            cam[i] = new double[] {dx * cos + dy * sin, -dx * sin + dy * cos, p[i][2] - camZ,
                    uv == null ? 0 : uv[i][0], uv == null ? 0 : uv[i][1]};
        }
        if (material != GLOW) color = lit(color, p);
        List<double[]> seen = new ArrayList<>(); // отрезаем то, что за камерой
        for (int i = 0; i < n; i++) {
            double[] a = cam[i], b = cam[(i + 1) % n];
            if (a[0] >= 0.2) seen.add(a);
            if (a[0] >= 0.2 != b[0] >= 0.2) {
                double k = (0.2 - a[0]) / (b[0] - a[0]);
                double[] c = new double[5];
                for (int j = 0; j < 5; j++) c[j] = a[j] + (b[j] - a[j]) * k;
                seen.add(c);
            }
        }
        if (seen.size() < 3) return;
        double[][] s = new double[seen.size()][]; // x, y, 1/d, u/d, v/d
        double top = 1e9, bottom = -1e9;
        for (int i = 0; i < s.length; i++) {
            double[] c = seen.get(i);
            double w = 1 / c[0];
            s[i] = new double[] {VW / 2.0 + c[1] * focal * w, horizon - c[2] * focal * w, w, c[3] * w, c[4] * w};
            top = Math.min(top, s[i][1]);
            bottom = Math.max(bottom, s[i][1]);
        }
        for (int y = Math.max(0, (int) Math.ceil(top - 0.5)); y < VH && y + 0.5 <= bottom; y++) {
            double[] l = null, r = null;
            double line = y + 0.5;
            for (int i = 0; i < s.length; i++) {
                double[] a = s[i], b = s[(i + 1) % s.length];
                if (a[1] <= line == b[1] <= line) continue;
                double k = (line - a[1]) / (b[1] - a[1]);
                double[] c = new double[5];
                for (int j = 0; j < 5; j++) c[j] = a[j] + (b[j] - a[j]) * k;
                if (l == null || c[0] < l[0]) l = c;
                if (r == null || c[0] > r[0]) r = c;
            }
            if (l == null) continue;
            double span = Math.max(1e-6, r[0] - l[0]);
            for (int x = Math.max(0, (int) Math.ceil(l[0] - 0.5)); x < VW && x + 0.5 <= r[0]; x++) {
                double k = (x + 0.5 - l[0]) / span, w = l[2] + (r[2] - l[2]) * k;
                int at = y * VW + x;
                if (w <= depth[at]) continue;
                depth[at] = (float) w;
                int c = color;
                if (uv != null) c = texture(color, (l[3] + (r[3] - l[3]) * k) / w, (l[4] + (r[4] - l[4]) * k) / w);
                canvas.data[at] = haze(c, 1 / w);
            }
        }
    }

    /** Солнечная сторона светлая и тёплая, теневая темнее и холоднее. */
    private int lit(int color, double[][] p) {
        double ax = p[1][0] - p[0][0], ay = p[1][1] - p[0][1], az = p[1][2] - p[0][2];
        double bx = p[2][0] - p[0][0], by = p[2][1] - p[0][1], bz = p[2][2] - p[0][2];
        double nx = ay * bz - az * by, ny = az * bx - ax * bz, nz = ax * by - ay * bx;
        double len = Math.sqrt(nx * nx + ny * ny + nz * nz);
        if (len < 1e-9) return color;
        if (nx * (camX - p[0][0]) + ny * (camY - p[0][1]) + nz * (camZ - p[0][2]) < 0) len = -len; // нормаль к камере
        double sun = Math.max(0, (nx * SUN_X + ny * SUN_Y + nz * SUN_Z) / len);
        double light = 0.58 + 0.65 * sun;
        int r = (int) Math.min(255, (color >> 16 & 255) * light * (0.96 + 0.1 * sun));
        int g = (int) Math.min(255, (color >> 8 & 255) * light);
        int b = (int) Math.min(255, (color & 255) * light * (1.1 - 0.18 * sun));
        return 0xFF000000 | r << 16 | g << 8 | b;
    }

    /** Рисунок поверхности; u и v привязаны к самому предмету и не «плывут» при движении. */
    private int texture(int color, double u, double v) {
        switch (material) {
            case WINDOWS -> {
                double pane = u * 2 % 1;
                if (pane > 0.22 && pane < 0.78 && v > 0.22 && v < 0.66) {
                    boolean frame = pane < 0.29 || pane > 0.71 || v < 0.28 || v > 0.6
                            || Math.abs(pane - 0.5) < 0.04 || Math.abs(v - 0.44) < 0.025;
                    return frame ? 0xFFF0F0E8 : mix(0xFF4A86B8, 0xFFBDE4FA, (v - 0.28) * 3 + (pane - 0.5));
                }
                if (v < 0.1) return (u * 8 % 1 < 0.1) ? 0xFF55524C : 0xFF7C776E; // каменный цоколь
                double row = v * 12; // кирпичная кладка
                boolean seam = row % 1 < 0.18 || (u * 6 + ((int) row & 1) * 0.5) % 1 < 0.08;
                return PixelCanvas.shade(color, seam ? 0.82 : 1);
            }
            case CAMO -> {
                double spot = soft(u * 7 + 20, v * 9 + 20);
                int c = spot > 158 ? mix(color, 0xFF2E2A1C, 0.45) : spot < 92 ? mix(color, 0xFF8A6A3C, 0.4) : color;
                if ((u * 6 + 40) % 1 < 0.05) c = PixelCanvas.shade(c, 0.7); // стыки листов брони
                else if (((u * 24 + 40) % 1 < 0.22) && ((v * 24 + 40) % 6 < 0.25)) c = PixelCanvas.shade(c, 1.35); // болты
                return c;
            }
            case LEAVES -> {
                int n = PixelCanvas.noise((int) ((u + 9) * 26), (int) ((v + 9) * 26)) % 7;
                return PixelCanvas.shade(color, n == 0 ? 0.65 : n == 1 ? 0.82 : n == 2 ? 1.22 : 1);
            }
            case ROCK -> {
                return PixelCanvas.shade(color, 0.72 + soft(u * 6 + v * 2, v * 9) / 450);
            }
            case ROOF -> {
                double row = v * 14;
                boolean edge = row % 1 < 0.25 || (u * 9 + ((int) row & 1) * 0.5) % 1 < 0.1;
                return PixelCanvas.shade(color, edge ? 0.68 : 1);
            }
            case TREAD -> {
                return PixelCanvas.shade(color, (u * 20 + 40) % 1 < 0.4 ? 1.7 : 0.9);
            }
            case BARK -> {
                return PixelCanvas.shade(color, (u * 30 + 40) % 1 < 0.35 ? 0.7 : 1.05);
            }
            default -> {
                return color;
            }
        }
    }

    /** Коробка, повёрнутая на angle: fwd и side — смещение центра от (x, y). */
    private void box(double x, double y, double angle, double fwd, double side, double z, double len, double wid,
                     double high, int color) {
        double c = Math.cos(angle), s = Math.sin(angle);
        double[][] q = new double[4][];
        double[][] corners = {{1, 1}, {-1, 1}, {-1, -1}, {1, -1}};
        for (int i = 0; i < 4; i++) {
            double f = fwd + corners[i][0] * len / 2, r = side + corners[i][1] * wid / 2;
            q[i] = new double[] {x + c * f - s * r, y + s * f + c * r};
        }
        z += baseZ;
        for (int i = 0; i < 4; i++) {
            double[] a = q[i], b = q[(i + 1) % 4];
            polygon(new double[][] {{a[0], a[1], z}, {b[0], b[1], z}, {b[0], b[1], z + high}, {a[0], a[1], z + high}},
                    new double[][] {{0, z - baseZ}, {wid, z - baseZ}, {wid, z - baseZ + high}, {0, z - baseZ + high}}, color);
        }
        polygon(new double[][] {{q[0][0], q[0][1], z + high}, {q[1][0], q[1][1], z + high},
                {q[2][0], q[2][1], z + high}, {q[3][0], q[3][1], z + high}},
                new double[][] {{0, 0}, {len, 0}, {len, wid}, {0, wid}}, color);
    }

    /** Ставит основание модели на склон: все её части наклоняются вместе. */
    private void base(double x, double y, boolean tilt) {
        baseX = x;
        baseY = y;
        baseZ = Math.max(height(x, y), WATER + 0.1);
        slopeX = tilt ? (height(x + 0.35, y) - height(x - 0.35, y)) * 0.5 / 0.7 : 0;
        slopeY = tilt ? (height(x, y + 0.35) - height(x, y - 0.35)) * 0.5 / 0.7 : 0;
    }

    private double[] at(double[] p, double z) {
        if (gun != null) { // ствол поднимается от башни к дульному срезу
            z += Math.tan(gun.pitch) * ((p[0] - gun.x) * Math.cos(gun.aim) + (p[1] - gun.y) * Math.sin(gun.aim) - 0.23);
        }
        return new double[] {p[0], p[1], baseZ + (p[0] - baseX) * slopeX + (p[1] - baseY) * slopeY + z};
    }

    /** Броня любой формы: контур {вперёд, вбок}; верх сужен в shrink раз, поэтому борта наклонные. */
    private void prism(Tank t, double angle, double[][] outline, double z, double high, double shrink, int color) {
        double c = Math.cos(angle), s = Math.sin(angle), mid = 0;
        for (double[] o : outline) mid += o[0] / outline.length;
        int n = outline.length;
        double[][] low = new double[n][], up = new double[n][];
        for (int i = 0; i < n; i++) {
            double f = outline[i][0], r = outline[i][1], uf = mid + (f - mid) * shrink, ur = r * shrink;
            low[i] = at(new double[] {t.x + c * f - s * r, t.y + s * f + c * r}, z);
            up[i] = at(new double[] {t.x + c * uf - s * ur, t.y + s * uf + c * ur}, z + high);
        }
        double along = 0;
        for (int i = 0; i < n; i++) {
            int k = (i + 1) % n;
            double wide = Math.hypot(outline[k][0] - outline[i][0], outline[k][1] - outline[i][1]);
            polygon(new double[][] {low[i], low[k], up[k], up[i]},
                    new double[][] {{along, z}, {along + wide, z}, {along + wide, z + high}, {along, z + high}}, color);
            along += wide;
        }
        polygon(up, outline, color);
    }

    private static double[][] rect(double f, double r, double len, double wid) {
        return new double[][] {{f + len / 2, r - wid / 2}, {f + len / 2, r + wid / 2},
                {f - len / 2, r + wid / 2}, {f - len / 2, r - wid / 2}};
    }

    private void model(Tank t) {
        boolean abrams = t.type == 1;
        int paint = t.hp <= 0 ? 0xFF383838 : abrams ? 0xFFB49A66 : 0xFF4F6B34;
        int dark = PixelCanvas.shade(paint, 0.65), black = 0xFF222226;
        base(t.x, t.y, true);
        slopeX += t.rock * Math.cos(t.hull);
        slopeY += t.rock * Math.sin(t.hull);
        double h = t.hull, a = t.aim, len = abrams ? 0.92 : 0.82;
        for (int side = -1; side <= 1; side += 2) {
            material = TREAD;
            prism(t, h, rect(0, side * 0.26, len, 0.13), 0, 0.17, 0.92, black); // гусеница
            material = PLAIN;
            int wheels = abrams ? 7 : 6;
            for (int i = 0; i < wheels; i++) { // катки
                double f = (i - (wheels - 1) / 2.0) * len * 0.8 / (wheels - 1);
                prism(t, h, rect(f, side * 0.33, 0.075, 0.025), 0.025, 0.085, 0.7, 0xFF6A6C60);
            }
            material = CAMO;
            prism(t, h, rect(0, side * 0.27, len * 0.98, 0.15), abrams ? 0.12 : 0.17, abrams ? 0.09 : 0.035, 1, dark); // экран
        }
        prism(t, h, rect(0, 0, len, 0.4), 0.14, 0.13, 0.86, paint); // корпус с наклонным лбом
        if (abrams) {
            double[][] wedge = {{0.28, -0.07}, {0.28, 0.07}, {0.1, 0.23}, {-0.32, 0.22}, {-0.32, -0.22}, {0.1, -0.23}};
            prism(t, a, wedge, 0.27, 0.14, 0.88, paint);
            prism(t, a, rect(-0.36, 0, 0.1, 0.34), 0.29, 0.09, 0.95, dark);        // корзина сзади
            prism(t, a, rect(-0.04, 0.1, 0.11, 0.1), 0.41, 0.05, 0.8, dark);       // люк командира
            prism(t, a, rect(0.06, 0.1, 0.17, 0.02), 0.47, 0.025, 1, black);       // пулемёт
        } else {
            double[][] dome = new double[8][];
            for (int i = 0; i < 8; i++) {
                double w = (i + 0.5) * Math.PI / 4;
                dome[i] = new double[] {0.22 * Math.cos(w), 0.21 * Math.sin(w)};
            }
            prism(t, a, dome, 0.27, 0.07, 0.94, paint);                            // круглая литая башня
            prism(t, a, dome, 0.34, 0.06, 0.62, paint);
            prism(t, a, rect(-0.05, 0.08, 0.1, 0.09), 0.39, 0.035, 0.8, dark);
            prism(t, h, rect(-0.46, -0.11, 0.09, 0.17), 0.2, 0.1, 0.8, dark);      // топливные бочки
            prism(t, h, rect(-0.46, 0.11, 0.09, 0.17), 0.2, 0.1, 0.8, dark);
        }
        gun = t;
        prism(t, a, rect(0.53, 0, 0.6, 0.045), 0.32, 0.045, 1, dark);              // орудие
        prism(t, a, rect(abrams ? 0.56 : 0.5, 0, 0.12, 0.075), 0.305, 0.075, 0.9, paint); // эжектор
        if (abrams) prism(t, a, rect(0.82, 0, 0.04, 0.065), 0.31, 0.065, 1, black);
        gun = null;
        material = PLAIN;
    }

    private static int mix(int a, int b, double k) {
        if (k <= 0) return a;
        if (k >= 1) return b;
        int r = (int) ((a >> 16 & 255) * (1 - k) + (b >> 16 & 255) * k);
        int g = (int) ((a >> 8 & 255) * (1 - k) + (b >> 8 & 255) * k);
        int u = (int) ((a & 255) * (1 - k) + (b & 255) * k);
        return 0xFF000000 | r << 16 | g << 8 | u;
    }

    /** Чем дальше, тем сильнее всё тонет в голубой дымке. */
    private static int haze(int c, double d) { return mix(c, 0xFFBCD4E6, Math.min(0.85, (d - 6) / 22)); }

    /** Плавный шум 0..255: пятна травы и облака. */
    private static double soft(double x, double y) {
        int ix = (int) Math.floor(x), iy = (int) Math.floor(y);
        double fx = x - ix, fy = y - iy;
        fx *= fx * (3 - 2 * fx);
        fy *= fy * (3 - 2 * fy);
        double up = PixelCanvas.noise(ix, iy) * (1 - fx) + PixelCanvas.noise(ix + 1, iy) * fx;
        double down = PixelCanvas.noise(ix, iy + 1) * (1 - fx) + PixelCanvas.noise(ix + 1, iy + 1) * fx;
        return up * (1 - fy) + down * fy;
    }

    /** Небо с солнцем, облаками и дальними холмами; всё поворачивается вместе с башней. */
    private void sky() {
        java.util.stream.IntStream.range(0, VW).parallel().forEach(x -> {
            double a = me.aim + Math.atan((x - VW / 2.0) / focal);
            double far = 13 + 6 * Math.sin(a * 5) + 4 * Math.sin(a * 11 + 1), near = 7 + 4 * Math.sin(a * 8 + 2) + 2 * Math.sin(a * 19);
            double sun = Math.atan2(Math.sin(a + 1.1), Math.cos(a + 1.1)) * focal;
            for (int y = 0; y <= horizon; y++) {
                int c = mix(0xFF3F7FD0, 0xFFCFE6F4, (double) y / horizon);
                double r = Math.sqrt(sun * sun + (y - 16) * (y - 16));
                c = mix(c, 0xFFFFF4B0, r < 8 ? 1 : (24 - r) / 40);
                double cloud = soft(a * 9 + time * 0.004, y * 0.11) * 0.7 + soft(a * 23, y * 0.25) * 0.3;
                if (y < horizon - 12) c = mix(c, 0xFFFFFFFF, (cloud - 140) / 55);
                if (horizon - y < far) c = 0xFF8FADC8;
                if (horizon - y < near) c = 0xFF6E9484;
                canvas.data[y * VW + x] = c;
            }
        });
    }

    /** Тени вытянуты от солнца: деревья, дома, танки и холмы. 1 — на свету. */
    private double shade(double wx, double wy, double ground) {
        if (height(wx + SUN_X * 3, wy + SUN_Y * 3) - ground > 0.75) return 0.66; // склон закрыл солнце
        for (double far = 0.15; far < 1.3; far += 0.36) {
            double x = wx + SUN_X * far * 1.25, y = wy + SUN_Y * far * 1.25;
            int kind = land(x, y);
            double dx = x - Math.floor(x) - 0.5, dy = y - Math.floor(y) - 0.5;
            if (kind == FOREST && round(dx, dy, 0.44 - far * 0.18)) return 0.56 + far * 0.12;
            if (kind == HOUSE && far < 0.9) return 0.56;
        }
        if (cast(me, wx, wy)) return 0.55;
        for (Tank t : enemies) if (cast(t, wx, wy)) return 0.55;
        return 1;
    }

    private static boolean round(double dx, double dy, double r) { return dx * dx + dy * dy < r * r; }

    private static boolean cast(Tank t, double wx, double wy) {
        return round(wx + SUN_X * 0.15 - t.x, wy + SUN_Y * 0.15 - t.y, 0.43)
                || round(wx + SUN_X * 0.55 - t.x, wy + SUN_Y * 0.55 - t.y, 0.27);
    }

    /** Всё, что стоит на земле. То, что далеко или за спиной, не рисуем. */
    private void scenery() {
        for (int y = Math.max(0, (int) camY - 27); y < Math.min(N, (int) camY + 28); y++) {
            for (int x = Math.max(0, (int) camX - 27); x < Math.min(N, (int) camX + 28); x++) {
                int kind = land[y][x];
                int seed = PixelCanvas.noise(x * 5 + 1, y * 11 + 3);
                boolean bush = kind == MEADOW && seed % 11 == 0 || kind == FOREST && seed % 3 == 0;
                if (kind == MEADOW && !bush) {
                    grass(x, y, seed);
                    continue;
                }
                if (kind == FIELD || kind == LAKE) continue;
                double dx = x + 0.5 - camX, dy = y + 0.5 - camY;
                double ahead = dx * cos + dy * sin, aside = Math.abs(-dx * sin + dy * cos);
                if (ahead < -1 || ahead > 24 || aside > ahead + 3 || dx * dx + dy * dy < 1.2) continue;
                if (bush && (ahead > camBack + 0.4 || aside > 1)) bush(x + 0.3 + seed % 5 * 0.1, y + 0.3 + seed / 5 % 5 * 0.1, seed);
                if (kind == MEADOW) {
                    grass(x, y, seed);
                    continue;
                }
                if (kind == FOREST && ahead < camBack + 0.4 && aside < 1.3) continue; // не заслоняем свой танк
                int n = PixelCanvas.noise(x * 3, y * 7);
                base(x + 0.5, y + 0.5, false);
                if (kind == FOREST) tree(x + 0.5, y + 0.5, n);
                else if (kind == HOUSE) house(x, y, n);
                else mountain(x, y, n);
            }
        }
    }

    private void bush(double x, double y, int n) {
        base(x, y, false);
        int leaf = n % 2 == 0 ? 0xFF3F7A26 : 0xFF568F2E;
        material = LEAVES;
        clump(x, y, 0.4, 0.2, n * 0.3, leaf);
        clump(x + 0.22, y + 0.1, 0.27, 0.14, n * 0.7, PixelCanvas.shade(leaf, 1.15));
        clump(x - 0.19, y - 0.13, 0.25, 0.13, n * 1.1, PixelCanvas.shade(leaf, 0.85));
        material = PLAIN;
    }

    /** Круглый куст: два повёрнутых куба и макушка. */
    private void clump(double x, double y, double size, double high, double turn, int color) {
        box(x, y, turn, 0, 0, 0, size, size, high, color);
        box(x, y, turn + Math.PI / 4, 0, 0, 0, size, size, high * 0.85, color);
        pyramid(x, y, size * 0.4, high, high + size * 0.3, PixelCanvas.shade(color, 1.1));
    }

    /** Стебель, пять лепестков и жёлтая серединка; качается на ветру. */
    private void flower(double x, double y, int r) {
        double z = height(x, y);
        if (z < 0) return;
        double sway = Math.sin(time * 0.12 + r) * 0.025, high = 0.16 + r % 5 * 0.018, cx = x + sway, top = z + high;
        int[] colors = {0xFFFFFFFF, 0xFFE8404C, 0xFF6A7CF0, 0xFFF08AD0, 0xFFFFA030};
        int petal = colors[r % colors.length];
        polygon(new double[][] {{x + sin * 0.012, y - cos * 0.012, z}, {x - sin * 0.012, y + cos * 0.012, z}, {cx, y, top}},
                null, 0xFF3E7A24);
        for (int i = 0; i < 5; i++) {
            double w = i * Math.PI * 0.4 + r, side = 0.55;
            polygon(new double[][] {{cx, y, top}, {cx + Math.cos(w - side) * 0.05, y + Math.sin(w - side) * 0.05, top + 0.018},
                    {cx + Math.cos(w) * 0.085, y + Math.sin(w) * 0.085, top + 0.026},
                    {cx + Math.cos(w + side) * 0.05, y + Math.sin(w + side) * 0.05, top + 0.018}}, null,
                    i % 2 == 0 ? petal : PixelCanvas.shade(petal, 0.88));
        }
        material = GLOW;
        box(cx, y, 0, 0, 0, top - baseZ, 0.035, 0.035, 0.03, 0xFFFFD020);
        material = PLAIN;
    }

    /** Пучки травинок; только вблизи, дальше их всё равно не разглядеть. */
    private void grass(int x, int y, int n) {
        if (Math.abs(x + 0.5 - camX) > 9 || Math.abs(y + 0.5 - camY) > 9) return;
        material = GLOW; // травинки тонкие, свет по граням им не нужен
        base(x + 0.5, y + 0.5, false);
        for (int i = 0; i < 2 && n % 3 != 0; i++) {
            int r = PixelCanvas.noise(x * 7 + i, y * 3 + i * 5);
            flower(x + 0.15 + r % 11 / 16.0, y + 0.15 + r / 11 % 11 / 16.0, r);
            material = GLOW;
        }
        for (int i = 0; i < 4; i++) {
            int r = PixelCanvas.noise(x * 4 + i, y * 4 + n % 7);
            double gx = x + r % 16 / 16.0, gy = y + r / 16 % 16 / 16.0, z = height(gx, gy);
            if (z < 0) continue; // на песке у воды не растёт
            double sway = Math.sin(time * 0.15 + r) * 0.03, high = 0.1 + r % 7 * 0.015;
            int color = r % 3 == 0 ? 0xFF9ACB48 : 0xFF5E9C30;
            for (int blade = -1; blade <= 1; blade++) {
                double ox = -sin * blade * 0.05, oy = cos * blade * 0.05; // веером поперёк взгляда
                polygon(new double[][] {{gx + ox - sin * 0.018, gy + oy + cos * 0.018, z},
                        {gx + ox + sin * 0.018, gy + oy - cos * 0.018, z},
                        {gx + ox * 2.2 + sway, gy + oy * 2.2, z + high}}, null, color);
            }
        }
        material = PLAIN;
    }

    private void tree(double x, double y, int n) {
        double high = 1.1 + n % 5 * 0.12;
        material = BARK;
        box(x, y, 0, 0, 0, 0, 0.16, 0.16, 0.35, 0xFF6A4424);
        int leaves = n % 2 == 0 ? 0xFF2E6B2A : 0xFF3C7E34;
        material = LEAVES;
        pyramid(x, y, 0.44, 0.3, high * 0.75, leaves);
        pyramid(x, y, 0.32, high * 0.55, high, PixelCanvas.shade(leaves, 1.15));
        material = PLAIN;
    }

    private void mountain(int x, int y, int n) {
        double high = 1.4 + n % 9 * 0.17;
        material = ROCK;
        pyramid(x + 0.5, y + 0.5, 0.75, 0, high, 0xFF7C8078);
        if (high > 2.2) pyramid(x + 0.5, y + 0.5, 0.2, high * 0.73, high + 0.02, 0xFFF0F4F8);
        material = PLAIN;
    }

    /** Четыре грани от квадрата на высоте from до вершины на высоте to. */
    private void pyramid(double x, double y, double half, double from, double to, int color) {
        from += baseZ;
        to += baseZ;
        double[][] q = {{x - half, y - half, from}, {x + half, y - half, from},
                {x + half, y + half, from}, {x - half, y + half, from}};
        for (int i = 0; i < 4; i++) {
            polygon(new double[][] {q[i], q[(i + 1) % 4], {x, y, to}},
                    new double[][] {{i, from - baseZ}, {i + 2 * half, from - baseZ}, {i + half, to - baseZ}}, color);
        }
    }

    private void house(int x, int y, int n) {
        int color = n % 2 == 0 ? 0xFFD8C090 : 0xFFC8C8C0;
        double a = 0.08, b = 0.92;
        material = WINDOWS;
        if (camY < y + a) side(x + a, y + a, x + b, y + a, color, 0.85);
        if (camY > y + b) side(x + b, y + b, x + a, y + b, color, 0.85);
        if (camX < x + a) side(x + a, y + b, x + a, y + a, color, 1);
        if (camX > x + b) side(x + b, y + a, x + b, y + b, color, 1);
        material = ROOF;
        pyramid(x + 0.5, y + 0.5, 0.55, 0.7, 1.25, 0xFFB04830);
        material = BARK;
        box(x + 0.72, y + 0.3, 0, 0, 0, 0.8, 0.12, 0.12, 0.55, 0xFF8A5040); // труба
        material = PLAIN;
    }

    private void side(double x1, double y1, double x2, double y2, int color, double light) {
        double z = baseZ;
        polygon(new double[][] {{x1, y1, z - 0.2}, {x2, y2, z - 0.2}, {x2, y2, z + 0.7}, {x1, y1, z + 0.7}},
                new double[][] {{0, 0.7}, {1, 0.7}, {1, 0}, {0, 0}}, PixelCanvas.shade(color, light));
    }

    /** Цвет земли в точке: луг с цветами, поле пшеницы, лесная подстилка или вода. */
    private int ground(double wx, double wy) {
        if (wx < 0 || wy < 0 || wx >= N || wy >= N) return 0xFF4A5A38;
        int kind = land[(int) wy][(int) wx];
        int grain = PixelCanvas.noise((int) (wx * 9), (int) (wy * 9));
        if (kind == FIELD) return (int) (wy * 5) % 2 == 0 ? 0xFFD8B848 : grain % 3 == 0 ? 0xFF9C7C30 : 0xFFC0A038;
        if (kind == FOREST) return grain % 4 == 0 ? 0xFF3A4A22 : 0xFF48602A;
        if (kind == MOUNTAIN) return 0xFF6C6E64;
        if (grain % 61 == 0) return 0xFFF8F0F0; // ромашки и одуванчики
        if (grain % 67 == 0) return 0xFFF0D030;
        int green = mix(0xFF4E8C30, 0xFF82B844, (soft(wx * 1.3, wy * 1.3) - 60) / 140);
        return grain % 9 == 0 ? PixelCanvas.shade(green, 0.86) : green;
    }

    private void paint() {
        cos = Math.cos(me.aim);
        sin = Math.sin(me.aim);
        double back = 0; // камера не уходит за стену
        while (back < 2.6 && !tall(me.x - cos * (back + 0.2), me.y - sin * (back + 0.2))) back += 0.1;
        back = Math.max(back, 1.3); // даже у стены свой танк остаётся в кадре
        camBack = back;
        camX = me.x - cos * back;
        camY = me.y - sin * back;
        boolean gunner = sight && me.hp > 0;
        focal = gunner ? F * 2.2 : F; // прицел приближает
        horizon = (gunner ? VH / 2 + (int) (focal * Math.tan(me.pitch)) : HORIZON + (int) (F * Math.tan(me.pitch) * 0.6))
                + recoil * (gunner ? 5 : 2);
        camZ = Math.max(Math.max(height(me.x, me.y), WATER) + CAM_H, height(camX, camY) + 1.1);
        if (gunner) { // глаз стрелка у основания ствола
            camBack = 0;
            camX = me.x + cos * 0.2;
            camY = me.y + sin * 0.2;
            camZ = muzzle(me) + 0.12;
        }
        Arrays.fill(depth, 0);
        sky();
        // рельеф: по каждому столбцу идём от камеры вдаль и закрашиваем то, что выше уже нарисованного
        java.util.stream.IntStream.range(0, VW).parallel().forEach(x -> {
            double k = (x - VW / 2.0) / focal, dx = cos - sin * k, dy = sin + cos * k;
            int low = VH;
            for (double d = 0.5; d < 34 && low > 0; d += Math.max(0.03, d * 0.012)) {
                double wx = camX + dx * d, wy = camY + dy * d, ground = height(wx, wy), z = Math.max(ground, WATER);
                int y = Math.max(0, (int) (horizon + (camZ - z) * focal / d));
                if (y >= low) continue;
                int c = ground(wx, wy);
                if (ground < WATER) { // вода: чем глубже, тем темнее, у берега видно дно
                    double deep = (WATER - ground) * 2.6;
                    c = mix(0xFFB8A868, mix(0xFF3E86C0, 0xFF123A6A, deep - 0.6), 0.35 + deep);
                    if (soft(wx * 3 + time * 0.05, wy * 7 - time * 0.08) > 190) c = mix(c, 0xFFE8F8FF, 0.7);
                } else {
                    if (ground < -0.04) c = mix(c, 0xFFC8B070, -ground * 7); // песчаный спуск к озеру
                    double light = 1 - (height(wx + 0.3, wy + 0.2) - ground) * 1.1 + ground * 0.08;
                    if (d < 9) light *= 0.9 + PixelCanvas.noise((int) (wx * 30), (int) (wy * 30)) % 64 / 320.0; // зерно почвы
                    c = PixelCanvas.shade(c, Math.max(0.6, Math.min(1.35, light)) * shade(wx, wy, ground));
                }
                c = haze(c, d);
                for (int row = y; row < low; row++) {
                    canvas.data[row * VW + x] = c;
                    depth[row * VW + x] = (float) (1 / d);
                }
                low = y;
            }
            for (int row = horizon + 1; row < low; row++) canvas.data[row * VW + x] = 0xFFBCD4E6;
        });
        scenery();
        for (Tank t : enemies) model(t);
        if (!gunner) model(me);
        material = GLOW;
        for (Shell s : shells) {
            base(s.x, s.y, false);
            box(s.x, s.y, s.angle, 0, 0, s.z - baseZ - 0.03, 0.16, 0.06, 0.06, 0xFFFFE060);
        }
        for (double[] b : booms) {
            double size = 0.15 + (6 - b[2]) * 0.07;
            base(b[0], b[1], false);
            box(b[0], b[1], b[2], 0, 0, b[3] - baseZ - size / 2, size, size, size, b[2] > 3 ? 0xFFFFD040 : 0xFFE06020);
        }
        material = PLAIN;
        // прицел там, куда прилетит снаряд
        double reach = 0.4, z = muzzle(me) + Math.tan(me.pitch) * 0.4; // летим как снаряд
        while (reach < 18 && !blocked(me.x + cos * reach, me.y + sin * reach, z)) {
            reach += 0.15;
            z += Math.tan(me.pitch) * 0.15;
        }
        int sy = (int) (horizon - (z - camZ) * focal / (reach + camBack));
        int ax = VW / 2 + (int) (focal * Math.tan(wrap(me.wantAim - me.aim))); // куда просят башню
        int ay = (int) (sy - focal * (Math.tan(me.wantPitch) - Math.tan(me.pitch)));
        if (Math.abs(ax - VW / 2) > 4 || Math.abs(ay - sy) > 4) {
            canvas.rect(ax - 2, ay - 2, 5, 1, 0xFFFFFFFF);
            canvas.rect(ax - 2, ay + 2, 5, 1, 0xFFFFFFFF);
            canvas.rect(ax - 2, ay - 2, 1, 5, 0xFFFFFFFF);
            canvas.rect(ax + 2, ay - 2, 1, 5, 0xFFFFFFFF);
        }
        if (gunner) scope(sy);
        else {
        canvas.rect(VW / 2 - 6, sy, 4, 1, 0xFFFFE040);
            canvas.rect(VW / 2 + 3, sy, 4, 1, 0xFFFFE040);
            canvas.rect(VW / 2, sy - 5, 1, 3, 0xFFFFE040);
            canvas.rect(VW / 2, sy + 3, 1, 3, 0xFFFFE040);
        }
        int full = 60, done = full * (45 - me.reload) / 45; // перезарядка
        canvas.rect(VW / 2 - full / 2, VH - 10, full, 4, 0xFF202428);
        canvas.rect(VW / 2 - full / 2, VH - 10, done, 4, me.reload == 0 ? 0xFF60E060 : 0xFFE0A030);
        if (gunner) return;
        // мини-карта
        int k = 1, mx = VW - N * k - 6, my = 6;
        canvas.rect(mx - 2, my - 2, N * k + 4, N * k + 4, 0xFF202830);
        for (int y = 0; y < N; y++) {
            for (int x = 0; x < N; x++) {
                canvas.rect(mx + x * k, my + y * k, k, k,
                        new int[] {0xFF66A83C, 0xFFD0B040, 0xFF235020, 0xFF2E6FB8, 0xFF7C8078, 0xFFE05030}[land[y][x]]);
            }
        }
        for (Tank t : enemies) {
            if (t.hp > 0) canvas.rect(mx + (int) (t.x * k) - 2, my + (int) (t.y * k) - 2, 5, 5, 0xFFFF4040);
        }
        canvas.rect(mx + (int) (me.x * k) - 2, my + (int) (me.y * k) - 2, 5, 5, 0xFF60FF60);
    }

    /** Круглое поле прицела с сеткой дальности. */
    private void scope(int sy) {
        int cx = VW / 2, cy = VH / 2, r = VH / 2 - 4;
        for (int y = 0; y < VH; y++) {
            int dy = y - cy, half = Math.abs(dy) < r ? (int) Math.sqrt(r * r - dy * dy) : 0;
            canvas.rect(0, y, cx - half, 1, 0xFF0A0C0A);
            canvas.rect(cx + half, y, VW - cx - half, 1, 0xFF0A0C0A);
        }
        int ink = 0xFF101010, red = 0xFFE03020;
        canvas.rect(cx - r, sy, r - 14, 1, ink);
        canvas.rect(cx + 14, sy, r - 14, 1, ink);
        canvas.rect(cx, sy + 8, 1, 60, ink);
        for (int i = 1; i <= 4; i++) canvas.rect(cx - 10 + i * 2, sy + i * 16, 21 - i * 4, 1, ink);
        canvas.rect(cx - 5, sy, 4, 1, red);
        canvas.rect(cx + 2, sy, 4, 1, red);
        canvas.rect(cx, sy - 5, 1, 4, red);
        canvas.rect(cx, sy + 2, 1, 4, red);
    }

    @Override
    protected void content(GuiGraphics g, int mx, int my) {
        boolean over = !online && lives <= 0;
        if (over || online && me.hp <= 0) mouse.release();
        else {
            double fine = sight ? 0.45 : 1; // в прицеле мышь точнее
            me.wantAim += mouse.turn() * fine;
            me.wantPitch = Math.max(LOW, Math.min(HIGH, me.wantPitch + mouse.lift() * 0.6 * fine));
            turret();
        }
        paint();
        int ox = left + 6, oy = top + 22;
        canvas.draw(g, ox, oy, SW, SH);
        g.drawString(font, online ? "HP " + me.hp + "  Убито: " + score : "Жизни: " + Math.max(0, lives) + "  Убито: " + score,
                ox + 4, oy + 3, 0xFFFFE040);
        if (online) g.drawString(font, scores(), ox + 4, oy + 13, 0xFFFFFFFF);
        hit(ox, oy, SW, SH, () -> {
            if (!over && me.hp > 0) mouse.capture();
        }, null);
        String status = over ? "Танк подбит!" : online && me.hp <= 0 ? "Тебя подбили! Enter — снова в бой"
                : mouse.active() ? "Esc — отпустить мышь" : "WASD, пробел. M мышь, V прицел";
        g.drawCenteredString(font, status, left + W / 2, top + H - 34, 0xFFFFFF);
        if (!online) button(g, mx, my, left + 8, top + H - 20, 70, 16, "Заново", this::restart);
        if (over) button(g, mx, my, left + 88, top + H - 20, 80, 16, "Поделиться",
                () -> Net.send(Net.POST, 0, null, "Подбил танков: " + score));
        if (!over) button(g, mx, my, left + 110, top + H - 20, 58, 16, me.type == 0 ? "Т-72" : "Abrams", () -> {
            me.type = 1 - me.type;
            for (Tank t : enemies) if (!online) t.type = 1 - me.type;
        });
        button(g, mx, my, left + W - 120, top + H - 20, 112, 16, online ? "Выйти из сети" : "Мультиплеер",
                this::toggleOnline);
    }

    private String scores() {
        Arena.State s = ArenaClient.state(Arena.TANKS);
        if (s == null) return "Подключение...";
        StringBuilder out = new StringBuilder("Игроков " + s.players().size() + " ·");
        s.players().stream().sorted((a, b) -> b.score() - a.score()).limit(3)
                .forEach(p -> out.append(' ').append(p.name()).append(' ').append(p.score()));
        return out.toString();
    }

    @Override
    public boolean mouseClicked(double mx, double my, int button) {
        if (mouse.active()) { // курсор спрятан, кнопки под ним не нажимаем
            if (button == 0) shoot();
            else if (button == 1) sight = !sight;
            return true;
        }
        return super.mouseClicked(mx, my, button);
    }

    @Override
    public boolean keyPressed(int key, int scan, int mods) {
        if (key == 256 && mouse.active()) {
            mouse.release();
            return true;
        }
        if (key == 86) {
            sight = !sight;
            return true;
        }
        if (key == 77) {
            if (mouse.active()) mouse.release();
            else mouse.capture();
            return true;
        }
        if ((key == 257 || key == 335) && online) {
            if (me.hp <= 0) ArenaClient.send(Arena.RESPAWN, Arena.TANKS, 0, 0);
            return true;
        }
        return super.keyPressed(key, scan, mods);
    }

    @Override
    public void removed() {
        mouse.release();
        if (online) toggleOnline();
        canvas.close();
        super.removed();
    }
}
