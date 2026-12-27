package com.craftphone;

import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.StringTag;
import net.minecraft.nbt.Tag;

import java.util.ArrayList;
import java.util.List;

/** Онлайн-кошелёк одного аккаунта. */
public class Wallet {
    public static final int MAX_AMOUNT = 1_000_000_000;
    private static final int MAX_HISTORY = 10;

    public long balance;
    public boolean frozen;
    public String pin = "";
    public final List<String> history = new ArrayList<>(); // новые в начале
    int wrongTries;        // не сохраняется
    long lockedUntil;      // не сохраняется

    void log(String line) {
        history.add(0, line);
        while (history.size() > MAX_HISTORY) history.remove(history.size() - 1);
    }

    /** null, если PIN верный, иначе текст ошибки. */
    String checkPin(String entered) {
        long now = System.currentTimeMillis();
        if (now < lockedUntil) return "Слишком много попыток, подожди минуту";
        if (!pin.isEmpty() && pin.equals(entered)) {
            wrongTries = 0;
            return null;
        }
        if (++wrongTries >= 3) {
            wrongTries = 0;
            lockedUntil = now + 60_000;
        }
        return "Неверный PIN";
    }

    CompoundTag save() {
        CompoundTag t = new CompoundTag();
        t.putLong("balance", balance);
        t.putBoolean("frozen", frozen);
        t.putString("pin", pin);
        ListTag list = new ListTag();
        history.forEach(line -> list.add(StringTag.valueOf(line)));
        t.put("history", list);
        return t;
    }

    static Wallet load(CompoundTag t) {
        Wallet w = new Wallet();
        w.balance = t.getLong("balance");
        w.frozen = t.getBoolean("frozen");
        w.pin = t.getString("pin");
        ListTag list = t.getList("history", Tag.TAG_STRING);
        for (int i = 0; i < list.size(); i++) w.history.add(list.getString(i));
        return w;
    }
}
