package com.craftphone.client;

import com.craftphone.Apps;
import com.craftphone.Net;
import net.minecraft.client.gui.GuiGraphics;

/** Магазин больших игр на ноутбуке. */
public class SteamScreen extends PhoneScreen {
    private int page;

    public SteamScreen() { super("TanniaApps"); }

    @Override
    protected void content(GuiGraphics g, int mx, int my) {
        g.drawString(font, ClientState.data.balance() + " mk", left + W - 50, top + 5, 0xFFD866);
        java.util.List<Integer> games = new java.util.ArrayList<>();
        for (int i = 0; i < Apps.ALL.length; i++) if (Apps.ALL[i].laptop()) games.add(i);
        int perPage = 5;
        int pages = Math.max(1, (games.size() + perPage - 1) / perPage);
        page = Math.max(0, Math.min(page, pages - 1));
        int y = top + 23;
        for (int n = page * perPage; n < Math.min(games.size(), (page + 1) * perPage); n++) {
            int i = games.get(n);
            Apps.App a = Apps.ALL[i];
            int id = i;
            boolean has = (ClientState.data.apps() & 1 << i) != 0;
            g.fill(left + 6, y, left + W - 6, y + 26, 0xFF1B2838);
            g.fill(left + 9, y + 3, left + 29, y + 23, a.color());
            g.drawCenteredString(font, a.icon(), left + 19, y + 9, 0xFFFFFF);
            g.drawString(font, a.name(), left + 36, y + 9, 0xFFFFFF);
            g.drawString(font, a.price() == 0 ? "Бесплатно" : a.price() + " mk", left + 150, y + 9, 0x8FD05A);
            String label = has ? "Играть" : a.price() == 0 ? "Установить" : "Купить";
            button(g, mx, my, left + W - 80, y + 5, 70, 16, label, () -> {
                if (has) minecraft.setScreen(MarketScreen.open(id));
                else Net.send(Net.APP_INSTALL, id, null, "");
            });
            y += 29;
        }
        button(g, mx, my, left + 8, top + 188, 28, 14, "◀", () -> page--);
        g.drawCenteredString(font, (page + 1) + "/" + pages, left + W / 2, top + 191, 0xAAB4C8);
        button(g, mx, my, left + W - 36, top + 188, 28, 14, "▶", () -> page++);
    }
}
