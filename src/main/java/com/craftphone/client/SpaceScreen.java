package com.craftphone.client;

import java.util.*;
import net.minecraft.client.gui.GuiGraphics;

/** Космобой: сбивай камни и корабли. */
public class SpaceScreen extends ArcadeScreen {
    private static final int SW = 288, SH = 164;
    private final Random random = new Random();
    private final List<int[]> shots = new ArrayList<>(), rocks = new ArrayList<>(); // x, y
    private int x, score, health, time;

    public SpaceScreen() {
        super("Космобой", 300, 230);
        restart();
    }

    @Override
    protected void restart() {
        shots.clear();
        rocks.clear();
        x = SW / 2;
        score = time = 0;
        health = 3;
    }

    @Override
    public void tick() {
        if (health <= 0) return;
        if (held(65, 263)) x = Math.max(8, x - 7);
        if (held(68, 262)) x = Math.min(SW - 8, x + 7);
        if (held(32, 32) && time % 5 == 0) shots.add(new int[] {x, SH - 20});
        if (time++ % Math.max(6, 18 - score / 10) == 0) rocks.add(new int[] {10 + random.nextInt(SW - 20), -10});
        shots.removeIf(s -> (s[1] -= 9) < 0);
        for (Iterator<int[]> it = rocks.iterator(); it.hasNext(); ) {
            int[] r = it.next();
            r[1] += 2 + score / 40;
            if (shots.removeIf(s -> Math.abs(s[0] - r[0]) < 10 && Math.abs(s[1] - r[1]) < 10)) {
                it.remove();
                score++;
            } else if (r[1] > SH - 18 && Math.abs(r[0] - x) < 16 || r[1] > SH) {
                it.remove();
                health--;
            }
        }
    }

    @Override
    protected void content(GuiGraphics g, int mx, int my) {
        int ox = left + 6, oy = top + 22;
        g.enableScissor(ox, oy, ox + SW, oy + SH);
        g.fill(ox, oy, ox + SW, oy + SH, 0xFF05061A);
        for (int i = 0; i < 40; i++) {
            int sx = ox + i * 73 % SW, sy = oy + (i * 41 + time) % SH;
            g.fill(sx, sy, sx + 1, sy + 1, 0xFF8890B0);
        }
        for (int[] s : shots) g.fill(ox + s[0] - 1, oy + s[1] - 4, ox + s[0] + 1, oy + s[1] + 4, 0xFF60FF80);
        for (int[] r : rocks) g.fill(ox + r[0] - 7, oy + r[1] - 7, ox + r[0] + 7, oy + r[1] + 7, 0xFF8A7A6A);
        g.fill(ox + x - 3, oy + SH - 20, ox + x + 3, oy + SH - 8, 0xFF60A0FF);
        g.fill(ox + x - 10, oy + SH - 12, ox + x + 10, oy + SH - 6, 0xFF60A0FF);
        g.disableScissor();
        String status = (health <= 0 ? "Корабль погиб! " : "Щит: " + health + "  ") + "Сбито: " + score;
        footer(g, mx, my, status, health <= 0 ? "Сбил в Космобое: " + score : null);
    }
}
