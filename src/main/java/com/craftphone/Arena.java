package com.craftphone;

import com.craftphone.client.ArenaClient;
import java.util.*;
import java.util.function.Supplier;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.server.level.ServerPlayer;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.event.entity.player.PlayerEvent;
import net.minecraftforge.event.server.ServerStoppedEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.DistExecutor;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.network.NetworkDirection;
import net.minecraftforge.network.NetworkEvent;
import net.minecraftforge.network.PacketDistributor;
import net.minecraftforge.network.simple.SimpleChannel;

/** Мультиплеер игр на ноутбуке. Здоровье, смерти и победителя считает сервер. */
@Mod.EventBusSubscriber(modid = CraftPhone.ID)
public final class Arena {
    public static final int CITY = 0, ALLEY = 1, TANKS = 2;
    public static final int JOIN = 0, LEAVE = 1, POS = 2, HIT = 3, START = 4, TOGGLE = 5, HEAL = 6, RESPAWN = 7;
    /** Флаги игрока. */
    public static final int WEAPON = 3, CAR = 4, HIDDEN = 8, MOVING = 16;

    /** Сообщение клиента. id: цель удара или номер переключателя; value: урон или счётчик выстрелов. */
    public record Up(int op, int mode, float x, float y, float angle, int flags, int value, int id) {
        void write(FriendlyByteBuf b) {
            b.writeByte(op);
            b.writeByte(mode);
            b.writeFloat(x);
            b.writeFloat(y);
            b.writeFloat(angle);
            b.writeByte(flags);
            b.writeVarInt(value);
            b.writeVarInt(id);
        }
        static Up read(FriendlyByteBuf b) {
            return new Up(b.readByte(), b.readByte(), b.readFloat(), b.readFloat(), b.readFloat(), b.readByte(),
                    b.readVarInt(), b.readVarInt());
        }
    }

    public record Player(int id, String name, float x, float y, float angle, int flags, int shots, int hp, int score,
                         int spawn, int life) {
        void write(FriendlyByteBuf b) {
            b.writeVarInt(id);
            b.writeUtf(name, 64);
            b.writeFloat(x);
            b.writeFloat(y);
            b.writeFloat(angle);
            b.writeByte(flags);
            b.writeVarInt(shots);
            b.writeVarInt(hp);
            b.writeVarInt(score);
            b.writeVarInt(spawn);
            b.writeVarInt(life);
        }
        static Player read(FriendlyByteBuf b) {
            return new Player(b.readVarInt(), b.readUtf(64), b.readFloat(), b.readFloat(), b.readFloat(), b.readByte(),
                    b.readVarInt(), b.readVarInt(), b.readVarInt(), b.readVarInt(), b.readVarInt());
        }
    }

    public record State(int mode, int me, boolean playing, int round, int level, String message,
                        List<Player> players, List<Integer> toggles) {
        void write(FriendlyByteBuf b) {
            b.writeByte(mode);
            b.writeVarInt(me);
            b.writeBoolean(playing);
            b.writeVarInt(round);
            b.writeVarInt(level);
            b.writeUtf(message, 200);
            b.writeCollection(players, (o, p) -> p.write(o));
            b.writeCollection(toggles, (o, i) -> o.writeVarInt(i));
        }
        static State read(FriendlyByteBuf b) {
            return new State(b.readByte(), b.readVarInt(), b.readBoolean(), b.readVarInt(), b.readVarInt(), b.readUtf(200),
                    b.readList(Player::read), b.readList(FriendlyByteBuf::readVarInt));
        }
    }

    private static final class Member {
        ServerPlayer player;
        float x, y, angle;
        int flags, shots, hp = 100, score, spawn, life, seen;
        final Map<Integer, Integer> lastHit = new HashMap<>();
    }

    private static final class Room {
        final Map<Integer, Member> members = new LinkedHashMap<>();
        final Set<Integer> toggles = new HashSet<>();
        boolean playing;
        int round, level;
        String message = "";
    }

    private static final Room[] ROOMS = {new Room(), new Room(), new Room()};
    private static int clock;

    static void register(SimpleChannel channel) {
        channel.registerMessage(9, Up.class, Up::write, Up::read, Arena::handleUp,
                Optional.of(NetworkDirection.PLAY_TO_SERVER));
        channel.registerMessage(10, State.class, State::write, State::read, Arena::handleState,
                Optional.of(NetworkDirection.PLAY_TO_CLIENT));
    }

    private static void handleState(State msg, Supplier<NetworkEvent.Context> ctx) {
        ctx.get().enqueueWork(() -> DistExecutor.unsafeRunWhenOn(Dist.CLIENT, () -> () -> ArenaClient.accept(msg)));
        ctx.get().setPacketHandled(true);
    }

    private static void handleUp(Up msg, Supplier<NetworkEvent.Context> ctx) {
        ctx.get().enqueueWork(() -> {
            ServerPlayer player = ctx.get().getSender();
            if (player != null) apply(player, msg);
        });
        ctx.get().setPacketHandled(true);
    }

