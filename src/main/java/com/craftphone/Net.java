package com.craftphone;

import com.craftphone.client.ClientState;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.fml.DistExecutor;
import net.minecraftforge.network.NetworkDirection;
import net.minecraftforge.network.NetworkEvent;
import net.minecraftforge.network.NetworkRegistry;
import net.minecraftforge.network.PacketDistributor;
import net.minecraftforge.network.simple.SimpleChannel;

import java.util.*;
import java.util.function.Supplier;

public class Net {
    public static final int OPEN = 0, POST = 1, LIKE = 2, DELETE = 3, FOLLOW = 4, MESSAGE = 5;
    public static final int MAX_TEXT = 150;
    private static final UUID NOBODY = new UUID(0, 0);
    private static final Map<UUID, Long> LAST_SEND = new HashMap<>();

    public static final SimpleChannel CHANNEL = NetworkRegistry.newSimpleChannel(
            new ResourceLocation(CraftPhone.ID, "main"), () -> "1", "1"::equals, "1"::equals);

    public static void register() {
        CHANNEL.registerMessage(0, Action.class, Action::write, Action::read, Net::handleAction,
                Optional.of(NetworkDirection.PLAY_TO_SERVER));
        CHANNEL.registerMessage(1, Sync.class, Sync::write, Sync::read, Net::handleSync,
                Optional.of(NetworkDirection.PLAY_TO_CLIENT));
    }

    public static void send(int type, int postId, UUID target, String text) {
        CHANNEL.sendToServer(new Action(type, postId, target == null ? NOBODY : target, text));
    }

    public record Action(int type, int postId, UUID target, String text) {
        void write(FriendlyByteBuf b) {
            b.writeVarInt(type);
            b.writeVarInt(postId);
            b.writeUUID(target);
            b.writeUtf(text, MAX_TEXT);
        }
        static Action read(FriendlyByteBuf b) {
            return new Action(b.readVarInt(), b.readVarInt(), b.readUUID(), b.readUtf(MAX_TEXT));
        }
    }

    public record PostView(int id, UUID author, String text, int likes, boolean liked) {}
    public record MsgView(UUID from, UUID to, String text) {}

    public record Sync(List<PostView> posts, List<MsgView> messages, Set<UUID> follows,
                       Map<UUID, String> names, boolean admin) {
        void write(FriendlyByteBuf b) {
            b.writeCollection(posts, (o, p) -> {
                o.writeVarInt(p.id());
                o.writeUUID(p.author());
                o.writeUtf(p.text());
                o.writeVarInt(p.likes());
                o.writeBoolean(p.liked());
            });
            b.writeCollection(messages, (o, m) -> {
                o.writeUUID(m.from());
                o.writeUUID(m.to());
                o.writeUtf(m.text());
            });
            b.writeCollection(follows, (o, id) -> o.writeUUID(id));
            b.writeMap(names, (o, id) -> o.writeUUID(id), (o, s) -> o.writeUtf(s));
            b.writeBoolean(admin);
        }
        static Sync read(FriendlyByteBuf b) {
            List<PostView> posts = b.readList(i -> new PostView(
                    i.readVarInt(), i.readUUID(), i.readUtf(), i.readVarInt(), i.readBoolean()));
            List<MsgView> messages = b.readList(i -> new MsgView(i.readUUID(), i.readUUID(), i.readUtf()));
            Set<UUID> follows = new HashSet<>(b.readList(i -> i.readUUID()));
            Map<UUID, String> names = b.readMap(i -> i.readUUID(), i -> i.readUtf());
            return new Sync(posts, messages, follows, names, b.readBoolean());
        }
    }

    private static void handleSync(Sync msg, Supplier<NetworkEvent.Context> ctx) {
        ctx.get().enqueueWork(() ->
                DistExecutor.unsafeRunWhenOn(Dist.CLIENT, () -> () -> ClientState.accept(msg)));
        ctx.get().setPacketHandled(true);
    }

    private static void handleAction(Action a, Supplier<NetworkEvent.Context> ctx) {
        ctx.get().enqueueWork(() -> {
            ServerPlayer player = ctx.get().getSender();
            // сервер не доверяет клиенту: без телефона в инвентаре ничего не делаем
            if (player == null || !CraftPhone.hasPhone(player)) return;
            apply(player, a);
        });
        ctx.get().setPacketHandled(true);
    }

    private static boolean tooFast(UUID id) {
        long now = System.currentTimeMillis();
        if (now - LAST_SEND.getOrDefault(id, 0L) < 1000) return true;
        LAST_SEND.put(id, now);
        return false;
    }

    private static void apply(ServerPlayer player, Action a) {
        PhoneData data = PhoneData.get(player.server);
        UUID me = player.getUUID();
        String myName = player.getGameProfile().getName();
        data.names.put(me, myName);
        String text = a.text().trim();

        switch (a.type()) {
            case POST -> {
                if (text.isEmpty() || tooFast(me)) break;
                data.addPost(me, text);
                for (ServerPlayer other : player.server.getPlayerList().getPlayers()) {
                    if (data.follows.getOrDefault(other.getUUID(), Set.of()).contains(me) && CraftPhone.hasPhone(other)) {
                        other.displayClientMessage(Component.literal("Новый пост от " + myName), true);
                    }
                }
            }
            case LIKE -> {
                PhoneData.Post p = data.find(a.postId());
                if (p != null && !p.likes.remove(me)) p.likes.add(me);
            }
            case DELETE -> {
                PhoneData.Post p = data.find(a.postId());
                if (p != null && (p.author.equals(me) || player.hasPermissions(2))) data.posts.remove(p);
            }
            case FOLLOW -> {
                if (a.target().equals(me) || !data.names.containsKey(a.target())) break;
                Set<UUID> set = data.follows.computeIfAbsent(me, k -> new HashSet<>());
                if (!set.remove(a.target())) set.add(a.target());
            }
            case MESSAGE -> {
                if (text.isEmpty() || !data.names.containsKey(a.target()) || tooFast(me)) break;
                data.addMessage(me, a.target(), text);
                ServerPlayer to = player.server.getPlayerList().getPlayer(a.target());
                if (to != null && CraftPhone.hasPhone(to)) {
                    to.displayClientMessage(Component.literal("Новое сообщение от " + myName), true);
                }
            }
            default -> { }
        }
        data.setDirty();

        for (ServerPlayer p : player.server.getPlayerList().getPlayers()) {
            data.names.put(p.getUUID(), p.getGameProfile().getName());
        }
        if (a.type() == OPEN) {
            sync(player, data);
        } else {
            for (ServerPlayer p : player.server.getPlayerList().getPlayers()) {
                if (CraftPhone.hasPhone(p)) sync(p, data);
            }
        }
    }

    private static void sync(ServerPlayer player, PhoneData data) {
        UUID me = player.getUUID();
        List<PostView> posts = new ArrayList<>();
        for (PhoneData.Post p : data.posts) {
            posts.add(new PostView(p.id, p.author, p.text, p.likes.size(), p.likes.contains(me)));
        }
        List<MsgView> messages = new ArrayList<>();
        for (int i = data.messages.size() - 1; i >= 0 && messages.size() < 200; i--) {
            PhoneData.Msg m = data.messages.get(i);
            if (m.from().equals(me) || m.to().equals(me)) messages.add(0, new MsgView(m.from(), m.to(), m.text()));
        }
        Sync msg = new Sync(posts, messages, data.follows.getOrDefault(me, Set.of()),
                data.names, player.hasPermissions(2));
        CHANNEL.send(PacketDistributor.PLAYER.with(() -> player), msg);
    }
}
