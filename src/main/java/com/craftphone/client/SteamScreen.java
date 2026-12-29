package com.craftphone.client;

import com.craftphone.Apps;
import com.craftphone.Net;
import net.minecraft.client.gui.GuiGraphics;

/** Магазин больших игр на ноутбуке. */
public class SteamScreen extends PhoneScreen {
    public SteamScreen() { super("TanniaApps"); }

    @Override
    protected void content(GuiGraphics g, int mx, int my) {
        g.drawString(font, ClientState.data.balance() + " mk", left + W - 50, top + 5, 0xFFD866);
        int y = top + 23;
        for (int i = 0; i < Apps.ALL.length; i++) {
            Apps.App a = Apps.ALL[i];
            if (!a.laptop()) continue;
            int id = i;
            boolean has = (ClientState.data.apps() & 1 << i) != 0;
            g.fill(left + 6, y, left + W - 6, y + 23, 0xFF1B2838);
            g.fill(left + 9, y + 2, left + 28, y + 21, a.color());
            g.drawCenteredString(font, a.icon(), left + 19, y + 8, 0xFFFFFF);
            g.drawString(font, a.name(), left + 36, y + 8, 0xFFFFFF);
            g.drawString(font, a.price() == 0 ? "Бесплатно" : a.price() + " mk", left + 150, y + 8, 0x8FD05A);
            String label = has ? "Играть" : a.price() == 0 ? "Установить" : "Купить";
            button(g, mx, my, left + W - 80, y + 4, 70, 15, label, () -> {
                if (has) minecraft.setScreen(MarketScreen.open(id));
                else Net.send(Net.APP_INSTALL, id, null, "");
            });
            y += 25;
        }
    }
}
