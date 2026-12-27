package com.craftphone.client;

import java.util.*;
import net.minecraft.client.gui.GuiGraphics;

/** Прыгун: беги по платформам, собирай монеты и не падай. */
public class JumperScreen extends ArcadeScreen {
    private static final int SW = 288, SH = 164;
    private final Random random = new Random();
    private final List<int[]> floors = new ArrayList<>(); // x, y, ширина, монета (1 есть)
    private double y, fall;
    private int coins, distance;
    private boolean ground, over;

    public JumperScreen() {
        super("Прыгун", 300, 230);
        restart();
    }

    @Override
    protected void restart() {
        floors.clear();
        floors.add(new int[] {0, 130, 200, 0});
        y = 100;
        fall = 0;
        coins = distance = 0;
        ground = over = false;
    }

    @Override
    public void tick() {
        if (over) return;
        int speed = 3 + Math.min(3, distance / 600);
        distance++;
        for (int[] f : floors) f[0] -= speed;
        floors.removeIf(f -> f[0] + f[2] < 0);
        int[] last = floors.get(floors.size() - 1);
        if (last[0] + last[2] < SW) {
            int height = Math.max(70, Math.min(145, last[1] + random.nextInt(51) - 25));
            floors.add(new int[] {last[0] + last[2] + 25 + random.nextInt(25), height, 50 + random.nextInt(60), 1});
        }
        if (ground && held(32, 265)) fall = -8;
        fall += 0.8;
        double next = y + fall;
        ground = false;
        for (int[] f : floors) {
            if (f[0] > 50 || f[0] + f[2] < 40) continue;
            if (fall >= 0 && y + 12 <= f[1] && next + 12 >= f[1]) {
                next = f[1] - 12;
                fall = 0;
                ground = true;
            }
            if (f[3] == 1 && f[0] + f[2] / 2 < 55 && Math.abs(next - (f[1] - 14)) < 20) {
                f[3] = 0;
                coins++;
            }
        }
        y = next;
        if (y > SH) over = true;
    }

    @Override
    protected void content(GuiGraphics g, int mx, int my) {
        int ox = left + 6, oy = top + 22;
        g.enableScissor(ox, oy, ox + SW, oy + SH);
        g.fill(ox, oy, ox + SW, oy + SH, 0xFF5AA0D8);
        for (int[] f : floors) {
            g.fill(ox + f[0], oy + f[1], ox + f[0] + f[2], oy + SH, 0xFF7A5030);
            g.fill(ox + f[0], oy + f[1], ox + f[0] + f[2], oy + f[1] + 4, 0xFF50B040);
            if (f[3] == 1) {
                int cx = ox + f[0] + f[2] / 2;
                g.fill(cx - 3, oy + f[1] - 12, cx + 3, oy + f[1] - 4, 0xFFFFD830);
            }
        }
        g.fill(ox + 40, oy + (int) y, ox + 50, oy + (int) y + 12, 0xFFD03A3A);
        g.disableScissor();
        footer(g, mx, my, (over ? "Упал! " : "Пробел прыжок  ") + "Монеты: " + coins,
                over ? "Собрал монет в Прыгуне: " + coins : null);
    }
}
