package com.craftphone.client;

import java.util.*;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.network.chat.Component;

/** Город в духе первой GTA: вид сверху, крыши с перспективой и сюжет. */
public class CityScreen extends ArcadeScreen {
    private static final int T = 16, N = 48, VW = 288, VH = 164;
    private static final String[] GUNS = {"Пистолет", "Автомат", "Ракетница"};
    private static final String[] CAR = {
            "..kkkk........kkkk..",
            "..kkkk........kkkk..",
            ".bbbbbbbbbbbbbbbbbb.",
            "rbddbbbbbbbbbbbbbbby",
            "rbbbbwwbllllbwwwbbby",
            "bbbbbwwbllllbwwwbbbb",
            "bbbbbwwbllllbwwwbbbb",
            "bbbbbwwbllllbwwwbbbb",
            "rbbbbwwbllllbwwwbbby",
            "rbddbbbbbbbbbbbbbbby",
            ".bbbbbbbbbbbbbbbbbb.",
            "..kkkk........kkkk..",
            "..kkkk........kkkk.."};
    private static final String[] MAN = {
            "..ss....",
            ".bbbs...",
            ".bbb....",
            "bbhhh...",
            "bbhhhf..",
            "bbhhh...",
            ".bbb....",
            ".bbbs...",
            "..ss...."};
    // сюжет: тип задания, кто говорит, что говорит, цель
    private static final int GO = 0, DRIVE = 1, HIT = 2, ESCAPE = 3, BOSS = 4;
    private static final int[] KIND = {GO, DRIVE, HIT, DRIVE, ESCAPE, BOSS};
    private static final String[] WHO = {"Дядя Жора", "Дядя Жора", "Лиза", "Лиза", "Аноним", "Дон Крипер"};
    private static final String[] TALK = {
            "Макс, ты вернулся! Твоего брата подставил Дон Крипер, и теперь он держит весь город. Для начала дойди до моего гаража.",
            "Без колёс тут делать нечего. Бери любую тачку (F) и гони в порт. Там тебя ждёт Лиза.",
            "Я вела счета Крипера, пока он не решил меня убрать. Его люди в фиолетовом уже ищут нас. Разберись с тремя.",
            "У них была флешка с чёрной бухгалтерией. Отвези её на машине журналисту, пока Крипер не очухался.",
            "Это ловушка! Крипер купил полицию. Уходи на явку: живым доберёшься — победим.",
            "Мальчик, ты стоил мне миллионы. Твой брат хотя бы умел проигрывать. Посмотрим, умеешь ли ты!"};
    private static final String[] GOAL = {"Дойди до гаража", "Доедь в порт на машине", "Убери людей Крипера",
            "Отвези флешку на машине", "Прорвись на явку", "Взорви чёрный лимузин Дона"};
    private static final String END = "Лимузин догорает, а флешка уже во всех новостях. Дона больше нет, брата отпустили. "
            + "Жора ставит чайник, Лиза улыбается. Город твой, Макс. КОНЕЦ. (Дальше можно кататься свободно.)";

    private static final class Thing {
        double x, y, angle;
        int hp, kind;
        Thing(double x, double y, int hp, int kind) { this.x = x; this.y = y; this.hp = hp; this.kind = kind; }
    }

    private final Random random = new Random();
    private final PixelCanvas canvas = new PixelCanvas(VW * 2, VH * 2);
    private final List<Thing> cars = new ArrayList<>(), police = new ArrayList<>(), people = new ArrayList<>(), gang = new ArrayList<>();
    private final List<Thing> bullets = new ArrayList<>(), cash = new ArrayList<>(), pickups = new ArrayList<>(), booms = new ArrayList<>();
    private final int[] ammo = new int[3];
    private Thing car, boss;
    private double px, py, angle, speed, goalX, goalY;
    private int gun, money, health, wanted, cooldown, time, mission;
    private boolean talking;

    public CityScreen() {
        super("Город", 300, 230);
        restart();
    }

    @Override
    protected void restart() {
        mission = money = 0;
        spawn();
    }

