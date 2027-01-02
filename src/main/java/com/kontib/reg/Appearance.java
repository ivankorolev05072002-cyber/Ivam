package com.kontib.reg;

import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.FriendlyByteBuf;

public record Appearance(boolean female, int face, int hair, int beard, int tone) {
    public static final String[] FACES = {"Овальное", "Квадратное", "Острое"};
    public static final String[] HAIRS = {"Без волос", "Короткие", "Длинные", "Ирокез"};
    public static final String[] BEARDS = {"Без растительности", "Усы", "Эспаньолка", "Борода"};
    public static final String[] TONES = {"Светлая", "Средняя", "Тёмная"};
    public static final Appearance DEFAULT = new Appearance(false, 0, 1, 0, 0);

    public Appearance {
        face = Math.floorMod(face, FACES.length);
        hair = Math.floorMod(hair, HAIRS.length);
        beard = female ? 0 : Math.floorMod(beard, BEARDS.length);
        tone = Math.floorMod(tone, TONES.length);
    }

    public void write(FriendlyByteBuf b) {
        b.writeBoolean(female);
        b.writeVarInt(face);
        b.writeVarInt(hair);
        b.writeVarInt(beard);
        b.writeVarInt(tone);
    }

    public static Appearance read(FriendlyByteBuf b) {
        return new Appearance(b.readBoolean(), b.readVarInt(), b.readVarInt(), b.readVarInt(), b.readVarInt());
    }

    public CompoundTag save() {
        CompoundTag t = new CompoundTag();
        t.putBoolean("female", female);
        t.putInt("face", face);
        t.putInt("hair", hair);
        t.putInt("beard", beard);
        t.putInt("tone", tone);
        return t;
    }

    public static Appearance load(CompoundTag t) {
        return new Appearance(t.getBoolean("female"), t.getInt("face"), t.getInt("hair"), t.getInt("beard"), t.getInt("tone"));
    }
}
