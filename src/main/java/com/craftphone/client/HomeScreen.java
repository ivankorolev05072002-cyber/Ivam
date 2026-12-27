package com.craftphone.client;

import com.craftphone.Apps;
import com.craftphone.Net;
import net.minecraft.client.gui.GuiGraphics;
import java.util.ArrayList;
import java.util.List;

public class HomeScreen extends PhoneScreen {
    public HomeScreen() { super(ClientState.laptop == null ? "Tannia 2027" : "Tannia 27m"); }

    private record Icon(String name, String icon, int color, Runnable open) {}
    private int page;

    @Override
    protected void content(GuiGraphics g, int mx, int my) {
        Wallpaper.draw(g, left, top + 18, W, H - 18);
        if (minecraft.level != null) {
            long t = (minecraft.level.getDayTime() + 6000) % 24000;
            String time = String.format("%02d:%02d", t / 1000, (t % 1000) * 60 / 1000);
            g.drawCenteredString(font, time, left + W / 2, top + 26, 0xFFFFFF);
        }
        String account = ClientState.data.names().get(ClientState.data.me());
        if (account != null) g.drawCenteredString(font, "@" + account, left + W / 2, top + 37, 0xFFD866);
        boolean laptop = ClientState.laptop != null;
        List<Icon> icons = new ArrayList<>();
        icons.add(new Icon("РК", "РК", 0xFF2F5FA8, () -> minecraft.setScreen(new JobsScreen())));
        icons.add(new Icon("Inet", "In", 0xFF3B6FD4, () -> minecraft.setScreen(new FeedScreen())));
        icons.add(new Icon("Сообщения", "✉", 0xFF3D9B5F, () -> minecraft.setScreen(new ChatScreen())));
        icons.add(new Icon("Кошелёк", "$", 0xFFB8862B, () -> minecraft.setScreen(new WalletScreen())));
        icons.add(new Icon("Маркет", "▼", 0xFF1F9E8A, () -> minecraft.setScreen(new MarketScreen())));
        icons.add(new Icon("Галерея", "▣", 0xFF7A8A3A, () -> minecraft.setScreen(new GalleryScreen())));
        icons.add(new Icon("Конструктор", "✎", 0xFF9A6A30, () -> minecraft.setScreen(new EditorScreen())));
        icons.add(new Icon("Аватар", "☺", 0xFF8A4FB8, () -> minecraft.setScreen(new AvatarScreen())));
        icons.add(new Icon("Настройки", "⚙", 0xFF5A6275, () -> minecraft.setScreen(new SettingsScreen())));
        if (!laptop) {
            icons.add(new Icon("Камера", "◉", 0xFF39414F, Camera::start));
            icons.add(new Icon("Видео", "▶", 0xFF9B3535, Camera::startVideo));
            icons.add(new Icon("Микрофон", "♪", 0xFFB0455A, () -> minecraft.setScreen(new VoiceScreen(true))));
        } else {
            icons.add(new Icon("Паровоз", "♨", 0xFF1B2838, () -> minecraft.setScreen(new SteamScreen())));
            if (ClientState.data.admin()) {
                icons.add(new Icon("Банк", "Б", 0xFF2E7D87, () -> minecraft.setScreen(new BankScreen())));
            }
        }
        for (int n = 0; n < Apps.ALL.length; n++) {
            if ((ClientState.data.apps() & 1 << n) == 0 || Apps.ALL[n].laptop() && !laptop) continue;
            int id = n;
            Apps.App a = Apps.ALL[n];
            icons.add(new Icon(a.name(), a.icon(), a.color(), () -> minecraft.setScreen(MarketScreen.open(id))));
        }
        for (Net.AppView a : ClientState.data.userApps()) {
            if (!ClientState.data.myApps().contains(a.id())) continue;
            icons.add(new Icon(a.name(), "✎", 0xFF4A5570, () -> minecraft.setScreen(new CustomAppScreen(a))));
        }
        int perPage = (laptop ? 6 : 4) * 4;
        int pages = (icons.size() + perPage - 1) / perPage;
        page = Math.max(0, Math.min(page, pages - 1));
        for (int i = page * perPage; i < Math.min(icons.size(), (page + 1) * perPage); i++) {
            Icon icon = icons.get(i);
            app(g, mx, my, i - page * perPage, icon.name(), icon.icon(), icon.color(), icon.open());
        }
        if (pages > 1) {
            button(g, mx, my, left + 4, top + 22, 16, 14, "◀", () -> page--);
            button(g, mx, my, left + W - 20, top + 22, 16, 14, "▶", () -> page++);
        }
    }

    /** Маленький квадратный значок с подписью под ним. */
    private void app(GuiGraphics g, int mx, int my, int i, String name, String icon, int color, Runnable open) {
        int columns = ClientState.laptop == null ? 4 : 6;
        int step = (W - 8) / columns;
        int x = left + 4 + (i % columns) * step + (step - 28) / 2, y = top + 52 + (i / columns) * 46;
        boolean hover = mx >= x && mx < x + 28 && my >= y && my < y + 28;
        if (hover) g.fill(x - 1, y - 1, x + 29, y + 29, 0xFFFFFFFF);
        g.fill(x, y, x + 28, y + 28, color);
        g.drawCenteredString(font, icon, x + 14, y + 10, 0xFFFFFF);
        g.pose().pushPose();
        g.pose().translate(x + 14, y + 31, 0);
        g.pose().scale(0.7f, 0.7f, 1f);
        g.drawCenteredString(font, name, 0, 0, 0xFFFFFF);
        g.pose().popPose();
        hit(x, y, 28, 38, open, null);
    }
}
