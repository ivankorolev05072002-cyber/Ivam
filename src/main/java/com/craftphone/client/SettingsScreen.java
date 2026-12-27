package com.craftphone.client;

import com.craftphone.Net;
import net.minecraft.client.gui.GuiGraphics;

/** Фон главного экрана: узор или своё фото. */
public class SettingsScreen extends PhoneScreen {
    private static final String[] NAMES = {"Клетки", "Полосы", "Точки", "Кирпичи"};

    public SettingsScreen() { super("Настройки"); }

    @Override
    protected void content(GuiGraphics g, int mx, int my) {
        g.drawCenteredString(font, "Фон главного экрана", left + W / 2, top + 24, 0xFFFFFF);
        int half = (W - 16) / 2;
        for (int i = 0; i < Net.PATTERNS; i++) {
            int pattern = i;
            int x = left + 6 + (i % 2) * (half + 4), y = top + 38 + (i / 2) * 60;
            Wallpaper.pattern(g, i, x, y, half, 40);
            boolean current = ClientState.data.wallPhoto() == 0 && ClientState.data.pattern() == i;
            button(g, mx, my, x, y + 42, half, 14, (current ? "✔ " : "") + NAMES[i],
                    () -> Net.send(Net.SET_PATTERN, pattern, null, ""));
            hit(x, y, half, 40, () -> Net.send(Net.SET_PATTERN, pattern, null, ""), null);
        }
        button(g, mx, my, left + 6, top + 166, W - 12, 18, "Сделать фото для фона",
                () -> Camera.start(Camera.Purpose.WALLPAPER));
        button(g, mx, my, left + 6, top + 188, W - 12, 16,
                "♪ Сообщение: " + Sounds.NAMES[VoiceSettings.messageSound], () -> {
                    VoiceSettings.messageSound = (VoiceSettings.messageSound + 1) % Sounds.NAMES.length;
                    VoiceSettings.save();
                    Speaker.stop(Sounds.MESSAGE);
                    Sounds.play(VoiceSettings.messageSound);
                });
        button(g, mx, my, left + 6, top + 208, W - 12, 16,
                "☎ Звонок: " + Sounds.NAMES[VoiceSettings.ringSound], () -> {
                    VoiceSettings.ringSound = (VoiceSettings.ringSound + 1) % Sounds.NAMES.length;
                    VoiceSettings.save();
                    Sounds.ring(VoiceSettings.ringSound);
                });
    }
}
