package com.craftphone.client;

import com.mojang.math.Axis;
import java.util.*;
import net.minecraft.client.gui.GuiGraphics;

/** Город: пешком и на машине, оружие, люди, деньги, взрывы и полиция. */
public class CityScreen extends ArcadeScreen {
    private static final int T = 16, N = 48, VW = 288, VH = 164;
    private static final String[] GUNS = {"Пистолет", "Автомат", "Ракетница"};

    private static final class Thing { // машина, человек, пуля, деньги, оружие или взрыв
        double x, y, angle;
        int hp, kind;
        Thing(double x, double y, int hp, int kind) { this.x = x; this.y = y; this.hp = hp; this.kind = kind; }
    }

    private final Random random = new Random();
    private final List<Thing> cars = new ArrayList<>(), police = new ArrayList<>(), people = new ArrayList<>();
    private final List<Thing> bullets = new ArrayList<>(), cash = new ArrayList<>(), pickups = new ArrayList<>();
    private final List<Thing> booms = new ArrayList<>();
    private final int[] ammo = new int[3];
    private Thing car; // машина, в которой сидим, или null
    private double px, py, angle, speed, goalX, goalY;
    private int gun, money, health, wanted, cooldown, time;

    public CityScreen() {
        super("Город", 300, 230);
        restart();
    }

