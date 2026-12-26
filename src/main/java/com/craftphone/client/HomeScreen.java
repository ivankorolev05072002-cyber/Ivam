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
        app(g, mx, my, 0, "Крафтграм", () -> minecraft.setScreen(new FeedScreen()));
        app(g, mx, my, 1, "Сообщения", () -> minecraft.setScreen(new ChatScreen()));
        app(g, mx, my, 2, "Змейка", () -> minecraft.setScreen(new SnakeScreen()));
        app(g, mx, my, 3, "2048", () -> minecraft.setScreen(new Game2048Screen()));
        app(g, mx, my, 4, "Крипер-сапёр", () -> minecraft.setScreen(new MinesScreen()));
        app(g, mx, my, 5, "Камера", Camera::start);
    }

    private void app(GuiGraphics g, int mx, int my, int i, String name, Runnable open) {
        button(g, mx, my, left + 8 + (i % 2) * 82, top + 48 + (i / 2) * 44, 78, 36, name, open);
    }
}
