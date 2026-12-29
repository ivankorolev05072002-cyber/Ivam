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

    // ---------- игры: у каждой очереди новый звук заменяет прежний ----------
    private static final UUID WEAPON = new UUID(0, 5), WORLD = new UUID(0, 6), VOICES = new UUID(0, 7), RAIN = new UUID(0, 8);

    static void shot(int weapon) {
        switch (weapon) {
            case 0 -> noise(WEAPON, 0.12, 2, 7000);   // пистолет
            case 1 -> noise(WEAPON, 0.28, 6, 10000);  // дробовик
            case 2 -> noise(WEAPON, 0.12, 3, 6000);   // пулемёт
            case 3 -> play(WEAPON, 0.16, 1800, 300);  // плазма
            default -> noise(WEAPON, 0.4, 14, 9000);  // ракета
        }
    }

    static void boom() { noise(WORLD, 0.55, 28, 14000); }

    static void pickup() {
        play(WORLD, 0.12, 700, 1400);
    }

    static void hurt() { play(VOICES, 0.16, 260, 110); }

    /** У каждого монстра свой голос: чем он крупнее, тем ниже. */
    static void monster(int kind) {
        double[] high = {320, 420, 220, 900, 120, 500, 100, 260, 90, 180};
        double f = high[Math.min(kind, high.length - 1)];
        play(VOICES, kind >= 6 ? 0.55 : 0.28, f, f * 0.4);
    }

    static void step() { noise(VOICES, 0.12, 20, 3500); }

    static void thud() { noise(WORLD, 0.14, 12, 9000); }

    /** Короткий писк для игр: от высоты from до высоты to. */
    static void blip(double from, double to, double seconds) { play(WEAPON, seconds, from, to); }

    static void car() { play(WORLD, 0.4, 70, 190); }

    static void engine(double speed) { play(VOICES, 0.16, 50 + speed * 14, 55 + speed * 16); }

    static void rain() { noise(RAIN, 0.56, 2, 900); }

    static void thunder() { noise(WORLD, 0.6, 60, 20000); }

    static void splash() { noise(VOICES, 0.16, 4, 3500); }

    static void glass() { noise(WEAPON, 0.14, 1, 6000); }

    static void heartbeat() { play(RAIN, 0.14, 90, 50); }

    static void siren() {
        Speaker.stop(VOICES);
        tone(VOICES, 0.24, 700, 950);
        tone(VOICES, 0.24, 950, 700);
    }

    static void win() {
        Speaker.stop(WORLD);
        for (int f : new int[] {523, 659, 784, 1047}) tone(WORLD, 0.12, f, f);
    }

    static void lose() { play(WORLD, 0.56, 400, 80); }

    private static void play(UUID queue, double seconds, double from, double to) {
        Speaker.stop(queue);
        tone(queue, seconds, from, to);
    }

    /** Шум с затуханием; чем больше smooth, тем глуше звук. */
    private static void noise(UUID queue, double seconds, int smooth, int loud) {
        Speaker.stop(queue);
        int frames = Math.max(3, (int) Math.round(seconds / 0.04)), total = frames * VoiceNet.SAMPLES;
        java.util.Random random = new java.util.Random();
        double value = 0, gain = Math.sqrt(smooth);
        float volume = Voice.volume();
        for (int f = 0; f < frames; f++) {
            short[] out = new short[VoiceNet.SAMPLES];
            for (int i = 0; i < out.length; i++) {
                double left = 1 - (double) (f * out.length + i) / total;
                value += (random.nextDouble() * 2 - 1 - value) / smooth;
                double v = Math.max(-1, Math.min(1, value * gain));
                out[i] = (short) (v * left * left * loud * volume);
            }
            Speaker.push(queue, out);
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
