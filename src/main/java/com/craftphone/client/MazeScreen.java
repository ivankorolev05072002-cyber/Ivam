package com.craftphone.client;

import java.io.IOException;
import java.io.Reader;
import java.io.Writer;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.*;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.network.chat.Component;
import net.minecraftforge.fml.loading.FMLPaths;

/** Шутер от первого лица: 16 заданий, 9 видов монстров, 5 видов оружия. */
public class MazeScreen extends ArcadeScreen {
    private static final int VW = 288, VH = 164, SW = VW * 2, SH = VH * 2, S = 64, N = 30;

    // монстры 0–8 (6–8 боссы), дальше гнездо и предметы
    private static final int IMP = 0, HOUND = 1, SOLDIER = 2, GHOST = 3, BRUTE = 4, MAGE = 5,
            GUARD = 6, QUEEN = 7, LORD = 8, NEST = 9, MED = 10, ARMOR = 11, AMMO = 12, CARD = 13, EXIT = 14,
            BARREL = 15, BALL = 16, PLASMA = 17, ROCKET = 18, BOOM = 19;
    private static final int[] HP = {4, 3, 4, 5, 18, 9, 70, 110, 190, 14, 1, 1, 1, 1, 1, 1, 1, 1, 1, 1};
    private static final double[] SPEED = {0.04, 0.095, 0.035, 0.055, 0.03, 0.03, 0.045, 0.025, 0.05};

    private static final String[] WEAPONS = {"Пистолет", "Дробовик", "Пулемёт", "Плазмаган", "Ракетница"};

    // задания: название, цель, число, монстры (цифры по кругу), сколько, стиль стен, рассказ
    // цели: K всех убить, C карты и выход, N гнёзда, S продержаться, B босс
    private static final String[][] LEVELS = {
            {"Ангар", "K", "0", "0002", "12", "0", "Марсианская база «Глубина» молчит трое суток. Шаттл разбит, ты выжил один. Зачисти ангар."},
            {"Казармы", "C", "2", "022", "16", "0", "Дверь в жилой блок заперта. Найди две карты доступа и доберись до выхода. Твои бывшие сослуживцы уже не люди."},
            {"Виварий", "K", "0", "0110", "20", "1", "Здесь держали образцы. Клетки открыты. Псы быстрые, не подпускай их. В ящике лежал дробовик."},
            {"Реактор", "N", "3", "0012", "18", "1", "Из реактора растут гнёзда. Пока они целы, твари не кончатся. Уничтожь все три. Бочки взрываются!"},
            {"Узел связи", "S", "100", "0122", "10", "1", "Надо отправить сигнал на Землю. Передача идёт долго. Продержись, пока она не закончится."},
            {"Страж шлюза", "B", "6", "00", "6", "1", "Шлюз вниз охраняет Железный Страж. Он бьёт очередями. Прячься за колоннами."},
            {"Шахты", "C", "3", "0134", "24", "2", "Под базой старые шахты. Три карты от лифта разбросаны в темноте. Появились громилы и призраки."},
            {"Кислотные стоки", "K", "0", "1330", "28", "2", "Трубы прорваны, на полу кислота. Зелёные лужи жгут. Тебе достался пулемёт."},
            {"Улей", "N", "5", "1103", "22", "3", "Пять гнёзд кормят Матку. Выжги их, пока рой не поднялся на поверхность."},
            {"Матка", "B", "7", "11", "10", "3", "Она огромная и плодит псов без остановки. Не трать время на мелочь."},
            {"Склеп", "C", "3", "3350", "28", "2", "Древние руины старше человечества. Колдуны переносятся с места на место."},
            {"Арсенал", "S", "130", "0245", "14", "0", "В арсенале лежат плазмаган и ракетница. Но дверь открывается медленно, а твари уже идут."},
            {"Врата", "K", "0", "01345", "34", "3", "Перед порталом собралась армия. Пробивайся. Береги ракеты."},
            {"Сердце бездны", "N", "6", "2345", "28", "4", "Портал питают шесть живых сердец. Разбей их все."},
            {"Тронный зал", "C", "4", "4455", "24", "4", "Четыре печати открывают путь к хозяину. Его лучшие воины здесь."},
            {"Архидемон", "B", "8", "045", "12", "4", "Вот кто устроил вторжение. Победишь его, и портал закроется навсегда."}};
    private static final String END = "Архидемон рухнул, портал схлопнулся. С Земли пришёл ответ на твой сигнал: эвакуационный корабль уже на орбите. "
            + "Ты поднимаешься из «Глубины» последним. Победа! КОНЕЦ.";
    private static final Path SAVE = FMLPaths.CONFIGDIR.get().resolve("craftphone-maze.properties");
    private static final int[][][] SPRITES = sprites();
    private static final int[][][] WALLS = walls();

    private static final class Thing {
        double x, y, dx, dy;
        int hp, kind, hurt, wait;
        boolean awake;
        Thing(double x, double y, int kind) {
            this.x = x;
            this.y = y;
            this.kind = kind;
            this.hp = HP[kind];
        }
    }

    private final PixelCanvas canvas = new PixelCanvas(SW, SH);
    private final List<Thing> things = new ArrayList<>(), born = new ArrayList<>();
    private final Random random = new Random();
    private final double[] depth = new double[SW];
    private final boolean[][] map = new boolean[N][N], acid = new boolean[N][N], seen = new boolean[N][N];
    private final List<int[]> rooms = new ArrayList<>();
    private final int[] ammo = new int[5];
    private double px, py, angle, bob;
    private int level, health, armor, kills, total, found, timer, flash, hurt, time, gun;
    private boolean talking;

    public MazeScreen() {
        super("Лабиринт Ада", 300, 230);
        load();
        start();
    }

    /** «Заново»: текущее задание, а после финала — вся игра. */
    @Override
    protected void restart() {
        if (level >= LEVELS.length) {
            level = total = 0;
            save();
        }
        start();
    }

    private void load() {
        Properties p = new Properties();
        try (Reader in = Files.newBufferedReader(SAVE)) {
            p.load(in);
            level = Math.max(0, Math.min(LEVELS.length, Integer.parseInt(p.getProperty("level", "0"))));
            total = Integer.parseInt(p.getProperty("kills", "0"));
        } catch (IOException | NumberFormatException e) {
            level = total = 0;
        }
    }

    private void save() {
        Properties p = new Properties();
        p.setProperty("level", "" + level);
        p.setProperty("kills", "" + total);
        try (Writer out = Files.newBufferedWriter(SAVE)) {
            p.store(out, "CraftPhone: Лабиринт Ада");
        } catch (IOException ignored) {
        }
    }

    private char goal() { return LEVELS[level][1].charAt(0); }

    private int number() { return Integer.parseInt(LEVELS[level][2]); }

    // ---------- карта ----------

