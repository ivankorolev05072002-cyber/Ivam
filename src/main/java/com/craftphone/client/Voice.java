package com.craftphone.client;

import com.craftphone.CraftPhone;
import com.craftphone.Net;
import com.craftphone.VoiceNet;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraft.network.chat.Component;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.player.Player;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.event.ClientPlayerNetworkEvent;
import net.minecraftforge.client.event.RegisterKeyMappingsEvent;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import org.lwjgl.glfw.GLFW;

import javax.sound.sampled.*;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

/** Захват микрофона, режимы «кнопка» и «по голосу», горячие клавиши. */
@Mod.EventBusSubscriber(modid = CraftPhone.ID, value = Dist.CLIENT)
public class Voice {
    static final AudioFormat FORMAT = new AudioFormat(16000f, 16, 1, true, false);
    private static final String CATEGORY = "key.categories.craftphone";
    public static final KeyMapping TALK = new KeyMapping("key.craftphone.talk", GLFW.GLFW_KEY_V, CATEGORY);
    public static final KeyMapping MUTE = new KeyMapping("key.craftphone.mute", GLFW.GLFW_KEY_N, CATEGORY);
    public static final KeyMapping SETTINGS = new KeyMapping("key.craftphone.settings", GLFW.GLFW_KEY_K, CATEGORY);
    public static final KeyMapping CALL = new KeyMapping("key.craftphone.call", GLFW.GLFW_KEY_J, CATEGORY);
    private static final UUID LOOPBACK = new UUID(0, 1);

    private static TargetDataLine mic;
    private static boolean running, failed, message;
    private static Adpcm codec = new Adpcm();
    private static UUID target;
    private static int frames, hang;
    private static int silent;      // тиков подряд микрофон ничего не отдавал
    private static long failedAt;
    private static byte[] preroll;
    private static java.io.ByteArrayOutputStream film; // звук снимаемого видео
    static int level;          // 0..100, для полоски громкости
    static boolean hearSelf;   // только на время проверки

    @Mod.EventBusSubscriber(modid = CraftPhone.ID, value = Dist.CLIENT, bus = Mod.EventBusSubscriber.Bus.MOD)
    public static class Keys {
        @SubscribeEvent
        public static void register(RegisterKeyMappingsEvent event) {
            event.register(TALK);
            event.register(MUTE);
            event.register(SETTINGS);
            event.register(CALL);
        }
    }

    private static void say(String text) {
        Player player = Minecraft.getInstance().player;
        if (player != null) player.displayClientMessage(Component.literal(text), true);
    }

    static List<String> devices() {
        List<String> names = new ArrayList<>();
        DataLine.Info info = new DataLine.Info(TargetDataLine.class, FORMAT);
        for (Mixer.Info m : AudioSystem.getMixerInfo()) {
            if (AudioSystem.getMixer(m).isLineSupported(info)) names.add(m.getName());
        }
        return names;
    }

    private static TargetDataLine findMic() throws LineUnavailableException {
        DataLine.Info info = new DataLine.Info(TargetDataLine.class, FORMAT);
        for (Mixer.Info m : AudioSystem.getMixerInfo()) {
            if (m.getName().equals(VoiceSettings.device) && AudioSystem.getMixer(m).isLineSupported(info)) {
                return (TargetDataLine) AudioSystem.getMixer(m).getLine(info);
            }
        }
        return AudioSystem.getTargetDataLine(FORMAT); // выбранный не найден
    }

    private static boolean open() {
        if (running) return true;
        // занятое устройство пробуем снова: в режиме «по голосу» иначе молчали бы до перезахода
        if (failed && System.currentTimeMillis() - failedAt < 3000) return false;
        try {
            if (mic == null) {
                mic = findMic();
                mic.open(FORMAT, 32000);
            }
            mic.flush();
            mic.start();
            running = true;
            failed = false;
            silent = 0;
        } catch (Exception e) {
            if (mic != null) mic.close();
            mic = null;
            if (!failed) say("Микрофон не найден или занят");
            failed = true;
            failedAt = System.currentTimeMillis();
        }
        return running;
    }

    private static void halt() {
        if (running) {
            mic.stop();
            mic.flush();
        }
        running = false;
        level = hang = 0;
        preroll = null;
    }

    /** Закрыть устройство: после выбора другого микрофона или выхода из мира. */
    static void reset() {
        halt();
        if (mic != null) mic.close();
        mic = null;
        failed = false;
    }

    /** Начало и конец звонка: открываем микрофон и динамик заново, чтобы звук не «зависал». */
    static void reopen() {
        if (!message) reset();
        Speaker.reopen();
    }

    static void toggleMute() {
        VoiceSettings.muted = !VoiceSettings.muted;
        VoiceSettings.save();
    }

    static void stopLoopback() { Speaker.stop(LOOPBACK); }

    static boolean recording() { return message; }

    static void startFilm() {
        halt();
        failed = false;
        film = new java.io.ByteArrayOutputStream();
    }

    /** Возвращает записанный звук и освобождает микрофон. */
    static byte[] stopFilm() {
        byte[] sound = film == null ? new byte[0] : film.toByteArray();
        film = null;
        halt();
        return sound;
    }

    static int recordedSeconds() { return frames / 25; }

