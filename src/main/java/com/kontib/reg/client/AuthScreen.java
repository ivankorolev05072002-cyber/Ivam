package com.kontib.reg.client;

import com.kontib.reg.Appearance;
import com.kontib.reg.Net;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.Style;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.FormattedCharSequence;

import java.util.function.Supplier;

public class AuthScreen extends Screen {
    private Net.AuthState state;
    private String login, password = "";
    private boolean female;
    private int face, hair = 1, beard, tone;

    public AuthScreen(Net.AuthState state) {
        super(Component.literal("Контибская регистрация"));
        this.state = state;
        this.login = state.login();
    }

    public void update(Net.AuthState next) {
        this.state = next;
        if (next.hasAccount()) login = next.login();
    }

    private Appearance look() {
        return new Appearance(female, face, hair, beard, tone);
    }

    @Override
    protected void init() {
        int x = width / 2 - 155;
        EditBox name = new EditBox(font, x, 45, 180, 20, Component.literal("Логин"));
        name.setMaxLength(16);
        name.setValue(login);
        name.setHint(Component.literal("Логин"));
        name.setResponder(s -> login = s);
        name.setEditable(!state.hasAccount());
        addRenderableWidget(name);

        EditBox pass = new EditBox(font, x, 70, 180, 20, Component.literal("Пароль"));
        pass.setMaxLength(32);
        pass.setValue(password);
        pass.setHint(Component.literal("Пароль"));
        pass.setResponder(s -> password = s);
        pass.setFormatter((s, i) -> FormattedCharSequence.forward("*".repeat(s.length()), Style.EMPTY));
        addRenderableWidget(pass);

        if (!state.hasAccount()) {
            option(x, 95, () -> "Пол: " + (female ? "женский" : "мужской"), () -> { female = !female; rebuildWidgets(); });
            option(x, 117, () -> "Лицо: " + Appearance.FACES[face], () -> face = (face + 1) % Appearance.FACES.length);
            option(x, 139, () -> "Волосы: " + Appearance.HAIRS[hair], () -> hair = (hair + 1) % Appearance.HAIRS.length);
            option(x, 161, () -> "Кожа: " + Appearance.TONES[tone], () -> tone = (tone + 1) % Appearance.TONES.length);
            if (!female) {
                option(x, 183, () -> Appearance.BEARDS[beard], () -> beard = (beard + 1) % Appearance.BEARDS.length);
            }
        }
        addRenderableWidget(Button.builder(Component.literal(state.hasAccount() ? "Войти" : "Зарегистрироваться / войти"),
                b -> Net.toServer(new Net.Submit(login, password, look()))).bounds(x, 208, 180, 20).build());
        addRenderableWidget(Button.builder(Component.literal("Отключиться"), b -> {
            if (minecraft != null && minecraft.getConnection() != null) {
                minecraft.getConnection().getConnection().disconnect(Component.literal("Вход отменён"));
            }
        }).bounds(x + 200, 208, 110, 20).build());
    }

    private void option(int x, int y, Supplier<String> label, Runnable next) {
        addRenderableWidget(Button.builder(Component.literal(label.get()), b -> {
            next.run();
            b.setMessage(Component.literal(label.get()));
        }).bounds(x, y, 180, 20).build());
    }

    private void part(GuiGraphics g, ResourceLocation skin, int x, int y, int u, int v, int w, int h) {
        g.blit(skin, x, y, w * 5, h * 5, u, v, w, h, 64, 64);
    }

    @Override
    public void render(GuiGraphics g, int mouseX, int mouseY, float partial) {
        renderBackground(g);
        g.drawCenteredString(font, title, width / 2, 15, 0xFFFFFF);
        g.drawCenteredString(font, state.message(), width / 2, 30, 0xFF5555);
        if (!state.hasAccount()) { // предпросмотр спереди
            ResourceLocation skin = SkinFactory.get(look());
            int cx = width / 2 + 100, y = 45, arm = female ? 3 : 4;
            part(g, skin, cx - 20, y, 8, 8, 8, 8);
            part(g, skin, cx - 20, y, 40, 8, 8, 8);
            part(g, skin, cx - 20, y + 40, 20, 20, 8, 12);
            part(g, skin, cx - 20 - arm * 5, y + 40, 44, 20, arm, 12);
            part(g, skin, cx + 20, y + 40, 36, 52, arm, 12);
            part(g, skin, cx - 20, y + 100, 4, 20, 4, 12);
            part(g, skin, cx, y + 100, 20, 52, 4, 12);
        }
        super.render(g, mouseX, mouseY, partial);
    }

    @Override public boolean shouldCloseOnEsc() { return false; }
    @Override public boolean isPauseScreen() { return false; }
}
