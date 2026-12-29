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

/** «Тёмный квартал»: стелс от первого лица в ночном городе под дождём. */
public class AlleyScreen extends ArcadeScreen {
    private static final int VW = 288, VH = 164, SW = 576, SH = 328, N = 30, L = N * 4, S = 128;

    // задания: название, охранников, сколько, фонарей, рассказ, цель:
    // E улики, L разбить фонари, O оглушить, S продержаться секунд, T улики на время, G улики без тревоги
    private static final String[][] LEVELS = {
            {"Дождь", "3", "1", "14", "Аня пропала в квартале банды «Вороны». Последнее, что она прислала, это фото кассеты. Найди кассету и уйди. Держись тени.", "E"},
            {"Переулки", "4", "2", "14", "На кассете склад и голос главаря по кличке Грач. Стекло под ногами хрустит: присядь (Shift). Собери записи патруля.", "E"},
            {"Темнота", "4", "4", "13", "Связной Михалыч проведёт тебя дальше, но только в темноте. Разбей бутылками (F) четыре фонаря и уходи.", "L"},
            {"Тихая работа", "6", "2", "13", "Патруль сторожит вход к Михалычу. Оглуши двоих сзади (пробел) и пройди. Тела не должны найти.", "O"},
            {"Рынок", "5", "3", "14", "Михалыч говорит: Аня журналистка и копала под Грача. Её записи спрятаны на рынке. Забери все три.", "E"},
            {"Облава", "7", "75", "12", "Тебя сдали. Квартал прочёсывают. Продержись, пока Михалыч не откроет ворота. Мусорные баки (E) тебе в помощь.", "S"},
            {"Ни звука", "6", "3", "13", "В конторе лежат списки купленных полицейских. Ни одной тревоги: заметят, и бумаги сожгут.", "G"},
            {"Склады", "7", "4", "11", "По спискам Аню держали на складах. Здесь темно, но патрулей больше. Гром заглушает шаги.", "E"},
            {"На время", "6", "4", "13", "Грузовик с уликами скоро уедет. Успей собрать четыре метки водителя и добраться до выхода.", "T"},
            {"Свет прожекторов", "7", "5", "18", "Двор освещён как стадион. Погаси пять фонарей, чтобы люди Михалыча прошли следом.", "L"},
            {"Депо", "8", "4", "12", "Ани на складе уже нет, её увезли в депо. Найди путевые листы. Их четыре.", "E"},
            {"Ночная смена", "9", "4", "12", "Охраняют тебя встречать готовы. Оглуши четверых, по одному и тихо.", "O"},
            {"Предатель", "8", "5", "13", "Михалыч оказался человеком Грача. Уходи и по дороге забери свои улики, пока их не нашли.", "T"},
            {"Крысиные норы", "9", "5", "11", "Аня оставила метки мелом. Пять знаков покажут дорогу к подвалам.", "E"},
            {"Архив", "8", "4", "13", "Главный архив Грача. Если поднимется тревога, его увезут. Работай как тень.", "G"},
            {"Гроза", "10", "100", "11", "Свет выключили по всему кварталу, «Вороны» охотятся вслепую. Дождись, пока Аня откроет дверь изнутри.", "S"},
            {"Сестра", "9", "5", "12", "Аня свободна, но без улик не уйдёт: Грач купит суд. Заберите пять кассет.", "E"},
            {"Чёрный ход", "10", "5", "12", "Выход перекрыт лучшими людьми Грача. Убери пятерых, чтобы Аня смогла пройти.", "O"},
            {"Без права на ошибку", "10", "4", "13", "Ключи от сейфа Грача у дежурных. Одна тревога, и всё пропало.", "G"},
            {"Гнездо", "12", "6", "12", "Логово Грача. Шесть последних улик, и квартал свободен. Не спеши.", "E"}};
    private static final String END = "Вы с Аней выходите через старое депо. Её репортаж и твои кассеты уже в эфире, Грача берут на рассвете. Дождь наконец кончился. КОНЕЦ.";
    private static final Path SAVE = FMLPaths.CONFIGDIR.get().resolve("craftphone-alley.properties");

    // охранник: спереди и со спины (левая половина зеркалится), лежащий
    private static final String[] FRONT = {
            "....kkkk", "...kAAAA", "...kAAAA", "..kkkkkk", "...kssss", "...ksks.", "...ksssS", "....kSSk",
            "..kkkBBk", ".kBBBBBr", "kBBkBBBr", "kBBkBBBB", "kBBkBBBB", "kssknnnn", "kk.kBBBB", "...kAAAk",
            "...kAAk.", "...kAAk.", "...kAAk.", "...kAAk.", "..kkkkk.", "..kkkkk."};
    private static final String[] BACK = {
            "....kkkk", "...kAAAA", "...kAAAA", "...kAAAA", "...kAAAA", "...knnnn", "...ksnnn", "....kssk",
            "..kkkBBB", ".kBBBBBB", "kBBkBaaa", "kBBkBBBB", "kBBkBBBB", "kssknnnn", "kk.kBBBB", "...kAAAk",
            "...kAAk.", "...kAAk.", "...kAAk.", "...kAAk.", "..kkkkk.", "..kkkkk."};
    private static final String[] BODY = {
            "................", "...kkk..........", "..ksssk.kkkkkk..", "..kssskkBBBBBBk.", "..kAAAkBBBBBBAAkkk",
            "...kkkkBBBBBkAAAAk", "......kkkkkk.kkkk."};
    private static final String[] BIN = {
            "kkkkkkkkkkkkkk", "kAaaaaaaaaaaAk", "kkkkkkkkkkkkkk", ".kGGGGGGGGGGk.", ".kGgGGgGGgGGk.",
            ".kGgGGgGGgGGk.", ".kGgGGgGGgGGk.", ".kGgGGgGGgGGk.", ".kGGGGGGGGGGk.", ".kkkkkkkkkkkk.", "..kk......kk.."};
    private static final String[] BOTTLE = {"..kk..", "..kk..", "..gg..", ".gwgg.", ".gwgg.", ".gggg.", ".kkkk."};
    private static final String[] TAPE = {"kkkkkkkkkk", "kyyyyyyyyk", "kywkyywkyk", "kyyyyyyyyk", "kkkkkkkkkk"};
    private static final String[] DOOR = {
            "kkkkkkkkkkkk", "kggggggggggk", "kgwwwwwwwwgk", "kggggggggggk", "kgGGGGGGGGgk", "kgGGGGGGGGgk",
            "kgGGGGGGGGgk", "kgGGGGGGyGgk", "kgGGGGGGGGgk", "kgGGGGGGGGgk", "kgGGGGGGGGgk", "kgGGGGGGGGgk", "kggggggggggk"};
    private static final String[] POLE = {
            "..kkkk..", ".kyyyyk.", ".kwwwwk.", "..kkkk..", "...kk...", "...kk...", "...kk...", "...kk...",
            "...kk...", "...kk...", "...kk...", "...kk...", "...kk...", "...kk...", "...kk...", "..kkkk.."};

