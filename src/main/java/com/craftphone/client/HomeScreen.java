package com.craftphone.client;

import net.minecraft.client.gui.GuiGraphics;

public class HomeScreen extends PhoneScreen {
    public HomeScreen() { super("CraftPhone"); }

    @Override
    protected void content(GuiGraphics g, int mx, int my) {
        if (minecraft.level != null) {
            long t = (minecraft.level.getDayTime() + 6000) % 24000;
            String time = String.format("%02d:%02d", t / 1000, (t % 1000) * 60 / 1000);
            g.drawCenteredString(font, time, left + W / 2, top + 28, 0xFFFFFF);
        }
        String account = ClientState.data.names().get(ClientState.data.me());
        if (account != null) g.drawCenteredString(font, "@" + account, left + W / 2, top + 38, 0xFFD866);
        boolean laptop = ClientState.laptop != null;
        int i = 0;
        app(g, mx, my, i++, "Крафтграм", () -> minecraft.setScreen(new FeedScreen()));
        app(g, mx, my, i++, "Сообщения", () -> minecraft.setScreen(new ChatScreen()));
        app(g, mx, my, i++, "Кошелёк", () -> minecraft.setScreen(new WalletScreen()));
        app(g, mx, my, i++, "Змейка", () -> minecraft.setScreen(new SnakeScreen()));
        app(g, mx, my, i++, "2048", () -> minecraft.setScreen(new Game2048Screen()));
        app(g, mx, my, i++, "Крипер-сапёр", () -> minecraft.setScreen(new MinesScreen()));
        if (!laptop) {
            app(g, mx, my, i++, "Камера", Camera::start);
            app(g, mx, my, i++, "Микрофон", () -> minecraft.setScreen(new VoiceScreen(true)));
        } else if (ClientState.data.admin()) {
            app(g, mx, my, i++, "Банк", () -> minecraft.setScreen(new BankScreen()));
        }
    }

    private void app(GuiGraphics g, int mx, int my, int i, String name, Runnable open) {
        int columns = ClientState.laptop == null ? 2 : 3;
        int step = (W - 12) / columns;
        button(g, mx, my, left + 8 + (i % columns) * step, top + 48 + (i / columns) * 44, step - 4, 36, name, open);
    }
}
