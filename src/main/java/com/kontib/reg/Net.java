package com.kontib.reg;

import com.kontib.reg.client.ClientHandler;
import net.minecraft.network.FriendlyByteBuf;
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
import java.util.function.BiConsumer;
import java.util.function.Function;
import java.util.function.Supplier;

public class Net {
    private static final SimpleChannel CH = NetworkRegistry.newSimpleChannel(
            new ResourceLocation(KontibMod.ID, "main"), () -> "1", "1"::equals, "1"::equals);
    private static int id = 0;

    public record RequestHello() {}
    public record Hello(String device) {}
    public record AuthState(boolean done, boolean hasAccount, String login, String message) {}
    public record Submit(String login, String password, Appearance look) {}
    public record Profile(UUID uuid, String login, Appearance look) {}
    public record Entry(String login, boolean banned, boolean owner, int perms) {}
    public record AdminList(List<Entry> entries, int myPerms, boolean iAmOwner) {}
    public record AdminAction(String login, int action, int bit) {}

    public static void register() {
        toClient(RequestHello.class, (m, b) -> {}, b -> new RequestHello(),
                m -> DistExecutor.unsafeRunWhenOn(Dist.CLIENT, () -> () -> ClientHandler.sendHello()));
        toClient(AuthState.class, (m, b) -> {
            b.writeBoolean(m.done); b.writeBoolean(m.hasAccount); b.writeUtf(m.login); b.writeUtf(m.message);
        }, b -> new AuthState(b.readBoolean(), b.readBoolean(), b.readUtf(), b.readUtf()),
                m -> DistExecutor.unsafeRunWhenOn(Dist.CLIENT, () -> () -> ClientHandler.auth(m)));
        toClient(Profile.class, (m, b) -> {
            b.writeUUID(m.uuid); b.writeUtf(m.login); m.look.write(b);
        }, b -> new Profile(b.readUUID(), b.readUtf(), Appearance.read(b)),
                m -> DistExecutor.unsafeRunWhenOn(Dist.CLIENT, () -> () -> ClientHandler.profile(m)));
        toClient(AdminList.class, (m, b) -> {
            b.writeCollection(m.entries, (buf, e) -> {
                buf.writeUtf(e.login); buf.writeBoolean(e.banned); buf.writeBoolean(e.owner); buf.writeVarInt(e.perms);
            });
            b.writeVarInt(m.myPerms); b.writeBoolean(m.iAmOwner);
        }, b -> new AdminList(b.readList(buf -> new Entry(buf.readUtf(), buf.readBoolean(), buf.readBoolean(), buf.readVarInt())),
                b.readVarInt(), b.readBoolean()),
                m -> DistExecutor.unsafeRunWhenOn(Dist.CLIENT, () -> () -> ClientHandler.admin(m)));

        toServer(Hello.class, (m, b) -> b.writeUtf(m.device, 36), b -> new Hello(b.readUtf(36)),
                (m, p) -> Auth.hello(p, m.device));
        toServer(Submit.class, (m, b) -> {
            b.writeUtf(m.login, 16); b.writeUtf(m.password, 32); m.look.write(b);
        }, b -> new Submit(b.readUtf(16), b.readUtf(32), Appearance.read(b)),
                (m, p) -> Auth.submit(p, m.login, m.password, m.look));
        toServer(AdminAction.class, (m, b) -> {
            b.writeUtf(m.login, 16); b.writeVarInt(m.action); b.writeVarInt(m.bit);
        }, b -> new AdminAction(b.readUtf(16), b.readVarInt(), b.readVarInt()),
                (m, p) -> Auth.admin(p, m.login, m.action, m.bit));
    }

    private static <T> void toClient(Class<T> type, BiConsumer<T, FriendlyByteBuf> enc,
                                     Function<FriendlyByteBuf, T> dec, java.util.function.Consumer<T> handler) {
        CH.registerMessage(id++, type, enc, dec, (T m, Supplier<NetworkEvent.Context> ctx) -> {
            ctx.get().enqueueWork(() -> handler.accept(m));
            ctx.get().setPacketHandled(true);
        }, Optional.of(NetworkDirection.PLAY_TO_CLIENT));
    }

    private static <T> void toServer(Class<T> type, BiConsumer<T, FriendlyByteBuf> enc,
                                     Function<FriendlyByteBuf, T> dec, BiConsumer<T, ServerPlayer> handler) {
        CH.registerMessage(id++, type, enc, dec, (T m, Supplier<NetworkEvent.Context> ctx) -> {
            ctx.get().enqueueWork(() -> {
                ServerPlayer p = ctx.get().getSender();
                if (p != null) handler.accept(m, p);
            });
            ctx.get().setPacketHandled(true);
        }, Optional.of(NetworkDirection.PLAY_TO_SERVER));
    }

    public static void send(ServerPlayer p, Object message) {
        CH.send(PacketDistributor.PLAYER.with(() -> p), message);
    }

    public static void toServer(Object message) {
        CH.sendToServer(message);
    }
}