    /** Всё заново, но сюжет остаётся на той же главе. */
    private void spawn() {
        px = py = 6 * T + 8;
        angle = speed = 0;
        wanted = cooldown = gun = time = 0;
        health = 100;
        car = boss = null;
        ammo[0] = 60;
        ammo[1] = ammo[2] = 0;
        for (List<Thing> l : List.of(cars, police, people, gang, bullets, cash, pickups, booms)) l.clear();
        cars.add(new Thing(px + 30, py, 3, 0));
        for (int i = 0; i < 18; i++) cars.add(spot(3, random.nextInt(4)));
        for (int i = 0; i < 40; i++) people.add(spot(1, random.nextInt(4)));
        for (int i = 0; i < 10; i++) pickups.add(spot(1, 1 + i % 2));
        startMission();
    }

    private void startMission() {
        talking = true;
        if (mission >= KIND.length) {
            goalX = goalY = -1000;
            return;
        }
        Thing t = far(1);
        goalX = t.x;
        goalY = t.y;
        if (KIND[mission] == HIT) {
            for (int i = 0; i < 3; i++) gang.add(far(2));
            ammo[0] += 30;
        } else if (KIND[mission] == ESCAPE) {
            wanted = 3;
        } else if (KIND[mission] == BOSS) {
            boss = far(20);
            ammo[1] += 150;
            ammo[2] += 12;
            gun = 2;
        }
    }

    private void complete() {
        money += 200 + mission * 100;
        health = 100;
        wanted = 0;
        police.clear();
        mission++;
        startMission();
    }

    private static boolean road(int x, int y) { return x % 6 < 2 || y % 6 < 2; }

    private static boolean solid(double x, double y) {
        return x < 0 || y < 0 || x >= N * T || y >= N * T || !road((int) x / T, (int) y / T);
    }

    private Thing spot(int hp, int kind) {
        int x, y;
        do {
            x = random.nextInt(N);
            y = random.nextInt(N);
        } while (!road(x, y));
        Thing t = new Thing(x * T + 8, y * T + 8, hp, kind);
        t.angle = random.nextInt(4) * Math.PI / 2;
        return t;
    }

    private Thing far(int hp) {
        Thing t;
        do t = spot(hp, 0); while (near(t, px, py, 220));
        return t;
    }

    private static boolean near(Thing t, double x, double y, double range) {
        return Math.hypot(t.x - x, t.y - y) < range;
    }

    private void shoot() {
        if (cooldown > 0 || ammo[gun] <= 0) return;
        ammo[gun]--;
        cooldown = gun == 0 ? 6 : gun == 1 ? 2 : 14;
        Thing b = new Thing(px, py, 18, gun);
        b.angle = angle;
        bullets.add(b);
    }

    private void explode(double x, double y) {
        booms.add(new Thing(x, y, 12, 0));
        people.removeIf(t -> near(t, x, y, 30) && cash.add(new Thing(t.x, t.y, 1, 0)));
        for (List<Thing> list : List.of(cars, police, gang)) {
            for (Thing t : list) if (near(t, x, y, 30)) t.hp -= 2;
        }
        if (boss != null && near(boss, x, y, 30)) boss.hp -= 4;
        if (Math.hypot(px - x, py - y) < 30) health -= 25;
    }

    private void crime(int stars) { wanted = Math.min(5, wanted + stars); }

    private boolean hitBy(Thing b) {
        for (Thing t : people) {
            if (!near(t, b.x, b.y, 6)) continue;
            people.remove(t);
            cash.add(new Thing(t.x, t.y, 1, 0));
            crime(1);
            return true;
        }
        for (List<Thing> list : List.of(cars, police, gang)) {
            for (Thing t : list) {
                if (near(t, b.x, b.y, 9)) {
                    t.hp--;
                    return true;
                }
            }
        }
        if (boss != null && near(boss, b.x, b.y, 11)) {
            boss.hp--;
            return true;
        }
        return false;
    }

