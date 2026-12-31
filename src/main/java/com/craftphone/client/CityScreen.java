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

/** Город в духе первой GTA: вид сверху, крыши с перспективой и сюжет. */
public class CityScreen extends ArcadeScreen {
    private static final int T = 16, N = CityMap.N, VW = 288, VH = 164;
    private static final String[] GUNS = {"Пистолет", "Автомат", "Ракетница"};
    private static final String[][] CARS = {buildCar(0), buildCar(1), buildCar(2)}; // седан, спорткар, пикап
    private static final String[][] MEN = {buildMan(0), buildMan(1), buildMan(2)};  // стоит, шаг, шаг

    /** Машина 40×22 носом вправо. b кузов, h блик, d тень, g стекло, l отблеск, k колесо, n бампер. */
    private static String[] buildCar(int type) {
        char[][] a = new char[22][40];
        for (char[] row : a) Arrays.fill(row, '.');
        for (int x : new int[] {6, 27}) {
            fill(a, x, 0, 8, 3, 'k');
            fill(a, x, 19, 8, 3, 'k');
        }
        for (int y = 2; y < 20; y++) {
            for (int x = 0; x < 40; x++) {
                int round = type == 1 ? 6 : 4; // скругление углов
                int cx = Math.max(0, Math.max(round - x, x - (39 - round)));
                int cy = Math.max(0, Math.max(2 + round - y, y - (19 - round)));
                if (cx * cx + cy * cy <= round * round) a[y][x] = y < 5 ? 'h' : y > 16 ? 'd' : 'b';
            }
        }
        if (type == 2) { // пикап: кузов сзади
            fill(a, 3, 5, 15, 12, 'd');
            for (int x = 5; x < 17; x += 3) fill(a, x, 6, 1, 10, 'k');
            fill(a, 20, 4, 4, 14, 'g');
            fill(a, 24, 5, 5, 12, 'h');
            fill(a, 29, 4, 5, 14, 'g');
        } else {
            int back = type == 1 ? 9 : 7;
            fill(a, back, 5, 5, 12, 'g');
            fill(a, back + 5, 5, 11, 12, type == 1 ? 'b' : 'h');
            fill(a, back + 16, 4, 6, 14, 'g');
            fill(a, back + 5, 4, 11, 1, 'g');
            fill(a, back + 5, 17, 11, 1, 'g');
            if (type == 1) { // гоночные полосы
                fill(a, 1, 8, back - 1, 2, 'w');
                fill(a, 1, 12, back - 1, 2, 'w');
                fill(a, back + 5, 8, 11, 2, 'w');
                fill(a, back + 5, 12, 11, 2, 'w');
                fill(a, 31, 8, 8, 2, 'w');
                fill(a, 31, 12, 8, 2, 'w');
            }
        }
        fill(a, 28, 1, 2, 2, 'd'); // зеркала
        fill(a, 28, 19, 2, 2, 'd');
        for (int i = 0; i < 3; i++) a[6 + i][type == 2 ? 30 + i : (type == 1 ? 26 + i : 24 + i)] = 'l';
        fill(a, 39, 8, 1, 6, 'n');
        fill(a, 0, 8, 1, 6, 'n');
        fill(a, 37, 3, 2, 3, 'y');
        fill(a, 37, 16, 2, 3, 'y');
        fill(a, 1, 3, 2, 3, 'r');
        fill(a, 1, 16, 2, 3, 'r');
        return strings(a);
    }

    /** Человек сверху 16×18: b куртка, d тень куртки, h волосы, f кожа, s ботинки. */
    private static String[] buildMan(int frame) {
        char[][] a = new char[18][16];
        for (char[] row : a) Arrays.fill(row, '.');
        int step = frame == 0 ? 0 : frame == 1 ? 3 : -3;
        fill(a, 6 + step, 4, 4, 3, 's'); // ноги
        fill(a, 6 - step, 11, 4, 3, 's');
        fill(a, 5 - step / 2, 1, 4, 3, 'b'); // руки
        fill(a, 5 + step / 2, 14, 4, 3, 'b');
        fill(a, 9 - step / 2, 1, 2, 3, 'f');
        fill(a, 9 + step / 2, 14, 2, 3, 'f');
        fill(a, 4, 3, 7, 12, 'b');
        fill(a, 4, 3, 2, 12, 'd');
        for (int y = 0; y < 18; y++) {
            for (int x = 0; x < 16; x++) {
                int dx = x - 9, dy = y * 2 - 17;
                if (dx * dx * 4 + dy * dy <= 45) a[y][x] = x >= 11 ? 'f' : 'h';
            }
        }
        return strings(a);
    }

    private static void fill(char[][] a, int x, int y, int w, int h, char c) {
        for (int j = y; j < y + h; j++) for (int i = x; i < x + w; i++) a[j][i] = c;
    }

    private static String[] strings(char[][] a) {
        String[] out = new String[a.length];
        for (int i = 0; i < a.length; i++) out[i] = new String(a[i]);
        return out;
    }

    // шаги заданий: G дойти, D доехать, T на время, K банда, W чёрные машины, S продержаться,
    // L уйти от полиции, C догнать беглеца, B босс. Число — сколько раз или секунд.
    private static final String[][] STORY = {
            {"Дядя Жора", "Возвращение", "Макс, ты вернулся! Брата подставил Дон Крипер, и город теперь его. Дойди до гаража, потом бери тачку (F).", "G1 D2"},
            {"Дядя Жора", "Развозка", "Деньги на войну сами не придут. Развези мои посылки по городу. Только на колёсах.", "D5"},
            {"Лиза", "Первая кровь", "Я вела счета Крипера, пока он не решил меня убрать. Его люди в фиолетовом уже ищут нас.", "G1 K4 K4"},
            {"Лиза", "Флешка", "У них была флешка с чёрной бухгалтерией. Забери копии из тайников и отвези журналисту.", "G3 D2"},
            {"Дядя Жора", "Срочный заказ", "Клиенты ждать не любят. На каждую точку у тебя минута. Опоздаешь — начнёшь маршрут заново.", "T6"},
            {"Барыга Шуруп", "Чужие тачки", "Хочешь оружие? Сначала сожги машины Крипера. Чёрные, их не спутаешь.", "W4 G1"},
            {"Аноним", "Ловушка", "Это была ловушка! Крипер купил полицию. Уходи на явку. Копы выходят из машин, не стой на месте.", "L1 L1"},
            {"Лиза", "Свидетель", "Бухгалтер Крипера готов говорить, но он прячется. Объезди его норы, пока не нашли другие.", "D4 K4 D1"},
            {"Беглец", "Предатель", "Бухгалтер удрал с чемоданом! Догони его белый фургон и останови.", "C1 G1"},
            {"Дядя Жора", "Осада гаража", "Крипер прислал бригады. Встреть их по всему району, пока они не добрались до нас.", "K5 K5 K5"},
            {"Барыга Шуруп", "Большой шум", "Отвлеки всю полицию на себя, пока мои ребята грузят склад. Продержись!", "S90 L1"},
            {"Лиза", "Ночной эфир", "Журналисту нужны доказательства из пяти мест. Время поджимает.", "T5 D2"},
            {"Дядя Жора", "Конвой", "Крипер вывозит деньги колонной. Ни одна машина не должна уехать.", "W6 C1"},
            {"Брат", "Звонок из камеры", "Макс, меня хотят убрать прямо в участке. Найди трёх продажных копов и их папку.", "G3 S60 D1"},
            {"Лиза", "Правая рука", "Бульдог, правая рука Крипера, бежит из города. Без него Дон останется один.", "K5 C1 K5"},
            {"Дядя Жора", "Перед бурей", "Последний день. Собери ребят по городу и пополни запасы.", "D6 T3"},
            {"Дон Крипер", "Жадность", "Мальчик, ты стоил мне миллионы. Мои лучшие люди уже ждут тебя.", "K6 K6 W4"},
            {"Дон Крипер", "Финал", "Твой брат хотя бы умел проигрывать. Посмотрим, умеешь ли ты! Догони мой лимузин.", "C1 S45 B1"}};
    private static final String END = "Лимузин догорает, а флешка уже во всех новостях. Дона больше нет, брата отпустили. "
            + "Жора ставит чайник, Лиза улыбается. Город твой, Макс. КОНЕЦ. (Дальше можно кататься свободно.)";
    private static final Path SAVE = FMLPaths.CONFIGDIR.get().resolve("craftphone-city.properties");