    private static final int LAMP = 0, DUMPSTER = 1, BOTTLES = 2, EVIDENCE = 3, EXIT = 4;

    private static final class Item {
        final double x, y;
        final int type;
        boolean off;
        Item(int type, double x, double y) {
            this.type = type;
            this.x = x;
            this.y = y;
        }
    }

    private static final class Guard {
        double x, y, angle, tx, ty, alert;
        int state, wait; // 0 патруль, 1 проверяет, 2 погоня
        boolean down, found;
    }

    private final PixelCanvas canvas = new PixelCanvas(SW, SH);
    private final Random random = new Random();
    private final boolean[][] map = new boolean[N][N], glass = new boolean[N][N];
    private final float[] light = new float[L * L];
    private final double[] depth = new double[SW];
    private final boolean[] puddle = new boolean[SW * SH];
    private int[][] textures; // Заполняется в build() после загрузки уровня.
    private final List<Item> items = new ArrayList<>();
    private final List<Guard> guards = new ArrayList<>();
    private double px = 1.5, py = 1.5, angle, bob, bx, by, bdx, bdy;
    private int level, health, bottles, found, time, flying, hurt, lightning, timer;
    // Анимация удара ножом: цель поражается в середине замаха, а не мгновенно.
    private int attackFrame, attackCooldown;
    private Guard attackTarget;
    private String failure = "";
    private boolean talking, crouch, running, hidden;
    private String note = "";
    private int noteTime;

    public AlleyScreen() {
        super("Тёмный квартал", 300, 230);
        load();
        start();
    }

    @Override
    protected void restart() {
        if (level >= LEVELS.length) {
            level = 0;
            save();
        }
        start();
    }

    private void load() {
        Properties p = new Properties();
        try (Reader in = Files.newBufferedReader(SAVE)) {
            p.load(in);
            level = Math.max(0, Math.min(LEVELS.length, Integer.parseInt(p.getProperty("level", "0"))));
        } catch (IOException | NumberFormatException e) {
            level = 0;
        }
    }

    private void save() {
        Properties p = new Properties();
        p.setProperty("level", "" + level);
        try (Writer out = Files.newBufferedWriter(SAVE)) {
            p.store(out, "CraftPhone: Тёмный квартал");
        } catch (IOException ignored) {
        }
    }

    private int number(int column) { return Integer.parseInt(LEVELS[level][column]); }

    private char goal() { return LEVELS[level][5].charAt(0); }

    /** Сколько уже сделано по цели задания. */
    private int progress() {
        return switch (goal()) {
            case 'L' -> (int) items.stream().filter(t -> t.type == LAMP && t.off).count();
            case 'O' -> (int) guards.stream().filter(g -> g.down).count();
            default -> found;
        };
    }

    private boolean complete() { return goal() == 'S' ? timer <= 0 : progress() >= number(2); }

    private String task() {
        String count = " " + Math.min(progress(), number(2)) + "/" + number(2);
        if (complete()) return "Иди к выходу!";
        return switch (goal()) {
            case 'L' -> "Разбей фонари" + count;
            case 'O' -> "Оглуши" + count;
            case 'S' -> "Продержись: " + timer / 20 + " с";
            case 'T' -> "Улики" + count + ", осталось " + timer / 20 + " с";
            case 'G' -> "Без тревоги. Улики" + count;
            default -> "Улики" + count;
        };
    }

    private void fail(String reason) {
        health = 0;
        failure = reason;
        Sounds.lose();
    }

    // ---------- карта и свет ----------

    /** Кварталы домов с улицами между ними: пройти можно везде. */
    private void build() {
        Random r = new Random(500 + level);
        for (int y = 0; y < N; y++) {
            for (int x = 0; x < N; x++) {
                map[y][x] = x == 0 || y == 0 || x == N - 1 || y == N - 1;
                glass[y][x] = false;
            }
        }
        for (int gy = 0; gy < 5; gy++) {
            for (int gx = 0; gx < 5; gx++) {
                int x0 = 3 + gx * 5, y0 = 3 + gy * 5, w = 2 + r.nextInt(2), h = 2 + r.nextInt(2);
                for (int y = y0; y < Math.min(N - 2, y0 + h); y++) {
                    for (int x = x0; x < Math.min(N - 2, x0 + w); x++) map[y][x] = true;
                }
            }
        }
        for (int i = 0; i < 20 + level * 3; i++) {
            int x = 2 + r.nextInt(N - 4), y = 2 + r.nextInt(N - 4);
            if (!map[y][x]) glass[y][x] = true;
        }
        textures = textures(level);
        items.clear();
        scatter(r, LAMP, number(3), 0);
        scatter(r, DUMPSTER, 11, 0);
        scatter(r, BOTTLES, goal() == 'L' ? 12 : 9, 0);
        if ("ETG".indexOf(goal()) >= 0) scatter(r, EVIDENCE, number(2), 9);
        items.add(new Item(EXIT, N - 2.5, N - 2.5));
        relight();
    }

