package com.craftphone.client;

import com.craftphone.Net;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.network.chat.Component;

/** Ноутбук: привязка телефона, чтобы сообщения с этого аккаунта приходили на него. */
public class LinkScreen extends PhoneScreen {
    private EditBox code;

    public LinkScreen() { super("Мой телефон"); }

    @Override
    protected void init() {
        super.init();
        String old = code == null ? "" : code.getValue();
        code = new EditBox(font, left + W / 2 - 40, top + 108, 80, 16, Component.literal("Код"));
        code.setMaxLength(4);
        code.setFilter(s -> s.matches("[0-9]*"));
        code.setValue(old);
        addRenderableWidget(code);
    }

    @Override
    public void tick() { code.tick(); }

    @Override
    protected void content(GuiGraphics g, int mx, int my) {
        int x = left + W / 2;
        String linked = ClientState.data.linked();
        code.visible = linked.isEmpty();
        if (!linked.isEmpty()) {
            g.drawCenteredString(font, "Привязан телефон @" + linked, x, top + 60, 0x7CE07C);
            g.drawCenteredString(font, "Сообщения этого ПК приходят на него", x, top + 76, 0xFFFFFF);
            button(g, mx, my, x - 50, top + 110, 100, 18, "Отвязать", () -> Net.send(Net.UNLINK, 0, null, ""));
            return;
        }
        g.drawCenteredString(font, "1. Подойди к своему ПК с телефоном в руке", x, top + 44, 0xFFFFFF);
        g.drawCenteredString(font, "2. Введи код от кошелька,", x, top + 62, 0xFFFFFF);
        g.drawCenteredString(font, "который на телефоне", x, top + 74, 0xFFD866);
        g.drawCenteredString(font, "(телефон → Кошелёк → код, 4 цифры)", x, top + 92, 0x8892A8);
        button(g, mx, my, x - 50, top + 134, 100, 18, "Привязать", this::send);
    }

    private void send() {
        if (code.getValue().length() != 4) return;
        Net.send(Net.LINK, 0, null, code.getValue());
        code.setValue("");
    }

    @Override
    public boolean keyPressed(int key, int scan, int mods) {
        if ((key == 257 || key == 335) && code.visible) {
            send();
            return true;
        }
        return super.keyPressed(key, scan, mods);
    }
}