    private void drive() {
        boolean up = held(87, 265), back = held(83, 264), l = held(65, 263), r = held(68, 262);
        double nx = px, ny = py;
        if (car != null) {
            speed = Math.max(-2, Math.min(6, speed + (up ? 0.3 : 0) - (back ? 0.4 : 0))) * 0.97;
            if (l) angle -= 0.14 * Math.min(1, Math.abs(speed) / 2);
            if (r) angle += 0.14 * Math.min(1, Math.abs(speed) / 2);
            nx += Math.cos(angle) * speed;
            ny += Math.sin(angle) * speed;
        } else {
            double dx = (r ? 2 : 0) - (l ? 2 : 0), dy = (back ? 2 : 0) - (up ? 2 : 0);
            if (dx != 0 || dy != 0) angle = Math.atan2(dy, dx);
            nx += dx;
            ny += dy;
        }
        if (!solid(nx, py)) px = nx; else speed *= 0.5;
        if (!solid(px, ny)) py = ny; else speed *= 0.5;
    }

    /** Один шаг по дороге к игроку (или от него). */
    private void follow(Thing p, double step, boolean away) {
        double best = 1e9, bx = p.x, by = p.y;
        for (int d = 0; d < 4; d++) {
            double a = d * Math.PI / 2, x = p.x + Math.cos(a) * step, y = p.y + Math.sin(a) * step;
            double dist = Math.hypot(x - px, y - py) * (away ? -1 : 1);
            if (!solid(x, y) && dist < best) {
                best = dist;
                bx = x;
                by = y;
                p.angle = a;
            }
        }
        p.x = bx;
        p.y = by;
    }

    private void wander(Thing t, double step) {
        double x = t.x + Math.cos(t.angle) * step, y = t.y + Math.sin(t.angle) * step;
        if (solid(x, y) || random.nextInt(60) == 0) t.angle = random.nextInt(4) * Math.PI / 2;
        else {
            t.x = x;
            t.y = y;
        }
    }

    @Override
    public void tick() {
        if (talking || health <= 0) return;
        time++;
        if (cooldown > 0) cooldown--;
        drive();
        if (held(32, 32)) shoot();
        for (Iterator<Thing> it = bullets.iterator(); it.hasNext(); ) {
            Thing b = it.next();
            boolean stop = false;
            for (int step = 0; step < 2 && !stop; step++) {
                b.x += Math.cos(b.angle) * 5;
                b.y += Math.sin(b.angle) * 5;
                stop = solid(b.x, b.y) || hitBy(b);
            }
            if (stop || --b.hp <= 0) {
                it.remove();
                if (b.kind == 2) explode(b.x, b.y);
            }
        }
        for (Thing t : people) wander(t, 0.7);
        if (car != null && Math.abs(speed) > 2) {
            if (people.removeIf(t -> near(t, px, py, 9))) crime(1);
            gang.removeIf(t -> near(t, px, py, 10));
        }
        List<Thing> dead = new ArrayList<>();
        for (List<Thing> list : List.of(cars, police)) {
            for (Thing t : list) if (t.hp <= 0) dead.add(t);
        }
        for (Thing t : dead) {
            if (police.remove(t)) {
                money += 50;
                crime(1);
            } else cars.remove(t);
            explode(t.x, t.y);
        }
        gang.removeIf(t -> t.hp <= 0);
        if (car != null && car.hp <= 0) {
            car = null;
            speed = 0;
            explode(px, py);
        }
        cash.removeIf(t -> {
            if (!near(t, px, py, 12)) return false;
            money += 25;
            return true;
        });
        pickups.removeIf(t -> {
            if (!near(t, px, py, 12)) return false;
            ammo[t.kind] += t.kind == 1 ? 60 : 5;
            gun = t.kind;
            return true;
        });
        booms.removeIf(t -> --t.hp <= 0);
        for (Thing t : gang) {
            if (near(t, px, py, 140)) {
                if (!near(t, px, py, 50)) follow(t, 1, false);
                if (near(t, px, py, 70) && time % 25 == 0) health -= 5;
            } else wander(t, 0.7);
        }
        if (police.size() < wanted && time % 40 == 0) {
            Thing cop = spot(4, 0);
            if (!near(cop, px, py, 120)) police.add(cop);
        }
        for (Thing p : police) {
            follow(p, 2.5, false);
            if (near(p, px, py, 60) && time % 25 == 0) health -= 4;
        }
        if (boss != null) { // лимузин удирает, пока цел, а раненый идёт на таран
            follow(boss, 2.2, boss.hp > 8);
            if (near(boss, px, py, 90) && time % 18 == 0) health -= 5;
            if (ammo[0] + ammo[1] + ammo[2] == 0) ammo[0] = 30;
            if (boss.hp <= 0) {
                explode(boss.x, boss.y);
                boss = null;
                complete();
                return;
            }
        } else if (time % 300 == 0 && wanted > 0) wanted--;
        if (time % 200 == 0 && people.size() < 40) people.add(spot(1, random.nextInt(4)));
        if (mission < KIND.length) {
            int kind = KIND[mission];
            boolean there = Math.hypot(px - goalX, py - goalY) < 18;
            if (kind == HIT ? gang.isEmpty() : kind != BOSS && there && (kind != DRIVE || car != null)) complete();
        }
    }