    /** Комнаты, соединённые коридорами по кругу: до любой можно дойти. Карта у задания всегда одна. */
    private void build() {
        Random r = new Random(9000 + level);
        for (int i = 0; i < N; i++) {
            Arrays.fill(map[i], true);
            Arrays.fill(acid[i], false);
            Arrays.fill(seen[i], false);
        }
        rooms.clear();
        int cell = 7; // сетка 4×4 участков, в каждом комната
        for (int gy = 0; gy < 4; gy++) {
            for (int i = 0; i < 4; i++) {
                int gx = gy % 2 == 0 ? i : 3 - i; // змейкой
                int w = 4 + r.nextInt(3), h = 4 + r.nextInt(3);
                int x = 1 + gx * cell + r.nextInt(cell - w + 1), y = 1 + gy * cell + r.nextInt(cell - h + 1);
                for (int b = y; b < y + h; b++) for (int a = x; a < x + w; a++) map[b][a] = false;
                if (w > 4 && h > 4) map[y + 2][x + 2] = true; // колонна для укрытия
                rooms.add(new int[] {x + 1, y + 1, x, y, w, h});
            }
        }
        for (int i = 1; i < rooms.size(); i++) corridor(rooms.get(i - 1), rooms.get(i));
        for (int i = 0; i < 5; i++) corridor(rooms.get(r.nextInt(16)), rooms.get(r.nextInt(16)));
        if (level >= 7) { // лужи кислоты
            for (int i = 0; i < 12 + level; i++) {
                int[] room = rooms.get(1 + r.nextInt(15));
                int x = room[2] + r.nextInt(room[4]), y = room[3] + r.nextInt(room[5]);
                acid[y][x] = !map[y][x];
            }
        }
    }

    private void corridor(int[] a, int[] b) {
        int x = a[0], y = a[1];
        while (x != b[0]) {
            map[y][x] = false;
            x += Integer.signum(b[0] - x);
        }
        while (y != b[1]) {
            map[y][x] = false;
            y += Integer.signum(b[1] - y);
        }
        map[y][x] = false;
    }

    private Thing put(int kind, int fromRoom) {
        for (int tries = 0; tries < 400; tries++) {
            int[] room = rooms.get(fromRoom + random.nextInt(rooms.size() - fromRoom));
            double x = room[2] + random.nextInt(room[4]) + 0.5, y = room[3] + random.nextInt(room[5]) + 0.5;
            if (!wall(x, y) && Math.hypot(x - px, y - py) > 6) {
                Thing t = new Thing(x, y, kind);
                things.add(t);
                return t;
            }
        }
        Thing t = new Thing(rooms.get(15)[0] + 0.5, rooms.get(15)[1] + 0.5, kind);
        things.add(t);
        return t;
    }

    private void start() {
        things.clear();
        born.clear();
        talking = true;
        health = 100;
        armor = flash = hurt = kills = found = time = gun = 0;
        if (level >= LEVELS.length) return;
        build();
        px = rooms.get(0)[0] + 0.5;
        py = rooms.get(0)[1] + 0.5;
        angle = 0;
        ammo[0] = 999;
        ammo[1] = level >= 2 ? 30 : 0;
        ammo[2] = level >= 7 ? 150 : 0;
        ammo[3] = level >= 11 ? 80 : 0;
        ammo[4] = level >= 11 ? 12 : 0;
        String mix = LEVELS[level][3];
        for (int i = 0; i < Integer.parseInt(LEVELS[level][4]); i++) put(mix.charAt(i % mix.length()) - '0', 2);
        char goal = goal();
        if (goal == 'N') for (int i = 0; i < number(); i++) put(NEST, 4);
        if (goal == 'C') {
            for (int i = 0; i < number(); i++) put(CARD, 3 + i * 3);
            things.add(new Thing(rooms.get(15)[0] + 0.5, rooms.get(15)[1] + 0.5, EXIT));
        }
        if (goal == 'B') put(number(), 12).awake = false;
        timer = goal == 'S' ? number() * 20 : 0;
        for (int i = 0; i < 7; i++) put(MED, 1);
        for (int i = 0; i < 4; i++) put(ARMOR, 1);
        for (int i = 0; i < 12; i++) put(AMMO, 1);
        for (int i = 0; i < 6 + level / 2; i++) put(BARREL, 1);
    }

    // ---------- игра ----------

    private boolean wall(double x, double y) {
        int cx = (int) x, cy = (int) y;
        return x < 0 || y < 0 || cx >= N || cy >= N || map[cy][cx];
    }

    private boolean sees(Thing t) {
        double d = Math.hypot(t.x - px, t.y - py);
        for (double s = 0; s < d; s += 0.1) {
            if (wall(px + (t.x - px) * s / d, py + (t.y - py) * s / d)) return false;
        }
        return true;
    }

    private static boolean monster(Thing t) { return t.kind <= NEST; }

    private int count(int kind) { return (int) things.stream().filter(t -> t.kind == kind).count(); }

    private int monsters() { return (int) things.stream().filter(MazeScreen::monster).count(); }

    private void move(Thing t, double dx, double dy) {
        if (!wall(t.x + dx, t.y)) t.x += dx;
        if (!wall(t.x, t.y + dy)) t.y += dy;
    }