    private static final class Thing {
        double x, y, angle;
        int hp, kind;
        Thing(double x, double y, int hp, int kind) { this.x = x; this.y = y; this.hp = hp; this.kind = kind; }
    }

    private final Random random = new Random();
    private final PixelCanvas canvas = new PixelCanvas(VW * 2, VH * 2);
    private final List<Thing> cars = new ArrayList<>(), police = new ArrayList<>(), people = new ArrayList<>(), gang = new ArrayList<>(), cops = new ArrayList<>();
    private final List<Thing> puffs = new ArrayList<>(), skids = new ArrayList<>(); // дым, искры, следы шин
    private final List<Thing> bullets = new ArrayList<>(), cash = new ArrayList<>(), pickups = new ArrayList<>(), booms = new ArrayList<>();
    private final int[] ammo = new int[3];
    private final List<Thing> ghosts = new ArrayList<>(); // пули соперников
    private final Thing hero = new Thing(0, 0, 1, 0);
    private Thing car, boss;
    private double px, py, angle, speed, goalX, goalY;
    private int gun, money, health, wanted, cooldown, time, mission;
    private boolean talking;
    private int step, done, timer, arrest, flash;
    private boolean busted;
    private int heard = 100; // здоровье на прошлом такте, чтобы озвучить урон
    private Thing runner;
    private boolean online;
    private int life, beat, shots;
    private final Map<Integer, Thing> rivals = new HashMap<>(); // соперники по сети; kind = флаги
    private final Map<Integer, Integer> heardShots = new HashMap<>();

    public CityScreen() {
        super("Город", 300, 230);
        load();
        spawn();
    }

    /** «Заново»: то же задание, а после финала — новая история. */
    @Override
    protected void restart() {
        if (online) return;
        if (mission >= STORY.length) {
            mission = step = done = money = 0;
            save();
        }
        spawn();
    }

    private void load() {
        Properties p = new Properties();
        try (Reader in = Files.newBufferedReader(SAVE)) {
            p.load(in);
            mission = Math.max(0, Math.min(STORY.length, Integer.parseInt(p.getProperty("mission", "0"))));
            money = Integer.parseInt(p.getProperty("money", "0"));
        } catch (IOException | NumberFormatException e) {
            mission = money = 0;
        }
    }

    private void save() {
        Properties p = new Properties();
        p.setProperty("mission", "" + mission);
        p.setProperty("money", "" + money);
        try (Writer out = Files.newBufferedWriter(SAVE)) {
            p.store(out, "CraftPhone: сюжет Города");
        } catch (IOException ignored) {
        }
    }

    private void spawn() {
        px = HOME[0];
        py = HOME[1];
        angle = speed = 0;
        wanted = cooldown = gun = time = arrest = flash = step = done = 0;
        health = heard = 100;
        busted = false;
        car = boss = runner = null;
        ammo[0] = 120;
        ammo[1] = mission >= 5 ? 200 : 0;
        ammo[2] = mission >= 5 ? 15 : 0;
        ghosts.clear();
        for (List<Thing> l : List.of(cars, police, people, gang, cops, bullets, cash, pickups, booms, puffs, skids)) l.clear();
        cars.add(new Thing(px + T, py, 3, 0));
        for (int i = 0; i < 70; i++) cars.add(spot(3, random.nextInt(4)));
        for (int i = 0; i < 150; i++) people.add(spot(1, random.nextInt(4)));
        for (int i = 0; i < 70; i++) pickups.add(spot(1, i % 3));
        for (List<Thing> l : List.of(cars, people, pickups)) keepNear(l);
        talking = true;
        startStep();
    }

    private char kind() { return STORY[mission][3].split(" ")[step].charAt(0); }

    private int need() { return Integer.parseInt(STORY[mission][3].split(" ")[step].substring(1)); }

    /** Готовит цели очередного шага задания. */
    private void startStep() {
        done = 0;
        gang.clear();
        boss = runner = null;
        goalX = goalY = -1000;
        if (mission >= STORY.length) return;
        char kind = kind();
        if (kind == 'G' || kind == 'D' || kind == 'T' || kind == 'L') newGoal();
        if (kind == 'T') timer = 60 * 20;
        if (kind == 'S') {
            timer = need() * 20;
            wanted = 4;
        }
        if (kind == 'L') wanted = 4;
        if (kind == 'K') {
            Thing lair = far(1);
            for (int i = 0; i < need(); i++) gang.add(new Thing(lair.x, lair.y, 2, 0));
            goalX = lair.x;
            goalY = lair.y;
            ammo[0] += 30;
        }
        if (kind == 'W') {
            for (int i = 0; i < need(); i++) gang.add(car(far(5)));
            ammo[1] += 80;
            ammo[2] += need();
        }
        if (kind == 'C') {
            runner = far(14);
            ammo[1] += 100;
            ammo[2] += 6;
        }
        if (kind == 'B') {
            boss = far(30);
            ammo[1] += 200;
            ammo[2] += 20;
            gun = 2;
        }
    }

    /** kind = 1: цель-машина, а не человек. */
    private static Thing car(Thing t) {
        t.kind = 1;
        return t;
    }

    private void newGoal() {
        Thing t = far(1);
        goalX = t.x;
        goalY = t.y;
    }

    private void nextStep() {
        money += 100;
        health = Math.min(100, health + 40);
        String[] steps = STORY[mission][3].split(" ");
        if (++step >= steps.length) {
            money += 300 + mission * 50;
            health = 100;
            wanted = 0;
            police.clear();
            cops.clear();
            mission++;
            step = 0;
            talking = true;
            save();
            Sounds.win();
        } else Sounds.pickup();
        startStep();
    }

    /** Одна точка или секунда шага выполнена. */
    private void progress() {
        if (++done >= need()) nextStep();
        else {
            newGoal();
            timer = 60 * 20;
        }
    }

