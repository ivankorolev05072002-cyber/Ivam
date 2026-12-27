package com.craftphone.client;

import com.craftphone.Apps;
import com.craftphone.Net;
import net.minecraft.client.gui.GuiGraphics;

import java.util.ArrayList;
import java.util.List;

/** MobTake: магазин приложений телефона. */
public class MarketScreen extends PhoneScreen {
    private int page;

    public MarketScreen() { super("MobTake"); }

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
            case 8 -> new CityScreen();
            case 9 -> new RacerScreen();
            case 10 -> new BreakoutScreen();
            case 11 -> new SpaceScreen();
            case 12 -> new TankScreen();
            case 14 -> new SnakeScreen();
            case 15 -> new Game2048Screen();
            case 16 -> new MinesScreen();
            case 17 -> new TetrisScreen();
            case 18 -> new PongScreen();
            default -> new JumperScreen();
        };
    }

    @Override
    protected void content(GuiGraphics g, int mx, int my) {
        int installed = ClientState.data.apps(), level = ClientState.data.storage();
        int total = Apps.STORAGE[level], used = Apps.total(installed, ClientState.data.gallery());
        g.drawCenteredString(font, "Память: " + used + " / " + total + " МБ", left + W / 2, top + 22, 0xFFFFFF);
        g.fill(left + 8, top + 33, left + W - 8, top + 38, 0xFF10151F);
        g.fill(left + 8, top + 33, left + 8 + (W - 16) * Math.min(used, total) / total, top + 38, 0xFF3D9B5F);

        List<Integer> games = new ArrayList<>();
        for (int i = 0; i < Apps.ALL.length; i++) if (!Apps.ALL[i].laptop()) games.add(i);
        int pages = (games.size() + 4) / 5;
        page = Math.max(0, Math.min(page, pages - 1));
        for (int n = page * 5; n < Math.min(games.size(), page * 5 + 5); n++) {
            int id = games.get(n), y = top + 44 + (n - page * 5) * 28;
            Apps.App a = Apps.ALL[id];
            g.fill(left + 8, y, left + 30, y + 22, a.color());
            g.drawCenteredString(font, a.icon(), left + 19, y + 7, 0xFFFFFF);
            g.drawString(font, a.name(), left + 35, y + 2, 0xFFFFFF);
            g.drawString(font, a.size() + " МБ", left + 35, y + 13, 0xAAB4C8);
            if ((installed & 1 << id) != 0) {
                button(g, mx, my, left + W - 68, y + 3, 42, 16, "Пуск", () -> minecraft.setScreen(open(id)));
                button(g, mx, my, left + W - 24, y + 3, 16, 16, "✕", () -> Net.send(Net.APP_REMOVE, id, null, ""));
            } else {
                boolean fits = a.size() <= total - used;
                button(g, mx, my, left + W - 68, y + 3, 60, 16, fits ? "Скачать" : "Нет места",
                        () -> { if (fits) Net.send(Net.APP_INSTALL, id, null, ""); });
            }
        }
        button(g, mx, my, left + 8, top + 188, 24, 13, "◀", () -> page--);
        g.drawCenteredString(font, (page + 1) + "/" + pages, left + W / 2, top + 191, 0xAAB4C8);
        button(g, mx, my, left + W - 32, top + 188, 24, 13, "▶", () -> page++);

        if (level < Apps.PRICE.length) {
            String label = "Память до " + Apps.STORAGE[level + 1] + " МБ: " + Apps.PRICE[level] + " mk";
            button(g, mx, my, left + 8, top + H - 20, W - 16, 16, label,
                    () -> Net.send(Net.STORAGE_UP, level, null, ""));
        }
    }
}