    private void enterOrExit() {
        if (health <= 0 || talking) return;
        if (car != null) {
            car.x = px;
            car.y = py;
            car.angle = angle;
            cars.add(car);
            car = null;
            speed = 0;
            return;
        }
        for (Thing c : cars) {
            if (near(c, px, py, 24)) {
                car = c;
                cars.remove(c);
                px = car.x;
                py = car.y;
                angle = car.angle;
                return;
            }
        }
    }

    private void paintGround(int camX, int camY) {
        for (int y = 0; y < canvas.h; y++) {
            for (int x = 0; x < canvas.w; x++) {
                int wx = x + camX, wy = y + camY, tx = Math.floorDiv(wx, 32), ty = Math.floorDiv(wy, 32);
                int n = PixelCanvas.noise(wx, wy), c;
                if (tx < 0 || ty < 0 || tx >= N || ty >= N) c = 0xFF1E4A6E + (PixelCanvas.noise(wx / 6, wy / 2) > 230 ? 0x203030 : 0);
                else if (road(tx, ty)) {
                    int mx = Math.floorMod(wx, 192), my = Math.floorMod(wy, 192);
                    c = 0xFF45474E + (n % 7) * 0x010101;
                    if (mx >= 31 && mx <= 32 && my >= 64 && wy % 24 < 12) c = 0xFFE8C840;
                    if (my >= 31 && my <= 32 && mx >= 64 && wx % 24 < 12) c = 0xFFE8C840;
                    if (mx < 64 && (my >= 66 && my < 80) && mx % 10 < 5) c = 0xFFCFD0D4; // зебра
                } else { // тротуар
                    c = wx % 8 == 0 || wy % 8 == 0 ? 0xFF6E6C68 : 0xFF8C8982 + (n % 5) * 0x010101;
                }
                canvas.data[y * canvas.w + x] = c;
            }
        }
    }