    private void checkStep() {
        if (mission >= STORY.length) return;
        char kind = kind();
        boolean there = Math.hypot(px - goalX, py - goalY) < 20;
        if (kind == 'G' && there) progress();
        else if (kind == 'D' && there && car != null) progress();
        else if (kind == 'T') {
            if (there) progress();
            else if (--timer <= 0) { // не успел: весь маршрут заново
                done = 0;
                timer = 60 * 20;
                newGoal();
            }
        } else if (kind == 'S') {
            wanted = Math.max(wanted, 4);
            if (--timer <= 0) {
                wanted = 0;
                police.clear();
                cops.clear();
                nextStep();
            }
        } else if (kind == 'L' && there) {
            wanted = 0;
            police.clear();
            cops.clear();
            progress();
        } else if ((kind == 'K' || kind == 'W') && gang.isEmpty()) nextStep();
    }

    /** Копы выходят из машины рядом с игроком, стреляют и пытаются арестовать. */
    private void updatePolice() {
        if (police.size() < wanted && time % 40 == 0) {
            Thing cop = around(4, 0); // kind машины: 0 с экипажем, 1 экипаж вышел
            if (cop != null) police.add(cop);
        }
        if (wanted == 0) {
            police.clear();
            cops.clear();
            arrest = 0;
            return;
        }
        boolean slow = car == null || Math.abs(speed) < 1.5;
        for (Thing p : police) {
            if (p.kind == 1) {
                if (!near(p, px, py, 260)) p.kind = 0; // игрок уехал: экипаж садится обратно
                continue;
            }
            follow(p, 2.5, false);
            if (slow && near(p, px, py, 70) && cops.size() < 8) {
                p.kind = 1;
                for (int side = -1; side <= 1; side += 2) {
                    double x = p.x - Math.sin(p.angle) * side * 9, y = p.y + Math.cos(p.angle) * side * 9;
                    boolean wall = solid(x, y);
                    cops.add(new Thing(wall ? p.x : x, wall ? p.y : y, 2, 0));
                }
            }
        }
        boolean grabbed = false;
        for (Thing c : cops) {
            c.angle = Math.atan2(py - c.y, px - c.x);
            if (!near(c, px, py, 9)) follow(c, 1.3, false);
            c.angle = Math.atan2(py - c.y, px - c.x);
            if (car == null && near(c, px, py, 14)) grabbed = true;
            if (near(c, px, py, 80) && (time + c.hashCode() & 31) == 0) {
                health -= 4;
                flash = 3;
            }
        }
        cops.removeIf(c -> c.hp <= 0 || !near(c, px, py, 320));
        arrest = grabbed ? arrest + 1 : 0;
        if (arrest > 30) {
            busted = true;
            money = money * 3 / 4;
            health = 0;
            save();
        }
    }

    private static boolean road(int x, int y) { int k = CityMap.at(x, y); return k == 5 || (x % 6 < 2 || y % 6 < 2) && k > 0; }

    /** Дом занимает квартал 4×4, если весь он на ровной земле (в лесу дома редки). */
    private static boolean house(int bx, int by) {
        boolean wood = false;
        for (int y = by * 6 + 2; y < by * 6 + 6; y++) {
            for (int x = bx * 6 + 2; x < bx * 6 + 6; x++) {
                int k = CityMap.at(x, y);
                if (k == 0 || k >= 4) return false; // ни в воде, ни на горе, ни на мосту
                wood |= k == 3;
            }
        }
        return !wood || PixelCanvas.noise(bx, by) % 4 == 0;
    }

    private static boolean solid(double x, double y) {
        if (x < 0 || y < 0) return true;
        int tx = (int) x / T, ty = (int) y / T;
        return CityMap.at(tx, ty) == 0 || tx % 6 >= 2 && ty % 6 >= 2 && house(tx / 6, ty / 6);
    }

    /** Большой остров: только сюда ставим людей, машины и цели. */
    private static final boolean[][] REACH = new boolean[N][N];
    private static final List<int[]> ROADS = new ArrayList<>();
    private static final double[] HOME;
    static {
        ArrayDeque<int[]> queue = new ArrayDeque<>();
        int sx = 0, sy = 0;
        double best = 1e9;
        for (int y = 0; y < N; y++) for (int x = 0; x < N; x++) { // старт у базы на западе
            double d = Math.hypot(x - N * 0.3, y - N * 0.36);
            if (road(x, y) && d < best) {
                best = d;
                sx = x;
                sy = y;
            }
        }
        HOME = new double[] {sx * T + 8, sy * T + 8};
        REACH[sy][sx] = true;
        queue.add(new int[] {sx, sy});
        while (!queue.isEmpty()) {
            int[] c = queue.poll();
            if (road(c[0], c[1])) ROADS.add(c);
            for (int[] n : new int[][] {{c[0] + 1, c[1]}, {c[0] - 1, c[1]}, {c[0], c[1] + 1}, {c[0], c[1] - 1}}) {
                if (solid(n[0] * T + 8, n[1] * T + 8) || REACH[n[1]][n[0]]) continue;
                REACH[n[1]][n[0]] = true;
                queue.add(n);
            }
        }
    }

    private Thing spot(int hp, int kind) {
        int[] at = ROADS.get(random.nextInt(ROADS.size()));
        int x = at[0], y = at[1];
        Thing t = new Thing(x * T + 8, y * T + 8, hp, kind);
        t.angle = random.nextInt(4) * Math.PI / 2;
        return t;
    }

    private Thing far(int hp) {
        Thing t;
        int tries = 0;
        do t = spot(hp, 0); while ((near(t, px, py, 500) || !near(t, px, py, 1100)) && ++tries < 3000);
        return t;
    }

    /** Точка за краем экрана, но недалеко; null, если не нашлась. */
    private Thing around(int hp, int kind) {
        for (int i = 0; i < 300; i++) {
            Thing t = spot(hp, kind);
            if (!near(t, px, py, 220) && near(t, px, py, 650)) return t;
        }
        return null;
    }

    /** Карта огромная: кто остался далеко, появляется снова рядом, чтобы город не пустел. */
    private void keepNear(List<Thing> list) {
        for (int i = 0; i < list.size(); i++) {
            Thing t = list.get(i);
            if (near(t, px, py, 750)) continue;
            Thing moved = around(t.hp, t.kind);
            if (moved != null) list.set(i, moved);
        }
    }

    private static boolean near(Thing t, double x, double y, double range) {
        return Math.hypot(t.x - x, t.y - y) < range;
    }

    private void shoot() {
        if (cooldown > 0 || ammo[gun] <= 0) return;
        ammo[gun]--;
        Sounds.shot(gun == 0 ? 0 : gun == 1 ? 2 : 4);
        cooldown = gun == 0 ? 6 : gun == 1 ? 2 : 14;
        shots++;
        Thing b = new Thing(px, py, 18, gun);
        b.angle = angle;
        bullets.add(b);
    }

    private void explode(double x, double y) {
        booms.add(new Thing(x, y, 12, 0));
        if (Math.hypot(px - x, py - y) < 300) Sounds.boom();
        puff(x, y, 30, 0); // искры
        puff(x, y, 18, 1); // дым
        people.removeIf(t -> near(t, x, y, 30) && cash.add(new Thing(t.x, t.y, 1, 0)));
        for (List<Thing> list : List.of(cars, police, gang, cops)) {
            for (Thing t : list) if (near(t, x, y, 30)) t.hp -= 2;
        }
        if (boss != null && near(boss, x, y, 30)) boss.hp -= 4;
        if (runner != null && near(runner, x, y, 30)) runner.hp -= 4;
        if (online) {
            rivals.forEach((id, r) -> {
                if (r.hp > 0 && near(r, x, y, 30)) ArenaClient.send(Arena.HIT, Arena.CITY, 60, id);
            });
        } else if (Math.hypot(px - x, py - y) < 30) health -= 25;
    }

