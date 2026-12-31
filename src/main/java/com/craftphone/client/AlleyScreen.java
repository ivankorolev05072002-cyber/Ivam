package com.craftphone.client;

import java.io.IOException;
import java.io.Reader;
import java.io.Writer;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.*;
import com.craftphone.Arena;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.network.chat.Component;
import net.minecraftforge.fml.loading.FMLPaths;

/** «Тёмный квартал»: нуарный стелс от первого лица: улицы, склады, конторы, квартиры и подвалы. */
public class AlleyScreen extends ArcadeScreen {
    private static final int VW = 288, VH = 164, SW = 384, SH = 218, N = 30, L = N * 4, S = AlleyArt.S;

    // задания: название, охранников, сколько, фонарей, рассказ, цель:
    // E улики, L разбить фонари, O оглушить, S продержаться секунд, T улики на время, G улики без тревоги
    private static final String[][] LEVELS = {
            {"Дождь", "3", "1", "14", "Аня пропала в квартале «Воронов». Кассета спрятана в одном из домов. Зайди внутрь (E открыть дверь) и держись тени.", "E"},
            {"Первый склад", "4", "2", "14", "На кассете склад главаря по кличке Грач. Иди внутрь за записями. Крадись (Shift) за спину и бей ножом (2, пробел).", "E"},
            {"Темнота", "4", "4", "13", "Связной Михалыч проведёт тебя дальше, но только в темноте. Разбей бутылками (F) четыре фонаря и уходи.", "L"},
            {"Тихая работа", "6", "2", "13", "Михалыч ждёт в старой общаге, а там патруль. Убери двоих сзади. Тела таскай (G) и прячь в шкафы (E).", "O"},
            {"Рынок", "5", "3", "14", "Михалыч говорит: Аня журналистка и копала под Грача. Её записи спрятаны на рынке. Забери все три.", "E"},
            {"Облава", "7", "75", "12", "Тебя сдали. Квартал прочёсывают. Продержись, пока Михалыч не откроет ворота. Мусорные баки (E) тебе в помощь.", "S"},
            {"Ни звука", "6", "3", "13", "В конторе лежат списки купленных полицейских. Ни одной тревоги: заметят, и бумаги сожгут.", "G"},
            {"Склады", "7", "4", "11", "По спискам Аню держали на складах. Патрулей больше. Гаси свет рубильниками (E) и работай в темноте.", "E"},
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
    // место каждого задания: 0 улица, 1 склад, 2 контора, 3 квартиры, 4 подвал
    private static final int[] PLACE = {0, 1, 0, 3, 0, 0, 2, 1, 0, 0, 1, 1, 3, 4, 2, 0, 4, 3, 2, 3};
    private static final String[] PLACES = {"Улицы", "Склад", "Контора", "Квартиры", "Подвал"};
    private static final String[] WEAPONS = {"Кулаки", "Нож", "Труба", "Метательные"};
    private static final Path SAVE = FMLPaths.CONFIGDIR.get().resolve("craftphone-alley.properties");

    private static final String[] BIN = {
            "kkkkkkkkkkkkkk", "kAaaaaaaaaaaAk", "kkkkkkkkkkkkkk", ".kGGGGGGGGGGk.", ".kGgGGgGGgGGk.",
            ".kGgGGgGGgGGk.", ".kGgGGgGGgGGk.", ".kGgGGgGGgGGk.", ".kGGGGGGGGGGk.", ".kkkkkkkkkkkk.", "..kk......kk.."};
    private static final String[] BOTTLE = {"..kk..", "..kk..", "..gg..", ".gwgg.", ".gwgg.", ".gggg.", ".kkkk."};
    private static final String[] TAPE = {"kkkkkkkkkk", "kyyyyyyyyk", "kywkyywkyk", "kyyyyyyyyk", "kkkkkkkkkk"};
    private static final String[] POLE = {
            "..kkkk..", ".kyyyyk.", ".kwwwwk.", "..kkkk..", "...kk...", "...kk...", "...kk...", "...kk...",
            "...kk...", "...kk...", "...kk...", "...kk...", "...kk...", "...kk...", "...kk...", "..kkkk.."};

    private static final int LAMP = 0, DUMPSTER = 1, BOTTLES = 2, EVIDENCE = 3, EXIT = 4, SWITCH = 5, MEDKIT = 6, PIPE = 7, KNIFE = 8;

    private static final class Item {
        final double x, y;
        final int type;
        boolean off, dark;
        Item(int type, double x, double y) {
            this.type = type;
            this.x = x;
            this.y = y;
        }
    }

    private static final class Guard {
        double x, y, angle, tx, ty, alert;
        int state, wait; // 0 патруль, 1 проверяет, 2 погоня
        boolean down, found, dead, gone;
        int hp = 100, stun, look;
        int net; // номер игрока в PvP
    }

    private final PixelCanvas canvas = new PixelCanvas(SW, SH);
    private final Random random = new Random();
    private final int[][] map = new int[N][N]; // 0 пусто, иначе номер текстуры + 1
    private final boolean[][] glass = new boolean[N][N], indoor = new boolean[N][N], door = new boolean[N][N], open = new boolean[N][N];
    private final float[][] light = new float[3][L * L];
    private final double[] depth = new double[SW], lit = new double[3];
    private final boolean[] puddle = new boolean[SW * SH];
    private final int[][] textures = AlleyArt.textures();
    private final AlleyArt.Art[][][] men = new AlleyArt.Art[3][2][2];
    private final AlleyArt.Art[] bodies = new AlleyArt.Art[3];
    private final AlleyArt.Art bin = AlleyArt.art(BIN), bottle = AlleyArt.art(BOTTLE), tape = AlleyArt.art(TAPE), pole = AlleyArt.art(POLE),
            hanging = AlleyArt.art("...kk...", "...kk...", "...kk...", "...kk...", "..kkkk..", ".kAAAAk.", "kAAAAAAk", ".yywwyy."),
            closet = AlleyArt.art("kkkkkkkkkkkk", "knnnnkknnnnk", "knnnnkknnnnk", "knnnnkknnnnk", "knnnnkknnnnk", "knnnykkynnnk",
                    "knnnnkknnnnk", "knnnnkknnnnk", "knnnnkknnnnk", "knnnnkknnnnk", "knnnnkknnnnk", "kkkkkkkkkkkk", ".kk......kk."),
            exit = AlleyArt.art("kkkkkkkkkkkk", "kggwwggwwggk", "kggggggggggk", "kkkkkkkkkkkk", "kGGGGggGGGGk", "kGGGGggGGGGk",
                    "kGGGGggGGGGk", "kGGGyggyGGGk", "kGGGGggGGGGk", "kGGGGggGGGGk", "kGGGGggGGGGk", "kGGGGggGGGGk", "kkkkkkkkkkkk"),
            panel = AlleyArt.art("kkkkkkkk", "kaaaaaak", "kakkkkak", "kakrrkak", "kakrrkak", "kakkkkak", "kaaaaaak", "kkkkkkkk"),
            medkit = AlleyArt.art("..kkkk..", "kkkkkkkk", "kwwrrwwk", "kwrrrrwk", "kwwrrwwk", "kkkkkkkk"),
            pipe = AlleyArt.art(".......aa", "......aAk", ".....aAk.", "....aAk..", "...aAk...", "..aAk....", "aaAk....."),
            knife = AlleyArt.art("......ww", ".....wak", "....wak.", "...wak..", "..kkk...", ".nnk....", "nn......");
    private final List<Item> items = new ArrayList<>();
    private final List<Guard> guards = new ArrayList<>();
    private double px = 1.5, py = 1.5, angle, bob, bx, by, bdx, bdy, kx, ky, kdx, kdy;
    private int level, health, bottles, found, time, flying, hurt, lightning, timer;
    private int weapon, knives, swing, fade, leaving, knifeFlying, finisher;
    private boolean hasPipe;
    private Guard carried, victim;
    private String failure = "";
    private boolean talking, crouch, running, hidden;
    private String note = "";
    private final MouseLook mouse = new MouseLook();
    private boolean pvp;
    private int round, storyLevel, beat;
    private Set<Integer> toggles = new HashSet<>();
    private int noteTime;

    public AlleyScreen() {
        super("Тёмный квартал", 300, 230);
        for (int v = 0; v < 3; v++) {
            bodies[v] = AlleyArt.body(v);
            for (int s = 0; s < 4; s++) men[v][s / 2][s % 2] = AlleyArt.guard(v, s / 2 == 0, s % 2);
        }
        load();
        start();
    }

    @Override
    protected void restart() {
        if (pvp) return;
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
            case 'O' -> "Убери" + count;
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

    private int place() { return PLACE[level]; }

    private void block(int x, int y, int w, int h, int texture) {
        for (int j = y; j < y + h; j++) {
            for (int i = x; i < x + w; i++) map[j][i] = texture + 1;
        }
    }

    private void doorway(int x, int y, boolean closed) {
        map[y][x] = 0;
        door[y][x] = closed;
    }

    private void build() {
        Random r = new Random(500 + level);
        int place = place();
        for (int y = 0; y < N; y++) {
            for (int x = 0; x < N; x++) {
                boolean border = x == 0 || y == 0 || x == N - 1 || y == N - 1;
                int wall = new int[] {AlleyArt.BRICK, AlleyArt.METAL, AlleyArt.PANEL, AlleyArt.PAPER, AlleyArt.STONE}[place];
                map[y][x] = border ? wall + 1 : 0;
                glass[y][x] = door[y][x] = open[y][x] = false;
                indoor[y][x] = place != 0;
            }
        }
        if (place == 0) street(r);
        else if (place == 1) warehouse(r);
        else rooms(r, place);
        for (int i = 0; i < 16 + level * 2; i++) {
            int x = 2 + r.nextInt(N - 4), y = 2 + r.nextInt(N - 4);
            if (map[y][x] == 0 && !door[y][x]) glass[y][x] = true;
        }
        items.clear();
        scatter(r, LAMP, number(3), 0, false);
        scatter(r, DUMPSTER, 11, 0, false);
        scatter(r, BOTTLES, goal() == 'L' ? 12 : 8, 0, false);
        if ("ETG".indexOf(goal()) >= 0) scatter(r, EVIDENCE, number(2), 9, true);
        if (place != 0) scatter(r, SWITCH, 7, 3, false);
        scatter(r, MEDKIT, 3, 8, true);
        scatter(r, PIPE, 2, 2, false);
        scatter(r, KNIFE, 4, 3, false);
        items.add(new Item(EXIT, N - 2.5, N - 2.5));
        relight();
    }

    /** Улица: четыре дома, в которые можно войти, и мелкие постройки между ними. */
    private void street(Random r) {
        for (int k = 0; k < 4; k++) {
            int x = 4 + (k % 2) * 14, y = 4 + (k / 2) * 14;
            for (int j = 0; j < 7; j++) {
                for (int i = 0; i < 7; i++) {
                    boolean edge = i == 0 || j == 0 || i == 6 || j == 6;
                    if (edge) map[y + j][x + i] = ((i + j) % 2 == 0 ? AlleyArt.BRICK : AlleyArt.WINDOW) + 1;
                    indoor[y + j][x + i] = !edge;
                }
            }
            doorway(x + 3, k < 2 ? y + 6 : y, true);
            doorway(k % 2 == 0 ? x + 6 : x, y + 3, true);
            block(x + 2, y + 2, 1, 1, AlleyArt.CRATE);
            block(x + 4, y + 4, 1, 1, k % 2 == 0 ? AlleyArt.BOOKS : AlleyArt.SHELF);
        }
        int[][] spots = {{13, 4}, {13, 9}, {4, 13}, {9, 14}, {19, 13}, {24, 14}, {13, 19}, {14, 24}, {14, 14}};
        for (int[] s : spots) block(s[0], s[1], 2, 1 + r.nextInt(2), r.nextBoolean() ? AlleyArt.SHUTTER : AlleyArt.GRAFFITI);
    }

    /** Склад: большой зал со стеллажами и штабелями ящиков. */
    private void warehouse(Random r) {
        for (int y = 4; y < N - 4; y += 5) {
            int shift = r.nextInt(8);
            for (int x = 3; x < N - 3; x++) {
                if ((x + shift) % 8 >= 2) block(x, y, 1, 1, (x + shift) % 8 < 5 ? AlleyArt.SHELF : AlleyArt.CRATE);
            }
        }
        for (int i = 0; i < 14; i++) block(3 + r.nextInt(N - 7), 6 + 5 * r.nextInt(4) + r.nextInt(2), 1, 1, AlleyArt.CRATE);
    }

    /** Комнаты с проёмами и дверями; мебель стоит в середине, поэтому пройти можно всегда. */
    private void rooms(Random r, int place) {
        int wall = place == 2 ? AlleyArt.PANEL : place == 3 ? AlleyArt.PAPER : AlleyArt.STONE;
        for (int line = 7; line <= 21; line += 7) {
            block(line, 1, 1, N - 2, wall);
            block(1, line, N - 2, 1, wall);
        }
        for (int line = 7; line <= 21; line += 7) {
            for (int room = 0; room < 4; room++) {
                double doors = place == 4 ? 0.25 : 0.65;
                doorway(line, room * 7 + 2 + r.nextInt(3), r.nextDouble() < doors);
                doorway(room * 7 + 2 + r.nextInt(3), line, r.nextDouble() < doors);
            }
        }
        int[] furniture = place == 2 ? new int[] {AlleyArt.CABINET, AlleyArt.SHELF}
                : place == 3 ? new int[] {AlleyArt.BOOKS, AlleyArt.CRATE} : new int[] {AlleyArt.STONE, AlleyArt.CRATE};
        for (int ry = 0; ry < 4; ry++) {
            for (int rx = 0; rx < 4; rx++) {
                for (int i = 0; i < 2; i++) block(rx * 7 + 3 + r.nextInt(2), ry * 7 + 3 + r.nextInt(2), 1, 1, furniture[r.nextInt(2)]);
            }
        }
    }

    private void scatter(Random r, int type, int amount, int minDistance, boolean inside) {
        for (int i = 0, tries = 0; i < amount && tries < 3000; tries++) {
            double x = 1 + r.nextInt(N - 2) + 0.5, y = 1 + r.nextInt(N - 2) + 0.5;
            if (map[(int) y][(int) x] != 0 || door[(int) y][(int) x] || Math.hypot(x - 1.5, y - 1.5) < Math.max(3, minDistance)) continue;
            if (inside && !indoor[(int) y][(int) x] && tries < 1500) continue;
            if (items.stream().anyMatch(t -> Math.hypot(t.x - x, t.y - y) < (type == LAMP && t.type == LAMP ? 3.5 : 1))) continue;
            items.add(new Item(type, x, y));
            i++;
        }
    }

    /** Цветной свет ламп с тенями от стен и затемнением в углах, по 4 точки на клетку. */
    private void relight() {
        double[][] lamp = {{1.35, 1.05, 0.65}, {1.15, 1.15, 0.95}, {0.95, 1.1, 1.35}, {1.4, 0.95, 0.55}, {0.8, 1.2, 0.8}};
        double[][] dark = {{0.08, 0.09, 0.15}, {0.06, 0.07, 0.09}, {0.05, 0.07, 0.11}, {0.09, 0.06, 0.07}, {0.04, 0.07, 0.06}};
        int place = place();
        for (int j = 0; j < L; j++) {
            for (int i = 0; i < L; i++) {
                double x = (i + 0.5) / 4, y = (j + 0.5) / 4, sum = 0;
                for (Item t : items) {
                    if (t.type != LAMP || t.off || t.dark) continue;
                    double d = Math.hypot(t.x - x, t.y - y);
                    if (d < 5 && clear(t.x, t.y, x, y)) sum += (1 - d / 5) * (1 - d / 5);
                }
                double corner = wall(x + 0.3, y) || wall(x - 0.3, y) || wall(x, y + 0.3) || wall(x, y - 0.3) ? 0.7 : 1;
                for (int c = 0; c < 3; c++) {
                    light[c][j * L + i] = (float) (Math.min(1.35, dark[place][c] + sum * lamp[place][c]) * corner);
                }
            }
        }
    }

    /** Мягкий цвет света в точке, результат в lit. */
    private void sample(double x, double y) {
        double gx = Math.max(0, Math.min(L - 1.001, x * 4 - 0.5)), gy = Math.max(0, Math.min(L - 1.001, y * 4 - 0.5));
        int i = (int) gx, j = (int) gy, p = j * L + i;
        double fx = gx - i, fy = gy - j;
        for (int c = 0; c < 3; c++) {
            float[] m = light[c];
            lit[c] = (m[p] * (1 - fx) + m[p + 1] * fx) * (1 - fy) + (m[p + L] * (1 - fx) + m[p + L + 1] * fx) * fy;
        }
    }

    private double lightAt(double x, double y) {
        sample(x, y);
        return (lit[0] + lit[1] + lit[2]) / 3;
    }

    /** Стена без учёта дверей: для поиска пути. */
    private boolean stone(int x, int y) {
        return x < 0 || y < 0 || x >= N || y >= N || map[y][x] != 0;
    }

    /** Стена или закрытая дверь: не пройти и не увидеть. */
    private boolean wall(double x, double y) {
        return x < 0 || y < 0 || stone((int) x, (int) y) || door[(int) y][(int) x] && !open[(int) y][(int) x];
    }

    private boolean clear(double x, double y, double x2, double y2) {
        double d = Math.hypot(x2 - x, y2 - y);
        for (double s = 0.15; s < d - 0.2; s += 0.15) {
            if (wall(x + (x2 - x) * s / d, y + (y2 - y) * s / d)) return false;
        }
        return true;
    }

    private void start() {
        talking = true;
        health = 100;
        bottles = 2;
        knives = 2;
        weapon = 1;
        hasPipe = false;
        carried = victim = null;
        found = flying = hurt = time = lightning = noteTime = swing = leaving = knifeFlying = finisher = 0;
        fade = 20;
        hidden = false;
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
            g.look = random.nextInt(3);
            wander(g);
            guards.add(g);
        }
    }

    private void wander(Guard g) {
        do {
            g.tx = 1.5 + random.nextInt(N - 2);
            g.ty = 1.5 + random.nextInt(N - 2);
        } while (stone((int) g.tx, (int) g.ty) || Math.hypot(g.tx - g.x, g.ty - g.y) > 10);
    }

    // ---------- игра ----------

    private void say(String text) {
        note = text;
        noteTime = 50;
    }

    /** Шум слышат все в радиусе и идут проверить. Гром глушит. */
    private void noise(double x, double y, double radius) {
        if (lightning > 0) radius *= 0.4;
        if (pvp) return;
        for (Guard g : guards) {
            double reach = clear(x, y, g.x, g.y) ? radius : radius * 0.6; // стены глушат
            if (g.down || g.state == 2 || Math.hypot(g.x - x, g.y - y) > reach) continue;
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
                    if (stone(n[0], n[1]) || way[n[1]][n[0]] <= way[c[1]][c[0]] + 1) continue;
                    way[n[1]][n[0]] = way[c[1]][c[0]] + 1;
                    queue.add(n);
                }
            }
            int cx = (int) g.x, cy = (int) g.y;
            int[][] near = {{cx + 1, cy}, {cx - 1, cy}, {cx, cy + 1}, {cx, cy - 1}};
            for (int[] n : near) {
                if (!stone(n[0], n[1]) && way[n[1]][n[0]] < way[cy][cx]) {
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
        int ax = (int) (g.x + Math.cos(g.angle) * 0.6), ay = (int) (g.y + Math.sin(g.angle) * 0.6);
        if (door[ay][ax] && !open[ay][ax]) { // охранник открывает дверь
            open[ay][ax] = true;
            relight();
            Sounds.thud();
        }
        g.x += (tx - g.x) / d * step;
        g.y += (ty - g.y) / d * step;
    }

    private static double wrap(double a) { return Math.atan2(Math.sin(a), Math.cos(a)); }

    private void think(Guard g) {
        if (g.down) return;
        if (g.stun > 0) {
            g.stun--;
            return;
        }
        for (Item s : items) { // дошёл до выключенного рубильника: включает свет
            if (s.type == SWITCH && s.off && g.state == 1 && Math.hypot(s.x - g.x, s.y - g.y) < 1.2) flip(s);
        }
        double d = Math.hypot(px - g.x, py - g.y);
        double seen = lightAt(px, py) + (lightning > 0 && !indoor[(int) py][(int) px] ? 0.9 : 0);
        double range = (1.4 + 7 * Math.min(1.2, seen)) * (crouch ? 0.7 : 1);
        boolean sees = !hidden && d < range && clear(g.x, g.y, px, py)
                && (Math.abs(wrap(Math.atan2(py - g.y, px - g.x) - g.angle)) < 0.7 || d < (crouch ? 0.45 : 0.9));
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
            if (other.down && !other.found && !other.gone && other != carried && Math.hypot(other.x - g.x, other.y - g.y) < 1.5 + 4 * lightAt(other.x, other.y)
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
        if (pvp && !netTick()) return;
        if (talking || health <= 0 || level >= LEVELS.length) return;
        time++;
        if (noteTime > 0) noteTime--;
        if (hurt > 0) hurt--;
        if (swing > 0) swing--;
        if (fade > 0) fade--;
        if (leaving > 0) {
            if (--leaving == 0) {
                level++;
                save();
                start();
            }
            return;
        }
        if (!pvp && finisher > 0) { // тихое убийство: все замирают на полсекунды
            if (--finisher == 0 && victim != null) {
                victim.down = true;
                victim = null;
            }
            return;
        }
        if (lightning > 0) lightning--;
        else if (place() == 0 && random.nextInt(360) == 0) {
            lightning = 26;
            Sounds.thunder();
        }
        if (place() == 0 && time % 12 == 0) Sounds.rain();
        crouch = held(340, 344);
        running = !crouch && held(341, 345);
        boolean look = mouse.active();
        if (look ? held(263, 263) : held(65, 263)) angle -= 0.11;
        if (look ? held(262, 262) : held(68, 262)) angle += 0.11;
        double go = (held(87, 265) ? 1 : 0) - (held(83, 264) ? 1 : 0);
        double speed = (crouch ? 0.045 : running ? 0.14 : 0.08) * (carried != null ? 0.55 : 1);
        double side = look ? (held(68, 68) ? 1 : 0) - (held(65, 65) ? 1 : 0) : 0;
        if ((go != 0 || side != 0) && !hidden) {
            double k = speed / Math.max(1, Math.hypot(go, side));
            double nx = px + (Math.cos(angle) * go - Math.sin(angle) * side) * k;
            double ny = py + (Math.sin(angle) * go + Math.cos(angle) * side) * k;
            if (!wall(nx + Math.signum(nx - px) * 0.2, py)) px = nx;
            if (!wall(px, ny + Math.signum(ny - py) * 0.2)) py = ny;
            bob += speed * 4;
            if (time % (running ? 5 : 8) == 0) {
                boolean wet = wetAt(px, py), crunch = glass[(int) py][(int) px];
                double radius = crouch ? 0.5 : running ? 7 : 2.5;
                if (crunch) radius = crouch ? 2 : 7;
                else if (wet) radius *= 1.6;
                if (crunch) Sounds.glass();
                else if (wet) Sounds.splash();
                else if (!crouch) Sounds.step();
                noise(px, py, radius);
            }
        }
        if (carried != null) {
            carried.x = px - Math.cos(angle) * 0.35;
            carried.y = py - Math.sin(angle) * 0.35;
        }
        if (flying > 0) throwing();
        if (knifeFlying > 0) knifeFlight();
        if (!pvp) for (Guard g : guards) think(g);
        if (!pvp && goal() == 'G' && guards.stream().anyMatch(g -> !g.down && g.state == 2)) fail("Тревога: задание провалено!");
        if (!pvp && goal() == 'S' && timer > 0 && --timer == 0) say("Ворота открыты! К выходу!");
        if (!pvp && goal() == 'T' && --timer <= 0) fail("Время вышло!");
        if (health <= 0) return;
        if (time % 600 == 0) for (Item t : items) if (t.type == BOTTLES) t.off = false;
        if (guards.stream().anyMatch(g -> !g.down && g.state == 2) && time % 14 == 0) Sounds.heartbeat();
        for (Item t : items) {
            if (t.type == SWITCH || t.off || Math.hypot(t.x - px, t.y - py) > 0.7) continue;
            if (t.type == BOTTLES && bottles < 5) {
                bottles++;
                t.off = true;
                Sounds.pickup();
            } else if (t.type == MEDKIT && health < 100) {
                health = Math.min(100, health + 40);
                if (pvp) ArenaClient.send(Arena.HEAL, Arena.ALLEY, 0, 0);
                t.off = true;
                say("Аптечка: +40");
                Sounds.pickup();
            } else if (t.type == PIPE && !hasPipe) {
                hasPipe = true;
                t.off = true;
                say("Труба! Клавиша 3");
                Sounds.pickup();
            } else if (t.type == KNIFE && knives < 6) {
                knives++;
                t.off = true;
                say("Метательный нож (4)");
                Sounds.pickup();
            } else if (t.type == EVIDENCE) {
                found++;
                t.off = true;
                say("Улика " + found + "/" + number(2));
                Sounds.pickup();
            } else if (t.type == EXIT && complete()) {
                leaving = 20; // затемнение и переход
                Sounds.win();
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
            share(items.indexOf(lamp));
            say("Фонарь разбит");
        }
        noise(bx, by, 9);
    }

    private void flip(Item s) {
        s.off = !s.off;
        share(items.indexOf(s));
        for (Item t : items) {
            if (t.type == LAMP && Math.hypot(t.x - s.x, t.y - s.y) < 8 && clear(s.x, s.y, t.x, t.y)) t.dark = s.off;
        }
        relight();
        Sounds.blip(300, 200, 0.08);
    }

    private Item near(int type) {
        for (Item t : items) {
            if (t.type == type && Math.hypot(t.x - px, t.y - py) < 1.1) return t;
        }
        return null;
    }

    /** Дверь рядом: {x, y} или null. */
    private int[] nearDoor() {
        for (double reach : new double[] {0.5, 0.9, 1.3}) {
            int x = (int) (px + Math.cos(angle) * reach), y = (int) (py + Math.sin(angle) * reach);
            if (x > 0 && y > 0 && x < N && y < N && door[y][x]) return new int[] {x, y};
        }
        return null;
    }

    /** Ближайший охранник перед игроком. */
    private Guard target() {
        Guard best = null;
        double dist = 1.35;
        for (Guard g : guards) {
            double d = Math.hypot(g.x - px, g.y - py);
            if (g.down || d > dist || !hidden && Math.abs(wrap(Math.atan2(g.y - py, g.x - px) - angle)) > 1 || !clear(px, py, g.x, g.y)) continue;
            best = g;
            dist = d;
        }
        return best;
    }

    /** Тихо: не в погоне и либо удар в спину, либо из темноты по ничего не подозревающему. */
    private boolean silent(Guard g) {
        return g.state != 2 && (hidden || Math.abs(wrap(Math.atan2(py - g.y, px - g.x) - g.angle)) > 1.6
                || g.alert < 0.2 && lightAt(px, py) < 0.22);
    }

    private void attack() {
        if (talking || health <= 0 || level >= LEVELS.length || swing > 0 || finisher > 0 || leaving > 0 || carried != null) return;
        swing = 8;
        if (weapon == 3) {
            if (knives == 0 || knifeFlying > 0 || hidden) return;
            knives--;
            kx = px;
            ky = py;
            kdx = Math.cos(angle) * 0.45;
            kdy = Math.sin(angle) * 0.45;
            knifeFlying = 22;
            Sounds.blip(900, 500, 0.08);
            return;
        }
        Guard g = target();
        if (g == null) {
            Sounds.blip(500, 300, 0.05);
            return;
        }
        if (pvp) {
            int damage = behind(g) ? new int[] {30, 100, 70}[weapon] : new int[] {15, 40, 35}[weapon];
            hidden = false;
            ArenaClient.send(Arena.HIT, Arena.ALLEY, damage, g.net);
            Sounds.thud();
            return;
        }
        if (silent(g)) {
            hidden = false;
            victim = g;
            finisher = 16;
            g.dead = weapon == 1;
            g.alert = 0;
            say(weapon == 1 ? "Тихое убийство" : "Тихо вырублен");
            Sounds.thud();
            if (weapon == 2) noise(g.x, g.y, 3);
        } else if (!hidden) { // открытый бой
            g.hp -= weapon == 1 ? 50 : weapon == 2 ? 40 : 20;
            g.stun = weapon == 2 ? 24 : 7;
            g.state = 2;
            g.alert = 1;
            g.tx = px;
            g.ty = py;
            if (g.hp <= 0) {
                g.down = true;
                g.dead = weapon == 1;
                say("Противник повержен");
            }
            Sounds.hurt();
            noise(px, py, 5);
        }
    }

    private void knifeFlight() {
        for (Guard g : guards) {
            if (g.down || Math.hypot(g.x - kx, g.y - ky) > 0.45) continue;
            if (pvp) {
                double from = Math.atan2(kdy, kdx);
                ArenaClient.send(Arena.HIT, Arena.ALLEY, Math.abs(wrap(from - g.angle)) < 1.5 ? 100 : 60, g.net);
                knifeFlying = 0;
                Sounds.thud();
                return;
            }
            if (g.state != 2) g.hp = 0;
            else g.hp -= 60;
            if (g.hp <= 0) {
                g.down = g.dead = true;
                g.alert = 0;
                say("Нож в цель");
            }
            knifeFlying = 0;
            Sounds.thud();
            return;
        }
        if (--knifeFlying > 0 && !wall(kx + kdx, ky + kdy)) {
            kx += kdx;
            ky += kdy;
        } else {
            knifeFlying = 0;
            items.add(new Item(KNIFE, kx, ky)); // промах: нож можно подобрать
        }
    }

    private void act(int key) {
        if (talking || health <= 0 || level >= LEVELS.length || finisher > 0 || leaving > 0) return;
        if (key == 32) attack();
        else if (key >= 49 && key <= 52) {
            if (key == 51 && !hasPipe) say("Трубу сначала найди");
            else weapon = key - 49;
        } else if (key == 70 && bottles > 0 && flying == 0 && !hidden) { // F: бросить бутылку
            bottles--;
            bx = px;
            by = py;
            bdx = Math.cos(angle) * 0.35;
            bdy = Math.sin(angle) * 0.35;
            flying = 18;
            Sounds.blip(500, 250, 0.12);
        } else if (key == 71 && !hidden && !pvp) { // G: тащить тело
            if (carried != null) carried = null;
            else for (Guard g : guards) {
                if (g.down && !g.gone && Math.hypot(g.x - px, g.y - py) < 1.2) {
                    carried = g;
                    g.found = false;
                    say("Тащишь тело. G: бросить");
                    break;
                }
            }
        } else if (key == 69) { // E: действие
            int[] d = nearDoor();
            Item s = near(SWITCH), b = near(DUMPSTER);
            if (hidden) hidden = false;
            else if (carried != null && b != null) {
                carried.gone = true;
                carried = null;
                say("Тело спрятано");
            } else if (d != null) {
                if (open[d[1]][d[0]] && Math.hypot(d[0] + 0.5 - px, d[1] + 0.5 - py) < 0.8) return;
                open[d[1]][d[0]] = !open[d[1]][d[0]];
                share(10000 + d[1] * N + d[0]);
                noise(d[0] + 0.5, d[1] + 0.5, crouch ? 1.5 : 3);
                relight();
            } else if (s != null) {
                flip(s);
                noise(s.x, s.y, 6);
            } else if (b != null) {
                hidden = true;
                for (Guard g : guards) if (g.state == 2 && g.alert > 0.5 && Math.hypot(g.x - px, g.y - py) < 2.5) hidden = false;
                say(hidden ? "Ты спрятался. E: вылезти" : "Тебя видят!");
            }
            Sounds.thud();
        }
    }

    // ---------- графика ----------

    /** Лужи бывают на улице и в подвале. */
    private boolean wetAt(double x, double y) {
        return (place() == 0 && !indoor[(int) y][(int) x] || place() == 4) && puddleAt(x, y);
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

    private static final double AMBIENT = 0.2; // только для картинки, на заметность не влияет

    /** Цвет пикселя под светом из lit, умноженным на k. */
    private int tint(int color, double k) {
        int r = Math.min(255, (int) ((color >> 16 & 255) * (lit[0] + AMBIENT) * k));
        int g = Math.min(255, (int) ((color >> 8 & 255) * (lit[1] + AMBIENT) * k));
        int b = Math.min(255, (int) ((color & 255) * (lit[2] + AMBIENT) * k));
        return 0xFF000000 | r << 16 | g << 8 | b;
    }

    /** Луч фонарика охранника, который насторожился. */
    private void torch(double x, double y) {
        for (Guard g : guards) {
            if (g.down || g.state == 0) continue;
            double dx = x - g.x, dy = y - g.y, d2 = dx * dx + dy * dy;
            if (d2 > 25 || d2 < 0.1) continue;
            double along = (dx * Math.cos(g.angle) + dy * Math.sin(g.angle)) / Math.sqrt(d2);
            if (along < 0.9) continue;
            double k = (along - 0.9) * 10 * (1 - d2 / 25);
            lit[0] += k * 0.8;
            lit[1] += k * 0.75;
            lit[2] += k * 0.6;
        }
    }

    private void paintWorld() {
        double dirX = Math.cos(angle), dirY = Math.sin(angle), planeX = -dirY * 0.66, planeY = dirX * 0.66;
        double flash = place() == 0 && (lightning > 20 || lightning > 10 && lightning < 15) ? 0.7 : 0;
        int horizon = SH / 2 + (crouch ? -14 : 0) + (int) (Math.sin(bob) * 3);
        double eye = crouch || hidden ? 0.32 : 0.5;
        int floorOut = AlleyArt.ASPHALT;
        int floorIn = new int[] {AlleyArt.PARQUET, AlleyArt.CONCRETE, AlleyArt.CARPET, AlleyArt.PARQUET, AlleyArt.TILES}[place()];
        int ceiling = place() == 2 ? AlleyArt.CEIL : AlleyArt.BEAMS;
        double roof = place() == 1 ? 1.5 : 1.1;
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
            int texture = map[my][mx] == 0 ? AlleyArt.DOOR : map[my][mx] - 1;
            boolean inside = indoor[side ? my - sy : my][side ? mx : mx - sx]; // с какой стороны смотрим
            double wallHeight = inside ? roof : 1.7, unit = SH / d;
            int bottom = (int) (horizon + unit * eye), topY = (int) (horizon - unit * (wallHeight - eye));
            double fog = Math.max(0.2, 1 - d * 0.05) * (side ? 0.82 : 1);
            sample(hx - rx / d * 0.12, hy - ry / d * 0.12);
            torch(hx, hy);
            double wr = lit[0] + flash, wg = lit[1] + flash, wb = lit[2] + flash;
            for (int y = 0; y <= Math.min(SH - 1, bottom); y++) {
                int color;
                if (y < topY) { // потолок или небо
                    double row = (roof - eye) * SH / Math.max(1, horizon - y), cx = px + row * rx, cy = py + row * ry;
                    if (y < horizon && cx > 0 && cy > 0 && cx < N && cy < N && indoor[(int) cy][(int) cx]) {
                        sample(cx, cy);
                        color = tint(textures[ceiling][((int) (cy * S) & (S - 1)) * S + ((int) (cx * S) & (S - 1))],
                                Math.max(0.2, 1 - row * 0.06) * 0.75);
                    } else {
                        int cloud = PixelCanvas.noise((int) (x / 24 + angle * 12), y / 9) % 10;
                        color = add(0xFF070912, cloud + (int) (flash * 120), cloud + (int) (flash * 125), cloud * 2 + (int) (flash * 150));
                    }
                } else {
                    double height = (bottom - y) / unit, rel = height / wallHeight;
                    double tv = texture == AlleyArt.DOOR || inside ? 1 - rel : 1 - rel * 1.7 % 1;
                    color = textures[texture][((int) (tv * S) & (S - 1)) * S + u];
                    boolean glow = texture == AlleyArt.WINDOW && !inside && (color >> 16 & 255) > 170 && (color & 255) < 120;
                    lit[0] = wr;
                    lit[1] = wg;
                    lit[2] = wb;
                    double shadow = Math.min(1, 0.55 + Math.min(height, wallHeight - height) * 2.5); // тень у пола и потолка
                    color = glow ? PixelCanvas.shade(color, fog + 0.15) : tint(color, fog * shadow * (1.1 - rel * 0.3));
                }
                canvas.data[y * SW + x] = color;
                puddle[y * SW + x] = false;
            }
        }
        for (int y = Math.max(0, horizon + 1); y < SH; y++) {
            double row = eye * SH / (y - horizon), stepX = row * 2 * planeX / SW, stepY = row * 2 * planeY / SW;
            double fx = px + row * (dirX - planeX), fy = py + row * (dirY - planeY), fog = Math.max(0.2, 1 - row * 0.05);
            for (int x = 0; x < SW; x++, fx += stepX, fy += stepY) {
                if (row >= depth[x]) continue;
                int i = y * SW + x, cx = (int) fx, cy = (int) fy;
                if (cx < 0 || cy < 0 || cx >= N || cy >= N) continue;
                boolean in = indoor[cy][cx];
                sample(fx, fy);
                torch(fx, fy);
                for (int c = 0; c < 3; c++) lit[c] += flash;
                int tx = (int) (fx * S), ty = (int) (fy * S);
                int color = tint(textures[in ? floorIn : floorOut][(ty & (S - 1)) * S + (tx & (S - 1))], fog);
                if (glass[cy][cx] && PixelCanvas.noise(tx / 2, ty / 2) > 232) color = add(tint(0xFFA0E0E8, fog), 20, 30, 30);
                boolean wet = wetAt(fx, fy);
                puddle[i] = wet;
                if (wet) { // отражение в луже
                    int wave = (int) (Math.sin(fy * 26 + time * 0.5) * 1.5);
                    int ry = Math.max(0, Math.min(SH - 1, 2 * horizon - y + (int) (SH * (0.5 - eye) * 0.2)));
                    int reflected = canvas.data[ry * SW + Math.max(0, Math.min(SW - 1, x + wave))];
                    color = add(PixelCanvas.shade(reflected, 0.6), 4, 8, 16);
                    if (ripple(fx, fy)) color = add(color, 70, 85, 100);
                }
                for (Guard g : guards) { // лужа крови и тень под ногами
                    double dx = fx - g.x, dy = fy - g.y, d2 = dx * dx + dy * dy;
                    if (g.gone || d2 > 0.2) continue;
                    if (g.down && g.dead && g != carried && d2 < 0.1 + PixelCanvas.noise(tx / 5, ty / 5) * 0.0004) {
                        color = PixelCanvas.shade(color, 0.5) & 0xFFFF3030 | 0x00280000;
                    } else if (!g.down && d2 < 0.09) color = PixelCanvas.shade(color, 0.45 + d2 * 5);
                }
                canvas.data[i] = color;
            }
        }
        paintSprites(dirX, dirY, horizon, eye, flash);
        if (place() != 0 || indoor[(int) py][(int) px]) return;
        for (int i = 0; i < 110; i++) { // струи дождя
            int x = Math.floorMod(PixelCanvas.noise(i, 1) * 7 + i * 37 - time * 2, SW);
            int y = Math.floorMod(PixelCanvas.noise(i, 2) * 5 + time * (11 + i % 5), SH);
            for (int k = 0; k < 7 + i % 4; k++) {
                int a = x - k / 3, b = y + k;
                if (a >= 0 && a < SW && b < SH) canvas.data[b * SW + a] = add(canvas.data[b * SW + a], 30, 36, 52);
            }
        }
    }

    private record Sprite(double x, double y, AlleyArt.Art art, double height, double lift, Guard guard, boolean glow) {}

    private void paintSprites(double dirX, double dirY, int horizon, double eye, double flash) {
        List<Sprite> list = new ArrayList<>();
        boolean indoors = place() != 0;
        double roof = place() == 1 ? 1.5 : 1.1;
        for (Item t : items) {
            if (t.off && t.type != LAMP && t.type != SWITCH) continue;
            switch (t.type) {
                case LAMP -> {
                    boolean on = !t.off && !t.dark;
                    if (indoors) list.add(new Sprite(t.x, t.y, hanging, 0.35, roof - 0.35, null, on));
                    else list.add(new Sprite(t.x, t.y, pole, 1.3, 0, null, on));
                }
                case DUMPSTER -> list.add(new Sprite(t.x, t.y, indoors ? closet : bin, indoors ? 0.85 : 0.55, 0, null, false));
                case BOTTLES -> list.add(new Sprite(t.x, t.y, bottle, 0.2, 0, null, false));
                case EVIDENCE -> list.add(new Sprite(t.x, t.y, tape, 0.16, 0.05 + Math.sin(time * 0.2) * 0.04, null, true));
                case EXIT -> list.add(new Sprite(t.x, t.y, exit, 1, 0, null, true));
                case SWITCH -> list.add(new Sprite(t.x, t.y, panel, 0.2, 0.35, null, !t.off));
                case MEDKIT -> list.add(new Sprite(t.x, t.y, medkit, 0.18, 0, null, true));
                case PIPE -> list.add(new Sprite(t.x, t.y, pipe, 0.22, 0, null, false));
                default -> list.add(new Sprite(t.x, t.y, knife, 0.16, 0, null, false));
            }
        }
        for (Guard g : guards) {
            if (g.gone || g == carried) continue;
            boolean facing = Math.cos(g.angle - Math.atan2(py - g.y, px - g.x)) > 0;
            boolean moving = g.stun == 0 && finisher == 0;
            AlleyArt.Art a = g.down ? bodies[g.look] : men[g.look][facing ? 0 : 1][moving ? (time / 5 % 2) : 0];
            double sink = g == victim ? (16 - finisher) * 0.028 : 0; // оседает на пол
            list.add(new Sprite(g.x, g.y, a, g.down ? 0.26 : 0.95 - sink, 0, g, false));
        }
        if (flying > 0) list.add(new Sprite(bx, by, bottle, 0.18, 0.35, null, false));
        if (knifeFlying > 0) list.add(new Sprite(kx, ky, knife, 0.14, 0.4, null, true));
        list.sort(Comparator.comparingDouble(s -> -Math.hypot(s.x - px, s.y - py)));
        for (Sprite s : list) {
            double rx = s.x - px, ry = s.y - py, d = rx * dirX + ry * dirY, lateral = (ry * dirX - rx * dirY) / 0.66;
            if (d < 0.2) continue;
            int height = (int) (SH * s.height / d);
            if (height < 2) continue;
            int width = Math.max(1, height * s.art.w() / s.art.h());
            int cx = (int) (SW / 2.0 * (1 + lateral / d)), ground = (int) (horizon + SH * (eye - s.lift) / d);
            sample(s.x, s.y);
            torch(s.x, s.y);
            for (int c = 0; c < 3; c++) lit[c] += 0.1 + flash;
            double fog = Math.max(0.25, 1 - d * 0.05);
            for (int x = Math.max(0, cx - width / 2); x < Math.min(SW, cx - width / 2 + width); x++) {
                if (depth[x] < d) continue;
                int u = (x - (cx - width / 2)) * s.art.w() / width;
                for (int k = 0; k < height; k++) {
                    int color = s.art.px()[k * s.art.h() / height * s.art.w() + u];
                    if (color == 0) continue;
                    int shaded = s.glow ? color : tint(color, fog);
                    if (s.guard != null && s.guard.stun > 0) shaded = add(shaded, 80, 0, 0);
                    int y = ground - height + k, mirrorY = ground + height - k;
                    if (y >= 0 && y < SH) canvas.data[y * SW + x] = shaded;
                    if (mirrorY >= 0 && mirrorY < SH && s.lift == 0 && puddle[mirrorY * SW + x]) {
                        canvas.data[mirrorY * SW + x] = PixelCanvas.shade(shaded, 0.5);
                    }
                }
            }
            if (s.glow && (s.art == pole || s.art == hanging) && depth[Math.max(0, Math.min(SW - 1, cx))] >= d) { // ореол
                int r = Math.min(60, (int) (SH * 0.3 / d)), cy = ground - height + (s.art == pole ? height / 10 : height);
                for (int y = -r; y <= r; y++) {
                    for (int x = -r; x <= r; x++) {
                        double glow = 1 - Math.sqrt(x * x + y * y) / (r + 1.0);
                        int a = cx + x, b = cy + y;
                        if (glow > 0 && a >= 0 && b >= 0 && a < SW && b < SH) {
                            canvas.data[b * SW + a] = add(canvas.data[b * SW + a], (int) (glow * 80), (int) (glow * 65), (int) (glow * 30));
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

    /** Толстая линия с переходом толщины: руки и оружие. */
    private void limb(double x, double y, double x2, double y2, double r, double r2, int color) {
        for (int i = 0; i <= 60; i++) {
            double t = i / 60.0, cx = x + (x2 - x) * t, cy = y + (y2 - y) * t, q = r + (r2 - r) * t;
            for (int dy = (int) -q; dy <= q; dy++) {
                for (int dx = (int) -q; dx <= q; dx++) {
                    if (dx * dx + dy * dy <= q * q) canvas.set((int) cx + dx, (int) cy + dy, PixelCanvas.shade(color, 1 - dx / (q + 1) * 0.35));
                }
            }
        }
    }

    /** Руки и оружие в кадре. */
    private void paintHands() {
        if (hidden || carried != null) return;
        double k = Math.sin((8 - swing) / 8.0 * Math.PI) * (swing > 0 ? 1 : 0), sway = Math.cos(bob / 2) * 5;
        double light = 0.45 + Math.min(0.6, lightAt(px, py));
        int skin = PixelCanvas.shade(0xFFD8A47C, light), sleeve = PixelCanvas.shade(0xFF262830, light);
        double x = SW * 0.72 + sway - k * 100, y = SH - 34 + Math.abs(sway) - k * 30;
        if (finisher > 0) {
            x = SW * 0.75 - (16 - finisher) * 11;
            y = SH - 90 + (16 - finisher) * 3;
        }
        limb(SW * 0.86, SH + 14, x, y + 4, 17, 10, sleeve);
        if (weapon == 0) {
            limb(x, y, x - 8, y - 10, 11, 10, skin);
            limb(SW * 0.14, SH + 14, SW * 0.3 - sway, SH - 26, 17, 10, sleeve);
            limb(SW * 0.3 - sway, SH - 28, SW * 0.32 - sway, SH - 36, 10, 9, skin);
            return;
        }
        if (weapon == 2) limb(x + 8, y + 10, x - 46, y - 78, 6, 6, PixelCanvas.shade(0xFF80868E, light));
        else if (weapon == 1 || knives > 0) {
            limb(x + 2, y, x - 8, y - 14, 5, 5, PixelCanvas.shade(0xFF4A2C14, light));
            limb(x - 14, y - 11, x - 3, y - 18, 2, 2, PixelCanvas.shade(0xFFC8A848, light));
            limb(x - 10, y - 18, x - 34, y - 62, 6, 1, PixelCanvas.shade(finisher > 0 && weapon == 1 && finisher < 8 ? 0xFF9A1C1C : 0xFFC8D0DC, light + 0.25));
        }
        limb(x, y + 2, x - 4, y - 4, 10, 9, skin);
    }

    private void paintHud() {
        paintHands();
        for (int y = 0; y < SH; y++) { // виньетка: темнота по краям
            for (int x = 0; x < SW; x++) {
                double dx = (x - SW / 2.0) / (SW / 2.0), dy = (y - SH / 2.0) / (SH / 2.0), k = dx * dx + dy * dy;
                double dim = k > 0.55 ? Math.max(0.3, 1.45 - k * 0.8) : 1;
                if (finisher > 0) dim *= Math.max(0.15, 1 - k * 1.2);
                dim *= 1 - Math.max(fade, leaving == 0 ? 0 : 20 - leaving) / 20.0; // затемнение между сценами
                if (dim < 1) canvas.data[y * SW + x] = PixelCanvas.shade(canvas.data[y * SW + x], Math.max(0, dim));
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
            for (int x = 0; x < N; x++) canvas.rect(SW - 94 + x * 3, 4 + y * 3, 3, 3, map[y][x] != 0 ? 0xFF50545C : door[y][x] ? 0xFF8A5A30 : indoor[y][x] ? 0xFF24262E : 0xFF14161A);
        }
        for (Item t : items) {
            if (pvp) break; // в PvP на карте не помечается никто и ничего, кроме тебя
            int c = t.type == EVIDENCE ? 0xFFFFE040 : t.type == EXIT ? 0xFF40FF80 : t.type == DUMPSTER ? 0xFF308040 : 0;
            if (c != 0 && !t.off) canvas.rect(SW - 94 + (int) (t.x * 3), 4 + (int) (t.y * 3), 3, 3, c);
        }
        for (Guard g : guards) {
            if (!pvp && !g.down) canvas.rect(SW - 94 + (int) (g.x * 3) - 1, 3 + (int) (g.y * 3), 3, 3, g.state == 2 ? 0xFFFF2020 : 0xFFC06060);
        }
        canvas.rect(SW - 95 + (int) (px * 3), 3 + (int) (py * 3), 3, 3, 0xFFFFFFFF);
    }

    @Override
    protected void content(GuiGraphics g, int mx, int my) {
        int ox = left + 6, oy = top + 22;
        boolean won = level >= LEVELS.length;
        if (won || health <= 0) mouse.release();
        else angle += mouse.turn();
        if (won) Arrays.fill(canvas.data, 0xFF080A10);
        else {
            paintWorld();
            paintHud();
        }
        canvas.draw(g, ox, oy, VW, VH);
        if (!won) {
            double seen = lightAt(px, py);
            g.drawString(font, hidden || seen < 0.22 ? "В тени" : seen < 0.5 ? "Полутень" : "На виду", ox + 63, oy + VH - 17, 0xFFFFFFFF);
            String arm = WEAPONS[weapon] + (weapon == 3 ? " " + knives : "") + " · бут. " + bottles;
            g.drawString(font, arm, ox + VW - font.width(arm) - 4, oy + VH - 11, 0xFF80E090);
            g.drawString(font, pvp ? pvpTask() : task(), ox + 4, oy + 3, 0xFFFFE040);
            if (noteTime > 0) g.drawString(font, note, ox + 4, oy + 14, 0xFFFF9080);
            String hint = hint();
            if (!talking && !hint.isEmpty()) g.drawCenteredString(font, hint, ox + VW / 2, oy + VH / 2 + 22, 0xFFFFFFFF);
        }
        if (talking) {
            var lines = font.split(Component.literal(won ? END : LEVELS[level][4]), VW - 20);
            int y = oy + 40, h = lines.size() * 10 + 30;
            g.fill(ox + 4, y, ox + VW - 4, y + h, 0xF0080A10);
            g.drawString(font, won ? "Свобода" : (level + 1) + "/" + LEVELS.length + " «" + LEVELS[level][0] + "» · " + PLACES[place()], ox + 10, y + 5, 0xFF90B0FF);
            for (int i = 0; i < lines.size(); i++) g.drawString(font, lines.get(i), ox + 10, y + 18 + i * 10, 0xFFFFFF);
            if (!won) g.drawString(font, "Enter ▶", ox + VW - 52, y + h - 11, 0xFF80FF80);
        }
        String status = health <= 0 ? (failure.isEmpty() ? "Тебя поймали!" : failure) + " Enter — заново" : "Пробел удар, 1-4 оружие, E, F бутылка, G тело";
        if (pvp) status = health <= 0 ? "Ты выбыл. Жди следующий раунд" : "M или клик — мышь, пробел удар";
        else if (mouse.active()) status = "Esc — отпустить мышь";
        g.drawCenteredString(font, status, left + W / 2, top + H - 34, 0xFFFFFF);
        if (!pvp) button(g, mx, my, left + 8, top + H - 20, 70, 16, "Заново", this::restart);
        if (won && !pvp) button(g, mx, my, left + 88, top + H - 20, 80, 16, "Поделиться",
                () -> com.craftphone.Net.send(com.craftphone.Net.POST, 0, null, "Я прошёл «Тёмный квартал» и спас сестру!"));
        button(g, mx, my, left + W - 120, top + H - 20, 112, 16, pvp ? "Выйти из PvP" : "PvP по сети", this::togglePvp);
    }

    /** Подсказка, что можно сделать прямо сейчас. */
    private String hint() {
        if (finisher > 0 || leaving > 0 || health <= 0) return "";
        Guard t = carried == null && weapon != 3 ? target() : null;
        if (pvp && t != null) return behind(t) ? "Пробел: удар в спину" : "Пробел: удар";
        if (t != null && silent(t)) return weapon == 1 ? "Пробел: тихое убийство" : "Пробел: тихо вырубить";
        if (hidden) return "E: вылезти";
        if (carried != null) return near(DUMPSTER) != null ? "E: спрятать тело" : "";
        if (nearDoor() != null) return "E: дверь";
        if (near(SWITCH) != null) return "E: рубильник";
        if (near(DUMPSTER) != null) return "E: спрятаться";
        for (Guard g : guards) {
            if (!pvp && g.down && !g.gone && Math.hypot(g.x - px, g.y - py) < 1.2) return "G: тащить тело";
        }
        return "";
    }

    @Override
    public boolean mouseClicked(double mx, double my, int button) {
        int ox = left + 6, oy = top + 22;
        if (mouse.active()) { // курсор спрятан, кнопки под ним не нажимаем
            if (button == 0) attack();
            else if (button == 1) act(70);
            return true;
        }
        if (button == 0 && !talking && mx >= ox && mx < ox + VW && my >= oy && my < oy + VH) {
            if (health > 0 && level < LEVELS.length) mouse.capture();
            attack();
            return true;
        }
        return super.mouseClicked(mx, my, button);
    }

    @Override
    public boolean keyPressed(int key, int scan, int mods) {
        if (key == 256 && mouse.active()) mouse.release();
        else if (key == 77) {
            if (mouse.active()) mouse.release();
            else mouse.capture();
        } else if (key == 257 || key == 335) {
            if (pvp) ArenaClient.send(Arena.START, Arena.ALLEY, 0, 0);
            else if (health <= 0) start();
            else talking = false;
        } else if (key == 69 || key == 70 || key == 71 || key == 32 || key >= 49 && key <= 52) act(key);
        else return super.keyPressed(key, scan, mods);
        return true;
    }

    @Override
    public void removed() {
        mouse.release();
        if (pvp) togglePvp();
        canvas.close();
        super.removed();
    }

    // ---------- PvP: выживает один, на карте никто не помечается ----------

    private void togglePvp() {
        pvp = !pvp;
        if (pvp) {
            storyLevel = level;
            round = 0;
            ArenaClient.join(Arena.ALLEY);
            start();
            guards.clear();
            talking = false;
        } else {
            ArenaClient.leave(Arena.ALLEY);
            level = storyLevel;
            start();
        }
    }

    /** Новый раунд: у всех одна и та же карта, места появления выдаёт сервер. */
    private void arena(int map, int spawn) {
        level = map;
        start();
        talking = false;
        guards.clear();
        items.removeIf(t -> t.type == EVIDENCE || t.type == EXIT);
        toggles = new HashSet<>();
        List<double[]> spots = spots();
        double[] at = spots.get(Math.floorMod(spawn, spots.size()));
        px = at[0];
        py = at[1];
    }

    /** Восемь мест как можно дальше друг от друга; у всех игроков получаются одинаковые. */
    private List<double[]> spots() {
        List<double[]> free = new ArrayList<>(), chosen = new ArrayList<>();
        boolean[][] seen = new boolean[N][N];
        ArrayDeque<int[]> queue = new ArrayDeque<>();
        queue.add(new int[] {1, 1});
        seen[1][1] = true;
        while (!queue.isEmpty()) { // только там, куда можно дойти
            int[] c = queue.poll();
            if (!door[c[1]][c[0]]) free.add(new double[] {c[0] + 0.5, c[1] + 0.5});
            for (int[] n : new int[][] {{c[0] + 1, c[1]}, {c[0] - 1, c[1]}, {c[0], c[1] + 1}, {c[0], c[1] - 1}}) {
                if (stone(n[0], n[1]) || seen[n[1]][n[0]]) continue;
                seen[n[1]][n[0]] = true;
                queue.add(n);
            }
        }
        chosen.add(free.get(0));
        while (chosen.size() < 8) {
            double[] best = free.get(0);
            double far = -1;
            for (double[] f : free) {
                double near = 1e9;
                for (double[] c : chosen) near = Math.min(near, Math.hypot(f[0] - c[0], f[1] - c[1]));
                if (near > far) {
                    far = near;
                    best = f;
                }
            }
            chosen.add(best);
        }
        return chosen;
    }

    private void share(int id) {
        if (pvp) ArenaClient.send(Arena.TOGGLE, Arena.ALLEY, 0, id);
    }

    /** Обмен с сервером. false: раунд не идёт или ты выбыл. */
    private boolean netTick() {
        Arena.State s = ArenaClient.state(Arena.ALLEY);
        Arena.Player me = ArenaClient.me(s);
        int flags = weapon & Arena.WEAPON | (hidden ? Arena.HIDDEN : 0);
        if (++beat % 2 == 0) ArenaClient.position(Arena.ALLEY, px, py, angle, flags, 0);
        if (me == null) return false;
        if (s.playing() && s.round() != round && me.hp() > 0) {
            round = s.round();
            arena(s.level(), me.spawn());
            return false; // сервер ещё не знает нашу новую позицию
        }
        if (me.hp() <= 0) health = 0; // в том числе зритель, зашедший посреди раунда
        if (round != s.round()) return false;
        if (me.hp() < health) {
            hurt = 5;
            Sounds.hurt();
        }
        health = me.hp();
        sync(new HashSet<>(s.toggles()));
        remote(s);
        return s.playing();
    }

    /** Двери, фонари и рубильники, переключённые другими игроками. */
    private void sync(Set<Integer> now) {
        Set<Integer> changed = new HashSet<>(now);
        changed.addAll(toggles);
        changed.removeIf(i -> now.contains(i) == toggles.contains(i));
        toggles = now;
        if (changed.isEmpty()) return;
        for (int id : changed) {
            boolean on = now.contains(id);
            if (id >= 10000 && id < 10000 + N * N) open[(id - 10000) / N][(id - 10000) % N] = on;
            else if (id >= 0 && id < items.size()) items.get(id).off = on;
        }
        for (Item lamp : items) {
            if (lamp.type != LAMP) continue;
            lamp.dark = items.stream().anyMatch(w -> w.type == SWITCH && w.off
                    && Math.hypot(lamp.x - w.x, lamp.y - w.y) < 8 && clear(w.x, w.y, lamp.x, lamp.y));
        }
        relight();
    }

    /** Соперники выглядят как люди квартала; спрятавшихся не видно. */
    private void remote(Arena.State s) {
        Map<Integer, Guard> old = new HashMap<>();
        for (Guard g : guards) old.put(g.net, g);
        guards.clear();
        for (Arena.Player p : s.players()) {
            if (p.id() == s.me() || p.x() == 0 && p.y() == 0) continue;
            Guard g = old.get(p.id());
            if (g == null) {
                g = new Guard();
                g.net = p.id();
                g.look = Math.floorMod(p.id(), 3);
                g.x = p.x();
                g.y = p.y();
            }
            double moved = Math.hypot(p.x() - g.x, p.y() - g.y);
            if (moved > 0.09 && Math.hypot(g.x - px, g.y - py) < 5 && time % 8 == 0) Sounds.step(); // слышны быстрые шаги
            g.x = moved > 3 ? p.x() : g.x + (p.x() - g.x) * 0.6;
            g.y = moved > 3 ? p.y() : g.y + (p.y() - g.y) * 0.6;
            g.angle = p.angle();
            g.down = p.hp() <= 0;
            g.gone = (p.flags() & Arena.HIDDEN) != 0;
            if (!g.gone) guards.add(g);
        }
    }

    private boolean behind(Guard g) {
        return Math.abs(wrap(Math.atan2(py - g.y, px - g.x) - g.angle)) > 1.6;
    }

    private String pvpTask() {
        Arena.State s = ArenaClient.state(Arena.ALLEY);
        if (s == null) return "Подключение...";
        if (s.playing()) return "В живых: " + s.players().stream().filter(p -> p.hp() > 0).count();
        String wait = s.players().size() < 2 ? "Ждём соперников..." : "Игроков: " + s.players().size() + ". Enter — старт";
        return s.message().isEmpty() ? wait : s.message() + ". " + wait;
    }
}