    private void scatter(Random r, int type, int amount, int minDistance) {
        for (int i = 0, tries = 0; i < amount && tries < 2000; tries++) {
            double x = 1 + r.nextInt(N - 2) + 0.5, y = 1 + r.nextInt(N - 2) + 0.5;
            if (wall(x, y) || Math.hypot(x - 1.5, y - 1.5) < Math.max(3, minDistance)) continue;
            if (items.stream().anyMatch(t -> Math.hypot(t.x - x, t.y - y) < (type == LAMP ? 3.5 : 1.5))) continue;
            items.add(new Item(type, x, y));
            i++;
        }
    }

    /** Свет фонарей с тенями от домов, по 4 точки на клетку. */
    private void relight() {
        for (int j = 0; j < L; j++) {
            for (int i = 0; i < L; i++) {
                double x = (i + 0.5) / 4, y = (j + 0.5) / 4, sum = 0.09;
                for (Item t : items) {
                    if (t.type != LAMP || t.off) continue;
                    double d = Math.hypot(t.x - x, t.y - y);
                    if (d < 5 && clear(t.x, t.y, x, y)) sum += (1 - d / 5) * (1 - d / 5) * 1.3;
                }
                light[j * L + i] = (float) Math.min(1.25, sum);
            }
        }
    }

    private double lightAt(double x, double y) {
        int i = Math.max(0, Math.min(L - 1, (int) (x * 4))), j = Math.max(0, Math.min(L - 1, (int) (y * 4)));
        return light[j * L + i];
    }

    private boolean wall(double x, double y) {
        return x < 0 || y < 0 || x >= N || y >= N || map[(int) y][(int) x];
    }

    private boolean clear(double x, double y, double x2, double y2) {
        double d = Math.hypot(x2 - x, y2 - y);
        for (double s = 0.2; s < d - 0.2; s += 0.2) {
            if (wall(x + (x2 - x) * s / d, y + (y2 - y) * s / d)) return false;
        }
        return true;
    }

    private void start() {
        talking = true;
        health = 100;
        bottles = 2;
        found = flying = hurt = time = lightning = noteTime = 0;
        hidden = false;
        attackFrame = attackCooldown = 0;
        attackTarget = null;
        failure = "";
        guards.clear();
        if (level >= LEVELS.length) return;
        px = py = 1.5;
        angle = 0.6;
        timer = goal() == 'S' ? number(2) * 20 : goal() == 'T' ? number(2) * 50 * 20 : 0;
        build();
        for (int i = 0; i < number(1); i++) {
            Guard g = new Guard();
            do {
                g.x = 1.5 + random.nextInt(N - 2);
                g.y = 1.5 + random.nextInt(N - 2);
            } while (wall(g.x, g.y) || Math.hypot(g.x - px, g.y - py) < 9);
            wander(g);
            guards.add(g);
        }
    }

    private void wander(Guard g) {
        do {
            g.tx = 1.5 + random.nextInt(N - 2);
            g.ty = 1.5 + random.nextInt(N - 2);
        } while (wall(g.tx, g.ty) || Math.hypot(g.tx - g.x, g.ty - g.y) > 10);
    }

    // ---------- игра ----------

    private void say(String text) {
        note = text;
        noteTime = 50;
    }

    /** Шум слышат все в радиусе и идут проверить. Гром глушит. */
    private void noise(double x, double y, double radius) {
        if (lightning > 0) radius *= 0.4;
        for (Guard g : guards) {
            if (g.down || g.state == 2 || Math.hypot(g.x - x, g.y - y) > radius) continue;
            g.state = 1;
            g.wait = 0;
            g.tx = x;
            g.ty = y;
        }
    }

    /** Идёт к цели в обход домов. */
    private void walk(Guard g, double speed) {
        double tx = g.tx, ty = g.ty;
        if (!clear(g.x, g.y, tx, ty)) {
            int[][] way = new int[N][N];
            for (int[] row : way) Arrays.fill(row, 9999);
            ArrayDeque<int[]> queue = new ArrayDeque<>();
            way[(int) ty][(int) tx] = 0;
            queue.add(new int[] {(int) tx, (int) ty});
            while (!queue.isEmpty()) {
                int[] c = queue.poll();
                int[][] near = {{c[0] + 1, c[1]}, {c[0] - 1, c[1]}, {c[0], c[1] + 1}, {c[0], c[1] - 1}};
                for (int[] n : near) {
                    if (wall(n[0], n[1]) || way[n[1]][n[0]] <= way[c[1]][c[0]] + 1) continue;
                    way[n[1]][n[0]] = way[c[1]][c[0]] + 1;
                    queue.add(n);
                }
            }
            int cx = (int) g.x, cy = (int) g.y;
            int[][] near = {{cx + 1, cy}, {cx - 1, cy}, {cx, cy + 1}, {cx, cy - 1}};
            for (int[] n : near) {
                if (!wall(n[0], n[1]) && way[n[1]][n[0]] < way[cy][cx]) {
                    tx = n[0] + 0.5;
                    ty = n[1] + 0.5;
                    break;
                }
            }
        }
        double d = Math.hypot(tx - g.x, ty - g.y);
        if (d < 0.01) return;
        g.angle = Math.atan2(ty - g.y, tx - g.x);
        double step = Math.min(speed, d);
        g.x += (tx - g.x) / d * step;
        g.y += (ty - g.y) / d * step;
    }

