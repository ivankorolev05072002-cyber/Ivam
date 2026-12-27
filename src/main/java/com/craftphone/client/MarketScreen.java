package com.craftphone.client;

import com.craftphone.Apps;
import com.craftphone.Net;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.client.gui.GuiGraphics;

/** Магазин приложений: игры и то, что сделали игроки. */
public class MarketScreen extends PhoneScreen {
    private boolean players;
    private int page, confirm;

    public MarketScreen() { super("Маркет"); }

    static PhoneScreen open(int id) {
        return switch (id) {
            case 0 -> new SnakeScreen();
            case 1 -> new Game2048Screen();
            case 2 -> new MinesScreen();
            case 3 -> new TetrisScreen();
            case 4 -> new BirdScreen();
            case 5 -> new PongScreen();
            case 6 -> new PairsScreen();
            case 7 -> new MazeScreen();
            default -> new CityScreen();
        };
    }

    @Override
    protected void content(GuiGraphics g, int mx, int my) {
        int installed = ClientState.data.apps(), level = ClientState.data.storage();
        int total = Apps.STORAGE[level];
        int used = Apps.total(installed, ClientState.data.gallery(), ClientState.data.myApps().size());
        g.drawCenteredString(font, "Память: " + used + " / " + total + " МБ", left + W / 2, top + 22, 0xFFFFFF);
        g.fill(left + 8, top + 33, left + W - 8, top + 38, 0xFF10151F);
        g.fill(left + 8, top + 33, left + 8 + (W - 16) * Math.min(used, total) / total, top + 38, 0xFF3D9B5F);
        int half = (W - 18) / 2;
        button(g, mx, my, left + 8, top + 42, half, 13, players ? "Игры" : "• Игры", () -> tab(false));
        button(g, mx, my, left + 10 + half, top + 42, half, 13, players ? "• От игроков" : "От игроков", () -> tab(true));

        List<Integer> games = new ArrayList<>();
        for (int i = 0; i < Apps.ALL.length; i++) if (!Apps.ALL[i].laptop()) games.add(i);
        int count = players ? ClientState.data.userApps().size() : games.size();
        int pages = Math.max(1, (count + 4) / 5);
        page = Math.max(0, Math.min(page, pages - 1));
        for (int i = page * 5; i < Math.min(count, page * 5 + 5); i++) {
            int y = top + 58 + (i - page * 5) * 26;
            if (players) userRow(g, mx, my, ClientState.data.userApps().get(i), y, total - used);
            else gameRow(g, mx, my, games.get(i), y, total - used);
        }
        button(g, mx, my, left + 8, top + 190, 24, 13, "◀", () -> page--);
        g.drawCenteredString(font, (page + 1) + "/" + pages, left + W / 2, top + 193, 0xAAB4C8);
        button(g, mx, my, left + W - 32, top + 190, 24, 13, "▶", () -> page++);

        if (level < Apps.PRICE.length) {
            String label = "Память до " + Apps.STORAGE[level + 1] + " МБ: " + Apps.PRICE[level] + " $";
            button(g, mx, my, left + 8, top + H - 20, W - 16, 16, label,
                    () -> Net.send(Net.STORAGE_UP, level, null, ""));
        }
    }

    private void tab(boolean value) {
        players = value;
        page = confirm = 0;
    }

    private void icon(GuiGraphics g, String icon, int color, String name, String note, int y) {
        g.fill(left + 8, y, left + 30, y + 22, color);
        g.drawCenteredString(font, icon, left + 19, y + 7, 0xFFFFFF);
        g.drawString(font, name, left + 35, y + 2, 0xFFFFFF);
        g.drawString(font, note, left + 35, y + 13, 0xAAB4C8);
    }

    private void gameRow(GuiGraphics g, int mx, int my, int id, int y, int free) {
        Apps.App a = Apps.ALL[id];
        icon(g, a.icon(), a.color(), a.name(), a.size() + " МБ", y);
        if ((ClientState.data.apps() & 1 << id) != 0) {
            button(g, mx, my, left + W - 68, y + 3, 42, 16, "Пуск", () -> minecraft.setScreen(open(id)));
            button(g, mx, my, left + W - 24, y + 3, 16, 16, "✕", () -> Net.send(Net.APP_REMOVE, id, null, ""));
        } else {
            boolean fits = a.size() <= free;
            button(g, mx, my, left + W - 68, y + 3, 60, 16, fits ? "Скачать" : "Нет места",
                    () -> { if (fits) Net.send(Net.APP_INSTALL, id, null, ""); });
        }
    }

    private void userRow(GuiGraphics g, int mx, int my, Net.AppView a, int y, int free) {
        icon(g, a.suspicious() ? "⚠" : "✎", a.suspicious() ? 0xFFB07020 : 0xFF4A5570, a.name(),
                a.suspicious() ? "Подозрительно!" : "@" + ClientState.name(a.author()), y);
        if (ClientState.data.myApps().contains(a.id())) {
            button(g, mx, my, left + W - 68, y + 3, 42, 16, "Пуск", () -> minecraft.setScreen(new CustomAppScreen(a)));
            button(g, mx, my, left + W - 24, y + 3, 16, 16, "✕", () -> Net.send(Net.CUSTOM_REMOVE, a.id(), null, ""));
            return;
        }
        boolean fits = Apps.CUSTOM_MB <= free;
        String label = !fits ? "Нет места" : confirm == a.id() ? "Точно?" : "Скачать";
        boolean mine = a.author().equals(ClientState.data.me()) || ClientState.data.admin();
        button(g, mx, my, left + W - (mine ? 76 : 68), y + 3, mine ? 50 : 60, 16, label, () -> {
            if (!fits) return;
            if (a.suspicious() && confirm != a.id()) confirm = a.id();
            else Net.send(Net.CUSTOM_INSTALL, a.id(), null, "");
        });
        if (mine) button(g, mx, my, left + W - 24, y + 3, 16, 16, "✕",
                () -> Net.send(Net.CUSTOM_DELETE, a.id(), null, ""));
    }
}
