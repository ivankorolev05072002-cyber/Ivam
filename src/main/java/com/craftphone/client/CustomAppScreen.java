package com.craftphone.client;

import com.craftphone.Net;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.network.chat.Component;
import net.minecraft.client.gui.GuiGraphics;

/** Запускает приложение, сделанное игроком. */
public class CustomAppScreen extends PhoneScreen {
    private final Net.AppView app;
    private String answer = "";
    private int question, score;
    private EditBox input;

    public CustomAppScreen(Net.AppView app) {
        super(app.name());
        this.app = app;
    }

    @Override
    protected void init() {
        super.init();
        input = new EditBox(font, left + 6, top + H - 44, W - 12, 16, Component.literal("Ответ"));
        input.setMaxLength(45);
        input.visible = app.type() == 1;
        addRenderableWidget(input);
        if (app.type() == 1) setInitialFocus(input);
    }

    @Override
    public void tick() { input.tick(); }

    private String part(int row, int side) {
        String[] p = app.rows().get(row).split("=", 2);
        return side < p.length ? p[side] : "";
    }

    private void text(GuiGraphics g, String s, int y, int color) {
        for (var line : font.split(Component.literal(s), W - 12)) {
            g.drawString(font, line, left + 6, y, color);
            y += 10;
        }
    }

    @Override
    protected void content(GuiGraphics g, int mx, int my) {
        if (app.type() == 0) {
            for (int i = 0; i < app.rows().size(); i++) {
                int row = i;
                button(g, mx, my, left + 6, top + 22 + i * 18, W - 12, 16, part(i, 0), () -> answer = part(row, 1));
            }
            text(g, answer, top + 136, 0xFFD866);
            return;
        }
        boolean done = question >= app.rows().size();
        input.visible = !done;
        text(g, done ? "Правильно " + score + " из " + app.rows().size() : part(question, 0), top + 30, 0xFFFFFF);
        text(g, answer, top + 90, 0xFFD866);
        button(g, mx, my, left + 6, top + H - 22, W - 12, 18, done ? "Заново" : "Ответить", this::reply);
    }

    private void reply() {
        if (question >= app.rows().size()) {
            question = score = 0;
            answer = "";
            return;
        }
        boolean right = input.getValue().trim().equalsIgnoreCase(part(question, 1).trim());
        if (right) score++;
        answer = right ? "Верно!" : "Нет, ответ: " + part(question, 1);
        input.setValue("");
        question++;
    }

    @Override
    public boolean keyPressed(int key, int scan, int mods) {
        if ((key == 257 || key == 335) && app.type() == 1) {
            reply();
            return true;
        }
        return super.keyPressed(key, scan, mods);
    }
}