    private static double wrap(double a) { return Math.atan2(Math.sin(a), Math.cos(a)); }

    private void think(Guard g) {
        if (g.down) return;
        double d = Math.hypot(px - g.x, py - g.y);
        double seen = lightAt(px, py) + (lightning > 0 ? 0.9 : 0);
        double range = (1.4 + 7 * Math.min(1.2, seen)) * (crouch ? 0.7 : 1);
        boolean sees = !hidden && d < range && clear(g.x, g.y, px, py)
                && (Math.abs(wrap(Math.atan2(py - g.y, px - g.x) - g.angle)) < 0.7 || d < 0.9);
        if (sees) g.alert = Math.min(1, g.alert + 0.03 + 0.12 * Math.max(0, 1 - d / range));
        else g.alert = Math.max(0, g.alert - 0.015);
        if (sees && g.alert >= 1 && g.state != 2) {
            g.state = 2;
            say("Тебя заметили!");
            Sounds.siren();
        }
        if (sees && (g.state == 2 || g.alert > 0.4)) {
            g.tx = px;
            g.ty = py;
            if (g.state == 0) g.state = 1;
        }
        for (Guard other : guards) { // нашёл оглушённого товарища
            if (other.down && !other.found && Math.hypot(other.x - g.x, other.y - g.y) < 1.5 + 4 * lightAt(other.x, other.y)
                    && Math.abs(wrap(Math.atan2(other.y - g.y, other.x - g.x) - g.angle)) < 0.7
                    && clear(g.x, g.y, other.x, other.y)) {
                other.found = true;
                say("Нашли тело! Тревога!");
                Sounds.siren();
                noise(other.x, other.y, 12);
            }
        }
        if (g.state == 2) {
            if (d > 0.7) walk(g, 0.085);
            else if (!hidden && time % 14 == 0) {
                health -= 20;
                hurt = 5;
                Sounds.hurt();
            }
            if (!sees && Math.hypot(g.tx - g.x, g.ty - g.y) < 0.3) {
                g.state = 1;
                g.wait = 0;
            }
        } else if (Math.hypot(g.tx - g.x, g.ty - g.y) > 0.3) walk(g, g.state == 1 ? 0.045 : 0.03);
        else {
            g.angle += g.state == 1 ? 0.12 : 0.04; // осматривается
            if (++g.wait > 60) {
                g.state = g.wait = 0;
                wander(g);
            }
        }
    }

    @Override
    public void tick() {
        if (talking || health <= 0 || level >= LEVELS.length) return;
        time++;
        if (attackCooldown > 0) attackCooldown--;
        if (attackFrame > 0) {
            attackFrame--;
            if (attackFrame == 5 && attackTarget != null && !attackTarget.down
                    && Math.hypot(attackTarget.x - px, attackTarget.y - py) < 1.7
                    && Math.abs(wrap(Math.atan2(py - attackTarget.y, px - attackTarget.x) - attackTarget.angle)) > 1.45) {
                attackTarget.down = true;
                attackTarget.alert = 0;
                say("Тихое устранение. Нож убран.");
                Sounds.thud();
            } else if (attackFrame == 5 && attackTarget == null) {
                say("Промах");
            }
            if (attackFrame == 0) attackTarget = null;
        }
        if (noteTime > 0) noteTime--;
        if (hurt > 0) hurt--;
        if (lightning > 0) lightning--;
        else if (random.nextInt(360) == 0) {
            lightning = 26;
            Sounds.thunder();
        }
        if (time % 12 == 0) Sounds.rain();
        crouch = held(340, 344);
        running = !crouch && held(341, 345);
        if (held(65, 263)) angle -= 0.11;
        if (held(68, 262)) angle += 0.11;
        double go = (held(87, 265) ? 1 : 0) - (held(83, 264) ? 1 : 0);
        double speed = crouch ? 0.045 : running ? 0.14 : 0.08;
        if (go != 0 && !hidden) {
            double nx = px + Math.cos(angle) * go * speed, ny = py + Math.sin(angle) * go * speed;
            if (!wall(nx + Math.signum(nx - px) * 0.2, py)) px = nx;
            if (!wall(px, ny + Math.signum(ny - py) * 0.2)) py = ny;
            bob += speed * 4;
            if (time % (running ? 5 : 8) == 0) {
                boolean wet = puddleAt(px, py), crunch = glass[(int) py][(int) px];
                double radius = crouch ? 0.5 : running ? 7 : 2.5;
                if (crunch) radius = crouch ? 2 : 7;
                else if (wet) radius *= 1.6;
                if (crunch) Sounds.glass();
                else if (wet) Sounds.splash();
                else if (!crouch) Sounds.step();
                noise(px, py, radius);
            }
        }
        if (flying > 0) throwing();
        for (Guard g : guards) think(g);
        if (goal() == 'G' && guards.stream().anyMatch(g -> !g.down && g.state == 2)) fail("Тревога: задание провалено!");
        if (goal() == 'S' && timer > 0 && --timer == 0) say("Ворота открыты! К выходу!");
        if (goal() == 'T' && --timer <= 0) fail("Время вышло!");
        if (health <= 0) return;
        if (time % 600 == 0) for (Item t : items) if (t.type == BOTTLES) t.off = false;
        if (guards.stream().anyMatch(g -> !g.down && g.state == 2) && time % 14 == 0) Sounds.heartbeat();
        for (Item t : items) {
            if (t.off || Math.hypot(t.x - px, t.y - py) > 0.7) continue;
            if (t.type == BOTTLES && bottles < 5) {
                bottles++;
                t.off = true;
                Sounds.pickup();
            } else if (t.type == EVIDENCE) {
                found++;
                t.off = true;
                say("Улика " + found + "/" + number(2));
                Sounds.pickup();
            } else if (t.type == EXIT && complete()) {
                level++;
                save();
                Sounds.win();
                start();
                return;
            } else if (t.type == EXIT && noteTime == 0) say("Сначала выполни задание");
        }
    }