    /** kind 0: искры, 1: дым. Скорость частицы лежит в angle (направление) и hp (жизнь). */
    private void puff(double x, double y, int amount, int kind) {
        for (int i = 0; i < amount && puffs.size() < 250; i++) {
            Thing t = new Thing(x + random.nextInt(9) - 4, y + random.nextInt(9) - 4,
                    8 + random.nextInt(kind == 0 ? 8 : 20), kind);
            t.angle = random.nextDouble() * Math.PI * 2;
            puffs.add(t);
        }
    }

    private void effects() {
        for (Iterator<Thing> it = puffs.iterator(); it.hasNext(); ) {
            Thing t = it.next();
            double v = t.kind == 0 ? 1.8 : 0.35;
            t.x += Math.cos(t.angle) * v;
            t.y += Math.sin(t.angle) * v;
            if (--t.hp <= 0) it.remove();
        }
        skids.removeIf(t -> --t.hp <= 0);
        if (car != null && Math.abs(speed) > 3 && (held(65, 263) || held(68, 262)) && skids.size() < 120) {
            Thing mark = new Thing(px, py, 60, 0);
            mark.angle = angle;
            skids.add(mark);
        }
        if (time % 4 == 0) { // дымят подбитые машины
            for (List<Thing> list : List.of(cars, police)) {
                for (Thing c : list) if (c.hp <= 1 && near(c, px, py, 200)) puff(c.x, c.y, 1, 1);
            }
            if (car != null && car.hp <= 1) puff(px, py, 1, 1);
        }
    }

    private void crime(int stars) { wanted = Math.min(5, wanted + stars); }

