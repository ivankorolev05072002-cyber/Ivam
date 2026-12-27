package com.craftphone.client;

import com.craftphone.VoiceNet;

/** IMA ADPCM: сжимает звук в 4 раза. Каждый кадр декодируется сам по себе. */
class Adpcm {
    private static final int[] STEP = {
            7, 8, 9, 10, 11, 12, 13, 14, 16, 17, 19, 21, 23, 25, 28, 31, 34, 37, 41, 45, 50, 55, 60, 66,
            73, 80, 88, 97, 107, 118, 130, 143, 157, 173, 190, 209, 230, 253, 279, 307, 337, 371, 408,
            449, 494, 544, 598, 658, 724, 796, 876, 963, 1060, 1166, 1282, 1411, 1552, 1707, 1878, 2066,
            2272, 2499, 2749, 3024, 3327, 3660, 4026, 4428, 4871, 5358, 5894, 6484, 7132, 7845, 8630,
            9493, 10442, 11487, 12635, 13899, 15289, 16818, 18500, 20350, 22385, 24623, 27086, 29794, 32767};
    private static final int[] SHIFT = {-1, -1, -1, -1, 2, 4, 6, 8};

    private int value, index;

    private void apply(int n) {
        int step = STEP[index];
        int diff = step >> 3;
        if ((n & 4) != 0) diff += step;
        if ((n & 2) != 0) diff += step >> 1;
        if ((n & 1) != 0) diff += step >> 2;
        value = Math.max(-32768, Math.min(32767, value + ((n & 8) != 0 ? -diff : diff)));
        index = Math.max(0, Math.min(88, index + SHIFT[n & 7]));
    }

    private int encodeSample(int sample) {
        int step = STEP[index], diff = sample - value, n = 0;
        if (diff < 0) { n = 8; diff = -diff; }
        if (diff >= step) { n |= 4; diff -= step; }
        if (diff >= step >> 1) { n |= 2; diff -= step >> 1; }
        if (diff >= step >> 2) n |= 1;
        apply(n);
        return n;
    }

    /** pcm: 16 бит little-endian. */
    byte[] encode(byte[] pcm) {
        byte[] out = new byte[VoiceNet.FRAME];
        out[0] = (byte) (value >> 8);
        out[1] = (byte) value;
        out[2] = (byte) index;
        for (int i = 0; i < VoiceNet.SAMPLES; i++) {
            int sample = (short) ((pcm[i * 2] & 255) | pcm[i * 2 + 1] << 8);
            out[3 + i / 2] |= (byte) (encodeSample(sample) << (i % 2 * 4));
        }
        return out;
    }

    static short[] decode(byte[] data, int offset, float volume) {
        Adpcm state = new Adpcm();
        state.value = (short) (data[offset] << 8 | (data[offset + 1] & 255));
        state.index = Math.max(0, Math.min(88, data[offset + 2] & 255));
        short[] out = new short[VoiceNet.SAMPLES];
        for (int i = 0; i < VoiceNet.SAMPLES; i++) {
            state.apply(data[offset + 3 + i / 2] >> (i % 2 * 4) & 15);
            out[i] = (short) Math.max(-32768, Math.min(32767, state.value * volume));
        }
        return out;
    }
}