    private void throwing() {
        bx += bdx;
        by += bdy;
        Item lamp = null;
        for (Item t : items) if (t.type == LAMP && !t.off && Math.hypot(t.x - bx, t.y - by) < 0.6) lamp = t;
        if (--flying > 0 && lamp == null && !wall(bx + bdx, by + bdy)) return;
        flying = 0;
        Sounds.glass();
        if (lamp != null) {
            lamp.off = true;
            relight();
            say("Фонарь разбит");
        }
        noise(bx, by, 9);
    }

    private void act(int key) {
        if (talking || health <= 0 || level >= LEVELS.length) return;
        if (key == 70 && bottles > 0 && flying == 0 && !hidden) { // F: бросить бутылку
            bottles--;
            bx = px;
            by = py;
            bdx = Math.cos(angle) * 0.35;
            bdy = Math.sin(angle) * 0.35;
            flying = 18;
            Sounds.blip(500, 250, 0.12);
        } else if (key == 69) { // E: спрятаться в бак
            if (hidden) hidden = false;
            else for (Item t : items) {
                if (t.type == DUMPSTER && Math.hypot(t.x - px, t.y - py) < 1.1) hidden = true;
            }
            if (hidden) {
                for (Guard g : guards) if (g.state == 2 && g.alert > 0.5 && Math.hypot(g.x - px, g.y - py) < 2.5) hidden = false;
                say(hidden ? "Ты в баке. E: вылезти" : "Тебя видят!");
            }
            Sounds.thud();
        } else if (key == 32 && !hidden && attackCooldown == 0) { // пробел: анимированный удар ножом
            attackFrame = 10;
            attackCooldown = 20;
            attackTarget = null;
            for (Guard g : guards) {
                if (g.down || g.state == 2 || Math.hypot(g.x - px, g.y - py) > 1.45) continue;
                if (Math.abs(wrap(Math.atan2(py - g.y, px - g.x) - g.angle)) > 1.45) {
                    attackTarget = g;
                    break;
                }
            }
        }
    }

    // ---------- графика ----------

    private static int[][] textures(int chapter) {
        int[][] out = new int[4][S * S];
        // Пять визуальных районов кампании: жилые кварталы, рынок, промзона,
        // подвалы и железнодорожное депо. Геометрия остаётся совместимой с картой.
        int zone = Math.floorMod(chapter / 4, 5);
        int[][] palettes = {
                {0xFF7A3C30, 0xFFE8B050, 0xFF666C74, 0xFFD83080},
                {0xFF80513A, 0xFFFFC86A, 0xFF77705A, 0xFF42A99B},
                {0xFF59616B, 0xFFB7A16B, 0xFF79503A, 0xFFE08038},
                {0xFF454B58, 0xFF8DA0A8, 0xFF51545D, 0xFF8D70B8},
                {0xFF62584D, 0xFFE0B66A, 0xFF795B43, 0xFFB84C42}
        };
        int[] palette = palettes[zone];
        for (int t = 0; t < 4; t++) {
            for (int v = 0; v < S; v++) {
                for (int u = 0; u < S; u++) {
                    int n = PixelCanvas.noise(u + t * 90, v) % 8, c;
                    if (t == 2) { // ржавые ставни
                        c = v % 6 < 2 ? 0xFF303438 : palette[2];
                        if (PixelCanvas.noise(u / 4, v / 5) > 215) c = palette[0];
                    } else {
                        int brick = u + (v / 8 % 2) * 8;
                        c = v % 8 == 0 || brick % 16 == 0 ? 0xFF484440 : t == 3 ? palette[3] : palette[0];
                        if (PixelCanvas.noise(brick / 16, v / 8) > 190) c = PixelCanvas.shade(c, 0.75);
                    }
                    boolean window = t == 1 && u > 14 && u < 50 && v > 8 && v < 38;
                    if (window) {
                        c = u % 18 < 3 || v % 15 < 3 ? 0xFF181410 : palette[1];
                        if (Math.hypot(u - 38, v - 26) < 6 || u > 33 && u < 43 && v > 28) c = 0xFF402810;
                    }
                    if (t == 3 && v > 24 && v < 44) { // граффити
                        double wave = Math.sin(u / 4.0) * 6 + 34;
                        if (Math.abs(v - wave) < 2) c = palette[3];
                        if (Math.abs(v - wave - 5) < 1 && u % 13 > 3) c = 0xFF30D0C0;
                    }
                    if (!window && v > 54) c = PixelCanvas.shade(c, 0.6); // сырой низ стены
                    if (PixelCanvas.noise(u / 2 + 7, t) > 225 && v > n * 3) c = PixelCanvas.shade(c, 0.8); // потёки
                    out[t][v * S + u] = PixelCanvas.shade(c, 0.9 + n * 0.025);
                }
            }
        }
        return out;
    }

    private static boolean puddleAt(double x, double y) {
        int i = (int) (x * 3), j = (int) (y * 3);
        double fx = x * 3 - i, fy = y * 3 - j;
        double a = PixelCanvas.noise(i / 2, j / 2), b = PixelCanvas.noise(i / 2 + 1, j / 2);
        double c = PixelCanvas.noise(i / 2, j / 2 + 1), d = PixelCanvas.noise(i / 2 + 1, j / 2 + 1);
        double u = ((i & 1) + fx) / 2, v = ((j & 1) + fy) / 2;
        return (a * (1 - u) + b * u) * (1 - v) + (c * (1 - u) + d * u) * v > 165;
    }

