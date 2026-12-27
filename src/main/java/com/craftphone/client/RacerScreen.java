package com.craftphone.client;

import java.util.*;
import net.minecraft.client.gui.GuiGraphics;

/** Гонки: объезжай машины, скорость растёт. */
public class RacerScreen extends ArcadeScreen {
    private static final int LANE = 36, H2 = 164;
    private final Random random = new Random();
    private final List<int[]> traffic = new ArrayList<>(); // полоса, высота
    private int lane, score, time;
    private boolean over, moved;

    public RacerScreen() {
        super("Гонки", 176, 230);
        restart();
    }

    @Override
    protected void restart() {
        traffic.clear();
        lane = 1;
        score = time = 0;
        over = false;
    }

    @Override
    public void tick() {
        if (over) return;
        boolean l = held(65, 263), r = held(68, 262);
        if (!moved && l && lane > 0) lane--;
        if (!moved && r && lane < 3) lane++;
        moved = l || r;
        int speed = 4 + score / 8;
        if (time++ % Math.max(9, 22 - score / 4) == 0) traffic.add(new int[] {random.nextInt(4), -20});
        for (Iterator<int[]> it = traffic.iterator(); it.hasNext(); ) {
            int[] c = it.next();
            c[1] += speed;
            if (c[0] == lane && c[1] + 20 > H2 - 26 && c[1] < H2 - 6) over = true;
            if (c[1] > H2) {
                it.remove();
                score++;
            }
        }
    }

    @Override
    protected void content(GuiGraphics g, int mx, int my) {
        int ox = left + 16, oy = top + 22;
        g.enableScissor(ox, oy, ox + 4 * LANE, oy + H2);
        g.fill(ox, oy, ox + 4 * LANE, oy + H2, 0xFF3A3D45);
        for (int i = 1; i < 4; i++) {
            for (int y = (time * 4) % 24 - 24; y < H2; y += 24) {
                g.fill(ox + i * LANE, oy + y, ox + i * LANE + 2, oy + y + 12, 0xFFFFFFFF);
            }
        }
        for (int[] c : traffic) g.fill(ox + c[0] * LANE + 8, oy + c[1], ox + c[0] * LANE + 28, oy + c[1] + 20, 0xFF3A70D0);
        g.fill(ox + lane * LANE + 8, oy + H2 - 26, ox + lane * LANE + 28, oy + H2 - 6, 0xFFD03A3A);
        g.disableScissor();
        footer(g, mx, my, (over ? "Авария! " : "") + "Обогнал: " + score, over ? "Обогнал в Гонках: " + score : null);
    }
}