    /** Дома: стены тянутся к крыше, которая смещается от центра экрана, как в GTA 1. */
    private void paintBuildings(int camX, int camY) {
        for (int by = 0; by < 8; by++) {
            for (int bx = 0; bx < 8; bx++) {
                int x = bx * 192 + 72 - camX, y = by * 192 + 72 - camY, s = 112;
                if (x > canvas.w + 40 || y > canvas.h + 40 || x + s < -40 || y + s < -40) continue;
                int seed = PixelCanvas.noise(bx, by);
                if (seed % 6 == 0) { // парк
                    canvas.rect(x, y, s, s, 0xFF3C7A38);
                    for (int i = 0; i < 14; i++) {
                        int cx = x + 12 + PixelCanvas.noise(i, seed) % 88, cy = y + 12 + PixelCanvas.noise(seed, i) % 88;
                        for (int j = -10; j <= 10; j++) for (int k = -10; k <= 10; k++) {
                            if (j * j + k * k < 100) canvas.set(cx + k, cy + j,
                                    PixelCanvas.shade(0xFF2F6B2C, 1.1 - (j + k) * 0.03 + PixelCanvas.noise(k + i, j) % 4 * 0.05));
                        }
                    }
                    continue;
                }
                int roof = new int[] {0xFF9A5A44, 0xFF6C7484, 0xFFA8946C, 0xFF5E7A70, 0xFF7A6080}[seed % 5];
                double height = 0.07 + seed % 4 * 0.03;
                double offX = (x + s / 2.0 - canvas.w / 2.0) * height, offY = (y + s / 2.0 - canvas.h / 2.0) * height;
                int layers = (int) Math.max(Math.abs(offX), Math.abs(offY)) + 1;
                for (int i = 0; i < layers; i++) {
                    int lx = x + (int) (offX * i / layers), ly = y + (int) (offY * i / layers);
                    boolean window = i % 7 > 2;
                    for (int k = 0; k < s; k++) {
                        int c = window && k % 14 > 5 ? (PixelCanvas.noise(k / 14, i / 7 + seed) > 190 ? 0xFFFFE08A : 0xFF27344A)
                                : PixelCanvas.shade(roof, 0.55);
                        canvas.set(lx + k, ly, c);
                        canvas.set(lx + k, ly + s - 1, c);
                        canvas.set(lx, ly + k, c);
                        canvas.set(lx + s - 1, ly + k, c);
                    }
                }
                int rx = x + (int) offX, ry = y + (int) offY;
                for (int j = 0; j < s; j++) for (int i = 0; i < s; i++) {
                    boolean edge = i < 4 || j < 4 || i >= s - 4 || j >= s - 4;
                    canvas.set(rx + i, ry + j, PixelCanvas.shade(roof, (edge ? 1.3 : 1) + PixelCanvas.noise(i + seed, j) % 9 * 0.012));
                }
                for (int i = 0; i < 3; i++) { // кондиционеры на крыше
                    int ax = rx + 12 + PixelCanvas.noise(seed, i + 9) % 70, ay = ry + 12 + PixelCanvas.noise(i + 9, seed) % 70;
                    canvas.rect(ax + 4, ay + 4, 18, 14, PixelCanvas.shade(roof, 0.6));
                    canvas.rect(ax, ay, 18, 14, 0xFFB8BCC4);
                    for (int k = 2; k < 12; k += 3) canvas.rect(ax + 2, ay + k, 14, 1, 0xFF50555F);
                }
            }
        }
    }

    private void paintCar(Thing c, double x, double y, double a, int body, int roof, int camX, int camY) {
        canvas.rotated(x * 2 - camX, y * 2 - camY, a, CAR, "kbdrywl",
                new int[] {0xFF101010, body, PixelCanvas.shade(body, 0.7), 0xFFE03030, 0xFFFFF0A0, 0xFF223450, roof}, 2);
    }

    private void paintMan(double x, double y, double a, int shirt, int camX, int camY) {
        canvas.rotated(x * 2 - camX, y * 2 - camY, a, MAN, "sbhf",
                new int[] {0xFF22242C, shirt, 0xFF4A3020, 0xFFEBB890}, 2.3);
    }

    private void blob(double x, double y, int r, int color) {
        for (int j = -r; j <= r; j++) for (int i = -r; i <= r; i++) {
            if (i * i + j * j <= r * r) canvas.set((int) x + i, (int) y + j, color);
        }
    }

