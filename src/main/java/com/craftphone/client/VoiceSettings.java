package com.craftphone.client;

import net.minecraftforge.fml.loading.FMLPaths;

import java.io.Reader;
import java.io.Writer;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Properties;

/** Настройки голоса, сохраняются в config/craftphone-voice.properties. */
class VoiceSettings {
    static String device = "";      // пусто = микрофон по умолчанию
    static int micGain = 100;       // проценты
    static int threshold = 25;      // порог для режима «по голосу»
    static int volume = 100;        // громкость других, проценты
    static boolean activation, muted, deaf;
    static int messageSound = 0, ringSound = 3; // номера из Sounds.NAMES

    static {
        load();
    }

    private static Path file() { return FMLPaths.CONFIGDIR.get().resolve("craftphone-voice.properties"); }

    private static int number(Properties p, String key, int def, int min, int max) {
        try {
            return Math.max(min, Math.min(max, Integer.parseInt(p.getProperty(key, "" + def))));
        } catch (NumberFormatException e) {
            return def;
        }
    }

    private static void load() {
        if (!Files.exists(file())) return;
        Properties p = new Properties();
        try (Reader in = Files.newBufferedReader(file(), StandardCharsets.UTF_8)) {
            p.load(in);
        } catch (Exception e) {
            e.printStackTrace();
            return;
        }
        device = p.getProperty("device", "");
        micGain = number(p, "micGain", 100, 25, 300);
        threshold = number(p, "threshold", 25, 5, 90);
        volume = number(p, "volume", 100, 0, 200);
        activation = Boolean.parseBoolean(p.getProperty("activation"));
        muted = Boolean.parseBoolean(p.getProperty("muted"));
        deaf = Boolean.parseBoolean(p.getProperty("deaf"));
        messageSound = number(p, "messageSound", 0, 0, 3);
        ringSound = number(p, "ringSound", 3, 0, 3);
    }

    static void save() {
        Properties p = new Properties();
        p.setProperty("device", device);
        p.setProperty("micGain", "" + micGain);
        p.setProperty("threshold", "" + threshold);
        p.setProperty("volume", "" + volume);
        p.setProperty("activation", "" + activation);
        p.setProperty("muted", "" + muted);
        p.setProperty("deaf", "" + deaf);
        p.setProperty("messageSound", "" + messageSound);
        p.setProperty("ringSound", "" + ringSound);
        try (Writer out = Files.newBufferedWriter(file(), StandardCharsets.UTF_8)) {
            p.store(out, "CraftPhone voice");
        } catch (Exception e) {
            e.printStackTrace();
        }
    }
}