    /** Круги от капель: в каждом квадратике воды своя капля со своим временем. */
    private boolean ripple(double x, double y) {
        int i = (int) (x * 4), j = (int) (y * 4);
        int phase = (time + PixelCanvas.noise(i, j)) % 14;
        if (phase > 8) return false;
        double cx = (i + 0.3 + PixelCanvas.noise(j, i) % 5 * 0.1) / 4, cy = (j + 0.3 + PixelCanvas.noise(i + 3, j) % 5 * 0.1) / 4;
        double d = Math.hypot(x - cx, y - cy);
        return Math.abs(d - phase * 0.014) < 0.008;
    }

    private static int add(int color, int r, int g, int b) {
        return 0xFF000000 | Math.min(255, (color >> 16 & 255) + r) << 16
                | Math.min(255, (color >> 8 & 255) + g) << 8 | Math.min(255, (color & 255) + b);
    }

    private void paintWorld() {
        double dirX = Math.cos(angle), dirY = Math.sin(angle), planeX = -dirY * 0.66, planeY = dirX * 0.66;
        double flash = lightning > 20 || lightning > 10 && lightning < 15 ? 0.7 : 0;
        int horizon = SH / 2 + (crouch ? -14 : 0) + (int) (Math.sin(bob) * 3);
        double eye = crouch || hidden ? 0.32 : 0.5;
        for (int x = 0; x < SW; x++) {
            double cam = 2.0 * x / SW - 1, rx = dirX + planeX * cam, ry = dirY + planeY * cam;
            int mx = (int) px, my = (int) py, sx = rx < 0 ? -1 : 1, sy = ry < 0 ? -1 : 1;
            double ddx = Math.abs(1 / rx), ddy = Math.abs(1 / ry);
            double nextX = (rx < 0 ? px - mx : mx + 1 - px) * ddx, nextY = (ry < 0 ? py - my : my + 1 - py) * ddy;
            boolean side;
            do {
                side = nextX >= nextY;
                if (side) {
                    nextY += ddy;
                    my += sy;
                } else {
                    nextX += ddx;
                    mx += sx;
                }
            } while (!wall(mx, my));
            double d = Math.max(0.05, side ? nextY - ddy : nextX - ddx);
            depth[x] = d;
            double hx = px + d * rx, hy = py + d * ry, at = side ? hx : hy;
            int u = (int) ((at - Math.floor(at)) * S) & (S - 1);
            int kind = Math.floorMod(mx * 7 + my * 11, 9);
            int texture = kind < 2 ? 1 : kind == 2 ? 2 : kind == 3 ? 3 : 0;
            double wallHeight = 1.7, unit = SH / d;
            int bottom = (int) (horizon + unit * eye), topY = (int) (horizon - unit * (wallHeight - eye));
            double lit = lightAt(hx - rx * 0.15, hy - ry * 0.15) * (side ? 0.8 : 1) + flash;
            double fog = Math.max(0.15, 1 - d * 0.055);
            for (int y = 0; y < Math.min(SH, bottom); y++) {
                int color;
                if (y < topY) { // небо с тучами
                    int cloud = PixelCanvas.noise((int) (x / 24 + angle * 12), y / 9) % 10;
                    color = add(0xFF070912, cloud + (int) (flash * 120), cloud + (int) (flash * 125), cloud * 2 + (int) (flash * 150));
                } else {
                    double height = (bottom - y) / unit; // высота точки над землёй
                    int v = (int) ((1 - height / wallHeight * 1.7 % 1) * S) & (S - 1);
                    color = textures[texture][v * S + u];
                    boolean glow = texture == 1 && (color >> 16 & 255) > 180 && (color & 255) < 120;
                    color = PixelCanvas.shade(color, glow ? fog + 0.15 : lit * fog * (1.1 - height * 0.25));
                }
                canvas.data[y * SW + x] = color;
                puddle[y * SW + x] = false;
            }
        }
        for (int y = Math.max(0, horizon + 1); y < SH; y++) {
            double row = eye * SH / (y - horizon), stepX = row * 2 * planeX / SW, stepY = row * 2 * planeY / SW;
            double fx = px + row * (dirX - planeX), fy = py + row * (dirY - planeY), fog = Math.max(0.15, 1 - row * 0.055);
            for (int x = 0; x < SW; x++, fx += stepX, fy += stepY) {
                if (row >= depth[x]) continue;
                int i = y * SW + x;
                double lit = (lightAt(fx, fy) + flash) * fog;
                int tx = (int) (fx * 32), ty = (int) (fy * 32), n = PixelCanvas.noise(tx, ty) % 10;
                int base = (tx & 31) == 0 || (ty & 31) == 0 ? 0xFF222428 : 0xFF484A52;
                if (n == 9) base = 0xFF686A74;
                if (PixelCanvas.noise(tx / 3 + ty / 7, ty / 2) > 244) base = 0xFF18191C; // трещины
                int color = PixelCanvas.shade(base, lit * (0.9 + n * 0.02));
                int cx = (int) fx, cy = (int) fy;
                if (cx >= 0 && cy >= 0 && cx < N && cy < N && glass[cy][cx] && PixelCanvas.noise(tx, ty) > 228) {
                    color = add(PixelCanvas.shade(0xFFA0E0E8, lit), 20, 30, 30);
                }
                boolean wet = puddleAt(fx, fy);
                puddle[i] = wet;
                if (wet) { // в луже отражается то, что над горизонтом
                    int wave = (int) (Math.sin(fy * 26 + time * 0.5) * 1.5);
                    int ry = Math.max(0, Math.min(SH - 1, 2 * horizon - y + (int) (SH * (0.5 - eye) * 0.2)));
                    int reflected = canvas.data[ry * SW + Math.max(0, Math.min(SW - 1, x + wave))];
                    color = add(PixelCanvas.shade(reflected, 0.6), (int) (lit * 14) + 4, (int) (lit * 18) + 8, (int) (lit * 22) + 16);
                    if (ripple(fx, fy)) color = add(color, 70, 85, 100);
                } else if (PixelCanvas.noise(tx + time * 7, ty) > 253) color = add(color, 40, 45, 60); // брызги
                canvas.data[i] = color;
            }
        }
        paintSprites(dirX, dirY, horizon, eye, flash);
        for (int i = 0; i < 110; i++) { // струи дождя
            int x = Math.floorMod(PixelCanvas.noise(i, 1) * 7 + i * 37 - time * 2, SW);
            int y = Math.floorMod(PixelCanvas.noise(i, 2) * 5 + time * (11 + i % 5), SH);
            for (int k = 0; k < 7 + i % 4; k++) {
                int a = x - k / 3, b = y + k;
                if (a >= 0 && a < SW && b < SH) canvas.data[b * SW + a] = add(canvas.data[b * SW + a], 30, 36, 52);
            }
        }
    }

