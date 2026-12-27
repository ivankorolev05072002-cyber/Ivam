package com.craftphone.client;

import com.craftphone.Apps;
import com.craftphone.Net;
import net.minecraft.client.gui.GuiGraphics;

/** Магазин больших игр на ноутбуке. */
public class SteamScreen extends PhoneScreen {
    public SteamScreen() { super("Паровоз"); }

    @Override
    protected void content(GuiGraphics g, int mx, int my) {
        int y = top + 26;
        for (int i = 0; i < Apps.ALL.length; i++) {
            Apps.App a = Apps.ALL[i];
            if (!a.laptop()) continue;
            int id = i;
            boolean has = (ClientState.data.apps() & 1 << i) != 0;
            g.fill(left + 8, y, left + W - 8, y + 50, 0xFF1B2838);
            g.fill(left + 12, y + 4, left + 60, y + 46, a.color());
            g.drawCenteredString(font, a.icon(), left + 36, y + 21, 0xFFFFFF);
            g.drawString(font, a.name(), left + 68, y + 8, 0xFFFFFF);
            g.drawString(font, "Бесплатно", left + 68, y + 22, 0x8FD05A);
            button(g, mx, my, left + W - 84, y + 30, 70, 16, has ? "Играть" : "Установить", () -> {
                if (has) minecraft.setScreen(MarketScreen.open(id));
                else Net.send(Net.APP_INSTALL, id, null, "");
            });
            y += 56;
        }
    }
}
