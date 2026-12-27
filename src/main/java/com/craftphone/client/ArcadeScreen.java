package com.craftphone.client;

import net.minecraft.client.gui.GuiGraphics;

/** Игры с управлением: стрелки и пробел не переключают кнопки. */
public abstract class ArcadeScreen extends GameScreen {
    protected ArcadeScreen(String title, int width, int height) { super(title, width, height); }

    @Override
    public boolean keyPressed(int key, int scan, int mods) {
        return key == 32 || direction(key) >= 0 || super.keyPressed(key, scan, mods);
    }
}