    @Override
    protected void restart() {
        px = py = 6 * T + 8;
        angle = speed = 0;
        money = wanted = cooldown = gun = time = 0;
        health = 100;
        car = null;
        ammo[0] = 40;
        ammo[1] = ammo[2] = 0;
        cars.clear();
        police.clear();
        people.clear();
        bullets.clear();
        cash.clear();
        pickups.clear();
        booms.clear();
        cars.add(new Thing(px + 30, py, 3, 0));
        for (int i = 0; i < 18; i++) cars.add(spot(3, 0));
        for (int i = 0; i < 40; i++) people.add(spot(1, 0));
        for (int i = 0; i < 10; i++) pickups.add(spot(1, 1 + i % 2));
        goal();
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

    private void goal() {
        Thing t = spot(1, 0);
        goalX = t.x;
        goalY = t.y;
    }

    private static boolean near(Thing t, double x, double y, double range) {
        return Math.hypot(t.x - x, t.y - y) < range;
    }

    private void shoot() {
        if (health <= 0 || cooldown > 0 || ammo[gun] <= 0) return;
        ammo[gun]--;
        cooldown = gun == 0 ? 6 : gun == 1 ? 2 : 14;
        Thing b = new Thing(px, py, 18, gun);
        b.angle = angle;
        bullets.add(b);
    }

    private void explode(double x, double y) {
        booms.add(new Thing(x, y, 12, 0));
        people.removeIf(t -> {
            if (!near(t, x, y, 30)) return false;
            cash.add(new Thing(t.x, t.y, 1, 0));
            return true;
        });
        for (List<Thing> list : List.of(cars, police)) {
            for (Thing t : list) if (near(t, x, y, 30)) t.hp -= 2;
        }
        if (Math.hypot(px - x, py - y) < 30) health -= 25;
    }

    private void crime(int stars) {
        wanted = Math.min(5, wanted + stars);
    }

    private boolean hitBy(Thing b) {
        for (Thing t : people) {
            if (!near(t, b.x, b.y, 6)) continue;
            people.remove(t);
            cash.add(new Thing(t.x, t.y, 1, 0));
            crime(1);
            return true;
        }
        for (List<Thing> list : List.of(cars, police)) {
            for (Thing t : list) {
                if (near(t, b.x, b.y, 9)) {
                    t.hp--;
                    return true;
                }
            }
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
            if (dx != 0 || dy != 0) angle = Math.atan2(dy, dx); // стреляем туда, куда идём
            nx += dx;
            ny += dy;
        }
        if (!solid(nx, py)) px = nx; else speed *= 0.5;
        if (!solid(px, ny)) py = ny; else speed *= 0.5;
    }

    @Override
    public void tick() {
        if (health <= 0) return;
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
        for (Thing t : people) { // пешеходы гуляют по дорогам
            double x = t.x + Math.cos(t.angle) * 0.7, y = t.y + Math.sin(t.angle) * 0.7;
            if (solid(x, y) || random.nextInt(60) == 0) t.angle = random.nextInt(4) * Math.PI / 2;
            else {
                t.x = x;
                t.y = y;
            }
        }
        if (car != null && Math.abs(speed) > 2 && people.removeIf(t -> near(t, px, py, 9))) crime(1);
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
        if (car != null && car.hp <= 0) { // взорвали нашу машину
            double x = px, y = py;
            car = null;
            explode(x, y);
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
        if (Math.hypot(px - goalX, py - goalY) < 14) {
            money += 100;
            ammo[0] += 15;
            goal();
        }
        if (police.size() < wanted && time % 40 == 0) {
            Thing cop = spot(4, 0);
            if (!near(cop, px, py, 120)) police.add(cop);
        }
        for (Thing p : police) chase(p);
        time++;
        if (time % 200 == 0 && people.size() < 40) people.add(spot(1, 0));
        if (time % 300 == 0 && wanted > 0) wanted--; // розыск понемногу спадает
    }

    private void chase(Thing p) {
        double best = 1e9, bx = p.x, by = p.y;
        for (int d = 0; d < 4; d++) {
            double a = d * Math.PI / 2, x = p.x + Math.cos(a) * 2.5, y = p.y + Math.sin(a) * 2.5;
            double dist = Math.hypot(x - px, y - py);
            if (!solid(x, y) && dist < best) {
                best = dist;
                bx = x;
                by = y;
                p.angle = a;
            }
        }
        p.x = bx;
        p.y = by;
        if (near(p, px, py, 60) && time % 25 == 0) health -= 4;
    }

    private void enterOrExit() {
        if (health <= 0) return;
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

    @Override
    protected void content(GuiGraphics g, int mx, int my) {
        int ox = left + 6, oy = top + 22;
        int camX = (int) px - VW / 2, camY = (int) py - VH / 2;
        g.enableScissor(ox, oy, ox + VW, oy + VH);
        g.fill(ox, oy, ox + VW, oy + VH, 0xFF23303A);
        for (int y = Math.floorDiv(camY, T); y <= (camY + VH) / T; y++) {
            for (int x = Math.floorDiv(camX, T); x <= (camX + VW) / T; x++) {
                if (x < 0 || y < 0 || x >= N || y >= N) continue;
                int sx = ox + x * T - camX, sy = oy + y * T - camY;
                if (road(x, y)) g.fill(sx, sy, sx + T, sy + T, 0xFF4A4D55);
                else g.fill(sx + 1, sy + 1, sx + T - 1, sy + T - 1, (x / 6 + y / 6) % 3 == 0 ? 0xFF8A6A50 : 0xFF6A7080);
            }
        }
        int dx = ox - camX, dy = oy - camY;
        box(g, dx + goalX, dy + goalY, 6, 0x90FFE040);
        for (Thing t : cash) box(g, dx + t.x, dy + t.y, 3, 0xFF40D060);
        for (Thing t : pickups) box(g, dx + t.x, dy + t.y, 4, t.kind == 1 ? 0xFF40C0FF : 0xFFFF8020);
        for (Thing t : people) box(g, dx + t.x, dy + t.y, 2, 0xFFE0C090);
        for (Thing c : cars) drawCar(g, dx + c.x, dy + c.y, c.angle, 0xFF3A70D0);
        for (Thing p : police) drawCar(g, dx + p.x, dy + p.y, p.angle, 0xFFF0F0F0);
        if (car != null) drawCar(g, dx + px, dy + py, angle, 0xFFD03A3A);
        else box(g, dx + px, dy + py, 3, 0xFFFF5050);
        for (Thing b : bullets) box(g, dx + b.x, dy + b.y, b.kind == 2 ? 3 : 1, 0xFFFFFF80);
        for (Thing t : booms) {
            int r = (13 - t.hp) * 3;
            box(g, dx + t.x, dy + t.y, r, 0x90FF6020);
            box(g, dx + t.x, dy + t.y, r / 2, 0xC0FFE060);
        }
        double a = Math.atan2(goalY - py, goalX - px);
        box(g, ox + VW / 2 + Math.cos(a) * 24, oy + VH / 2 + Math.sin(a) * 24, 2, 0xFFFFE040);
        g.drawString(font, "♥ " + Math.max(0, health) + "  " + "★".repeat(wanted), ox + 3, oy + 3, 0xFFFF80);
        g.drawString(font, GUNS[gun] + ": " + ammo[gun] + " (Q)", ox + 3, oy + VH - 11, 0xFFFFFF);
        g.disableScissor();
        String status = (health <= 0 ? "Игра окончена! " : "F машина, пробел огонь  ") + "Деньги: " + money;
        footer(g, mx, my, status, health <= 0 ? "Заработал в Городе: " + money : null);
    }

    private void box(GuiGraphics g, double x, double y, int r, int color) {
        g.fill((int) x - r, (int) y - r, (int) x + r, (int) y + r, color);
    }

    private void drawCar(GuiGraphics g, double x, double y, double a, int color) {
        g.pose().pushPose();
        g.pose().translate(x, y, 0);
        g.pose().mulPose(Axis.ZP.rotation((float) a));
        g.fill(-9, -5, 9, 5, color);
        g.fill(2, -4, 5, 4, 0xFF101828);
        g.pose().popPose();
    }

    @Override
    public boolean keyPressed(int key, int scan, int mods) {
        if (key == 70) enterOrExit();
        else if (key == 81) gun = (gun + 1) % GUNS.length;
        else return super.keyPressed(key, scan, mods);
        return true;
    }
}
