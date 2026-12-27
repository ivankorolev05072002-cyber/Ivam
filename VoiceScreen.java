package com.craftphone.client;

import net.minecraft.client.gui.GuiGraphics;

import java.util.List;

/** Настройки голоса и проверка микрофона. Открывается из телефона или клавишей K. */
public class VoiceScreen extends PhoneScreen {
    private final boolean fromPhone;

    public VoiceScreen(boolean fromPhone) {
        super("Голосовой чат", 176, 230);
        this.fromPhone = fromPhone;
    }

    @Override
    protected void back() {
        if (fromPhone) super.back(); else minecraft.setScreen(null);
    }

    @Override
    public void removed() {
        Voice.hearSelf = false;
        Voice.stopLoopback();
        VoiceSettings.save();
    }

    private void nextDevice() {
        List<String> names = Voice.devices();
        int next = names.indexOf(VoiceSettings.device) + 1; // после последнего снова «по умолчанию»
        VoiceSettings.device = next < names.size() ? names.get(next) : "";
        Voice.reset();
    }

    private static int clamp(int v, int min, int max) { return Math.max(min, Math.min(max, v)); }

    private void row(GuiGraphics g, int mx, int my, int y, String label, Runnable action) {
        button(g, mx, my, left + 4, y, W - 8, 16, label, action);
    }

    private void slider(GuiGraphics g, int mx, int my, int y, String label, Runnable minus, Runnable plus) {
        button(g, mx, my, left + 4, y, 18, 16, "-", minus);
        g.drawCenteredString(font, label, left + W / 2, y + 4, 0xFFFFFF);
        button(g, mx, my, left + W - 22, y, 18, 16, "+", plus);
    }

    @Override
    protected void content(GuiGraphics g, int mx, int my) {
        String name = VoiceSettings.device.isEmpty() ? "по умолчанию" : VoiceSettings.device;
        row(g, mx, my, top + 22, font.plainSubstrByWidth("Мик: " + name, W - 16), this::nextDevice);

        // полоска уровня; жёлтая черта показывает порог
        int x = left + 6, width = W - 12, y = top + 41;
        g.fill(x, y, x + width, y + 9, 0xFF10151F);
        boolean loud = Voice.level >= VoiceSettings.threshold;
        g.fill(x, y, x + width * Voice.level / 100, y + 9, loud ? 0xFF5DD35D : 0xFF4A6FA5);
        int mark = x + width * VoiceSettings.threshold / 100;
        g.fill(mark, y - 1, mark + 1, y + 10, 0xFFFFD866);

        row(g, mx, my, top + 53, "Микрофон: " + (VoiceSettings.muted ? "ВЫКЛ" : "вкл"), Voice::toggleMute);
        row(g, mx, my, top + 71, "Режим: " + (VoiceSettings.activation ? "по голосу"
                : "кнопка " + Voice.TALK.getTranslatedKeyMessage().getString()),
                () -> VoiceSettings.activation = !VoiceSettings.activation);
        slider(g, mx, my, top + 89, "Мой мик: " + VoiceSettings.micGain + "%",
                () -> VoiceSettings.micGain = clamp(VoiceSettings.micGain - 25, 25, 300),
                () -> VoiceSettings.micGain = clamp(VoiceSettings.micGain + 25, 25, 300));
        slider(g, mx, my, top + 107, "Порог: " + VoiceSettings.threshold,
                () -> VoiceSettings.threshold = clamp(VoiceSettings.threshold - 5, 5, 90),
                () -> VoiceSettings.threshold = clamp(VoiceSettings.threshold + 5, 5, 90));
        row(g, mx, my, top + 125, "Слышать других: " + (VoiceSettings.deaf ? "нет" : "да"), () -> {
            VoiceSettings.deaf = !VoiceSettings.deaf;
            Speaker.clear();
        });
        slider(g, mx, my, top + 143, "Другие: " + VoiceSettings.volume + "%",
                () -> VoiceSettings.volume = clamp(VoiceSettings.volume - 25, 0, 200),
                () -> VoiceSettings.volume = clamp(VoiceSettings.volume + 25, 0, 200));
        row(g, mx, my, top + 161, "Слышать себя: " + (Voice.hearSelf ? "да" : "нет"), () -> {
            Voice.hearSelf = !Voice.hearSelf;
            if (!Voice.hearSelf) Voice.stopLoopback();
        });
        g.drawCenteredString(font, "Пока открыто это меню,", left + W / 2, top + 188, 0x999999);
        g.drawCenteredString(font, "другие тебя не слышат", left + W / 2, top + 198, 0x999999);
    }
}
