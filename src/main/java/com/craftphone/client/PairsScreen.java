package com.craftphone.client;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import net.minecraft.client.gui.GuiGraphics;

public class PairsScreen extends GameScreen {
    private static final String SIGNS = "♠♣♥♦★☀♪☂";
    private final List<Integer> cards = new ArrayList<>();
    private final boolean[] found = new boolean[16];
    private int first, second, wait, moves, left16;

    public PairsScreen() {
        super("Пары");
        restart();
    }

    @Override
    protected void restart() {
        cards.clear();
        for (int i = 0; i < 16; i++) cards.add(i / 2);
        Collections.shuffle(cards);
        java.util.Arrays.fill(found, false);
        first = second = -1;
        moves = wait = 0;
        left16 = 16;
    }

    private void pick(int i) {
        if (wait > 0 || found[i] || i == first) return;
        if (first < 0) {
            first = i;
            return;
        }
        second = i;
        moves++;
        if (cards.get(first).equals(cards.get(second))) {
            found[first] = found[second] = true;
            left16 -= 2;
            first = second = -1;
        } else wait = 15;
    }

    @Override
    public void tick() {
        if (wait > 0 && --wait == 0) first = second = -1;
    }

    @Override
    protected void content(GuiGraphics g, int mx, int my) {
        for (int i = 0; i < 16; i++) {
            int x = left + 14 + i % 4 * 38, y = top + 26 + i / 4 * 38, index = i;
            boolean open = found[i] || i == first || i == second;
            g.fill(x, y, x + 34, y + 34, open ? 0xFF3A4766 : 0xFFA04878);
            if (open) g.drawCenteredString(font, String.valueOf(SIGNS.charAt(cards.get(i))), x + 17, y + 13, 0xFFFFFF);
            hit(x, y, 34, 34, () -> pick(index), null);
        }
        footer(g, mx, my, (left16 == 0 ? "Победа! " : "") + "Ходов: " + moves,
                left16 == 0 ? "Нашёл все пары за " + moves + " ходов" : null);
    }
}