    private int[][] distances() {
        int[][] way = new int[N][N];
        for (int[] row : way) Arrays.fill(row, 9999);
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

    private void damage(int amount) {
        int blocked = Math.min(armor, amount / 2);
        armor -= blocked;
        health -= amount - blocked;
        hurt = 4;
        MazeAudio.play(MazeAudio.HIT);
    }

    private void fire(Thing from, int kind, double a, double speed) {
        if (from.kind <= NEST) MazeAudio.play(MazeAudio.MONSTER_SHOT);
        Thing f = new Thing(from.x, from.y, kind);
        f.dx = Math.cos(a) * speed;
        f.dy = Math.sin(a) * speed;
        born.add(f);
    }

    private void explode(double x, double y) {
        MazeAudio.play(MazeAudio.EXPLOSION);
        born.add(new Thing(x, y, BOOM));
        born.get(born.size() - 1).wait = 8;
        for (Thing t : things) {
            if ((monster(t) || t.kind == BARREL) && t.hp > 0 && Math.hypot(t.x - x, t.y - y) < 2.2) {
                t.hp -= t.kind == BARREL ? 1 : 14;
                t.hurt = 3;
            }
        }
        if (Math.hypot(px - x, py - y) < 1.8) damage(28);
    }

    private void think(Thing t, int[][] way) {
        double d = Math.hypot(t.x - px, t.y - py);
        boolean see = d < 14 && sees(t);
        if (see || t.hurt > 0 || monsters() <= 5 || goal() == 'S') t.awake = true;
        if (!t.awake) return;
        t.wait++;
        if (t.kind == NEST) {
            if (t.wait % 130 == 0 && monsters() < 40 && d < 14) born.add(awake(t.x, t.y, random.nextInt(3) == 0 ? HOUND : IMP));
            return;
        }
        double melee = t.kind >= GUARD ? 1.4 : 0.9;
        if (d > melee) {
            double tx = px, ty = py;
            if (!see) {
                int cx = (int) t.x, cy = (int) t.y;
                int[][] around = {{cx + 1, cy}, {cx - 1, cy}, {cx, cy + 1}, {cx, cy - 1}};
                for (int[] n : around) {
                    if (!wall(n[0], n[1]) && way[n[1]][n[0]] < way[cy][cx]) {
                        tx = n[0] + 0.5;
                        ty = n[1] + 0.5;
                        break;
                    }
                }
            }
            double len = Math.max(0.001, Math.hypot(tx - t.x, ty - t.y));
            boolean keep = see && d < 4 && (t.kind == SOLDIER || t.kind == MAGE);
            if (!keep) move(t, (tx - t.x) / len * SPEED[t.kind], (ty - t.y) / len * SPEED[t.kind]);
        } else if (t.wait % 12 == 0) damage(new int[] {8, 9, 6, 10, 20, 9, 22, 24, 28}[t.kind]);
        if (!see) return;
        double a = Math.atan2(py - t.y, px - t.x);
        if (t.kind == IMP && t.wait % 50 == 0) fire(t, BALL, a, 0.14);
        else if (t.kind == SOLDIER && t.wait % 40 == 0 && random.nextInt(10) < 6) damage(7);
        else if (t.kind == MAGE && t.wait % 45 == 0) {
            for (int i = -1; i <= 1; i++) fire(t, BALL, a + i * 0.22, 0.13);
            if (random.nextBoolean()) { // колдун переносится вбок
                double side = random.nextBoolean() ? 2 : -2;
                double x = t.x - Math.sin(a) * side, y = t.y + Math.cos(a) * side;
                if (!wall(x, y)) {
                    t.x = x;
                    t.y = y;
                }
            }
        } else if (t.kind == GUARD && t.wait % 45 < 16 && t.wait % 4 == 0) fire(t, BALL, a, 0.2);
        else if (t.kind == QUEEN) {
            if (t.wait % 90 == 0 && monsters() < 30) for (int i = 0; i < 3; i++) born.add(awake(t.x, t.y, HOUND));
            if (t.wait % 40 == 0) for (int i = -2; i <= 2; i++) fire(t, BALL, a + i * 0.2, 0.11);
        } else if (t.kind == LORD) {
            boolean rage = t.hp < HP[LORD] / 2;
            if (t.wait % (rage ? 24 : 40) == 0) for (int i = -2; i <= 2; i++) fire(t, BALL, a + i * 0.17, 0.16);
            if (t.wait % 200 == 0) born.add(awake(t.x, t.y, rage ? MAGE : IMP));
            if (rage && t.wait % 150 == 0) for (int i = 0; i < 16; i++) fire(t, BALL, i * Math.PI / 8, 0.1);
        }
    }

    private Thing awake(double x, double y, int kind) {
        Thing t = new Thing(x, y, kind);
        t.awake = true;
        return t;
    }

    @Override
    public void tick() {
        if (talking || health <= 0 || level >= LEVELS.length) return;
        time++;
        if (flash > 0) flash--;
        if (hurt > 0) hurt--;
        if (held(65, 263)) angle -= 0.13;
        if (held(68, 262)) angle += 0.13;
        double go = (held(87, 265) ? 0.15 : 0) - (held(83, 264) ? 0.15 : 0);
        double side = (held(67, 67) ? 0.12 : 0) - (held(90, 90) ? 0.12 : 0);
        double nx = px + Math.cos(angle) * go - Math.sin(angle) * side;
        double ny = py + Math.sin(angle) * go + Math.cos(angle) * side;
        if (!wall(nx, py)) px = nx;
        if (!wall(px, ny)) py = ny;
        if (go != 0 || side != 0) bob += 0.5;
        if (held(32, 32)) shoot();
        for (int y = -4; y <= 4; y++) for (int x = -4; x <= 4; x++) { // разведанное на карте
            int a = (int) px + x, b = (int) py + y;
            if (a >= 0 && b >= 0 && a < N && b < N) seen[b][a] = true;
        }
        if (acid[(int) py][(int) px] && time % 12 == 0) damage(5);

        int[][] way = distances();
        for (Thing t : things) {
            double d = Math.hypot(t.x - px, t.y - py);
            if (t.hurt > 0) t.hurt--;
            if (monster(t)) {
                if (t.hp > 0) think(t, way);
            } else if (t.kind == BOOM) t.wait--;
            else if (t.kind >= BALL) {
                t.x += t.dx;
                t.y += t.dy;
                Thing hit = null;
                if (t.kind != BALL) {
                    for (Thing m : things) {
                        if ((monster(m) || m.kind == BARREL) && m.hp > 0 && Math.hypot(m.x - t.x, m.y - t.y) < 0.6) hit = m;
                    }
                }
                boolean gone = wall(t.x, t.y) || hit != null || t.kind == BALL && d < 0.45;
                if (!gone) continue;
                if (t.kind == BALL && d < 0.45) damage(11);
                if (t.kind == PLASMA && hit != null) {
                    hit.hp -= 4;
                    hit.hurt = 3;
                }
                if (t.kind == ROCKET) explode(t.x - t.dx, t.y - t.dy);
                t.hp = 0;
            } else if (d < 0.6) pickup(t);
        }
        for (Thing t : new ArrayList<>(things)) {
            if (t.hp > 0) continue;
            if (t.kind == BARREL) explode(t.x, t.y);
            if (monster(t)) {
                MazeAudio.play(MazeAudio.MONSTER_DEATH);
                kills++;
                total++;
                if (t.kind != NEST && random.nextInt(5) == 0) born.add(new Thing(t.x, t.y, AMMO));
            }
        }
        things.removeIf(t -> t.hp <= 0 || t.kind == BOOM && t.wait <= 0);
        things.addAll(born);
        born.clear();
        checkGoal();
    }

    private void pickup(Thing t) {
        if (t.kind == MED && health < 100) health = Math.min(100, health + 25);
        else if (t.kind == ARMOR && armor < 100) armor = Math.min(100, armor + 35);
        else if (t.kind == AMMO) {
            ammo[1] += level >= 2 ? 8 : 0;
            ammo[2] += level >= 7 ? 40 : 0;
            ammo[3] += level >= 11 ? 20 : 0;
            ammo[4] += level >= 11 ? 3 : 0;
        } else if (t.kind == CARD) found++;
        else return;
        MazeAudio.play(MazeAudio.PICKUP);
        t.hp = 0;
    }

    private void checkGoal() {
        char goal = goal();
        boolean done = false;
        if (goal == 'K') done = monsters() == 0;
        else if (goal == 'N') done = count(NEST) == 0;
        else if (goal == 'B') done = count(number()) == 0;
        else if (goal == 'S') {
            if (--timer % 90 == 0 && monsters() < 24) {
                String mix = LEVELS[level][3];
                for (int i = 0; i < 4; i++) put(mix.charAt(random.nextInt(mix.length())) - '0', 0).awake = true;
                put(AMMO, 0);
                if (random.nextBoolean()) put(MED, 0);
            }
            done = timer <= 0;
        } else if (found >= number()) {
            for (Thing t : things) if (t.kind == EXIT && Math.hypot(t.x - px, t.y - py) < 0.8) done = true;
        }
        if (done) {
            MazeAudio.play(MazeAudio.LEVEL_CLEAR);
            level++;
            save();
            start();
        }
    }

    private void shoot() {
        if (talking || health <= 0 || level >= LEVELS.length || flash > 0 || ammo[gun] <= 0) return;
        flash = new int[] {7, 16, 2, 5, 18}[gun];
        MazeAudio.play(gun);
        if (gun > 0) ammo[gun]--;
        Thing me = new Thing(px, py, gun == 4 ? ROCKET : PLASMA);
        if (gun >= 3) {
            fire(me, me.kind, angle, gun == 4 ? 0.3 : 0.45);
            return;
        }
        Thing target = null;
        double best = 99;
        for (Thing t : things) {
            if (!monster(t) && t.kind != BARREL || t.hp <= 0) continue;
            double d = Math.hypot(t.x - px, t.y - py), a = Math.atan2(t.y - py, t.x - px) - angle;
            a = Math.atan2(Math.sin(a), Math.cos(a));
            if (d < best && Math.abs(a) < (gun == 1 ? 0.16 : 0.04) + 0.3 / Math.max(1, d) && sees(t)) {
                best = d;
                target = t;
            }
        }
        if (target == null) return;
        target.hp -= gun == 0 ? 2 : gun == 2 ? 1 : best < 3.5 ? 10 : 5;
        target.hurt = 3;
    }

    // ---------- графика ----------

    /** Фигуры на спрайте 64×64: овал с объёмной закраской и прямоугольник. */
    private static void oval(int[] p, double cx, double cy, double rx, double ry, int color) {
        for (int y = 0; y < S; y++) for (int x = 0; x < S; x++) {
            double u = (x - cx) / rx, v = (y - cy) / ry, d = u * u + v * v;
            if (d > 1) continue;
            double light = d > 0.82 ? 0.45 : 1.12 - u * 0.22 - v * 0.28 + PixelCanvas.noise(x, y) % 5 * 0.03;
            p[y * S + x] = PixelCanvas.shade(color, light);
        }
    }

    private static void box(int[] p, int x, int y, int w, int h, int color) {
        for (int j = Math.max(0, y); j < Math.min(S, y + h); j++) {
            for (int i = Math.max(0, x); i < Math.min(S, x + w); i++) {
                boolean edge = i == x || j == y || i == x + w - 1 || j == y + h - 1;
                p[j * S + i] = PixelCanvas.shade(color, edge ? 0.55 : 1 + PixelCanvas.noise(i, j) % 4 * 0.03);
            }
        }
    }

    private static void eyes(int[] p, int y, int gap, int color) {
        box(p, 32 - gap - 4, y, 5, 4, color);
        box(p, 32 + gap, y, 5, 4, color);
    }

    private static void teeth(int[] p, int y, int w) {
        box(p, 32 - w / 2, y, w, 6, 0xFF300408);
        for (int x = 32 - w / 2 + 1; x < 32 + w / 2 - 2; x += 4) {
            box(p, x, y, 2, 3, 0xFFFFFFF0);
            box(p, x + 1, y + 4, 2, 2, 0xFFFFFFF0);
        }
    }

    private static void legs(int[] p, int step, int gap, int top, int w, int color) {
        box(p, 32 - gap - w, top, w, 63 - top - step, color);
        box(p, 32 + gap, top, w, 63 - top - (4 - step), color);
    }

    private static void horns(int[] p, int y, int spread, int length) {
        for (int i = 0; i < length; i++) {
            box(p, 32 - spread - i / 2 - 3, y - i, 4, 2, 0xFFE8DCC0);
            box(p, 32 + spread + i / 2 - 1, y - i, 4, 2, 0xFFE8DCC0);
        }
    }

    private static int[] sprite(int kind, int step) {
        if (kind <= NEST) return creatureSprite(kind, step);
        int[] p = new int[S * S];
        switch (kind) {
            case IMP -> {
                legs(p, step, 4, 44, 8, 0xFF7A4424);
                oval(p, 32, 36, 14, 14, 0xFFA86030);
                oval(p, 14, 36 + step, 5, 13, 0xFF96522A);
                oval(p, 50, 40 - step, 5, 13, 0xFF96522A);
                oval(p, 32, 18, 12, 11, 0xFFB06834);
                horns(p, 12, 7, 9);
                eyes(p, 15, 3, 0xFFFFE030);
                teeth(p, 23, 12);
            }
            case HOUND -> {
                for (int i = 0; i < 4; i++) box(p, 10 + i * 13, 46, 6, 17 - (i % 2 == 0 ? step : 4 - step), 0xFF6A2030);
                oval(p, 32, 42, 24, 12, 0xFFA83848);
                oval(p, 32, 38, 15, 14, 0xFFC04858);
                for (int i = 0; i < 5; i++) box(p, 20 + i * 6, 22 + Math.abs(i - 2) * 2, 3, 6, 0xFFE8DCC0);
                eyes(p, 32, 4, 0xFF60FF60);
                teeth(p, 41, 20);
            }
            case SOLDIER -> {
                legs(p, step, 2, 42, 9, 0xFF3A4A2C);
                box(p, 20, 24, 24, 20, 0xFF5A7040);
                box(p, 24, 28, 16, 10, 0xFF404830);
                oval(p, 32, 16, 9, 10, 0xFF80A078);
                oval(p, 32, 11, 11, 7, 0xFF4A5A38);
                eyes(p, 16, 2, 0xFFFF3020);
                box(p, 14, 32, 30, 7, 0xFF30343C);
                box(p, 16, 38, 6, 10, 0xFF30343C);
                box(p, 44, 26, 6, 14, 0xFF5A7040);
            }
            case GHOST -> {
                oval(p, 32, 28, 17, 20, 0xFF90C8E8);
                for (int y = 40; y < 62; y++) {
                    int w = (62 - y) * 3 / 4, wave = (int) (Math.sin(y / 3.0 + step) * 3);
                    box(p, 32 - w + wave, y, w * 2 + 1, 1, 0xFF6090C0);
                }
                for (int y = 0; y < S; y++) for (int x = 0; x < S; x++) { // полупрозрачность сеткой
                    if ((x + y & 3) == 0) p[y * S + x] = 0;
                }
                oval(p, 25, 24, 4, 6, 0xFF101830);
                oval(p, 39, 24, 4, 6, 0xFF101830);
                oval(p, 32, 37, 5, 6, 0xFF101830);
            }
            case BRUTE -> {
                legs(p, step, 3, 46, 12, 0xFF2A5A2C);
                oval(p, 32, 34, 22, 18, 0xFF4A9048);
                oval(p, 9, 38 + step, 9, 15, 0xFF3C7A3A);
                oval(p, 55, 42 - step, 9, 15, 0xFF3C7A3A);
                box(p, 16, 42, 32, 5, 0xFF585C66);
                box(p, 28, 41, 8, 7, 0xFFF0C030);
                oval(p, 32, 15, 10, 9, 0xFF5AA050);
                eyes(p, 12, 2, 0xFFFF4020);
                teeth(p, 19, 12);
            }
            case MAGE -> {
                for (int y = 26; y < 63; y++) box(p, 32 - (y - 14) / 2, y, y - 14, 1, y % 9 < 2 ? 0xFFD0A030 : 0xFF5A2878);
                oval(p, 32, 18, 12, 13, 0xFF45205C);
                oval(p, 32, 20, 8, 8, 0xFF180818);
                eyes(p, 17 + step / 4, 1, 0xFFE060FF);
                box(p, 50, 12, 3, 50, 0xFF8A5A30);
                oval(p, 51, 10, 6 + step / 2.0, 6 + step / 2.0, 0xFFE060FF);
            }
            case GUARD -> {
                legs(p, step, 4, 42, 13, 0xFF505868);
                box(p, 13, 20, 38, 26, 0xFF8890A0);
                box(p, 22, 26, 20, 14, 0xFF404858);
                oval(p, 32, 33, 6, 6, 0xFFFF9020);
                for (int side = 0; side < 2; side++) {
                    box(p, side * 49, 24, 15, 20, 0xFF687080);
                    oval(p, 7 + side * 50, 46, 6, 6, 0xFF202428);
                }
                box(p, 22, 4, 20, 17, 0xFF787F90);
                box(p, 25, 10, 14, 5, 0xFFFF2020);
            }
            case QUEEN -> {
                for (int i = 0; i < 3; i++) {
                    box(p, 2 + i * 6, 30 + i * 9 + step, 16, 4, 0xFF5A2040);
                    box(p, 46 - i * 6, 30 + i * 9 + 4 - step, 16, 4, 0xFF5A2040);
                }
                oval(p, 32, 46, 22, 17, 0xFF8A3060);
                for (int i = 0; i < 6; i++) oval(p, 18 + i % 3 * 14, 42 + i / 3 * 11, 5, 5, 0xFFD8E060);
                oval(p, 32, 22, 15, 14, 0xFFB04880);
                horns(p, 14, 6, 13);
                for (int i = 0; i < 3; i++) eyes(p, 15 + i * 6, 2 + i % 2 * 4, 0xFFFFF040);
                teeth(p, 33, 18);
            }
            case LORD -> {
                for (int i = 0; i < 26; i++) { // крылья
                    box(p, i / 2, 8 + i, 4, 26 - i / 2, 0xFF4A0C18);
                    box(p, 60 - i / 2, 8 + i, 4, 26 - i / 2, 0xFF4A0C18);
                }
                legs(p, step, 3, 44, 11, 0xFF40101C);
                oval(p, 32, 34, 17, 17, 0xFFB01820);
                oval(p, 32, 36, 7, 8, 0xFFFFB020);
                oval(p, 12, 38 + step, 6, 13, 0xFF901018);
                oval(p, 52, 40 - step, 6, 13, 0xFF901018);
                oval(p, 32, 15, 11, 11, 0xFFC02028);
                horns(p, 10, 8, 11);
                eyes(p, 11, 2, 0xFFFFF040);
                teeth(p, 19, 14);
            }
            case NEST -> {
                oval(p, 32, 50, 26 + step / 2.0, 14, 0xFF6A1830);
                oval(p, 32, 40, 16 + step / 2.0, 18 + step / 2.0, 0xFFA02848);
                for (int i = 0; i < 5; i++) oval(p, 18 + i * 7, 34 + (i % 2) * 14, 3, 3, 0xFFFFD040);
            }
            case MED -> {
                box(p, 20, 46, 24, 16, 0xFFE8E8E8);
                box(p, 29, 48, 6, 12, 0xFFD82020);
                box(p, 26, 51, 12, 6, 0xFFD82020);
            }
            case ARMOR -> {
                box(p, 20, 42, 24, 20, 0xFF3070D0);
                box(p, 27, 42, 10, 6, 0xFF102030);
                box(p, 24, 52, 16, 4, 0xFFA0D0FF);
            }
            case AMMO -> {
                box(p, 20, 50, 24, 12, 0xFF4A6A2A);
                for (int i = 0; i < 4; i++) box(p, 23 + i * 5, 44, 3, 8, 0xFFF0C030);
            }
            case CARD -> {
                box(p, 22, 34 + step, 20, 14, 0xFF30D0F0);
                box(p, 25, 37 + step, 6, 5, 0xFFF0C030);
                box(p, 25, 44 + step, 14, 2, 0xFF104050);
            }
            case EXIT -> {
                box(p, 14, 6, 36, 57, 0xFF505868);
                box(p, 19, 12, 26, 50, step == 0 ? 0xFF30C060 : 0xFF50F090);
                box(p, 24, 16, 16, 5, 0xFFFFFFFF);
            }
            case BARREL -> {
                box(p, 20, 34, 24, 28, 0xFF8A3020);
                box(p, 20, 40, 24, 3, 0xFF404448);
                box(p, 20, 53, 24, 3, 0xFF404448);
                oval(p, 32, 34, 12, 4, 0xFF50E040);
            }
            case BALL -> {
                oval(p, 32, 32, 12 + step / 2.0, 12 + step / 2.0, 0xFFE04010);
                oval(p, 32, 32, 6, 6, 0xFFFFF080);
            }
            case PLASMA -> {
                oval(p, 32, 34, 10 + step / 2.0, 10, 0xFF2090F0);
                oval(p, 32, 34, 4, 4, 0xFFE0FFFF);
            }
            case ROCKET -> {
                oval(p, 32, 36, 9, 9, 0xFF808890);
                oval(p, 32, 36, 4 + step / 2.0, 4, 0xFFFFA020);
            }
            default -> { // взрыв
                oval(p, 32, 34, 28, 28, 0xFFE05010);
                oval(p, 30, 32, 17, 17, 0xFFFFB020);
                oval(p, 34, 30, 8, 8, 0xFFFFF8C0);
            }
        }
        return p;
    }

    /**
     * Настоящие пиксельные спрайты монстров: каждый символ — отдельный пиксель
     * исходного рисунка 16x16, увеличенный nearest-neighbour до 64x64.
     * Тени, блики, броня и лица нарисованы пиксельными кластерами, а не овалами.
     */
    private static int[] creatureSprite(int kind, int step) {
        final String[][] art = {
            { // IMP — рогатый бес
                "......DDDD......",".....DMMMD.....","....DMLLLMD....","...DDMEEEMDD...","...DMLTTT LMD..",
                "...DMMMMMMMD...","....DMMMMMD....","...DMMDDMMD....","..DMMMD DMMMD..","..DMMMD DMMMD..",
                "...DMMMDMMD....","....DMMMMMD....","...DDMDDMDD....","..DD.DD..DD.DD..","..DD......DD...","................"
            },
            { // HOUND — четырёхлапая пасть
                "................","......DD........",".....DMMDD......","....DMLLMMDD....","...DDMEEEMMMD...","..DMMMMMMMMMMD..",
                ".DMMMMMTTTMMMMMD","DMMMMMMTTTMMMMMMD","DMMMMMMMMMMMMMMMD","..DMMMMMMMMMMMD..","...DDMMMMMMMDD...",
                "..DD.DMMD.DMMD...","..DD.DMMD.DMMD...","..D...DD...D.....","................","................"
            },
            { // SOLDIER — заражённый солдат
                "......DDDD......",".....DMMMMD.....","....DMLLLLMD....","....DMEEMEMD....",".....DMMMMD.....",
                "...DDDAAAADDD...","..DMMDAAAAD MMD..","..DMMMMMMMMMMD..","...DMMDDDDMMD....","....DMMDDMMD.....",
                "...DMM....MMD....","...DMM....MMD....","...DD......DD....","..DDD......DDD...","................","................"
            },
            { // GHOST — парящий призрак
                ".......DD.......",".....DDMMDD.....","....DMMMMMMD....","...DMMEEE MMMD...","...DMMDDDDMMD...","...DMMMMMMMMMD..",
                "...DMMMMMMMMMD..","....DMMMMMMMD...",".....DMMMMMD....",".....DMMMMMD....","....DMMMDMMMD...","...DMM..D..MMD...",
                "..DMM...D...MMD..",".DD....DDD....DD.","................","................"
            },
            { // BRUTE — массивный мутант
                ".......DD.......",".....DDMMDD.....","....DMMMMMMD....","...DMMEEE MMMD...","..DMMMMMMMMMMMD..",
                ".DMMMMMMMMMMMMMD.","DMMMMDDMMMMDDMMMMD","DMMMD..MMMM..DMMMD","DMMMMMMMMMMMMMMMD","..DMMMMMMMMMMMMD..",
                "...DMMDDDDMMMD....","..DDMM....MMDD....","..DDMM....MMDD....",".DDD..........DDD.","................","................"
            },
            { // MAGE — демон-колдун
                ".......DD.......","......DTTD......",".....DMMMMD.....","....DDMEE MDD....","...DMMMMMMMMMD...","..DMMMMMMMMMMMD..",
                "...DMMDDDDMMMD...","....DMMMMMMMD....",".....DMMMMMD.....","....DMMMMMMMMD...","...DMM.....MMMD..",
                "..DMM.......MMMD.","..DD.........DD..","...........DD.....","..........DLED....","..........DDD....."
            },
            { // GUARD — бронированный страж
                ".....DDDDDD......","....DMMMMMMMD....","...DMMEEEE MMMD...","...DMMMMMMMMMD...","..DAAAAAAAAAA D..",
                ".DAAMMDAAAAMM AAD.","DAAAMMDAAAAMM AAAD","DAAAAAAAAAAAAAAAD","..DAADDDDDDAAD....","...DAAMMAMM AAD....",
                "...DMM....MMD.....","...DMM....MMD.....","..DDDD....DDDD....","..DD........DD....","................","................"
            },
            { // QUEEN — многоглазая матка
                "....DD....DD.....","...DMMDDDDMM D....","..DMMMMMMMMMMD...","..DMMEEMMEE MMD...","...DMMMMMMMMMD....",
                "..DDMMMMMMMMMDD..",".DMMMMMMMMMMMMMD.","DMMMMEEMMMEEMMMMMD","DMMMMMMMMMMMMMMMMD",".DMMMMMMMMMMMMMMD.",
                "..DMMMMMMMMMMMMD..","...DMMDDDDMMMD....","..DDMM....MMDD....",".DDD........DDD...","..DD..........DD..","................"
            },
            { // LORD — крылатый архидемон
                "DD...DDDDDD...DD","DMD.DMMMMMMD.DMD","DMMDDMEEEMMDDMMD","DMMMMMMMMMMMMMMD","DDMMMMMMMMMMMDD.",
                "..DMMMMMMMMMMD...","...DMMDDDDMMD....","..DMMMMMMMMMMMD..",".DMMMMMMMMMMMMMD.","DMMMDMMMMMMMDMMMMD",
                "DMM..DMMMMMD..MMMD",".....DMM..MMD......","....DMM....MMD.....","...DDD......DDD....","..DDD........DDD...","................"
            },
            { // NEST — пульсирующее гнездо
                "................",".....DDDDDD......","...DDMMMMMMDD....","..DMMMMMMMMMMD...","..DMMDDMMDDMMMD..",
                ".DMMMMMMMMMMMMMD.","DMMMDMMMMMMMDMMMD","DMMMDMEE MMDMMDMMD","DMMMMMMMMMMMMMMMD","..DMMDDMMMMDDMMD..",
                "...DMMMMMMMMMMD...","....DDMMMMMMDD....","..DD..DMMMMD..DD..",".DD....DDDD....DD.","................","................"
            }
        };
        // Рисунки выше используют только символы палитры; пробелы нормализуем в прозрачность.
        String[] rows = art[kind];
        int[] p = new int[S * S];
        int[][] palettes = {
            {0xFF241018,0xFF783B24,0xFFB96B38,0xFFFFD34E,0xFFF4E7C8,0xFF4A211C,0xFF000000},
            {0xFF260D18,0xFF76283A,0xFFBC4B5A,0xFF65FF64,0xFFFFE6CC,0xFF401020,0xFF000000},
            {0xFF172018,0xFF405A35,0xFF78975C,0xFFFF4B36,0xFFB7C7A0,0xFF252A20,0xFF000000},
            {0xFF15243C,0xFF426F9A,0xFF9BD9F0,0xFFB8F8FF,0xFFE9FFFF,0xFF263D64,0xFF000000},
            {0xFF102818,0xFF36783A,0xFF69B85C,0xFFFF573D,0xFFE4F2C8,0xFF243E28,0xFF000000},
            {0xFF1C1028,0xFF4C286C,0xFF8A55B0,0xFFE878FF,0xFFF3D8FF,0xFF32184C,0xFF000000},
            {0xFF202630,0xFF586575,0xFFA8B5C4,0xFFFFA52E,0xFFFFE0A0,0xFF394452,0xFF000000},
            {0xFF2C1024,0xFF702448,0xFFB84F7D,0xFFFFF05A,0xFFFFE6B0,0xFF49152F,0xFF000000},
            {0xFF200810,0xFF651421,0xFFB52B35,0xFFFFD34A,0xFFFFE8B8,0xFF3B0C18,0xFF000000},
            {0xFF260D20,0xFF70203F,0xFFB63D65,0xFFFFD84D,0xFFFFE9B5,0xFF40142C,0xFF000000}
        };
        String keys = "DML E T A";
        // Уплотнённая палитра: D=тень, M=основа, L=свет, E=глаза, T=зубы, A=броня.
        int[] colors = palettes[kind];
        for (int y = 0; y < 16; y++) {
            for (int x = 0; x < 16; x++) {
                char ch = x < rows[y].length() ? rows[y].charAt(x) : '.';
                int ci = switch (ch) {
                    case 'D' -> 0; case 'M' -> 1; case 'L' -> 2; case 'E' -> 3;
                    case 'T' -> 4; case 'A' -> 5; default -> -1;
                };
                if (ci < 0) continue;
                int yy = y;
                if ((kind == IMP || kind == HOUND || kind == SOLDIER || kind == BRUTE) && y >= 11 && y <= 14)
                    yy += ((x + step) % 4 < 2) ? step / 2 : 0;
                int color = colors[ci];
                for (int py = yy * 4; py < Math.min(S, (yy + 1) * 4); py++)
                    for (int px = x * 4; px < (x + 1) * 4; px++) p[py * S + px] = color;
            }
        }
        // Несколько чётких бликов, чтобы объём читался даже на маленьком экране.
        for (int y = 0; y < S; y++) for (int x = 0; x < S; x++) {
            int c = p[y * S + x];
            if (c != 0 && ((x + y * 3 + kind * 7) % 29 == 0))
                p[y * S + x] = PixelCanvas.shade(c, 1.22);
        }
        return p;
    }

    private static int[][][] sprites() {
        int[][][] out = new int[BOOM + 1][2][];
        for (int k = 0; k <= BOOM; k++) {
            out[k][0] = sprite(k, 0);
            out[k][1] = sprite(k, 4);
        }
        return out;
    }

    /** Пять видов стен: кирпич, панели базы, камень шахт, плоть улья, ад. */
    private static int[][][] walls() {
        int[][][] out = new int[5][2][S * S];
        for (int style = 0; style < 5; style++) {
            for (int variant = 0; variant < 2; variant++) {
                for (int v = 0; v < S; v++) for (int u = 0; u < S; u++) {
                    int n = PixelCanvas.noise(u + variant * 70, v + style * 40) % 8, c;
                    double k = 0.9 + n * 0.025;
                    if (style == 0) {
                        int brick = u + (v / 16 % 2) * 16;
                        boolean mortar = v % 16 < 2 || brick % 32 < 2;
                        c = mortar ? 0xFF807A70 : 0xFF9A4A30;
                        if (!mortar && (v % 16 == 2 || brick % 32 == 2)) k *= 1.3;
                        if (variant == 1 && Math.hypot(u - 40, v - 30) < 11 + n) c = 0xFF501010;
                    } else if (style == 1) {
                        c = u % 32 < 2 || v % 32 < 2 ? 0xFF30343C : 0xFF78808C;
                        if ((u % 32 == 5 || u % 32 == 27) && (v % 32 == 5 || v % 32 == 27)) c = 0xFFD0D8E0;
                        if (v > 27 && v < 37) c = (u + v) / 6 % 2 == 0 ? 0xFFE0B020 : 0xFF202020;
                        if (variant == 1 && u > 14 && u < 50 && v > 8 && v < 26) c = v % 4 < 2 ? 0xFF30E080 : 0xFF103820;
                    } else if (style == 2) {
                        int stone = PixelCanvas.noise((u + v / 3) / 11 + variant * 9, v / 9);
                        c = 0xFF6A5848;
                        k = 0.55 + stone % 6 * 0.12 + n * 0.02;
                        if (variant == 1 && Math.abs(u - 32 - (int) (Math.sin(v / 5.0) * 8)) < 2) c = 0xFFF0C040;
                    } else {
                        double vein = Math.sin(u / 5.0 + Math.sin(v / 7.0) * 2) + Math.sin(v / 4.0 + u / 11.0);
                        boolean line = Math.abs(vein) < 0.25;
                        c = style == 3 ? (line ? 0xFFD06080 : 0xFF6A1C38) : (line ? 0xFFFF7020 : 0xFF38101C);
                        double skull = Math.hypot(u - 32, v - 28);
                        if (variant == 1 && (skull < 14 || u > 25 && u < 39 && v > 36 && v < 48)) {
                            c = Math.hypot(u - 26, v - 28) < 4 || Math.hypot(u - 38, v - 28) < 4 ? 0xFF100000 : 0xFFC8B8A0;
                        }
                    }
                    out[style][variant][v * S + u] = PixelCanvas.shade(c, k);
                }
            }
        }
        return out;
    }

    private void paintWorld() {
        int style = Integer.parseInt(LEVELS[level][5]);
        double dirX = Math.cos(angle), dirY = Math.sin(angle), planeX = -dirY * 0.66, planeY = dirX * 0.66;
        double light = flash > 0 && gun != 2 ? 1.25 : 1; // вспышка выстрела освещает зал
        int floor = new int[] {0xFF5A5048, 0xFF586070, 0xFF584434, 0xFF582030, 0xFF401418}[style];
        int ceiling = new int[] {0xFF303440, 0xFF202838, 0xFF241C18, 0xFF280C18, 0xFF200808}[style];
        for (int y = SH / 2; y < SH; y++) {
            double row = 0.5 * SH / (y - SH / 2 + 1), fog = Math.max(0.12, 1 - row * 0.085) * light;
            double fx = px + row * (dirX - planeX), fy = py + row * (dirY - planeY);
            double sx = row * 2 * planeX / SW, sy = row * 2 * planeY / SW;
            for (int x = 0; x < SW; x++, fx += sx, fy += sy) {
                int u = (int) (fx * 32) & 31, v = (int) (fy * 32) & 31, cx = (int) fx, cy = (int) fy;
                int n = PixelCanvas.noise(u, v) % 6, c = floor;
                double k = u < 1 || v < 1 ? 0.55 : 1 + n * 0.04;
                if (cx >= 0 && cy >= 0 && cx < N && cy < N && acid[cy][cx]) {
                    c = 0xFF40C030;
                    k = 0.8 + PixelCanvas.noise((u + time) / 4, v / 4) % 8 * 0.07;
                }
                canvas.data[y * SW + x] = PixelCanvas.shade(c, fog * k);
                boolean lamp = style == 1 && u > 10 && u < 22 && v > 10 && v < 22 && ((cx + cy) & 1) == 0;
                canvas.data[(SH - 1 - y) * SW + x] = PixelCanvas.shade(lamp ? 0xFFD0F0FF : ceiling,
                        lamp ? Math.max(0.5, fog) : fog * (1 + n * 0.07));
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
            int u = (int) ((hit - Math.floor(hit)) * S) & (S - 1), h = (int) (SH / d);
            int[] texture = WALLS[style][Math.floorMod(mx * 7 + my * 13, 6) == 0 ? 1 : 0];
            double fog = Math.max(0.12, 1 - d * 0.075) * (side ? 0.72 : 1) * light;
            for (int y = Math.max(0, (SH - h) / 2); y < Math.min(SH, (SH + h) / 2); y++) {
                int v = (int) ((y - (SH - h) / 2.0) * S / h) & (S - 1);
                canvas.data[y * SW + x] = PixelCanvas.shade(texture[v * S + u], fog);
            }
        }
        things.sort(Comparator.comparingDouble(t -> -Math.hypot(t.x - px, t.y - py)));
        for (Thing t : things) {
            double rx = t.x - px, ry = t.y - py;
            double d = rx * dirX + ry * dirY, lateral = (ry * dirX - rx * dirY) / 0.66;
            if (d < 0.25) continue;
            double scale = t.kind == LORD ? 1.6 : t.kind == QUEEN || t.kind == GUARD ? 1.35 : t.kind == BRUTE ? 1.1 : 0.85;
            int size = (int) (SH * scale / d), cx = (int) (SW / 2.0 * (1 + lateral / d));
            if (size < 1) continue;
            int bottom = (int) (SH / 2 + SH / 2.0 / d), x0 = cx - size / 2, y0 = bottom - size;
            double fog = t.kind >= BALL ? 1 : Math.max(0.3, 1 - d * 0.06);
            int[] art = SPRITES[t.kind][(time / 5) % 2];
            for (int x = Math.max(0, x0); x < Math.min(SW, x0 + size); x++) {
                if (depth[x] < d) continue;
                for (int y = Math.max(0, y0); y < Math.min(SH, bottom); y++) {
                    int c = art[(y - y0) * S / size * S + (x - x0) * S / size];
                    if (c != 0) canvas.data[y * SW + x] = t.hurt > 0 ? 0xFFFFFFFF : PixelCanvas.shade(c, fog);
                }
            }
        }
    }

    private void paintGun() {
        int rate = new int[] {7, 16, 2, 5, 18}[gun];
        boolean shot = flash > rate / 2;
        int cx = SW / 2 + (int) (Math.sin(bob * 0.5) * 14);
        int top = SH - 118 + (int) Math.abs(Math.cos(bob * 0.5) * 9) + (shot ? 14 : 0);
        if (shot) {
            int color = gun == 3 ? 0xFF40C0FF : 0xFFFFA020, r = gun == 1 || gun == 4 ? 40 : 26;
            for (int j = -r; j <= r; j++) for (int i = -r; i <= r; i++) {
                int d = Math.abs(i) + Math.abs(j) + PixelCanvas.noise(i + time, j) % 14;
                if (d < r) canvas.set(cx + i, top + j - 8, d < r / 2 ? 0xFFFFFFE0 : color);
            }
        }
        if (gun == 0) {
            tube(cx - 13, top, 26, 70, 0xFF6A707C);
            canvas.rect(cx - 4, top - 6, 8, 8, 0xFF303440);
        } else if (gun == 1) {
            tube(cx - 25, top, 24, 80, 0xFF585E68);
            tube(cx + 1, top, 24, 80, 0xFF585E68);
            tube(cx - 30, top + 46, 60, 40, 0xFF8A5428);
        } else if (gun == 2) {
            for (int i = -2; i <= 2; i++) tube(cx + i * 13 - 6, top + Math.abs(i) * 4 + (time + i & 1) * 2, 12, 70, 0xFF707884);
            tube(cx - 38, top + 40, 76, 50, 0xFF404650);
        } else if (gun == 3) {
            tube(cx - 34, top + 12, 68, 80, 0xFF4A5A70);
            for (int i = 0; i < 4; i++) canvas.rect(cx - 26, top + 20 + i * 12, 52, 5, (time / 2 + i) % 2 == 0 ? 0xFF60E0FF : 0xFF1060A0);
            tube(cx - 16, top - 6, 32, 24, 0xFF8890A0);
        } else {
            tube(cx - 32, top, 64, 100, 0xFF4A6030);
            for (int j = -18; j <= 18; j++) for (int i = -26; i <= 26; i++) {
                if (i * i * 324 + j * j * 676 < 219024) canvas.set(cx + i, top + 12 + j, 0xFF101410);
            }
            canvas.rect(cx - 32, top + 36, 64, 6, 0xFFE0B020);
        }
        for (int hand = -1; hand <= 1; hand += 2) { // руки в перчатках
            tube(cx + hand * 38 - 17, top + 62, 34, 60, 0xFF6A4A34);
            for (int i = 0; i < 4; i++) tube(cx + hand * 24 - 8, top + 64 + i * 10, 18, 8, 0xFFC08860);
        }
    }

    /** Полоса с объёмной закраской: ствол, рука. */
    private void tube(int x, int y, int w, int h, int color) {
        for (int i = 0; i < w; i++) {
            double k = 0.45 + Math.sin(Math.PI * (i + 0.5) / w) * 0.75;
            canvas.rect(x + i, y, 1, h, PixelCanvas.shade(color, k));
        }
        canvas.rect(x, y, w, 2, PixelCanvas.shade(color, 1.4));
    }

    private void paintFace(int x, int y) {
        int blood = health > 70 ? 0 : health > 35 ? 1 : 2;
        canvas.rect(x, y, 36, 40, 0xFF18181C);
        canvas.rect(x + 6, y + 6, 24, 30, 0xFFE0A880);
        canvas.rect(x + 4, y + 3, 28, 8, 0xFF5A3818);
        int look = time / 25 % 3 - 1;
        for (int e = 0; e < 2; e++) {
            canvas.rect(x + 10 + e * 11, y + 16, 6, 4, 0xFFF0F0F0);
            canvas.rect(x + 12 + e * 11 + look, y + 16, 3, 4, 0xFF203860);
        }
        canvas.rect(x + 16, y + 20, 4, 7, 0xFFB87858);
        canvas.rect(x + 12, y + 29, 12, hurt > 0 ? 6 : 2, 0xFF601818);
        if (blood > 0) canvas.rect(x + 8, y + 10, 4, 14, 0xFFA01010);
        if (blood > 1) canvas.rect(x + 24, y + 22, 4, 14, 0xFFA01010);
    }

    @Override
    protected void content(GuiGraphics g, int mx, int my) {
        int ox = left + 6, oy = top + 22;
        boolean won = level >= LEVELS.length;
        if (won) Arrays.fill(canvas.data, 0xFF140808);
        else {
            paintWorld();
            paintGun();
            canvas.rect(SW / 2 - 1, SH / 2 - 8, 2, 6, 0xFFFFFFFF);
            canvas.rect(SW / 2 - 1, SH / 2 + 3, 2, 6, 0xFFFFFFFF);
            canvas.rect(SW / 2 - 8, SH / 2 - 1, 6, 2, 0xFFFFFFFF);
            canvas.rect(SW / 2 + 3, SH / 2 - 1, 6, 2, 0xFFFFFFFF);
            for (int y = 0; y < N; y++) for (int x = 0; x < N; x++) { // карта разведанного
                if (seen[y][x]) canvas.rect(SW - 94 + x * 3, 4 + y * 3, 3, 3, map[y][x] ? 0xFF8890A0 : acid[y][x] ? 0xFF308020 : 0xFF181820);
            }
            for (Thing t : things) {
                int c = t.kind == CARD ? 0xFF30E0FF : t.kind == EXIT ? 0xFF40FF80 : t.kind == NEST ? 0xFFFF40FF
                        : monster(t) && t.awake ? 0xFFFF3030 : 0;
                if (c != 0) canvas.rect(SW - 95 + (int) (t.x * 3), 3 + (int) (t.y * 3), 3, 3, c);
            }
            canvas.rect(SW - 95 + (int) (px * 3), 3 + (int) (py * 3), 4, 4, 0xFFFFFFFF);
            for (Thing t : things) if (t.kind >= GUARD && t.kind <= LORD) {
                canvas.rect(70, 8, 360, 14, 0xFF200808);
                canvas.rect(72, 10, Math.max(0, t.hp) * 356 / HP[t.kind], 10, 0xFFE02020);
            }
            if (hurt > 0) {
                for (int i = 0; i < 10; i += 2) {
                    canvas.rect(i, i, SW - i * 2, 1, 0xFFC01010);
                    canvas.rect(i, i, 1, SH - i * 2, 0xFFC01010);
                    canvas.rect(SW - 1 - i, i, 1, SH - i * 2, 0xFFC01010);
                }
            }
            canvas.rect(0, SH - 46, 150, 46, 0xFF3A3E48);
            canvas.rect(SW - 170, SH - 46, 170, 46, 0xFF3A3E48);
            paintFace(152, SH - 43);
        }
        canvas.draw(g, ox, oy, VW, VH);
        hit(ox, oy, VW, VH, this::shoot, null);
        if (!won) {
            g.drawString(font, "♥ " + Math.max(0, health), ox + 4, oy + VH - 20, health < 30 ? 0xFFFF4040 : 0xFFFFFFFF);
            g.drawString(font, "Броня " + armor, ox + 4, oy + VH - 10, 0xFF80C0FF);
            g.drawString(font, WEAPONS[gun], ox + VW - 82, oy + VH - 20, 0xFFFFE040);
            g.drawString(font, "Патроны " + (gun == 0 ? "∞" : ammo[gun]), ox + VW - 82, oy + VH - 10, 0xFFFFFFFF);
            g.drawString(font, task(), ox + 3, oy + 14, 0xFFFFE040);
        }
        if (talking) {
            var lines = font.split(Component.literal(won ? END : LEVELS[level][6]), VW - 20);
            int y = oy + 36, h = lines.size() * 10 + 30;
            g.fill(ox + 4, y, ox + VW - 4, y + h, 0xF0180808);
            String head = won ? "Победа!" : (level + 1) + "/" + LEVELS.length + " «" + LEVELS[level][0] + "»";
            g.drawString(font, head, ox + 10, y + 5, 0xFFFF6040);
            for (int i = 0; i < lines.size(); i++) g.drawString(font, lines.get(i), ox + 10, y + 18 + i * 10, 0xFFFFFF);
            if (!won) g.drawString(font, "Enter ▶", ox + VW - 52, y + h - 11, 0xFF80FF80);
        }
        String status = health <= 0 ? "Ты погиб! Enter — заново" : "1–5 оружие, Z/C вбок. Убито: " + total;
        footer(g, mx, my, status, won || health <= 0 ? "Лабиринт Ада: заданий " + level + "/16, убито " + total : null);
    }

    private String task() {
        return switch (goal()) {
            case 'K' -> "Убей всех: " + monsters();
            case 'N' -> "Уничтожь гнёзда: " + count(NEST);
            case 'S' -> "Продержись: " + timer / 20 + " с";
            case 'B' -> "Убей босса";
            default -> found < number() ? "Карты: " + found + "/" + number() : "Иди к выходу";
        };
    }

    @Override
    public void removed() {
        canvas.close();
        super.removed();
    }

    @Override
    public boolean keyPressed(int key, int scan, int mods) {
        if (key == 257 || key == 335) {
            if (health <= 0) start();
            else if (level < LEVELS.length) talking = false;
        } else if (key >= 49 && key <= 53) {
            if (ammo[key - 49] > 0) gun = key - 49;
        } else if (key == 81) {
            do gun = (gun + 1) % 5; while (ammo[gun] <= 0);
        } else if (key == 32) shoot();
        else return key == 90 || key == 67 || super.keyPressed(key, scan, mods);
        return true;
    }
}
