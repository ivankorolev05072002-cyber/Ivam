package com.craftphone.client;

import net.minecraft.client.gui.GuiGraphics;

public class HomeScreen extends PhoneScreen {
    public HomeScreen() { super(ClientState.laptop == null ? "Tannia 2027" : "Tannia 27m"); }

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
        int i = 0;
        app(g, mx, my, i++, "РК", "РК", 0xFF2F5FA8, () -> minecraft.setScreen(new JobsScreen()));
        app(g, mx, my, i++, "Inet", "In", 0xFF3B6FD4, () -> minecraft.setScreen(new FeedScreen()));
        app(g, mx, my, i++, "Сообщения", "✉", 0xFF3D9B5F, () -> minecraft.setScreen(new ChatScreen()));
        app(g, mx, my, i++, "Кошелёк", "$", 0xFFB8862B, () -> minecraft.setScreen(new WalletScreen()));
        app(g, mx, my, i++, "Змейка", "~", 0xFF5DAA3C, () -> minecraft.setScreen(new SnakeScreen()));
        app(g, mx, my, i++, "2048", "2k", 0xFFC0623A, () -> minecraft.setScreen(new Game2048Screen()));
        app(g, mx, my, i++, "Сапёр", "☠", 0xFF4A7A52, () -> minecraft.setScreen(new MinesScreen()));
        app(g, mx, my, i++, "Аватар", "☺", 0xFF8A4FB8, () -> minecraft.setScreen(new AvatarScreen()));
        app(g, mx, my, i++, "Настройки", "⚙", 0xFF5A6275, () -> minecraft.setScreen(new SettingsScreen()));
        if (!laptop) {
            app(g, mx, my, i++, "Камера", "◉", 0xFF39414F, Camera::start);
            app(g, mx, my, i++, "Видео", "▶", 0xFF9B3535, Camera::startVideo);
            app(g, mx, my, i++, "Микрофон", "♪", 0xFFB0455A, () -> minecraft.setScreen(new VoiceScreen(true)));
        } else if (ClientState.data.admin()) {
            app(g, mx, my, i++, "Банк", "Б", 0xFF2E7D87, () -> minecraft.setScreen(new BankScreen()));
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
