package com.craftphone;

import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.chat.Component;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.event.entity.player.PlayerEvent;
import net.minecraftforge.event.server.ServerStoppedEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.DistExecutor;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.network.NetworkEvent;
import net.minecraftforge.network.PacketDistributor;

import java.util.*;
import java.util.function.Supplier;

/** Звонки между телефонами: гудки до 30 секунд, разговор до 5 минут. */
@Mod.EventBusSubscriber(modid = CraftPhone.ID)
public class Calls {
    public static final int NONE = 0, OUTGOING = 1, INCOMING = 2, TALKING = 3, MESSAGE = 4;
    private static final int RING_TICKS = 30 * 20, TALK_TICKS = 5 * 60 * 20;

    /** Что показать игроку: состояние и имя собеседника. */
    public record State(int state, String name) {
        void write(FriendlyByteBuf b) {
            b.writeVarInt(state);
            b.writeUtf(name);
        }
        static State read(FriendlyByteBuf b) { return new State(b.readVarInt(), b.readUtf()); }
    }

    static void handleState(State msg, Supplier<NetworkEvent.Context> ctx) {
        ctx.get().enqueueWork(() -> DistExecutor.unsafeRunWhenOn(Dist.CLIENT,
                () -> () -> com.craftphone.client.CallScreen.accept(msg)));
        ctx.get().setPacketHandled(true);
    }

    private static final class Call {
        UUID from, to;               // игроки
        UUID fromAccount, toAccount; // их телефоны
        boolean active;
        int ticks;
    }

    private static final Map<UUID, Call> CALLS = new HashMap<>(); // по игроку, у звонка две записи

    static void start(ServerPlayer player, UUID me, UUID target, PhoneData data) {
        if (CALLS.containsKey(player.getUUID()) || me.equals(target) || !data.accounts.containsKey(target)) return;
        ServerPlayer other = null;
        for (ServerPlayer p : player.server.getPlayerList().getPlayers()) {
            if (p != player && data.carries(p, target)) other = p;
        }
        if (other == null) {
            player.sendSystemMessage(Component.literal("Абонент не в сети"));
            return;
        }
        if (CALLS.containsKey(other.getUUID())) {
            player.sendSystemMessage(Component.literal("Занято"));
            return;
        }
        Call call = new Call();
        call.from = player.getUUID();
        call.to = other.getUUID();
        call.fromAccount = me;
        call.toAccount = target;
        CALLS.put(call.from, call);
        CALLS.put(call.to, call);
        send(player, OUTGOING, data.accounts.get(target).name());
        send(other, INCOMING, data.accounts.get(me).name());
    }

    static void answer(ServerPlayer player, PhoneData data) {
        Call call = CALLS.get(player.getUUID());
        if (call == null || call.active || !call.to.equals(player.getUUID())) return;
        ServerPlayer caller = player.server.getPlayerList().getPlayer(call.from);
        if (caller == null || !data.accounts.containsKey(call.fromAccount)
                || !data.accounts.containsKey(call.toAccount)) {
            end(player.server, call);
            return;
        }
        call.active = true;
        call.ticks = 0;
        send(caller, TALKING, data.accounts.get(call.toAccount).name());
        send(player, TALKING, data.accounts.get(call.fromAccount).name());
    }

    static void hangUp(ServerPlayer player) {
        Call call = CALLS.get(player.getUUID());
        if (call != null) end(player.server, call);
    }

    /** С кем сейчас идёт разговор, или null. */
    static UUID partner(UUID player) {
        Call call = CALLS.get(player);
        if (call == null || !call.active) return null;
        return call.from.equals(player) ? call.to : call.from;
    }

    private static void end(MinecraftServer server, Call call) {
        for (UUID id : new UUID[] {call.from, call.to}) {
            CALLS.remove(id);
            ServerPlayer p = server.getPlayerList().getPlayer(id);
            if (p != null) send(p, NONE, "");
        }
    }

    private static void send(ServerPlayer player, int state, String name) {
        Net.CHANNEL.send(PacketDistributor.PLAYER.with(() -> player), new State(state, name));
    }

    @SubscribeEvent
    public static void onTick(TickEvent.ServerTickEvent event) {
        if (event.phase != TickEvent.Phase.END || CALLS.isEmpty()) return;
        MinecraftServer server = event.getServer();
        PhoneData data = PhoneData.get(server);
        for (Call call : new HashSet<>(CALLS.values())) {
            call.ticks++;
            boolean over = call.ticks >= (call.active ? TALK_TICKS : RING_TICKS);
            if (call.ticks % 20 == 0) { // телефон выбросили или аккаунт удалён
                ServerPlayer a = server.getPlayerList().getPlayer(call.from);
                ServerPlayer b = server.getPlayerList().getPlayer(call.to);
                over |= a == null || b == null || !data.carries(b, call.toAccount)
                        || !data.accounts.containsKey(call.fromAccount);
            }
            if (over) end(server, call);
        }
    }

    @SubscribeEvent
    public static void onLogout(PlayerEvent.PlayerLoggedOutEvent event) {
        if (event.getEntity() instanceof ServerPlayer player) hangUp(player);
    }

    @SubscribeEvent
    public static void onStop(ServerStoppedEvent event) { CALLS.clear(); }
}
