package com.kontib.reg;

import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.StringTag;
import net.minecraft.nbt.Tag;
import net.minecraft.server.MinecraftServer;
import net.minecraft.world.level.saveddata.SavedData;

import javax.crypto.SecretKeyFactory;
import javax.crypto.spec.PBEKeySpec;
import java.security.MessageDigest;
import java.security.SecureRandom;
import java.util.*;

/** Все аккаунты. Хранится в world/data/kontibreg.dat */
public class AccountData extends SavedData {
    public static final int BAN = 1, DELETE = 2, GRANT = 4, ALL = 7;
    private static final SecureRandom RANDOM = new SecureRandom();

    public static class Account {
        public String login;
        public byte[] salt, hash;
        public Appearance look;
        public final Set<String> devices = new HashSet<>();
        public final Set<String> uuids = new HashSet<>();
        public boolean banned, owner;
        public int perms;

        public boolean can(int perm) { return owner || (perms & perm) != 0; }
        public boolean isAdmin() { return owner || perms != 0; }
        public boolean checkPassword(String password) {
            return MessageDigest.isEqual(hash, pbkdf2(password, salt));
        }
    }

    public final Map<String, Account> accounts = new LinkedHashMap<>();
    public boolean adminClaimed;
    public String adminKey = "";

    public static AccountData get(MinecraftServer server) {
        return server.overworld().getDataStorage().computeIfAbsent(AccountData::load, AccountData::new, "kontibreg");
    }

    public static String key(String login) { return login.toLowerCase(Locale.ROOT); }

    public Account byLogin(String login) { return accounts.get(key(login)); }

    public Account byDeviceOrUuid(String device, String uuid) {
        for (Account a : accounts.values()) if (a.devices.contains(device)) return a;
        for (Account a : accounts.values()) if (a.uuids.contains(uuid)) return a;
        return null;
    }

    public Account create(String login, String password, Appearance look) {
        Account a = new Account();
        a.login = login;
        a.salt = new byte[16];
        RANDOM.nextBytes(a.salt);
        a.hash = pbkdf2(password, a.salt);
        a.look = look;
        accounts.put(key(login), a);
        setDirty();
        return a;
    }

    public String ensureAdminKey() {
        if (adminKey.isEmpty()) {
            adminKey = String.format("%08X%08X", RANDOM.nextInt(), RANDOM.nextInt());
            setDirty();
        }
        return adminKey;
    }

    private static byte[] pbkdf2(String password, byte[] salt) {
        try {
            PBEKeySpec spec = new PBEKeySpec(password.toCharArray(), salt, 65536, 256);
            return SecretKeyFactory.getInstance("PBKDF2WithHmacSHA256").generateSecret(spec).getEncoded();
        } catch (Exception e) {
            throw new IllegalStateException(e);
        }
    }

    private static ListTag strings(Set<String> set) {
        ListTag list = new ListTag();
        set.forEach(s -> list.add(StringTag.valueOf(s)));
        return list;
    }

    @Override
    public CompoundTag save(CompoundTag tag) {
        ListTag list = new ListTag();
        for (Account a : accounts.values()) {
            CompoundTag t = new CompoundTag();
            t.putString("login", a.login);
            t.putByteArray("salt", a.salt);
            t.putByteArray("hash", a.hash);
            t.put("look", a.look.save());
            t.put("devices", strings(a.devices));
            t.put("uuids", strings(a.uuids));
            t.putBoolean("banned", a.banned);
            t.putBoolean("owner", a.owner);
            t.putInt("perms", a.perms);
            list.add(t);
        }
        tag.put("accounts", list);
        tag.putBoolean("adminClaimed", adminClaimed);
        tag.putString("adminKey", adminKey);
        return tag;
    }

    public static AccountData load(CompoundTag tag) {
        AccountData data = new AccountData();
        for (Tag raw : tag.getList("accounts", Tag.TAG_COMPOUND)) {
            CompoundTag t = (CompoundTag) raw;
            Account a = new Account();
            a.login = t.getString("login");
            a.salt = t.getByteArray("salt");
            a.hash = t.getByteArray("hash");
            a.look = Appearance.load(t.getCompound("look"));
            t.getList("devices", Tag.TAG_STRING).forEach(s -> a.devices.add(s.getAsString()));
            t.getList("uuids", Tag.TAG_STRING).forEach(s -> a.uuids.add(s.getAsString()));
            a.banned = t.getBoolean("banned");
            a.owner = t.getBoolean("owner");
            a.perms = t.getInt("perms");
            data.accounts.put(key(a.login), a);
        }
        data.adminClaimed = tag.getBoolean("adminClaimed");
        data.adminKey = tag.getString("adminKey");
        return data;
    }
}