    private record Sprite(double x, double y, String[] art, double height, double lift, boolean mirror, Guard guard, int step) {}

    private void paintSprites(double dirX, double dirY, int horizon, double eye, double flash) {
        List<Sprite> list = new ArrayList<>();
        for (Item t : items) {
            if (t.off && t.type != LAMP) continue;
            String[] art = t.type == LAMP ? POLE : t.type == DUMPSTER ? BIN : t.type == BOTTLES ? BOTTLE
                    : t.type == EVIDENCE ? TAPE : DOOR;
            double height = t.type == LAMP ? 1.3 : t.type == DUMPSTER ? 0.55 : t.type == EXIT ? 1.1 : 0.22;
            list.add(new Sprite(t.x, t.y, art, height, 0, false, null, t.off ? 1 : 0));
        }
        for (Guard g : guards) {
            boolean facing = Math.cos(g.angle - Math.atan2(py - g.y, px - g.x)) > 0;
            list.add(new Sprite(g.x, g.y, g.down ? BODY : facing ? FRONT : BACK, g.down ? 0.25 : 0.95, 0,
                    !g.down, g, time / 5 % 2));
        }
        if (flying > 0) list.add(new Sprite(bx, by, BOTTLE, 0.18, 0.35, false, null, 0));
        list.sort(Comparator.comparingDouble(s -> -Math.hypot(s.x - px, s.y - py)));
        for (Sprite s : list) {
            double rx = s.x - px, ry = s.y - py, d = rx * dirX + ry * dirY, lateral = (ry * dirX - rx * dirY) / 0.66;
            if (d < 0.2) continue;
            int height = (int) (SH * s.height / d);
            if (height < 2) continue;
            int columns = s.mirror ? s.art[0].length() * 2 : s.art[0].length();
            int width = Math.max(1, height * columns / s.art.length);
            int cx = (int) (SW / 2.0 * (1 + lateral / d)), ground = (int) (horizon + SH * (eye - s.lift) / d);
            double lit = Math.min(1.3, lightAt(s.x, s.y) + 0.12 + flash) * Math.max(0.2, 1 - d * 0.055);
            for (int x = Math.max(0, cx - width / 2); x < Math.min(SW, cx - width / 2 + width); x++) {
                if (depth[x] < d) continue;
                int u = (x - (cx - width / 2)) * columns / width;
                boolean right = s.mirror && u >= s.art[0].length();
                if (right) u = columns - 1 - u;
                for (int k = 0; k < height; k++) {
                    int v = k * s.art.length / height;
                    if (s.guard != null && !s.guard.down && right && s.step == 1 && v >= 15) v = Math.min(21, v + 1);
                    String line = s.art[v];
                    int color = u < line.length() ? Pix.color(line.charAt(u)) : 0;
                    if (color == 0) continue;
                    boolean bright = s.art == TAPE || s.art == DOOR || s.art == POLE && v < 3 && s.step == 0;
                    int shaded = PixelCanvas.shade(color, bright ? 1 : lit);
                    int y = ground - height + k, mirrorY = ground + (height - k) / 1;
                    if (y >= 0 && y < SH) canvas.data[y * SW + x] = shaded;
                    if (mirrorY >= 0 && mirrorY < SH && puddle[mirrorY * SW + x]) { // отражение в луже
                        canvas.data[mirrorY * SW + x] = PixelCanvas.shade(shaded, 0.5);
                    }
                }
            }
            if (s.art == POLE && s.step == 0 && depth[Math.max(0, Math.min(SW - 1, cx))] >= d) { // ореол фонаря
                int r = Math.min(60, (int) (SH * 0.3 / d)), cy = ground - height + height / 10;
                for (int y = -r; y <= r; y++) {
                    for (int x = -r; x <= r; x++) {
                        double glow = 1 - Math.sqrt(x * x + y * y) / (r + 1.0);
                        int a = cx + x, b = cy + y;
                        if (glow > 0 && a >= 0 && b >= 0 && a < SW && b < SH) {
                            canvas.data[b * SW + a] = add(canvas.data[b * SW + a], (int) (glow * 90), (int) (glow * 70), (int) (glow * 25));
                        }
                    }
                }
            }
            Guard g = s.guard;
            if (g != null && !g.down && (g.alert > 0.05 || g.state > 0)) { // значок тревоги над головой
                int color = g.state == 2 ? 0xFFFF3030 : 0xFFFFD030, y = Math.max(2, ground - height - 14);
                canvas.rect(cx - 10, y + 9, 20, 2, 0xFF101010);
                canvas.rect(cx - 10, y + 9, (int) (20 * g.alert), 2, color);
                canvas.rect(cx - 1, y, 3, 5, color);
                canvas.rect(cx - 1, y + 6, 3, 2, color);
            }
        }
    }

