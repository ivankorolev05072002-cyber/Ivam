package com.craftphone.client;

import java.util.*;
import net.minecraft.client.gui.GuiGraphics;

/** Танки: уничтожай врагов, стены из кирпича можно ломать. */
public class TankScreen extends ArcadeScreen {
    private static final int CW = 18, CH = 10, C = 16;
    private static final int[][] DIRS = {{0, -1}, {1, 0}, {0, 1}, {-1, 0}};
    private final Random random = new Random();
    private final boolean[][] bricks = new boolean[CH][CW];
    private final List<int[]> tanks = new ArrayList<>(), shells = new ArrayList<>(); // x, y, направление, чей
    private int[] me;
    private int score, lives, time, reload;

    public TankScreen() {
        super("Танки", 300, 230);
        restart();
    }

    @Override
    protected void restart() {
        for (int y = 0; y < CH; y++) {
            for (int x = 0; x < CW; x++) bricks[y][x] = y % 3 == 1 && x % 3 != 0 && random.nextInt(4) != 0;
        }
        tanks.clear();
        shells.clear();
        me = new int[] {0, CH - 1, 1, 0};
        score = time = reload = 0;
        lives = 3;
    }

    private boolean free(int x, int y) {
        if (x < 0 || y < 0 || x >= CW || y >= CH || bricks[y][x] || me[0] == x && me[1] == y) return false;
        for (int[] t : tanks) if (t[0] == x && t[1] == y) return false;
        return true;
    }

    private void step(int[] t, int dir) {
        t[2] = dir;
        int x = t[0] + DIRS[dir][0], y = t[1] + DIRS[dir][1];
        if (free(x, y)) {
            t[0] = x;
            t[1] = y;
        }
    }

    private void fire(int[] t, int owner) { shells.add(new int[] {t[0], t[1], t[2], owner}); }

    @Override
    public void tick() {
        if (lives <= 0) return;
        time++;
        if (reload > 0) reload--;
        if (time % 3 == 0) {
            if (held(87, 265)) step(me, 0);
            else if (held(68, 262)) step(me, 1);
            else if (held(83, 264)) step(me, 2);
            else if (held(65, 263)) step(me, 3);
        }
        if (held(32, 32) && reload == 0) {
            fire(me, 0);
            reload = 8;
        }
        if (time % 40 == 1 && tanks.size() < 4) {
            int x = random.nextInt(CW);
            if (free(x, 0)) tanks.add(new int[] {x, 0, 2, 1});
        }
        if (time % 9 == 0) {
            for (int[] t : tanks) {
                int dir = t[2];
                if (random.nextInt(3) == 0) dir = random.nextInt(4);
                step(t, dir);
                if (random.nextInt(5) == 0) fire(t, 1);
            }
        }
        for (Iterator<int[]> it = shells.iterator(); it.hasNext(); ) {
            int[] s = it.next();
            s[0] += DIRS[s[2]][0];
            s[1] += DIRS[s[2]][1];
            if (s[0] < 0 || s[1] < 0 || s[0] >= CW || s[1] >= CH) it.remove();
            else if (bricks[s[1]][s[0]]) {
                bricks[s[1]][s[0]] = false;
                it.remove();
            } else if (s[3] == 0 && tanks.removeIf(t -> t[0] == s[0] && t[1] == s[1])) {
                score++;
                it.remove();
            } else if (s[3] == 1 && me[0] == s[0] && me[1] == s[1]) {
                lives--;
                it.remove();
            }
        }
    }

    @Override
    protected void content(GuiGraphics g, int mx, int my) {
        int ox = left + 6, oy = top + 24;
        g.fill(ox, oy, ox + CW * C, oy + CH * C, 0xFF1A2014);
        for (int y = 0; y < CH; y++) {
            for (int x = 0; x < CW; x++) {
                if (bricks[y][x]) g.fill(ox + x * C + 1, oy + y * C + 1, ox + x * C + C, oy + y * C + C, 0xFFA05030);
            }
        }
        for (int[] t : tanks) tank(g, ox, oy, t, 0xFFC04040);
        tank(g, ox, oy, me, 0xFF50B040);
        for (int[] s : shells) g.fill(ox + s[0] * C + 6, oy + s[1] * C + 6, ox + s[0] * C + 10, oy + s[1] * C + 10, 0xFFFFE060);
        String status = (lives <= 0 ? "Танк подбит! " : "Жизни: " + lives + "  ") + "Уничтожено: " + score;
        footer(g, mx, my, status, lives <= 0 ? "Подбил танков: " + score : null);
    }

    private void tank(GuiGraphics g, int ox, int oy, int[] t, int color) {
        int x = ox + t[0] * C + 8, y = oy + t[1] * C + 8, dx = DIRS[t[2]][0], dy = DIRS[t[2]][1];
        g.fill(x - 6, y - 6, x + 6, y + 6, color);
        g.fill(x + dx * 7 - 2, y + dy * 7 - 2, x + dx * 7 + 2, y + dy * 7 + 2, 0xFFDDDDDD);
    }
}
