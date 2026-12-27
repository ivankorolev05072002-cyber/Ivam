package com.craftphone.client;

import com.mojang.blaze3d.platform.InputConstants;
import com.mojang.math.Axis;
import java.util.*;
import net.minecraft.client.gui.GuiGraphics;

/** Город сверху: пешком или на машине, доставки и полиция. */
public class CityScreen extends GameScreen {
    private static final int T = 16, N = 48, VW = 288, VH = 164;
    private final Random random = new Random();
    private final List<double[]> cars = new ArrayList<>(); // x, y, угол
    private final List<double[]> police = new ArrayList<>();
    private double px, py, angle, speed, goalX, goalY;
    private boolean driving, over;
    private int money;

    public CityScreen() {
        super("Город", 300, 230);
        restart();
    }

    @Override
    protected void restart() {
        px = 6 * T + 8;
        py = 6 * T + 8;
        angle = speed = 0;
        money = 0;
        driving = over = false;
        police.clear();
        cars.clear();
        cars.add(new double[] {px + 30, py, 0});
        for (int i = 0; i < 14; i++) cars.add(spot());
        goal();
    }

    private static boolean road(int x, int y) { return x % 6 < 2 || y % 6 < 2; }

    private static boolean solid(double x, double y) {
        return x < 0 || y < 0 || x >= N * T || y >= N * T || !road((int) x / T, (int) y / T);
    }

    private double[] spot() {
        int x, y;
        do {
            x = random.nextInt(N);
            y = random.nextInt(N);
        } while (!road(x, y));
        return new double[] {x * T + 8, y * T + 8, random.nextInt(4) * Math.PI / 2};
    }

    private void goal() {
        double[] s = spot();
        goalX = s[0];
        goalY = s[1];
    }

    private boolean down(int key) {
        return InputConstants.isKeyDown(minecraft.getWindow().getWindow(), key);
    }

    @Override
    public void tick() {
        if (over) return;
        boolean up = down(87) || down(265), back = down(83) || down(264);
        boolean l = down(65) || down(263), r = down(68) || down(262);
        double nx, ny;
        if (driving) {
            speed = Math.max(-2, Math.min(6, speed + (up ? 0.3 : 0) - (back ? 0.4 : 0))) * 0.97;
            if (l) angle -= 0.14 * Math.min(1, Math.abs(speed) / 2);
            if (r) angle += 0.14 * Math.min(1, Math.abs(speed) / 2);
            nx = px + Math.cos(angle) * speed;
            ny = py + Math.sin(angle) * speed;
        } else {
            nx = px + (r ? 2 : 0) - (l ? 2 : 0);
            ny = py + (back ? 2 : 0) - (up ? 2 : 0);
        }
        if (!solid(nx, py)) px = nx; else speed *= 0.5;
        if (!solid(px, ny)) py = ny; else speed *= 0.5;
        if (Math.hypot(px - goalX, py - goalY) < 14) {
            money += 100;
            goal();
            if (police.size() < 3) police.add(spot());
        }
        for (double[] p : police) {
            double best = 1e9, bx = p[0], by = p[1];
            for (int d = 0; d < 4; d++) { // полиция едет по дорогам в твою сторону
                double a = d * Math.PI / 2, x = p[0] + Math.cos(a) * 2.5, y = p[1] + Math.sin(a) * 2.5;
                double dist = Math.hypot(x - px, y - py);
                if (!solid(x, y) && dist < best) {
                    best = dist;
                    bx = x;
                    by = y;
                    p[2] = a;
                }
            }
            p[0] = bx;
            p[1] = by;
            if (Math.hypot(p[0] - px, p[1] - py) < 10) over = true;
        }
    }

    private void enterOrExit() {
        if (over) return;
        if (driving) {
            driving = false;
            cars.add(new double[] {px, py, angle});
            speed = 0;
            return;
        }
        for (double[] c : cars) {
            if (Math.hypot(c[0] - px, c[1] - py) < 24) {
                px = c[0];
                py = c[1];
                angle = c[2];
                cars.remove(c);
                driving = true;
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
        int gx = ox + (int) goalX - camX, gy = oy + (int) goalY - camY;
        g.fill(gx - 6, gy - 6, gx + 6, gy + 6, 0xFFFFE040);
        for (double[] c : cars) car(g, ox + c[0] - camX, oy + c[1] - camY, c[2], 0xFF3A70D0);
        for (double[] p : police) car(g, ox + p[0] - camX, oy + p[1] - camY, p[2], 0xFFF0F0F0);
        if (driving) car(g, ox + VW / 2.0, oy + VH / 2.0, angle, 0xFFD03A3A);
        else g.fill(ox + VW / 2 - 3, oy + VH / 2 - 3, ox + VW / 2 + 3, oy + VH / 2 + 3, 0xFFFFB090);
        // стрелка к цели
        double a = Math.atan2(goalY - py, goalX - px);
        int ax = ox + VW / 2 + (int) (Math.cos(a) * 24), ay = oy + VH / 2 + (int) (Math.sin(a) * 24);
        g.fill(ax - 2, ay - 2, ax + 2, ay + 2, 0xFFFFE040);
        g.disableScissor();
        String status = (over ? "Арестован! " : driving ? "F — выйти  " : "F — сесть в машину  ") + "Деньги: " + money;
        footer(g, mx, my, status, over ? "Заработал в Городе: " + money : null);
    }

    private void car(GuiGraphics g, double x, double y, double a, int color) {
        g.pose().pushPose();
        g.pose().translate(x, y, 0);
        g.pose().mulPose(Axis.ZP.rotation((float) a));
        g.fill(-9, -5, 9, 5, color);
        g.fill(2, -4, 5, 4, 0xFF101828);
        g.pose().popPose();
    }

    @Override
    public boolean keyPressed(int key, int scan, int mods) {
        if (key == 70) {
            enterOrExit();
            return true;
        }
        return direction(key) >= 0 || super.keyPressed(key, scan, mods);
    }
}
