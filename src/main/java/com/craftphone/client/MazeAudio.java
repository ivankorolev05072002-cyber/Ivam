package com.craftphone.client;

import com.craftphone.VoiceNet;
import java.util.UUID;

/**
 * Ретро-FPS звуки, синтезируемые на лету.
 * Это оригинальные короткие эффекты в духе классических шутеров 90-х,
 * не копии защищённых аудиозаписей Doom.
 */
final class MazeAudio {
    static final int PISTOL = 0, SHOTGUN = 1, CHAINGUN = 2, PLASMA = 3, ROCKET = 4;
    static final int MONSTER_SHOT = 5, HIT = 6, MONSTER_DEATH = 7,
            EXPLOSION = 8, PICKUP = 9, LEVEL_CLEAR = 10;

    private static final UUID[] CHANNELS = new UUID[11];
    static {
        for (int i = 0; i < CHANNELS.length; i++) CHANNELS[i] = new UUID(0x4D415A4541554449L, i + 1);
    }

    private MazeAudio() {}

    static void play(int sound) {
        if (sound < 0 || sound >= CHANNELS.length) return;
        Speaker.stop(CHANNELS[sound]);
        int frames = switch (sound) {
            case PISTOL -> 4;
            case SHOTGUN -> 7;
            case CHAINGUN -> 3;
            case PLASMA -> 6;
            case ROCKET, EXPLOSION -> 9;
            case MONSTER_SHOT, HIT, MONSTER_DEATH -> 5;
            case PICKUP -> 8;
            default -> 12;
        };
        short[][] pcm = new short[frames][VoiceNet.SAMPLES];
        long seed = 0x9E3779B97F4A7C15L ^ (sound * 0xD1B54A32D192ED03L);
        int total = frames * VoiceNet.SAMPLES;
        for (int n = 0; n < total; n++) {
            double t = n / 16000.0;
            double x = n / (double) total;
            double env;
            double f0, f1, noise, mix, amp;
            switch (sound) {
                case PISTOL -> { f0=150; f1=48; noise=0.82; mix=0.48; amp=0.72; env=Math.exp(-x*8); }
                case SHOTGUN -> { f0=95; f1=34; noise=1.0; mix=0.72; amp=0.95; env=Math.exp(-x*5.2); }
                case CHAINGUN -> { f0=210; f1=75; noise=0.76; mix=0.36; amp=0.62; env=Math.exp(-x*11); }
                case PLASMA -> { f0=980; f1=190; noise=0.10; mix=0.84; amp=0.56; env=Math.pow(1-x,1.3); }
                case ROCKET -> { f0=120; f1=42; noise=0.65; mix=0.78; amp=0.8; env=Math.min(1,x*8)*Math.exp(-x*2.6); }
                case MONSTER_SHOT -> { f0=360; f1=95; noise=0.38; mix=0.95; amp=0.48; env=Math.pow(1-x,0.7); }
                case HIT -> { f0=125; f1=52; noise=0.95; mix=0.3; amp=0.55; env=Math.exp(-x*7); }
                case MONSTER_DEATH -> { f0=270; f1=42; noise=0.42; mix=0.72; amp=0.62; env=Math.pow(1-x,1.4); }
                case EXPLOSION -> { f0=72; f1=28; noise=1.0; mix=0.88; amp=0.92; env=Math.exp(-x*3.1); }
                default -> { f0=600; f1=1100; noise=0.0; mix=1.0; amp=0.38; env=1.0; }
            }
            seed ^= seed << 13; seed ^= seed >>> 7; seed ^= seed << 17;
            double rnd = ((seed >>> 40) / (double)0xFFFFFF) * 2 - 1;
            double freq = f0 + (f1-f0)*x;
            double tone;
            if (sound == PICKUP || sound == LEVEL_CLEAR) {
                int note = sound == PICKUP ? Math.min(3, (int)(x*4)) : Math.min(3, (int)(x*4));
                double[] notes = sound == PICKUP ? new double[]{660,880,990,1320} : new double[]{392,523,659,784};
                freq = notes[note];
                tone = Math.sin(2*Math.PI*freq*t);
                env = sound == PICKUP ? 0.9 : 0.75;
            } else if (sound == PLASMA || sound == MONSTER_SHOT) {
                tone = Math.sin(2*Math.PI*freq*t) >= 0 ? 1 : -1;
                tone *= 0.75 + 0.25*Math.sin(2*Math.PI*17*t);
            } else {
                tone = Math.sin(2*Math.PI*freq*t) + 0.25*Math.sin(2*Math.PI*freq*2.03*t);
            }
            double sample = (tone*mix + rnd*noise) * env * amp;
            // Small 90s-style grit and hard transient, with safe headroom.
            sample = Math.tanh(sample*1.6) * 0.78;
            pcm[n / VoiceNet.SAMPLES][n % VoiceNet.SAMPLES] = (short)(sample * 32767);
        }
        for (short[] frame : pcm) Speaker.push(CHANNELS[sound], frame);
    }
}
