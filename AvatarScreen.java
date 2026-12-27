package com.craftphone.client;

import net.minecraft.client.gui.GuiGraphics;

public class AvatarScreen extends PhoneScreen {
    public AvatarScreen() { super("Аватар"); }

    @Override
    protected void content(GuiGraphics g, int mx, int my) {
        avatar(g, ClientState.data.me(), left + (W - 72) / 2, top + 34, 72);
        g.drawCenteredString(font, "Виден в Inet и переписке", left + W / 2, top + 118, 0xAAAAAA);
        button(g, mx, my, left + 6, top + 136, W - 12, 18, "Сделать фото",
                () -> Camera.start(Camera.Purpose.AVATAR));
    }
}