    static void startMessage(UUID to) {
        halt();
        failed = false;
        if (!open()) return;
        message = true;
        target = to;
        frames = 0;
        Net.send(Net.VOICE_START, 0, null, "");
    }

    static void sendMessage() {
        if (!message) return;
        message = false;
        halt();
        Net.send(Net.VOICE_SEND, 0, target, "");
    }

    static void cancelMessage() {
        if (!message) return;
        message = false;
        halt(); // сервер забудет запись при следующей
    }

    @SubscribeEvent
    public static void onTick(TickEvent.ClientTickEvent event) {
        if (event.phase != TickEvent.Phase.END) return;
        Minecraft mc = Minecraft.getInstance();
        if (mc.player == null) return;
        while (MUTE.consumeClick()) toggleMute();
        while (SETTINGS.consumeClick()) {
            if (mc.screen == null) mc.setScreen(new VoiceScreen(false));
        }
        if (message && !(mc.screen instanceof ChatScreen)) cancelMessage();

        boolean testing = mc.screen instanceof VoiceScreen; // в настройках другие не слышат
        boolean filming = film != null;
        if (filming && VoiceSettings.muted) return;
        boolean live = !filming && !message && !testing && !VoiceSettings.muted
                && (CallScreen.talking() || VoiceSettings.activation || (TALK.isDown() && mc.screen == null));

        if (!filming && !message && !testing && !live) {
            halt();
            failed = false;
            return;
        }
        if (!open()) return;

        byte[] pcm = new byte[VoiceNet.SAMPLES * 2];
        if (mic.available() >= pcm.length) silent = 0;
        else if (mic.available() == 0 && ++silent > 40) { // 2 секунды без звука: устройство зависло
            reset();
            return;
        }
        while (running && mic.available() >= pcm.length) {
            mic.read(pcm, 0, pcm.length);
            level = amplify(pcm);
            byte[] frame = codec.encode(pcm);
            if (filming) {
                if (film.size() < VoiceNet.FRAME * 750) film.writeBytes(frame);
            } else if (message) {
                Net.CHANNEL.sendToServer(new VoiceNet.Up(frame, true));
                if (++frames >= VoiceNet.MAX_FRAMES) sendMessage();
            } else if (testing) {
                if (hearSelf) Speaker.push(LOOPBACK, Adpcm.decode(frame, 0, 1f));
            } else {
                transmit(frame);
            }
        }
    }

    private static void transmit(byte[] frame) {
        if (VoiceSettings.activation) {
            if (level >= VoiceSettings.threshold) hang = 12; // ещё полсекунды после фразы
            if (hang == 0) {
                preroll = frame; // чтобы не обрезалось начало слова
                return;
            }
            hang--;
            if (preroll != null) Net.CHANNEL.sendToServer(new VoiceNet.Up(preroll, false));
            preroll = null;
        }
        Net.CHANNEL.sendToServer(new VoiceNet.Up(frame, false));
    }

    /** Применяет громкость микрофона и возвращает уровень 0..100. */
    private static int amplify(byte[] pcm) {
        double sum = 0;
        for (int i = 0; i < pcm.length; i += 2) {
            int v = (short) ((pcm[i] & 255) | pcm[i + 1] << 8);
            v = Math.max(-32768, Math.min(32767, v * VoiceSettings.micGain / 100));
            pcm[i] = (byte) v;
            pcm[i + 1] = (byte) (v >> 8);
            sum += (double) v * v;
        }
        double rms = Math.sqrt(sum / (pcm.length / 2));
        return (int) Math.min(100, Math.sqrt(rms / 32767) * 150);
    }

    static float volume() {
        Minecraft mc = Minecraft.getInstance();
        return mc.options.getSoundSourceVolume(SoundSource.MASTER)
                * mc.options.getSoundSourceVolume(SoundSource.VOICE)
                * VoiceSettings.volume / 100f;
    }

    /** Чем дальше говорящий, тем тише. */
    public static void hear(UUID speaker, byte[] frame, boolean call) {
        Minecraft mc = Minecraft.getInstance();
        if (VoiceSettings.deaf || mc.level == null || mc.player == null || frame.length != VoiceNet.FRAME) return;
        if (call) {
            Speaker.push(speaker, Adpcm.decode(frame, 0, volume()));
            return;
        }
        Player from = mc.level.getPlayerByUUID(speaker);
        if (from == null) return;
        float near = 6f;
        float fade = 1f - (from.distanceTo(mc.player) - near) / (VoiceNet.RANGE - near);
        float gain = Math.max(0f, Math.min(1f, fade));
        if (gain <= 0f) return;
        Speaker.push(speaker, Adpcm.decode(frame, 0, gain * volume()));
    }

    public static void playClip(byte[] data) {
        Speaker.stop(Speaker.CLIP);
        for (int i = 0; i + VoiceNet.FRAME <= data.length; i += VoiceNet.FRAME) {
            Speaker.push(Speaker.CLIP, Adpcm.decode(data, i, volume()));
        }
    }

    @SubscribeEvent
    public static void onLogout(ClientPlayerNetworkEvent.LoggingOut event) {
        message = false;
        film = null;
        reset();
        Speaker.clear();
    }
}
