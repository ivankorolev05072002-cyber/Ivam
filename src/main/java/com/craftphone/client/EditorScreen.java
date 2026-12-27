package com.craftphone.client;

import com.craftphone.Net;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.network.chat.Component;
import java.nio.charset.StandardCharsets;
import net.minecraft.client.gui.GuiGraphics;

/** Конструктор: игрок делает своего помощника или викторину. */
public class EditorScreen extends PhoneScreen {
    private int type; // 0 помощник, 1 викторина
    private final EditBox[] boxes = new EditBox[13]; // название, потом пары «вопрос, ответ»
    private String error = "";

    public EditorScreen() { super("Конструктор"); }

    @Override
    protected void init() {
        super.init();
        for (int i = 0; i < boxes.length; i++) {
            String old = boxes[i] == null ? "" : boxes[i].getValue();
            int half = (W - 14) / 2;
            int x = i == 0 || i % 2 == 1 ? left + 6 : left + 8 + half;
            int y = i == 0 ? top + 40 : top + 70 + (i - 1) / 2 * 20;
            EditBox box = new EditBox(font, x, y, i == 0 ? W - 12 : half, 16, Component.literal("Поле"));
            box.setMaxLength(i == 0 ? 14 : i % 2 == 1 ? 30 : 45);
            box.setValue(old);
            boxes[i] = box;
            addRenderableWidget(box);
        }
    }

    @Override
    public void tick() {
        for (EditBox box : boxes) box.tick();
    }

    @Override
    protected void content(GuiGraphics g, int mx, int my) {
        button(g, mx, my, left + 24, top + 21, W - 30, 14, type == 0 ? "Тип: помощник" : "Тип: викторина",
                () -> type = 1 - type);
        g.drawString(font, "Название выше, ниже вопрос и ответ", left + 6, top + 59, 0xAAAAAA);
        g.drawCenteredString(font, error, left + W / 2, top + H - 36, 0xFF7070);
        button(g, mx, my, left + 6, top + H - 22, W - 12, 18, "Опубликовать в Маркет", this::publish);
    }

    private void publish() {
        StringBuilder rows = new StringBuilder();
        for (int i = 1; i < boxes.length; i += 2) {
            String q = boxes[i].getValue().replace("=", " ").trim(), a = boxes[i + 1].getValue().trim();
            if (!q.isEmpty() && !a.isEmpty()) rows.append('\n').append(q).append('=').append(a);
        }
        String name = boxes[0].getValue().trim();
        if (name.isEmpty() || rows.length() == 0) {
            error = "Нужны название и хотя бы одна пара";
            return;
        }
        Net.sendImage(Net.APP_PUBLISH, (type + "\n" + name + rows).getBytes(StandardCharsets.UTF_8));
        minecraft.setScreen(new MarketScreen());
    }
}
