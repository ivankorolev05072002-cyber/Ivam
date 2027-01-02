package com.kontib.reg;

import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.phys.Vec3;

import java.util.*;

/** Серверная логика входа и админ-действий. */
public class Auth {
    public static class Pending {
        public final Vec3 pos;
        public String device;
        public int ticks, fails;
        Pending(Vec3 pos) { this.pos = pos; }
    }

    public static final Map<UUID, Pending> PENDING = new HashMap<>();
    public static final Map<UUID, String> ONLINE = new HashMap<>();

    public static AccountData.Account account(ServerPlayer p) {
        String login = ONLINE.get(p.getUUID());
        return login == null ? null : AccountData.get(p.server).byLogin(login);
    }

    public static void start(ServerPlayer p) {
        PENDING.put(p.getUUID(), new Pending(p.position()));
        Net.send(p, new Net.RequestHello());
    }

    private static void kick(ServerPlayer p, String reason) {
        p.connection.disconnect(Component.literal(reason));
    }

    public static void hello(ServerPlayer p, String device) {
        Pending pending = PENDING.get(p.getUUID());
        if (pending == null || device.length() != 36) return;
        pending.device = device;
        AccountData.Account a = AccountData.get(p.server).byDeviceOrUuid(device, p.getStringUUID());
        if (a != null && a.banned) {
            kick(p, "Ваш аккаунт заблокирован");
            return;
        }
        Net.send(p, new Net.AuthState(false, a != null, a == null ? "" : a.login, ""));
    }

    public static void submit(ServerPlayer p, String login, String password, Appearance look) {
        Pending pending = PENDING.get(p.getUUID());
        if (pending == null || pending.device == null) return;
        AccountData data = AccountData.get(p.server);
        AccountData.Account own = data.byDeviceOrUuid(pending.device, p.getStringUUID());
        AccountData.Account a = own != null ? own : data.byLogin(login);

        if (!login.matches("[\\p{L}0-9_]{3,16}")) {
            fail(p, own, "Логин: 3-16 букв, цифр или _");
            return;
        }
        if (password.length() < 6 || password.length() > 32) {
            fail(p, own, "Пароль: от 6 до 32 символов");
            return;
        }
        if (a != null) {
            if (!a.login.equalsIgnoreCase(login) || !a.checkPassword(password)) {
                if (++pending.fails >= 5) kick(p, "Слишком много попыток");
                else fail(p, own, own != null ? "Неверный пароль" : "Логин занят или пароль неверный");
                return;
            }
            if (a.banned) {
                kick(p, "Ваш аккаунт заблокирован");
                return;
            }
            if (ONLINE.containsValue(a.login)) {
                kick(p, "Этот аккаунт уже в игре");
                return;
            }
        } else {
            a = data.create(login, password, look);
        }
        a.devices.add(pending.device);
        a.uuids.add(p.getStringUUID());
        data.setDirty();

        PENDING.remove(p.getUUID());
        ONLINE.put(p.getUUID(), a.login);
        p.refreshDisplayName();
        p.refreshTabListName();
        Net.send(p, new Net.AuthState(true, true, a.login, ""));
        syncProfiles(p);
        p.sendSystemMessage(Component.literal("Добро пожаловать, " + a.login + "!"));
    }

    private static void fail(ServerPlayer p, AccountData.Account own, String message) {
        Net.send(p, new Net.AuthState(false, own != null, own == null ? "" : own.login, message));
    }

    /** Отдаёт новичку все образы, а остальным образ новичка. */
    private static void syncProfiles(ServerPlayer joined) {
        AccountData data = AccountData.get(joined.server);
        for (ServerPlayer other : joined.server.getPlayerList().getPlayers()) {
            String login = ONLINE.get(other.getUUID());
            if (login == null) continue;
            AccountData.Account a = data.byLogin(login);
            if (a == null) continue; // аккаунт только что удалён
            Net.send(joined, new Net.Profile(other.getUUID(), a.login, a.look));
            if (other != joined) {
                AccountData.Account me = account(joined);
                Net.send(other, new Net.Profile(joined.getUUID(), me.login, me.look));
            }
        }
    }

    public static void openPanel(ServerPlayer p) {
        AccountData.Account me = account(p);
        if (me == null || !me.isAdmin()) {
            p.sendSystemMessage(Component.literal("Нет прав администратора"));
            return;
        }
        List<Net.Entry> list = AccountData.get(p.server).accounts.values().stream()
                .map(a -> new Net.Entry(a.login, a.banned, a.owner, a.perms)).toList();
        Net.send(p, new Net.AdminList(list, me.owner ? AccountData.ALL : me.perms, me.owner));
    }

    /** action: 0 = бан/разбан, 1 = удалить, 2 = переключить право bit. Все проверки на сервере. */
    public static void admin(ServerPlayer p, String login, int action, int bit) {
        AccountData data = AccountData.get(p.server);
        AccountData.Account me = account(p);
        AccountData.Account target = data.byLogin(login);
        if (me == null || target == null || target == me || target.owner) return;

        int need = action == 0 ? AccountData.BAN : action == 1 ? AccountData.DELETE : AccountData.GRANT;
        if (!me.can(need)) return;
        // Других админов трогает только Главный
        if (!me.owner && target.isAdmin()) return;

        if (action == 0) {
            target.banned = !target.banned;
            if (target.banned) kickAccount(p, target.login, "Ваш аккаунт заблокирован");
        } else if (action == 1) {
            kickAccount(p, target.login, "Ваш аккаунт удалён. Зайдите и создайте новый");
            data.accounts.remove(AccountData.key(target.login));
        } else if (action == 2) {
            // Нельзя выдать право, которого нет у тебя самого
            if ((bit != AccountData.BAN && bit != AccountData.DELETE && bit != AccountData.GRANT) || !me.can(bit)) return;
            target.perms ^= bit;
        }
        data.setDirty();
        openPanel(p);
    }

    private static void kickAccount(ServerPlayer admin, String login, String reason) {
        for (ServerPlayer other : List.copyOf(admin.server.getPlayerList().getPlayers())) {
            if (login.equals(ONLINE.get(other.getUUID()))) kick(other, reason);
        }
    }
}