    @Override
    protected void content(GuiGraphics g, int mx, int my) {
        int ox = left + 6, oy = top + 22;
        int camX = (int) (px * 2) - VW, camY = (int) (py * 2) - VH;
        paintGround(camX, camY);
        int[] paint = {0xFF3A70D0, 0xFF3C9A58, 0xFFD0A030, 0xFF8A8E98};
        if (mission < KIND.length && KIND[mission] != HIT && KIND[mission] != BOSS) {
            for (int r = 24 + time % 8; r > 0; r -= 8) {
                for (int i = 0; i < 90; i++) {
                    blob(goalX * 2 - camX + Math.cos(i * 0.07) * r, goalY * 2 - camY + Math.sin(i * 0.07) * r, 1, 0xFFFFE040);
                }
            }
        }
        for (Thing t : cash) canvas.rect((int) t.x * 2 - camX - 6, (int) t.y * 2 - camY - 4, 12, 8, 0xFF40D060);
        for (Thing t : pickups) {
            canvas.rect((int) t.x * 2 - camX - 7, (int) t.y * 2 - camY - 7, 14, 14, 0xFF303440);
            canvas.rect((int) t.x * 2 - camX - 5, (int) t.y * 2 - camY - 2, 10, 4, t.kind == 1 ? 0xFF40C0FF : 0xFFFF8020);
        }
        for (Thing t : people) paintMan(t.x, t.y, t.angle, paint[t.kind], camX, camY);
        for (Thing t : gang) paintMan(t.x, t.y, t.angle, 0xFFB040E0, camX, camY);
        for (Thing c : cars) paintCar(c, c.x, c.y, c.angle, paint[c.kind], paint[c.kind], camX, camY);
        for (Thing p : police) paintCar(p, p.x, p.y, p.angle, 0xFFF0F0F0, time % 10 < 5 ? 0xFFE02020 : 0xFF2050E0, camX, camY);
        if (boss != null) canvas.rotated(boss.x * 2 - camX, boss.y * 2 - camY, boss.angle, CAR, "kbdrywl",
                new int[] {0xFF101010, 0xFF18141C, 0xFF5020A0, 0xFFE03030, 0xFFFFF0A0, 0xFF6030A0, 0xFFD0A020}, 2.6);
        if (car != null) paintCar(car, px, py, angle, 0xFFD03A3A, 0xFFD03A3A, camX, camY);
        else paintMan(px, py, angle, 0xFFD03A3A, camX, camY);
        for (Thing b : bullets) blob(b.x * 2 - camX, b.y * 2 - camY, b.kind == 2 ? 5 : 2, 0xFFFFFF80);
        for (Thing t : booms) {
            int r = (13 - t.hp) * 6;
            for (int j = -r; j <= r; j++) for (int i = -r; i <= r; i++) {
                int d = i * i + j * j, n = PixelCanvas.noise(i + time, j);
                if (d < r * r && n > 60) canvas.set((int) t.x * 2 - camX + i, (int) t.y * 2 - camY + j,
                        d < r * r / 4 ? 0xFFFFF0A0 : n > 160 ? 0xFFFF9020 : 0xFFD04018);
            }
        }
        paintBuildings(camX, camY);
        Thing mark = boss != null ? boss : gang.isEmpty() ? null : gang.get(0);
        double gx = mark != null ? mark.x : goalX, gy = mark != null ? mark.y : goalY;
        if (mission < KIND.length) {
            double a = Math.atan2(gy - py, gx - px);
            for (int i = 0; i < 5; i++) blob(VW + Math.cos(a) * (46 + i * 3), VH + Math.sin(a) * (46 + i * 3), 5 - i, 0xFFFFE040);
        }
        canvas.draw(g, ox, oy, VW, VH);
        g.drawString(font, "♥ " + Math.max(0, health) + "  " + "★".repeat(wanted), ox + 3, oy + 3, 0xFFFF80);
        g.drawString(font, GUNS[gun] + ": " + ammo[gun] + " (Q)", ox + 3, oy + VH - 11, 0xFFFFFF);
        if (mission < KIND.length) g.drawString(font, GOAL[mission], ox + 3, oy + 14, 0xFFFFE040);
        if (boss != null) g.drawString(font, "Дон: " + boss.hp, ox + VW - 50, oy + 3, 0xFFFF6060);
        if (talking) {
            boolean end = mission >= KIND.length;
            var lines = font.split(Component.literal(end ? END : TALK[mission]), VW - 16);
            int h = lines.size() * 10 + 26, y = oy + VH - h;
            g.fill(ox, y, ox + VW, oy + VH, 0xF0101420);
            g.drawString(font, end ? "Финал" : "Глава " + (mission + 1) + ". " + WHO[mission], ox + 8, y + 4, 0xFFFFD040);
            for (int i = 0; i < lines.size(); i++) g.drawString(font, lines.get(i), ox + 8, y + 16 + i * 10, 0xFFFFFF);
            g.drawString(font, "Enter ▶", ox + VW - 46, oy + VH - 10, 0xFF80FF80);
        }
        String status = (health <= 0 ? "Потрачено! Enter — заново  " : "F машина, пробел огонь  ") + "Деньги: " + money;
        footer(g, mx, my, status, health <= 0 ? "Заработал в Городе: " + money : null);
    }

    @Override
    public void removed() {
        canvas.close();
        super.removed();
    }

    @Override
    public boolean keyPressed(int key, int scan, int mods) {
        if (key == 257 || key == 335) {
            if (health <= 0) spawn();
            else talking = false;
        } else if (key == 70) enterOrExit();
        else if (key == 81) gun = (gun + 1) % GUNS.length;
        else return super.keyPressed(key, scan, mods);
        return true;
    }
}