    private static void apply(ServerPlayer player, Up up) {
        if (up.mode() < 0 || up.mode() >= ROOMS.length) return;
        Room room = ROOMS[up.mode()];
        int id = player.getId();
        if (up.op() == JOIN) {
            Member m = new Member();
            m.player = player;
            m.seen = clock;
            m.spawn = freeSpawn(room);
            if (up.mode() == ALLEY && room.playing) m.hp = 0; // ждёт следующего раунда зрителем
            room.members.put(id, m);
            return;
        }
        Member me = room.members.get(id);
        if (me == null) return;
        me.player = player; // после возрождения в мире объект игрока новый
        me.seen = clock;
        switch (up.op()) {
            case LEAVE -> {
                room.members.remove(id);
                if (room.members.isEmpty()) room.toggles.clear(); // пустая комната: стены снова целы
            }
            case POS -> {
                if (!Float.isFinite(up.x()) || !Float.isFinite(up.y()) || !Float.isFinite(up.angle())) return;
                me.x = up.x();
                me.y = up.y();
                me.angle = up.angle();
                me.flags = up.flags();
                me.shots = up.value();
            }
            case HIT -> hit(room, up, me);
            case START -> {
                if (up.mode() == ALLEY && !room.playing && room.members.size() >= 2) start(room);
            }
            case TOGGLE -> {
                if (me.hp <= 0 || room.toggles.size() >= 2000) return;
                // кирпич в танках только ломается; двери и фонари переключаются туда-обратно
                if (up.mode() == TANKS) room.toggles.add(up.id());
                else if (!room.toggles.remove(up.id())) room.toggles.add(up.id());
            }
            case HEAL -> {
                if (me.hp > 0) me.hp = Math.min(100, me.hp + 40);
            }
            case RESPAWN -> {
                if (up.mode() != ALLEY && me.hp <= 0) {
                    me.hp = 100;
                    me.life++;
                    me.spawn = (me.spawn + 3) % 8;
                }
            }
            default -> { }
        }
    }

    private static void hit(Room room, Up up, Member me) {
        Member target = room.members.get(up.id());
        boolean free = up.mode() != ALLEY; // свободная охота с возрождением
        if (target == null || target == me || me.hp <= 0 || target.hp <= 0 || !free && !room.playing) return;
        double reach = up.mode() == CITY ? 420 : up.mode() == TANKS ? 190 : 14;
        if (Math.hypot(target.x - me.x, target.y - me.y) > reach) return;
        Integer last = me.lastHit.get(up.id());
        if (last != null && clock - last < 2) return;
        me.lastHit.put(up.id(), clock);
        target.hp = Math.max(0, target.hp - Math.max(1, Math.min(100, up.value())));
        if (target.hp == 0) {
            if (free) me.score++;
            room.message = name(me) + " убил " + name(target);
        }
    }

    private static void start(Room room) {
        room.playing = true;
        room.round++;
        room.level = new Random().nextInt(20);
        room.toggles.clear();
        room.message = "";
        List<Integer> spawns = new ArrayList<>(List.of(0, 1, 2, 3, 4, 5, 6, 7));
        Collections.shuffle(spawns);
        int i = 0;
        for (Member m : room.members.values()) {
            m.hp = 100;
            m.spawn = spawns.get(i++ % spawns.size());
            m.lastHit.clear();
        }
    }

    private static int freeSpawn(Room room) {
        for (int i = 0; i < 8; i++) {
            int s = i;
            if (room.members.values().stream().noneMatch(m -> m.spawn == s)) return i;
        }
        return room.members.size() % 8;
    }

    private static String name(Member m) { return m.player.getGameProfile().getName(); }

    @SubscribeEvent
    public static void onTick(TickEvent.ServerTickEvent event) {
        if (event.phase != TickEvent.Phase.END) return;
        clock++;
        if (clock % 2 != 0) return;
        for (int mode = 0; mode < ROOMS.length; mode++) {
            Room room = ROOMS[mode];
            // тот, кто свернул игру или завис, выбывает через 10 секунд
            room.members.values().removeIf(m -> clock - m.seen > 200 || m.player.hasDisconnected());
            if (room.playing) {
                List<Member> alive = room.members.values().stream().filter(m -> m.hp > 0).toList();
                if (alive.size() <= 1) {
                    room.playing = false;
                    if (alive.isEmpty()) room.message = "Никто не выжил";
                    else {
                        alive.get(0).score++;
                        room.message = "Выжил и победил: " + name(alive.get(0));
                    }
                }
            }
            if (room.members.isEmpty()) {
                room.toggles.clear();
                continue;
            }
            List<Player> players = new ArrayList<>();
            room.members.forEach((id, m) -> players.add(new Player(id, name(m), m.x, m.y, m.angle, m.flags, m.shots,
                    m.hp, m.score, m.spawn, m.life)));
            for (Map.Entry<Integer, Member> e : room.members.entrySet()) {
                State state = new State(mode, e.getKey(), room.playing, room.round, room.level, room.message,
                        players, List.copyOf(room.toggles));
                ServerPlayer to = e.getValue().player;
                Net.CHANNEL.send(PacketDistributor.PLAYER.with(() -> to), state);
            }
        }
    }

    @SubscribeEvent
    public static void onLogout(PlayerEvent.PlayerLoggedOutEvent event) {
        for (Room room : ROOMS) room.members.remove(event.getEntity().getId());
    }

    @SubscribeEvent
    public static void onStop(ServerStoppedEvent event) {
        ROOMS[CITY] = new Room();
        ROOMS[ALLEY] = new Room();
        ROOMS[TANKS] = new Room();
    }
}