    private boolean hitBy(Thing b) {
        for (Map.Entry<Integer, Thing> e : rivals.entrySet()) {
            Thing r = e.getValue();
            if (r.hp <= 0 || !near(r, b.x, b.y, 9)) continue;
            if (b.hp >= 0) ArenaClient.send(Arena.HIT, Arena.CITY, b.kind == 0 ? 20 : b.kind == 1 ? 9 : 40, e.getKey());
            return true;
        }
        for (Thing t : people) {
            if (!near(t, b.x, b.y, 6)) continue;
            people.remove(t);
            cash.add(new Thing(t.x, t.y, 1, 0));
            crime(1);
            return true;
        }
        for (List<Thing> list : List.of(cars, police, gang, cops)) {
            for (Thing t : list) {
                if (near(t, b.x, b.y, 9)) {
                    t.hp--;
                    return true;
                }
            }
        }
        if (runner != null && near(runner, b.x, b.y, 11)) {
            runner.hp--;
            return true;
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
        if (online) {
            netTick();
            return;
        }
        if (talking) return;
        if (health <= 0) {
            if (heard > 0) Sounds.lose();
            heard = 0;
            return;
        }
        time++;
        if (health < heard) {
            if (health <= 0) Sounds.lose();
            else if (time % 4 == 0 || heard - health > 10) Sounds.hurt();
        }
        heard = health;
        if (wanted > 0 && time % 30 == 0 && police.stream().anyMatch(p -> near(p, px, py, 180))) Sounds.siren();
        if (cooldown > 0) cooldown--;
        drive();
        if (time % 12 == 0) {
            if (car != null && Math.abs(speed) > 1) Sounds.engine(Math.abs(speed));
            else if (car == null && (held(87, 265) || held(83, 264) || held(65, 263) || held(68, 262))) Sounds.step();
        }
        effects();
        if (held(32, 32)) shoot();
        for (Iterator<Thing> it = bullets.iterator(); it.hasNext(); ) {
            Thing b = it.next();
            boolean stop = false;
            for (int step = 0; step < 2 && !stop; step++) {
                b.x += Math.cos(b.angle) * 5;
                b.y += Math.sin(b.angle) * 5;
                stop = solid(b.x, b.y) || hitBy(b);
            }
            if (stop) puff(b.x, b.y, 4, 0);
            if (stop || --b.hp <= 0) {
                it.remove();
                if (b.kind == 2) explode(b.x, b.y);
            }
        }
        for (Thing t : people) wander(t, 0.7);
        if (car != null && Math.abs(speed) > 2) {
            if (people.removeIf(t -> near(t, px, py, 9))) crime(1);
            gang.removeIf(t -> t.kind == 0 && near(t, px, py, 10));
            cops.removeIf(t -> near(t, px, py, 10));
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
        gang.removeIf(t -> {
            if (t.hp > 0) return false;
            if (t.kind == 1) explode(t.x, t.y);
            return true;
        });
        if (car != null && car.hp <= 0) {
            car = null;
            speed = 0;
            explode(px, py);
        }
        cash.removeIf(t -> {
            if (!near(t, px, py, 12)) return false;
            money += 25;
            Sounds.pickup();
            return true;
        });
        pickups.removeIf(t -> {
            if (!near(t, px, py, 12)) return false;
            if (t.kind == 0) health = Math.min(100, health + 35); // аптечка
            else ammo[t.kind] += t.kind == 1 ? 60 : 5;
            Sounds.pickup();
            return true;
        });
        booms.removeIf(t -> --t.hp <= 0);
        for (Thing t : gang) {
            if (t.kind == 1) wander(t, 0.6); // чёрные машины катаются
            else if (near(t, px, py, 140)) {
                if (!near(t, px, py, 50)) follow(t, 1, false);
                if (near(t, px, py, 70) && time % 30 == 0) health -= 4;
            } else wander(t, 0.4);
        }
        updatePolice();
        if (runner != null) {
            follow(runner, near(runner, px, py, 260) ? 3.2 : 0.8, true);
            if (ammo[0] + ammo[1] + ammo[2] == 0) ammo[0] = 30;
            if (runner.hp <= 0) {
                explode(runner.x, runner.y);
                runner = null;
                nextStep();
                return;
            }
        }
        if (boss != null) { // лимузин удирает, пока цел, а раненый идёт на таран
            follow(boss, 2.4, boss.hp > 12);
            if (near(boss, px, py, 90) && time % 18 == 0) health -= 4;
            if (ammo[0] + ammo[1] + ammo[2] == 0) ammo[0] = 30;
            if (boss.hp <= 0) {
                explode(boss.x, boss.y);
                boss = null;
                nextStep();
                return;
            }
        }
        if (wanted > 0 && time % 300 == 0) wanted--;
        if (flash > 0) flash--;
        if (time % 20 == 0) for (List<Thing> l : List.of(cars, people, pickups)) keepNear(l);
        if (time % 100 == 0 && people.size() < 150) people.add(spot(1, random.nextInt(4)));
        if (time % 200 == 0) { // рядом всегда есть на чём уехать
            if (car == null && cars.stream().noneMatch(c -> near(c, px, py, 150))) {
                Thing c = spot(3, random.nextInt(4));
                for (int i = 0; i < 200 && (near(c, px, py, 60) || !near(c, px, py, 200)); i++) c = spot(3, c.kind);
                cars.add(c);
            }
            if (pickups.size() < 70) pickups.add(spot(1, random.nextInt(3)));
        }
        checkStep();
    }

    private void enterOrExit() {
        if (health <= 0 || talking) return;
        if (online) { // по сети у каждого своя машина: F садиться и выходить
            car = car == null ? new Thing(px, py, 3, 0) : null;
            speed = 0;
            Sounds.car();
            return;
        }
        if (car != null) {
            car.x = px;
            car.y = py;
            car.angle = angle;
            cars.add(car);
            car = null;
            speed = 0;
            Sounds.car();
            return;
        }
        for (Thing c : cars) {
            if (near(c, px, py, 24)) {
                car = c;
                cars.remove(c);
                px = car.x;
                py = car.y;
                angle = car.angle;
                Sounds.car();
                return;
            }
        }
    }

    private void paintGround(int camX, int camY) {
        int tide = time / 3;
        for (int y = 0; y < canvas.h; y++) {
            for (int x = 0; x < canvas.w; x++) {
                int wx = x + camX, wy = y + camY, tx = Math.floorDiv(wx, 32), ty = Math.floorDiv(wy, 32);
                int n = PixelCanvas.noise(wx, wy), c;
                int ground = CityMap.at(tx, ty);
                if (ground == 0) { // живая вода
                    int wave = PixelCanvas.noise((wx + tide) / 8, (wy + tide / 3) / 3);
                    c = wave > 235 ? 0xFF6FA8C8 : wave > 200 ? 0xFF2C6088 : 0xFF1E4A6E;
                }
                else if (ground == 5) { // мост: доски и перила по краям над водой
                    int lx = Math.floorMod(wx, 32), ly = Math.floorMod(wy, 32);
                    boolean rail = lx < 3 && CityMap.at(tx - 1, ty) == 0 || lx > 28 && CityMap.at(tx + 1, ty) == 0
                            || ly < 3 && CityMap.at(tx, ty - 1) == 0 || ly > 28 && CityMap.at(tx, ty + 1) == 0;
                    c = rail ? 0xFF4A3018 : (wy % 8 == 0 ? 0xFF6E4A28 : 0xFF9A6C3C) + (n % 3) * 0x020201;
                }
                else if (!road(tx, ty) && !(tx % 6 >= 2 && ty % 6 >= 2 && house(tx / 6, ty / 6))) { // природа острова
                    int kind = CityMap.at(Math.floorDiv(wx + n % 7 - 3, 32), Math.floorDiv(wy + n % 5 - 2, 32));
                    if (kind == 0 || kind == 5) kind = 1;
                    c = new int[] {0, 0xFF9C9278, 0xFF639A3E, 0xFF3C7032, 0xFFE4E8EE}[kind]
                            + (PixelCanvas.noise(wx / 3, wy / 3) % 9) * 0x010101;
                }
                else if (road(tx, ty)) {
                    int mx = Math.floorMod(wx, 192), my = Math.floorMod(wy, 192);
                    c = 0xFF45474E + (n % 7) * 0x010101;
                    if (mx >= 31 && mx <= 32 && my >= 64 && wy % 24 < 12) c = 0xFFE8C840;
                    if (my >= 31 && my <= 32 && mx >= 64 && wx % 24 < 12) c = 0xFFE8C840;
                    if (mx < 64 && (my >= 66 && my < 80) && mx % 10 < 5) c = 0xFFCFD0D4; // зебра
                    if (n == 3 && wx % 3 == 0) c = 0xFF2E3036; // трещинки
                    int hx = Math.floorMod(wx, 384) - 44, hy = Math.floorMod(wy, 384) - 118, hole = hx * hx + hy * hy;
                    if (hole < 64) c = hole > 40 || (hx + 8) % 4 == 0 ? 0xFF2A2C30 : 0xFF5A5C62; // люк
                } else { // тротуар
                    c = wx % 8 == 0 || wy % 8 == 0 ? 0xFF6E6C68 : 0xFF8C8982 + (n % 5) * 0x010101;
                    int bx = Math.floorMod(wx, 192), by = Math.floorMod(wy, 192);
                    if (bx == 64 || bx == 65 || by == 64 || by == 65 || bx >= 190 || by >= 190) c = 0xFFC4C2BA; // бордюр
                }
                canvas.data[y * canvas.w + x] = c;
            }
        }
    }

    /** Дома: стены тянутся к крыше, которая смещается от центра экрана, как в GTA 1. */
    private void paintBuildings(int camX, int camY) {
        for (int by = 0; by < N / 6; by++) {
            for (int bx = 0; bx < N / 6; bx++) {
                int x = bx * 192 + 72 - camX, y = by * 192 + 72 - camY, s = 112;
                if (x > canvas.w + 40 || y > canvas.h + 40 || x + s < -40 || y + s < -40 || !house(bx, by)) continue;
                int seed = PixelCanvas.noise(bx, by);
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
                int extra = seed % 4;
                if (extra == 1) { // бассейн
                    canvas.rect(rx + 58, ry + 60, 40, 30, 0xFFE8E4D8);
                    for (int j = 3; j < 27; j++) for (int i = 3; i < 37; i++) {
                        canvas.set(rx + 58 + i, ry + 60 + j,
                                PixelCanvas.noise((i + time / 4) / 4, j / 2) > 200 ? 0xFF9FE8FF : 0xFF30A8D8);
                    }
                } else if (extra == 2) { // вертолётная площадка
                    for (int j = -22; j <= 22; j++) for (int i = -22; i <= 22; i++) {
                        int d = i * i + j * j;
                        if (d <= 484) canvas.set(rx + 74 + i, ry + 74 + j, d > 400 ? 0xFFF0D040 : 0xFF404450);
                    }
                    canvas.rect(rx + 64, ry + 62, 5, 24, 0xFFF0F0F0);
                    canvas.rect(rx + 79, ry + 62, 5, 24, 0xFFF0F0F0);
                    canvas.rect(rx + 64, ry + 72, 20, 5, 0xFFF0F0F0);
                } else if (extra == 3) { // стеклянная крыша
                    for (int j = 0; j < 36; j++) for (int i = 0; i < 36; i++) {
                        canvas.set(rx + 56 + i, ry + 56 + j, i % 12 < 2 || j % 12 < 2 ? 0xFF303844
                                : (i + j) % 24 < 5 ? 0xFFC8F0FF : 0xFF5890B0);
                    }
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
        double sx = x * 2 - camX, sy = y * 2 - camY;
        if (sx < -60 || sy < -60 || sx > canvas.w + 60 || sy > canvas.h + 60) return;
        String[] art = CARS[c.kind == 1 && body == 0xFF202028 ? 2 : Math.floorMod(System.identityHashCode(c), 3)];
        canvas.shadow(sx + 5, sy + 6, a, art, 1.1);
        canvas.rotated(sx, sy, a, art, "kbhdglwnyr",
                new int[] {0xFF101010, body, PixelCanvas.shade(body, 1.3), PixelCanvas.shade(body, 0.62),
                        0xFF1C2C48, 0xFF9CC8F0, 0xFFF0F0F0, 0xFFB8BCC4, 0xFFFFF0A0, 0xFFE03030}, 1.1);
    }

    private void paintMan(Thing t, double x, double y, double a, int shirt, boolean walking, int camX, int camY) {
        double sx = x * 2 - camX, sy = y * 2 - camY;
        if (sx < -20 || sy < -20 || sx > canvas.w + 20 || sy > canvas.h + 20) return;
        int hash = Math.floorMod(System.identityHashCode(t), 4);
        String[] art = MEN[walking ? new int[] {1, 0, 2, 0}[(time / 3 + hash) % 4] : 0];
        int hair = new int[] {0xFF3A2414, 0xFF18181C, 0xFFC89838, 0xFF8A3820}[hash];
        canvas.shadow(sx + 3, sy + 4, a, art, 1.15);
        canvas.rotated(sx, sy, a, art, "bdhfs",
                new int[] {shirt, PixelCanvas.shade(shirt, 0.65), hair, 0xFFEBB890, 0xFF22242C}, 1.15);
    }

    /** Деревья, фонари и следы шин. */
    private void paintProps(int camX, int camY) {
        for (int ty = Math.floorDiv(camY, 32) - 1; ty <= (camY + canvas.h) / 32 + 1; ty++) { // деревья в лесу
            for (int tx = Math.floorDiv(camX, 32) - 1; tx <= (camX + canvas.w) / 32 + 1; tx++) {
                int n = PixelCanvas.noise(tx + 7, ty + 3);
                if (CityMap.at(tx, ty) != 3 || tx % 6 < 2 || ty % 6 < 2 || n % 3 != 0) continue;
                int x = tx * 32 + 8 + n % 17 - camX, y = ty * 32 + 8 + n / 3 % 17 - camY;
                blob(x + 4, y + 5, 10, 0xFF24441E);
                blob(x, y, 10, 0xFF2F6B2C);
                blob(x - 3, y - 3, 5, 0xFF478A38);
            }
        }
        for (Thing t : skids) {
            double nx = -Math.sin(t.angle) * 8, ny = Math.cos(t.angle) * 8;
            for (int side = -1; side <= 1; side += 2) {
                blob(t.x * 2 - camX + nx * side, t.y * 2 - camY + ny * side, 2, 0xFF25262B);
            }
        }
        for (int gy = Math.floorDiv(camY, 192); gy <= (camY + canvas.h) / 192; gy++) {
            for (int gx = Math.floorDiv(camX, 192); gx <= (camX + canvas.w) / 192; gx++) {
                if (!road(gx * 6 + 1, gy * 6 + 1)) continue;
                for (int corner = 0; corner < 2; corner++) { // фонари на углах квартала
                    int x = gx * 192 + (corner == 0 ? 68 : 188) - camX, y = gy * 192 + (corner == 0 ? 68 : 188) - camY;
                    canvas.darken(x + 3, y + 3, 16, 4);
                    blob(x, y, 4, 0xFF282A30);
                    blob(x, y, 2, 0xFFFFE890);
                }
            }
        }
    }

    private void paintPuffs(int camX, int camY) {
        for (Thing t : puffs) {
            double x = t.x * 2 - camX, y = t.y * 2 - camY;
            if (t.kind == 0) blob(x, y, t.hp > 7 ? 2 : 1, t.hp > 9 ? 0xFFFFF0A0 : 0xFFFF8020);
            else canvas.smoke((int) x, (int) y, 3 + (28 - t.hp) / 4);
        }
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
        paintProps(camX, camY);
        int[] paint = {0xFF3A70D0, 0xFF3C9A58, 0xFFD0A030, 0xFF8A8E98};
        if (goalX >= 0 && "GDTL".indexOf(kind()) >= 0) {
            for (int r = 24 + time % 8; r > 0; r -= 8) {
                for (int i = 0; i < 90; i++) {
                    blob(goalX * 2 - camX + Math.cos(i * 0.07) * r, goalY * 2 - camY + Math.sin(i * 0.07) * r, 1, 0xFFFFE040);
                }
            }
        }
        for (Thing t : cash) canvas.rect((int) t.x * 2 - camX - 6, (int) t.y * 2 - camY - 4, 12, 8, 0xFF40D060);
        for (Thing t : pickups) {
            canvas.rect((int) t.x * 2 - camX - 7, (int) t.y * 2 - camY - 7, 14, 14, 0xFF303440);
            canvas.rect((int) t.x * 2 - camX - 5, (int) t.y * 2 - camY - 2, 10, 4, t.kind == 0 ? 0xFFE03030 : t.kind == 1 ? 0xFF40C0FF : 0xFFFF8020);
        }
        for (Thing t : people) paintMan(t, t.x, t.y, t.angle, paint[t.kind], true, camX, camY);
        for (Thing t : gang) {
            if (t.kind == 1) paintCar(t, t.x, t.y, t.angle, 0xFF202028, 0xFF303040, camX, camY);
            else paintMan(t, t.x, t.y, t.angle, 0xFF9038C0, true, camX, camY);
        }
        for (Thing c : cops) paintMan(c, c.x, c.y, c.angle, 0xFF2040A0, true, camX, camY);
        for (Thing c : cars) paintCar(c, c.x, c.y, c.angle, paint[c.kind], paint[c.kind], camX, camY);
        if (runner != null) paintCar(runner, runner.x, runner.y, runner.angle, 0xFFE8E8D0, 0xFFB0B090, camX, camY);
        for (Thing p : police) {
            paintCar(p, p.x, p.y, p.angle, 0xFFF0F0F0, 0, camX, camY);
            boolean red = time % 10 < 5; // мигалка
            double nx = -Math.sin(p.angle) * 4, ny = Math.cos(p.angle) * 4;
            blob(p.x * 2 - camX + nx, p.y * 2 - camY + ny, 4, red ? 0xFFFF3030 : 0xFF701818);
            blob(p.x * 2 - camX - nx, p.y * 2 - camY - ny, 4, red ? 0xFF182070 : 0xFF3060FF);
        }
        if (boss != null) {
            canvas.shadow(boss.x * 2 - camX + 6, boss.y * 2 - camY + 8, boss.angle, CARS[0], 1.7);
            canvas.rotated(boss.x * 2 - camX, boss.y * 2 - camY, boss.angle, CARS[0], "kbhdglwnyr",
                    new int[] {0xFF101010, 0xFF18141C, 0xFF38304A, 0xFF0C0A10, 0xFF5020A0, 0xFFB890F0, 0xFFD0A020,
                            0xFFD0A020, 0xFFFFF0A0, 0xFFE03030}, 1.7);
        }
        if (car != null) paintCar(car, px, py, angle, 0xFFD03A3A, 0xFFD03A3A, camX, camY);
        else {
            boolean moving = held(87, 265) || held(83, 264) || held(65, 263) || held(68, 262);
            paintMan(hero, px, py, angle, 0xFFD03A3A, moving, camX, camY);
        }
        if (cooldown > (gun == 0 ? 3 : gun == 1 ? 0 : 10)) { // вспышка выстрела
            double x = px * 2 - camX + Math.cos(angle) * 18, y = py * 2 - camY + Math.sin(angle) * 18;
            blob(x, y, 5, 0xFFFFB030);
            blob(x, y, 2, 0xFFFFFFE0);
        }
        for (Thing b : ghosts) blob(b.x * 2 - camX, b.y * 2 - camY, b.kind == 2 ? 5 : 2, 0xFFFFB060);
        for (Thing b : bullets) blob(b.x * 2 - camX, b.y * 2 - camY, b.kind == 2 ? 5 : 2, 0xFFFFFF80);
        for (Thing t : booms) {
            int r = (13 - t.hp) * 6;
            for (int j = -r; j <= r; j++) for (int i = -r; i <= r; i++) {
                int d = i * i + j * j, n = PixelCanvas.noise(i + time, j);
                if (d < r * r && n > 60) canvas.set((int) t.x * 2 - camX + i, (int) t.y * 2 - camY + j,
                        d < r * r / 4 ? 0xFFFFF0A0 : n > 160 ? 0xFFFF9020 : 0xFFD04018);
            }
        }
        for (Thing r : rivals.values()) {
            if (r.hp <= 0) continue;
            if ((r.kind & Arena.CAR) != 0) paintCar(r, r.x, r.y, r.angle, 0xFFE07820, 0xFFE07820, camX, camY);
            else paintMan(r, r.x, r.y, r.angle, 0xFFE07820, (r.kind & Arena.MOVING) != 0, camX, camY);
        }
        paintPuffs(camX, camY);
        paintBuildings(camX, camY);
        Thing mark = boss != null ? boss : runner != null ? runner : gang.isEmpty() ? null : gang.get(0);
        double gx = mark != null ? mark.x : goalX, gy = mark != null ? mark.y : goalY;
        if (gx >= 0) {
            double a = Math.atan2(gy - py, gx - px);
            for (int i = 0; i < 5; i++) blob(VW + Math.cos(a) * (46 + i * 3), VH + Math.sin(a) * (46 + i * 3), 5 - i, 0xFFFFE040);
        }
        // карта в углу: ты белый, цель жёлтая, полиция синяя
        int mapX = canvas.w - 104, mapY = canvas.h - 104;
        canvas.rect(mapX - 2, mapY - 2, 100, 100, 0xFF101014);
        int zoom = N / 96; // одна точка мини-карты = несколько клеток
        for (int y = 0; y < 96; y++) for (int x = 0; x < 96; x++) {
            int k = CityMap.at(x * zoom + 1, y * zoom + 1);
            canvas.set(mapX + x, mapY + y, new int[] {0xFF1E4A6E, 0xFF9C9278, 0xFF639A3E, 0xFF3C7032, 0xFFE4E8EE, 0xFFC87828}[k]);
        }
        if (online) for (Thing r : rivals.values()) if (r.hp > 0) blob(mapX + r.x / (T * zoom), mapY + r.y / (T * zoom), 2, 0xFFFF3030);
        for (Thing p : police) blob(mapX + p.x / (T * zoom), mapY + p.y / (T * zoom), 2, 0xFF3060FF);
        if (gx >= 0) blob(mapX + gx / (T * zoom), mapY + gy / (T * zoom), 3, 0xFFFFE040);
        blob(mapX + px / (T * zoom), mapY + py / (T * zoom), 2, 0xFFFFFFFF);
        if (flash > 0) canvas.rect(0, 0, canvas.w, 6, 0xFFC02020);
        // панели интерфейса
        canvas.darken(0, 0, 150, 42);
        canvas.darken(0, canvas.h - 26, 230, 26);
        canvas.rect(8, 6, 104, 10, 0xFF101014);
        canvas.rect(10, 8, Math.max(0, health), 6, health > 50 ? 0xFF48C850 : health > 25 ? 0xFFF0B030 : 0xFFE03030);
        if (talking) {
            canvas.rect(0, canvas.h - 136, canvas.w, 136, 0xFF101420);
            canvas.rect(0, canvas.h - 136, canvas.w, 3, 0xFFFFD040);
            String who = mission >= STORY.length ? "Дядя Жора" : STORY[mission][0];
            portrait(who, 10, canvas.h - 120);
        }
        canvas.draw(g, ox, oy, VW, VH);
        g.drawString(font, "★".repeat(wanted), ox + 60, oy + 3, 0xFFFFD040);
        g.drawString(font, GUNS[gun] + ": " + ammo[gun] + " (Q)", ox + 3, oy + VH - 11, 0xFFFFFF);
        if (online) g.drawString(font, scores(), ox + 3, oy + 14, 0xFFFFE040);
        else if (mission < STORY.length && !talking) g.drawString(font, task(), ox + 3, oy + 14, 0xFFFFE040);
        if (boss != null) g.drawString(font, "Дон: " + boss.hp, ox + VW - 50, oy + 3, 0xFFFF6060);
        if (runner != null) g.drawString(font, "Беглец: " + runner.hp, ox + VW - 66, oy + 3, 0xFFFF6060);
        if (talking) {
            boolean end = mission >= STORY.length;
            var lines = font.split(Component.literal(end ? END : STORY[mission][2]), VW - 60);
            int y = oy + VH - 66;
            String head = end ? "Финал" : (mission + 1) + "/" + STORY.length + " «" + STORY[mission][1] + "». " + STORY[mission][0];
            g.drawString(font, head, ox + 50, y + 4, 0xFFFFD040);
            for (int i = 0; i < Math.min(5, lines.size()); i++) {
                g.drawString(font, lines.get(i), ox + 50, y + 15 + i * 9, 0xFFFFFF);
            }
            g.drawString(font, "Enter ▶", ox + VW - 46, oy + VH - 10, 0xFF80FF80);
        }
        String status = (health <= 0 ? (busted ? "Арестован!" : "Потрачено!") + " Enter — заново  " : "F машина, пробел огонь  ") + "Деньги: " + money;
        if (online) status = health <= 0 ? "Тебя убили! Enter — возродиться" : "F машина, пробел огонь, Q оружие";
        g.drawCenteredString(font, status, left + W / 2, top + H - 34, 0xFFFFFF);
        if (!online) button(g, mx, my, left + 8, top + H - 20, 70, 16, "Заново", this::restart);
        if (!online && health <= 0) button(g, mx, my, left + 88, top + H - 20, 80, 16, "Поделиться",
                () -> com.craftphone.Net.send(com.craftphone.Net.POST, 0, null, "Заработал в Городе: " + money));
        button(g, mx, my, left + W - 120, top + H - 20, 112, 16, online ? "Выйти из сети" : "Мультиплеер", this::toggleOnline);
    }

    /** Портрет собеседника 16×18, нарисованный крупными пикселями. */
    private void portrait(String who, int x, int y) {
        int skin = 0xFFEBB890, hair = 0xFF5A5A60, shirt = 0xFF4A7040;
        if (who.equals("Лиза")) { hair = 0xFFC85028; shirt = 0xFF803060; }
        else if (who.equals("Дон Крипер")) { skin = 0xFF70B858; hair = 0xFF2A6A2C; shirt = 0xFF301848; }
        else if (who.startsWith("Барыга")) { hair = 0xFF18181C; shirt = 0xFF906820; }
        else if (who.equals("Аноним")) { skin = 0xFF303038; hair = 0xFF18181C; shirt = 0xFF18181C; }
        else if (who.equals("Брат") || who.equals("Беглец")) { hair = 0xFF3A2414; shirt = 0xFFD07020; }
        canvas.rect(x, y, 76, 100, 0xFFFFD040);
        canvas.rect(x + 3, y + 3, 70, 94, 0xFF283050);
        canvas.rect(x + 10, y + 70, 56, 27, shirt);
        canvas.rect(x + 30, y + 62, 16, 14, PixelCanvas.shade(skin, 0.8));
        canvas.rect(x + 20, y + 22, 36, 44, skin);
        canvas.rect(x + 16, y + 14, 44, 16, hair);
        canvas.rect(x + 16, y + 30, 6, who.equals("Лиза") ? 46 : 14, hair);
        canvas.rect(x + 54, y + 30, 6, who.equals("Лиза") ? 46 : 14, hair);
        boolean blink = time % 60 < 3;
        for (int eye = 0; eye < 2; eye++) {
            canvas.rect(x + 26 + eye * 16, y + 38, 8, blink ? 2 : 6, 0xFFF4F4F4);
            canvas.rect(x + 29 + eye * 16, y + 38, 3, blink ? 2 : 6, who.equals("Аноним") ? 0xFFE03030 : 0xFF182030);
        }
        canvas.rect(x + 36, y + 46, 4, 8, PixelCanvas.shade(skin, 0.75));
        canvas.rect(x + 30, y + 58, 16, 3, 0xFF7A2828);
        if (who.equals("Дядя Жора")) canvas.rect(x + 26, y + 54, 24, 4, 0xFF8A8A90); // усы
    }

    private String task() {
        char kind = kind();
        String count = need() > 1 ? " " + done + "/" + need() : "";
        return switch (kind) {
            case 'G' -> "Доберись до метки" + count;
            case 'D' -> "Доедь на машине" + count;
            case 'T' -> "Успей: " + timer / 20 + " с" + count;
            case 'K' -> "Убери банду: " + gang.size();
            case 'W' -> "Взорви чёрные машины: " + gang.size();
            case 'S' -> "Продержись: " + timer / 20 + " с";
            case 'L' -> "Уйди на явку";
            case 'C' -> "Догони и останови беглеца";
            default -> "Взорви лимузин Дона";
        };
    }

    @Override
    public void removed() {
        if (online) toggleOnline();
        if (mission < STORY.length) save();
        canvas.close();
        super.removed();
    }

    @Override
    public boolean keyPressed(int key, int scan, int mods) {
        if (key == 257 || key == 335) {
            if (online) {
                if (health <= 0) ArenaClient.send(Arena.RESPAWN, Arena.CITY, 0, 0);
            } else if (health <= 0) spawn();
            else talking = false;
        } else if (key == 70) enterOrExit();
        else if (key == 81) gun = (gun + 1) % GUNS.length;
        else return super.keyPressed(key, scan, mods);
        return true;
    }

    // ---------- мультиплеер: свободная охота на острове ----------

    private void toggleOnline() {
        online = !online;
        rivals.clear();
        heardShots.clear();
        if (!online) {
            ArenaClient.leave(Arena.CITY);
            spawn();
            return;
        }
        ArenaClient.join(Arena.CITY);
        life = -1;
        talking = false;
        wanted = 0;
        car = boss = runner = null;
        goalX = goalY = -1000;
        for (List<Thing> l : List.of(cars, police, people, gang, cops, bullets, cash, pickups, booms, puffs, skids)) l.clear();
    }

    private void netTick() {
        Arena.State s = ArenaClient.state(Arena.CITY);
        Arena.Player me = ArenaClient.me(s);
        if (me == null) return;
        if (me.life() != life) { // появление: восемь разных точек острова
            life = me.life();
            int[] at = ROADS.get(Math.min(ROADS.size() - 1, (me.spawn() % 8) * 170)); // рядом друг с другом
            px = at[0] * T + 8;
            py = at[1] * T + 8;
            health = heard = 100;
            speed = 0;
            car = null;
            ammo[0] = 150;
            ammo[1] = 200;
            ammo[2] = 8;
        }
        if (me.hp() < health) {
            flash = 3;
            if (me.hp() > 0) Sounds.hurt();
            else Sounds.lose();
        }
        health = me.hp();
        time++;
        if (cooldown > 0) cooldown--;
        if (flash > 0) flash--;
        boolean moving = false;
        if (health > 0) {
            double x = px, y = py;
            drive();
            moving = x != px || y != py;
            if (held(32, 32)) shoot();
        } else car = null;
        effects();
        booms.removeIf(t -> --t.hp <= 0);
        rivals.keySet().removeIf(id -> s.players().stream().noneMatch(p -> p.id() == id));
        for (Arena.Player p : s.players()) {
            if (p.id() == s.me() || p.x() == 0 && p.y() == 0) continue;
            Thing r = rivals.computeIfAbsent(p.id(), id -> new Thing(p.x(), p.y(), 100, 0));
            boolean jump = Math.hypot(p.x() - r.x, p.y() - r.y) > 80;
            r.x = jump ? p.x() : r.x + (p.x() - r.x) * 0.6;
            r.y = jump ? p.y() : r.y + (p.y() - r.y) * 0.6;
            r.angle = p.angle();
            r.hp = p.hp();
            r.kind = p.flags();
            Integer before = heardShots.put(p.id(), p.shots());
            if (before != null && p.shots() != before) { // чужие пули только рисуются, урон шлёт стрелок
                Thing b = new Thing(r.x, r.y, 18, p.flags() & Arena.WEAPON);
                b.angle = p.angle();
                ghosts.add(b);
                if (near(r, px, py, 250)) Sounds.shot(b.kind == 0 ? 0 : b.kind == 1 ? 2 : 4);
            }
        }
        for (List<Thing> list : List.of(bullets, ghosts)) {
            for (Iterator<Thing> it = list.iterator(); it.hasNext(); ) {
                Thing b = it.next();
                boolean stop = false;
                for (int i = 0; i < 2 && !stop; i++) {
                    b.x += Math.cos(b.angle) * 5;
                    b.y += Math.sin(b.angle) * 5;
                    stop = solid(b.x, b.y) || list == bullets && hitBy(b);
                }
                if (stop) puff(b.x, b.y, 4, 0);
                if (stop || --b.hp <= 0) {
                    it.remove();
                    if (b.kind == 2) {
                        if (list == bullets) explode(b.x, b.y);
                        else booms.add(new Thing(b.x, b.y, 12, 0));
                    }
                }
            }
        }
        if (car != null && Math.abs(speed) > 2 && time % 4 == 0) { // наезд
            rivals.forEach((id, r) -> {
                if (r.hp > 0 && near(r, px, py, 12)) ArenaClient.send(Arena.HIT, Arena.CITY, 50, id);
            });
        }
        if (++beat % 2 == 0) {
            int flags = gun & Arena.WEAPON | (car != null ? Arena.CAR : 0) | (moving ? Arena.MOVING : 0);
            ArenaClient.position(Arena.CITY, px, py, angle, flags, shots);
        }
    }

    private String scores() {
        Arena.State s = ArenaClient.state(Arena.CITY);
        if (s == null) return "Подключение...";
        StringBuilder out = new StringBuilder("Игроков " + s.players().size() + " ·");
        s.players().stream().sorted((a, b) -> b.score() - a.score()).limit(3)
                .forEach(p -> out.append(' ').append(p.name()).append(' ').append(p.score()));
        return out.toString();
    }
}
