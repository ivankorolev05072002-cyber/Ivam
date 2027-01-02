package com.craftphone.client;

import com.craftphone.VoiceNet;

import javax.sound.sampled.AudioSystem;
import javax.sound.sampled.SourceDataLine;
import java.util.*;

/** Смешивает всех говорящих и играет в отдельном потоке, чтобы не тормозить игру. */
class Speaker {
    static final UUID CLIP = new UUID(0, 0); // очередь голосового сообщения
    private static final Map<UUID, Deque<short[]>> QUEUES = new HashMap<>();
    private static final Set<UUID> PLAYING = new HashSet<>();
    static final UUID VIDEO = new UUID(0, 2); // звук видео
    private static final Map<UUID, Integer> WAITING = new HashMap<>();
    private static volatile Thread thread;

    static synchronized void push(UUID who, short[] frame) {
        Deque<short[]> queue = QUEUES.computeIfAbsent(who, k -> new ArrayDeque<>());
        queue.add(frame);
        if (!who.equals(CLIP) && !who.equals(VIDEO) && !who.equals(Sounds.MESSAGE) && !who.equals(Sounds.RING) && queue.size() > 15) queue.poll(); // не копим задержку
        if (thread == null || !thread.isAlive()) {
            thread = new Thread(Speaker::run, "CraftPhone voice");
            thread.setDaemon(true);
            thread.start();
        }
    }

    /** Старый поток закроет устройство, новый откроет его при следующем звуке. */
    static synchronized void reopen() { thread = null; }

    static synchronized void stop(UUID who) {
        QUEUES.remove(who);
        PLAYING.remove(who);
        WAITING.remove(who);
    }

    static synchronized void clear() {
        QUEUES.clear();
        PLAYING.clear();
        WAITING.clear();
    }

    private static synchronized int[] mix() {
        int[] sum = null;
        Iterator<Map.Entry<UUID, Deque<short[]>>> it = QUEUES.entrySet().iterator();
        while (it.hasNext()) {
            Map.Entry<UUID, Deque<short[]>> e = it.next();
            if (!PLAYING.contains(e.getKey())) {
                // небольшой запас против заиканий, но короткий хвост фразы долго не держим
                if (e.getValue().size() < 3 && WAITING.merge(e.getKey(), 1, Integer::sum) < 4) continue;
                WAITING.remove(e.getKey());
                PLAYING.add(e.getKey());
            }
            short[] frame = e.getValue().poll();
            if (frame == null) {
                PLAYING.remove(e.getKey());
                it.remove();
                continue;
            }
            if (sum == null) sum = new int[VoiceNet.SAMPLES];
            for (int i = 0; i < sum.length; i++) sum[i] += frame[i];
        }
        return sum;
    }

    private static void run() {
        try (SourceDataLine line = AudioSystem.getSourceDataLine(Voice.FORMAT)) {
            line.open(Voice.FORMAT, VoiceNet.SAMPLES * 2 * 4);
            line.start();
            byte[] out = new byte[VoiceNet.SAMPLES * 2];
            while (Thread.currentThread() == thread) {
                int[] sum = mix();
                // Устройство всегда получает данные, даже в тишине: иначе оно
                // по кругу повторяет последний кусочек звука.
                if (sum == null) Arrays.fill(out, (byte) 0);
                else for (int i = 0; i < sum.length; i++) {
                    int v = Math.max(-32768, Math.min(32767, sum[i]));
                    out[i * 2] = (byte) v;
                    out[i * 2 + 1] = (byte) (v >> 8);
                }
                line.write(out, 0, out.length);
            }
        } catch (Exception e) {
            e.printStackTrace();
        }
    }
}
