package com.craftphone;

import com.craftphone.client.Voice;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.server.level.ServerPlayer;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.fml.DistExecutor;
import net.minecraftforge.network.NetworkDirection;
import net.minecraftforge.network.NetworkEvent;
import net.minecraftforge.network.PacketDistributor;
import net.minecraftforge.network.simple.SimpleChannel;

import java.io.ByteArrayOutputStream;
import java.util.*;
import java.util.function.Supplier;

/** Пересылка голоса: тем, кто рядом, или в голосовое сообщение. */
public class VoiceNet {
    public static final int RANGE = 25;          // дальность слышимости в блоках
    public static final int SAMPLES = 640;       // 40 мс при 16 кГц
    public static final int FRAME = 3 + SAMPLES / 2;
    public static final int MAX_FRAMES = 250;    // 10 секунд
    private static final Map<UUID, ByteArrayOutputStream> RECORDINGS = new HashMap<>();

    static void register(SimpleChannel channel) {
        channel.registerMessage(3, Up.class, Up::write, Up::read, VoiceNet::handleUp,
                Optional.of(NetworkDirection.PLAY_TO_SERVER));
        channel.registerMessage(4, Speech.class, Speech::write, Speech::read, VoiceNet::handleSpeech,
                Optional.of(NetworkDirection.PLAY_TO_CLIENT));
        channel.registerMessage(5, Clip.class, Clip::write, Clip::read, VoiceNet::handleClip,
                Optional.of(NetworkDirection.PLAY_TO_CLIENT));
    }

    public record Up(byte[] frame, boolean message) {
        void write(FriendlyByteBuf b) {
            b.writeByteArray(frame);
            b.writeBoolean(message);
        }
        static Up read(FriendlyByteBuf b) { return new Up(b.readByteArray(FRAME), b.readBoolean()); }
    }

    public record Speech(UUID speaker, byte[] frame, boolean call) {
        void write(FriendlyByteBuf b) {
            b.writeUUID(speaker);
            b.writeByteArray(frame);
            b.writeBoolean(call);
        }
        static Speech read(FriendlyByteBuf b) {
            return new Speech(b.readUUID(), b.readByteArray(FRAME), b.readBoolean());
        }
    }

    public record Clip(byte[] data) {
        void write(FriendlyByteBuf b) { b.writeByteArray(data); }
        static Clip read(FriendlyByteBuf b) { return new Clip(b.readByteArray(FRAME * MAX_FRAMES)); }
    }

    private static void handleUp(Up msg, Supplier<NetworkEvent.Context> ctx) {
        ctx.get().enqueueWork(() -> {
            ServerPlayer player = ctx.get().getSender();
            if (player == null || msg.frame().length != FRAME) return;
            if (msg.message()) {
                ByteArrayOutputStream out = RECORDINGS.get(player.getUUID());
                if (out != null && out.size() < FRAME * MAX_FRAMES) out.writeBytes(msg.frame());
                return;
            }
            Speech speech = new Speech(player.getUUID(), msg.frame(), false);
            UUID partner = Calls.partner(player.getUUID());
            if (partner != null) { // собеседник по телефону слышит на любом расстоянии
                ServerPlayer to = player.server.getPlayerList().getPlayer(partner);
                if (to != null) {
                    Net.CHANNEL.send(PacketDistributor.PLAYER.with(() -> to),
                            new Speech(player.getUUID(), msg.frame(), true));
                }
            }
            for (ServerPlayer other : player.server.getPlayerList().getPlayers()) {
                if (other == player || other.level() != player.level() || other.getUUID().equals(partner)) continue;
                if (other.distanceToSqr(player) > RANGE * RANGE) continue;
                if (player.isSpectator() && !other.isSpectator()) continue;
                Net.CHANNEL.send(PacketDistributor.PLAYER.with(() -> other), speech);
            }
        });
        ctx.get().setPacketHandled(true);
    }

    private static void handleSpeech(Speech msg, Supplier<NetworkEvent.Context> ctx) {
        ctx.get().enqueueWork(() ->
                DistExecutor.unsafeRunWhenOn(Dist.CLIENT, () -> () -> Voice.hear(msg.speaker(), msg.frame(), msg.call())));
        ctx.get().setPacketHandled(true);
    }

    private static void handleClip(Clip msg, Supplier<NetworkEvent.Context> ctx) {
        ctx.get().enqueueWork(() ->
                DistExecutor.unsafeRunWhenOn(Dist.CLIENT, () -> () -> Voice.playClip(msg.data())));
        ctx.get().setPacketHandled(true);
    }

    static void startRecording(ServerPlayer player) {
        RECORDINGS.put(player.getUUID(), new ByteArrayOutputStream());
    }

    static byte[] finishRecording(ServerPlayer player) {
        ByteArrayOutputStream out = RECORDINGS.remove(player.getUUID());
        return out == null || out.size() < FRAME * 5 ? null : out.toByteArray();
    }

    /** Отдаёт голосовое только отправителю или получателю. */
    static void sendClip(ServerPlayer player, UUID me, PhoneData data, int voiceId) {
        for (PhoneData.Msg m : data.messages) {
            if (voiceId != 0 && m.voiceId() == voiceId && (m.from().equals(me) || m.to().equals(me))) {
                Net.CHANNEL.send(PacketDistributor.PLAYER.with(() -> player), new Clip(m.voice()));
                return;
            }
        }
    }

    static int seconds(byte[] voice) {
        return voice.length == 0 ? 0 : Math.max(1, Math.round(voice.length / FRAME * 0.04f));
    }
}
