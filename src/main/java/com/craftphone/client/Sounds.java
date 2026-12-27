package com.craftphone.client;

import com.craftphone.VoiceNet;

import java.util.UUID;

/** Простые звуки телефона, которые считаются прямо в игре. */
class Sounds {
    static final String[] NAMES = {"Капля", "Колокольчик", "Бип", "Мелодия"};
    static final UUID MESSAGE = new UUID(0, 3), RING = new UUID(0, 4);

    static void play(int kind) {
        switch (kind) {
            case 0 -> tone(MESSAGE, 0.18, 1400, 500);       // капля: тон быстро падает
            case 1 -> tone(MESSAGE, 0.5, 1568, 1568);
            case 2 -> {
                tone(MESSAGE, 0.08, 1000, 1000);
                tone(MESSAGE, 0.08, 1000, 1000);
            }
            default -> {
                for (int f : new int[] {523, 659, 784, 1047}) tone(MESSAGE, 0.12, f, f);
            }
        }
    }

    static void ring(int kind) {
        Speaker.stop(RING);
        for (int n = 0; n < 2; n++) {
            switch (kind) {
                case 0 -> { tone(RING, 0.18, 1400, 500); tone(RING, 0.18, 1600, 600); }
                case 1 -> { tone(RING, 0.3, 1568, 1568); tone(RING, 0.3, 1319, 1319); }
                case 2 -> { tone(RING, 0.15, 1000, 1000); tone(RING, 0.15, 750, 750); }
                default -> { for (int f : new int[] {659, 784, 988, 784}) tone(RING, 0.14, f, f); }
            }
        }
    }

    /** Гудок, пока ждём ответа. */
    static void beep() { tone(RING, 0.9, 425, 425); }

    private static void tone(UUID queue, double seconds, double from, double to) {
        int frames = Math.max(1, (int) Math.round(seconds / 0.04)), total = frames * VoiceNet.SAMPLES;
        double phase = 0;
        float volume = Voice.volume();
        for (int f = 0; f < frames; f++) {
            short[] out = new short[VoiceNet.SAMPLES];
            for (int i = 0; i < out.length; i++) {
                int n = f * out.length + i;
                phase += 2 * Math.PI * (from + (to - from) * n / total) / 16000;
                double envelope = Math.min(1, Math.min(n / 80.0, (total - n) / (total * 0.4)));
                out[i] = (short) (Math.sin(phase) * envelope * 6000 * volume);
            }
            Speaker.push(queue, out);
        }
    }
}
