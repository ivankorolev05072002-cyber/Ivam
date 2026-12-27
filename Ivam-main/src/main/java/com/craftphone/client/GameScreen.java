package com.craftphone.client;

import com.craftphone.Net;
import net.minecraft.client.gui.GuiGraphics;

/** Общее для игр: кнопки «Заново» и «Поделиться результатом в ленте». */
public abstract class GameScreen extends PhoneScreen {
    private boolean shared;

    protected GameScreen(String title) { super(title, 176, 230); }

    protected GameScreen(String title, int width, int height) { super(title, width, height); }

    protected abstract void restart();

    /** Зажата ли клавиша: буква или стрелка. */
    protected boolean held(int letter, int arrow) {
        long window = minecraft.getWindow().getWindow();
        return com.mojang.blaze3d.platform.InputConstants.isKeyDown(window, letter)
                || com.mojang.blaze3d.platform.InputConstants.isKeyDown(window, arrow);
    }

    protected void footer(GuiGraphics g, int mx, int my, String status, String shareText) {
        g.drawCenteredString(font, status, left + W / 2, top + H - 34, 0xFFFFFF);
        button(g, mx, my, left + 8, top + H - 20, 70, 16, "Заново", () -> {
            shared = false;
            restart();
        });
        if (shareText != null) {
            button(g, mx, my, left + 88, top + H - 20, 80, 16, shared ? "Отправлено" : "Поделиться", () -> {
                if (!shared) Net.send(Net.POST, 0, null, shareText);
                shared = true;
            });
        }
    }

    /** 0 вверх, 1 вправо, 2 вниз, 3 влево, -1 другая клавиша. Стрелки и WASD. */
    protected static int direction(int key) {
        return switch (key) {
            case 265, 87 -> 0;
            case 262, 68 -> 1;
            case 264, 83 -> 2;
            case 263, 65 -> 3;
            default -> -1;
        };
    }
}