    private void paintHud() {
        for (int y = 0; y < SH; y++) { // виньетка: темнота по краям
            for (int x = 0; x < SW; x++) {
                double dx = (x - SW / 2.0) / (SW / 2.0), dy = (y - SH / 2.0) / (SH / 2.0), k = dx * dx + dy * dy;
                if (k > 0.55) canvas.data[y * SW + x] = PixelCanvas.shade(canvas.data[y * SW + x], Math.max(0.3, 1.45 - k * 0.8));
            }
        }
        if (hidden) { // щель в крышке бака
            canvas.rect(0, 0, SW, 80, 0xFF050805);
            canvas.rect(0, 126, SW, SH - 126, 0xFF050805);
        }
        if (hurt > 0) {
            canvas.rect(0, 0, SW, 5, 0xFF900808);
            canvas.rect(0, SH - 5, SW, 5, 0xFF900808);
        }
        int visible = (int) (Math.min(1, lightAt(px, py)) * 70);
        canvas.rect(6, SH - 22, 74, 7, 0xFF101014);
        canvas.rect(8, SH - 21, visible, 5, visible > 40 ? 0xFFFFE070 : 0xFF5070A0);
        canvas.rect(6, SH - 12, 74, 7, 0xFF101014);
        canvas.rect(8, SH - 11, Math.max(0, health) * 70 / 100, 5, 0xFFD03838);
        for (int y = 0; y < N; y++) { // карта
            for (int x = 0; x < N; x++) canvas.rect(SW - 94 + x * 3, 4 + y * 3, 3, 3, map[y][x] ? 0xFF50545C : 0xFF14161A);
        }
        for (Item t : items) {
            int c = t.type == EVIDENCE ? 0xFFFFE040 : t.type == EXIT ? 0xFF40FF80 : t.type == DUMPSTER ? 0xFF308040 : 0;
            if (c != 0 && !t.off) canvas.rect(SW - 94 + (int) (t.x * 3), 4 + (int) (t.y * 3), 3, 3, c);
        }
        for (Guard g : guards) {
            if (!g.down) canvas.rect(SW - 94 + (int) (g.x * 3) - 1, 3 + (int) (g.y * 3), 3, 3, g.state == 2 ? 0xFFFF2020 : 0xFFC06060);
        }
        canvas.rect(SW - 95 + (int) (px * 3), 3 + (int) (py * 3), 3, 3, 0xFFFFFFFF);
        // Нож в правой руке: несколько фаз замаха создают ощущение оружия от первого лица.
        int swing = attackFrame > 0 ? 10 - attackFrame : 0;
        int kx = SW - 88 + (swing < 5 ? swing * 3 : (10 - swing) * 3);
        int ky = SH - 48 + (attackFrame > 0 ? (int) (Math.sin(swing * Math.PI / 10) * 24) : 0);
        canvas.rect(kx + 17, ky + 12, 19, 13, 0xFF8B5637);
        canvas.rect(kx + 21, ky + 7, 5, 10, 0xFFD5D9DE);
        canvas.rect(kx + 25, ky + 2, 5, 9, 0xFFE9EDF2);
        canvas.rect(kx + 30, ky - 4, 4, 9, 0xFFBFC8D2);
        canvas.rect(kx + 15, ky + 10, 24, 3, 0xFF292D34);
    }

    @Override
    protected void content(GuiGraphics g, int mx, int my) {
        int ox = left + 6, oy = top + 22;
        boolean won = level >= LEVELS.length;
        if (won) Arrays.fill(canvas.data, 0xFF080A10);
        else {
            paintWorld();
            paintHud();
        }
        canvas.draw(g, ox, oy, VW, VH);
        if (!won) {
            g.drawString(font, "Свет", ox + 63, oy + VH - 17, 0xFFFFFFFF);
            g.drawString(font, "Бутылки " + bottles, ox + VW - 66, oy + VH - 11, 0xFF80E090);
            g.drawString(font, task(), ox + 4, oy + 3, 0xFFFFE040);
            if (noteTime > 0) g.drawString(font, note, ox + 4, oy + 14, 0xFFFF9080);
        }
        if (talking) {
            var lines = font.split(Component.literal(won ? END : LEVELS[level][4]), VW - 20);
            int y = oy + 40, h = lines.size() * 10 + 30;
            g.fill(ox + 4, y, ox + VW - 4, y + h, 0xF0080A10);
            g.drawString(font, won ? "Свобода" : (level + 1) + "/" + LEVELS.length + " «" + LEVELS[level][0] + "»", ox + 10, y + 5, 0xFF90B0FF);
            for (int i = 0; i < lines.size(); i++) g.drawString(font, lines.get(i), ox + 10, y + 18 + i * 10, 0xFFFFFF);
            if (!won) g.drawString(font, "Enter ▶", ox + VW - 52, y + h - 11, 0xFF80FF80);
        }
        String status = health <= 0 ? (failure.isEmpty() ? "Тебя поймали!" : failure) + " Enter — заново" : "Нож: пробел сзади · F бутылка · E бак · Shift красться";
        footer(g, mx, my, status, won ? "Я прошёл «Тёмный квартал» и спас сестру!" : null);
    }

    @Override
    public boolean keyPressed(int key, int scan, int mods) {
        if (key == 257 || key == 335) {
            if (health <= 0) start();
            else talking = false;
        } else if (key == 69 || key == 70 || key == 32) act(key);
        else return super.keyPressed(key, scan, mods);
        return true;
    }

    @Override
    public void removed() {
        canvas.close();
        super.removed();
    }
}
