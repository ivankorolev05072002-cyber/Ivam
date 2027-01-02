package com.craftphone;

import com.craftphone.client.ClientHooks;
import com.craftphone.client.ClientState;
import net.minecraft.core.BlockPos;
import net.minecraft.world.phys.Vec3;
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
    public static final int OPEN = 0, POST = 1, LIKE = 2, DELETE = 3, FOLLOW = 4, MESSAGE = 5, PHOTO = 6, PHOTO_GET = 7,
            VOICE_START = 8, VOICE_SEND = 9, VOICE_GET = 10, FLASH = 11,
            SET_PIN = 12, TRANSFER = 13, TOP_UP = 14, FREEZE = 15, DELETE_ACCOUNT = 16,
            SET_PATTERN = 17, SET_WALL_PHOTO = 18, SET_AVATAR = 19,
            UPLOAD = 20, VIDEO_POST = 21, VIDEO_GET = 22, VACANCY_ADD = 23, VACANCY_DEL = 24,
            APP_INSTALL = 25, APP_REMOVE = 26, STORAGE_UP = 27,
            VIDEO_SEND = 28, SAVE_PHOTO = 29, SAVE_VIDEO = 30, GAL_DEL = 31, GAL_POST = 32, GAL_SEND = 33,
            EDIT_POST = 34, EDIT_PHOTO = 35, EDIT_MSG = 36,
            CALL_START = 41, CALL_ANSWER = 42, CALL_END = 43,
            LINK = 44, UNLINK = 45, PHOTO_SEND = 46;
    public static final int MAX_VIDEO = 2_500_000;   // байт на одно видео
    public static final int CHUNK = 18_000;        // видео уходит на сервер частями
    public static final int MAX_TITLE = 32, MAX_PAY = 20;
    private static final int MAX_WIRE = 256;
    private static final Map<UUID, java.io.ByteArrayOutputStream> UPLOADS = new HashMap<>();
    public static final int PATTERNS = 4;
    /** Кто сейчас сидит за ноутбуком и за каким. */
    private static final Map<UUID, BlockPos> LAPTOPS = new HashMap<>();
    // PHOTO_W x PHOTO_H — размер на экране и размер старых снимков
    public static final int PHOTO_W = 128, PHOTO_H = 72, OLD_BYTES = PHOTO_W * PHOTO_H * 2; // RGB565
    public static final int IMG_W = 320, IMG_H = 180, PHOTO_BYTES = IMG_W * IMG_H * 2; // новые фото
    public static final int VIDEO_W = 256, VIDEO_H = 144;

    public static boolean isImage(byte[] data) {
        return data.length == PHOTO_BYTES || data.length == OLD_BYTES; // старые фото тоже открываются
    }
    public static final int MAX_CAPTION = 50;
    private static final byte[] NO_PHOTO = new byte[0];
    public static final int MAX_TEXT = 150;
    private static final UUID NOBODY = new UUID(0, 0);
    private static final Map<UUID, Long> LAST_SEND = new HashMap<>();

    public static final SimpleChannel CHANNEL = NetworkRegistry.newSimpleChannel(
            new ResourceLocation(CraftPhone.ID, "main"), () -> "18", "18"::equals, "18"::equals);

    public static void register() {
        CHANNEL.registerMessage(0, Action.class, Action::write, Action::read, Net::handleAction,
                Optional.of(NetworkDirection.PLAY_TO_SERVER));
        CHANNEL.registerMessage(1, Sync.class, Sync::write, Sync::read, Net::handleSync,
                Optional.of(NetworkDirection.PLAY_TO_CLIENT));
        CHANNEL.registerMessage(2, Photo.class, Photo::write, Photo::read, Net::handlePhoto,
                Optional.of(NetworkDirection.PLAY_TO_CLIENT));
        VoiceNet.register(CHANNEL);
        Arena.register(CHANNEL);
        CHANNEL.registerMessage(8, Calls.State.class, Calls.State::write, Calls.State::read, Calls::handleState,
                java.util.Optional.of(net.minecraftforge.network.NetworkDirection.PLAY_TO_CLIENT));
        CHANNEL.registerMessage(7, Video.class, Video::write, Video::read, Net::handleVideo,
                Optional.of(NetworkDirection.PLAY_TO_CLIENT));
        CHANNEL.registerMessage(6, OpenLaptop.class, OpenLaptop::write, OpenLaptop::read, Net::handleOpenLaptop,
                Optional.of(NetworkDirection.PLAY_TO_CLIENT));
    }

    public static void send(int type, int postId, UUID target, String text) {
        CHANNEL.sendToServer(new Action(type, postId, target == null ? NOBODY : target, text, NO_PHOTO, ClientState.laptop));
    }

    /** Картинки и видео не влезают в один пакет, поэтому сначала уходят частями. */
    private static void upload(byte[] data) {
        for (int at = 0; at < data.length; at += CHUNK) {
            byte[] part = Arrays.copyOfRange(data, at, Math.min(data.length, at + CHUNK));
            CHANNEL.sendToServer(new Action(UPLOAD, at, NOBODY, "", part, ClientState.laptop));
        }
    }

    public static void sendImage(int type, byte[] image) {
        sendImage(type, 0, image);
    }

    public static void sendImageTo(int type, UUID target, byte[] image) {
        upload(image);
        CHANNEL.sendToServer(new Action(type, 0, target, "", NO_PHOTO, ClientState.laptop));
    }

    public static void sendImage(int type, int id, byte[] image) {
        upload(image);
        CHANNEL.sendToServer(new Action(type, id, NOBODY, "", NO_PHOTO, ClientState.laptop));
    }

    public static void sendPhoto(String caption, byte[] photo) {
        upload(photo);
        CHANNEL.sendToServer(new Action(PHOTO, 0, NOBODY, caption, NO_PHOTO, ClientState.laptop));
    }

    public static void sendVideo(int type, UUID target, String caption, byte[] thumbnail, byte[] video) {
        byte[] both = Arrays.copyOf(thumbnail, thumbnail.length + video.length); // обложка, за ней видео
        System.arraycopy(video, 0, both, thumbnail.length, video.length);
        upload(both);
        CHANNEL.sendToServer(new Action(type, 0, target == null ? NOBODY : target, caption, NO_PHOTO, ClientState.laptop));
    }

    /** Видео идёт клиенту частями: один пакет не может быть больше мегабайта. */
    public record Video(int postId, int at, int total, byte[] data) {
        void write(FriendlyByteBuf b) {
            b.writeVarInt(postId);
            b.writeVarInt(at);
            b.writeVarInt(total);
            b.writeByteArray(data);
        }
        static Video read(FriendlyByteBuf b) {
            return new Video(b.readVarInt(), b.readVarInt(), b.readVarInt(), b.readByteArray(500_000));
        }
    }

    private static void sendClip(ServerPlayer player, int id, byte[] video) {
        for (int at = 0; at < video.length; at += 500_000) {
            Video part = new Video(id, at, video.length, Arrays.copyOfRange(video, at, Math.min(video.length, at + 500_000)));
            CHANNEL.send(PacketDistributor.PLAYER.with(() -> player), part);
        }
    }

    private static void handleVideo(Video msg, Supplier<NetworkEvent.Context> ctx) {
        ctx.get().enqueueWork(() ->
                DistExecutor.unsafeRunWhenOn(Dist.CLIENT, () -> () -> ClientState.acceptVideo(msg)));
        ctx.get().setPacketHandled(true);
    }

    public record Photo(int postId, byte[] data) {
        void write(FriendlyByteBuf b) {
            b.writeVarInt(postId);
            b.writeByteArray(data);
        }
        static Photo read(FriendlyByteBuf b) {
            return new Photo(b.readVarInt(), b.readByteArray(PHOTO_BYTES));
        }
    }

    private static void handlePhoto(Photo msg, Supplier<NetworkEvent.Context> ctx) {
        ctx.get().enqueueWork(() ->
                DistExecutor.unsafeRunWhenOn(Dist.CLIENT, () -> () -> ClientState.acceptPhoto(msg)));
        ctx.get().setPacketHandled(true);
    }

    public record Action(int type, int postId, UUID target, String text, byte[] photo, BlockPos laptop) {
        void write(FriendlyByteBuf b) {
            b.writeVarInt(type);
            b.writeVarInt(postId);
            b.writeUUID(target);
            b.writeUtf(text, MAX_WIRE);
            b.writeByteArray(photo);
            b.writeBoolean(laptop != null);
            if (laptop != null) b.writeBlockPos(laptop);
        }
        static Action read(FriendlyByteBuf b) {
            return new Action(b.readVarInt(), b.readVarInt(), b.readUUID(), b.readUtf(MAX_WIRE), b.readByteArray(CHUNK),
                    b.readBoolean() ? b.readBlockPos() : null);
        }
    }

    public record PostView(int id, UUID author, String text, int likes, boolean liked, boolean photo, boolean video,
                           int image) {}
    public record VacancyView(int id, UUID author, String title, String pay, String text) {}
    public record MsgView(UUID from, UUID to, String text, int voiceId, int seconds) {}

    public record Sync(List<PostView> posts, List<MsgView> messages, Set<UUID> follows,
                       Map<UUID, String> names, UUID me,
                       long balance, boolean frozen, boolean hasPin, List<String> history,
                       boolean admin, Set<UUID> frozenAccounts, Map<UUID, Long> balances,
                       Map<UUID, Integer> avatars, int pattern, int wallPhoto, List<VacancyView> vacancies,
                       int apps, int storage,
                       List<Integer> gallery, Map<UUID, Integer> followers, String linked) {
        void write(FriendlyByteBuf b) {
            b.writeCollection(posts, (o, p) -> {
                o.writeVarInt(p.id());
                o.writeUUID(p.author());
                o.writeUtf(p.text());
                o.writeVarInt(p.likes());
                o.writeBoolean(p.liked());
                o.writeBoolean(p.photo());
                o.writeBoolean(p.video());
                o.writeVarInt(p.image());
            });
            b.writeCollection(messages, (o, m) -> {
                o.writeUUID(m.from());
                o.writeUUID(m.to());
                o.writeUtf(m.text());
                o.writeVarInt(m.voiceId());
                o.writeVarInt(m.seconds());
            });
            b.writeCollection(follows, (o, id) -> o.writeUUID(id));
            b.writeMap(names, (o, id) -> o.writeUUID(id), (o, s) -> o.writeUtf(s));
            b.writeUUID(me);
            b.writeLong(balance);
            b.writeBoolean(frozen);
            b.writeBoolean(hasPin);
            b.writeCollection(history, (o, s) -> o.writeUtf(s));
            b.writeBoolean(admin);
            b.writeCollection(frozenAccounts, (o, id) -> o.writeUUID(id));
            b.writeMap(balances, (o, id) -> o.writeUUID(id), (o, v) -> o.writeLong(v));
            b.writeMap(avatars, (o, id) -> o.writeUUID(id), (o, v) -> o.writeVarInt(v));
            b.writeVarInt(pattern);
            b.writeVarInt(wallPhoto);
            b.writeCollection(vacancies, (o, v) -> {
                o.writeVarInt(v.id());
                o.writeUUID(v.author());
                o.writeUtf(v.title());
                o.writeUtf(v.pay());
                o.writeUtf(v.text());
            });
            b.writeVarInt(apps);
            b.writeVarInt(storage);
            b.writeCollection(gallery, (o, v) -> o.writeInt(v));
            b.writeMap(followers, (o, id) -> o.writeUUID(id), (o, v) -> o.writeVarInt(v));
            b.writeUtf(linked);
        }
        static Sync read(FriendlyByteBuf b) {
            List<PostView> posts = b.readList(i -> new PostView(
                    i.readVarInt(), i.readUUID(), i.readUtf(), i.readVarInt(), i.readBoolean(), i.readBoolean(), i.readBoolean(),
                    i.readVarInt()));
            List<MsgView> messages = b.readList(i -> new MsgView(
                    i.readUUID(), i.readUUID(), i.readUtf(), i.readVarInt(), i.readVarInt()));
            Set<UUID> follows = new HashSet<>(b.readList(i -> i.readUUID()));
            Map<UUID, String> names = b.readMap(i -> i.readUUID(), i -> i.readUtf());
            UUID me = b.readUUID();
            long balance = b.readLong();
            boolean frozen = b.readBoolean();
            boolean hasPin = b.readBoolean();
            List<String> history = b.readList(i -> i.readUtf());
            boolean admin = b.readBoolean();
            Set<UUID> frozenAccounts = new HashSet<>(b.readList(i -> i.readUUID()));
            return new Sync(posts, messages, follows, names, me, balance, frozen, hasPin, history,
                    admin, frozenAccounts,
                    b.readMap(i -> i.readUUID(), i -> i.readLong()),
                    b.readMap(i -> i.readUUID(), i -> i.readVarInt()), b.readVarInt(), b.readVarInt(),
                    b.readList(i -> new VacancyView(i.readVarInt(), i.readUUID(), i.readUtf(), i.readUtf(), i.readUtf())),
                    b.readVarInt(), b.readVarInt(),
                    b.readList(i -> i.readInt()),
                    b.readMap(i -> i.readUUID(), i -> i.readVarInt()), b.readUtf());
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
            if (player == null) return;
            if (a.type() == FLASH) { // только при открытом Дата-центре
                if (player.containerMenu instanceof DataCenterMenu menu && menu.stillValid(player)) {
                    menu.flash(player, a.text());
                }
                return;
            }
            // отвечать и сбрасывать можно, не открывая телефон
            if (a.type() == CALL_ANSWER) {
                Calls.answer(player, PhoneData.get(player.server));
                return;
            }
            if (a.type() == CALL_END) {
                Calls.hangUp(player);
                return;
            }
            if (a.laptop() == null) LAPTOPS.remove(player.getUUID());
            else LAPTOPS.put(player.getUUID(), a.laptop());
            apply(player, a);
        });
        ctx.get().setPacketHandled(true);
    }

    public record OpenLaptop(BlockPos pos) {
        void write(FriendlyByteBuf b) { b.writeBlockPos(pos); }
        static OpenLaptop read(FriendlyByteBuf b) { return new OpenLaptop(b.readBlockPos()); }
    }

    static void openLaptop(ServerPlayer player, BlockPos pos) {
        CHANNEL.send(PacketDistributor.PLAYER.with(() -> player), new OpenLaptop(pos));
    }

    private static void handleOpenLaptop(OpenLaptop msg, Supplier<NetworkEvent.Context> ctx) {
        ctx.get().enqueueWork(() -> DistExecutor.unsafeRunWhenOn(Dist.CLIENT,
                () -> () -> ClientHooks.openLaptop(msg.pos())));
        ctx.get().setPacketHandled(true);
    }

    /** Аккаунт ноутбука, если игрок стоит рядом с ним, иначе null. */
    private static UUID laptopAccount(ServerPlayer player, PhoneData data, BlockPos pos) {
        if (pos == null || !player.level().isLoaded(pos)
                || player.distanceToSqr(Vec3.atCenterOf(pos)) > 64) return null;
        return player.level().getBlockEntity(pos) instanceof LaptopBlockEntity laptop
                && laptop.account != null && data.accounts.containsKey(laptop.account) ? laptop.account : null;
    }

    /** Банк и права админа работают только с ноутбука. */
    private static boolean adminOnLaptop(ServerPlayer player, PhoneData data, UUID me) {
        return me.equals(laptopAccount(player, data, LAPTOPS.get(player.getUUID()))) && data.isAdmin(player, me);
    }

    private static boolean tooFast(UUID id) {
        long now = System.currentTimeMillis();
        if (now - LAST_SEND.getOrDefault(id, 0L) < 1000) return true;
        LAST_SEND.put(id, now);
        return false;
    }

    /** Уведомляет всех, у кого с собой телефон этого аккаунта. */
    private static void notify(ServerPlayer from, PhoneData data, UUID account, String text) {
        for (ServerPlayer p : from.server.getPlayerList().getPlayers()) {
            if (data.carries(p, account)) p.displayClientMessage(Component.literal(text), true);
        }
    }

    /** Звук нового сообщения у того, чей это телефон. */
    private static void ding(ServerPlayer from, PhoneData data, UUID account) {
        for (ServerPlayer p : from.server.getPlayerList().getPlayers()) {
            if (p != from && data.carries(p, account)) {
                CHANNEL.send(PacketDistributor.PLAYER.with(() -> p), new Calls.State(Calls.MESSAGE, ""));
            }
        }
    }

    private static void tell(ServerPlayer player, String text) {
        player.displayClientMessage(Component.literal(text), false);
    }

    private static void transfer(ServerPlayer player, PhoneData data, UUID me, UUID to, int amount, String pin) {
        if (to.equals(me) || !data.accounts.containsKey(to) || amount <= 0 || amount > Wallet.MAX_AMOUNT) return;
        Wallet from = data.wallet(me);
        String error = from.checkPin(pin);
        if (error == null && from.frozen) error = "Счёт заморожен";
        if (error == null && from.balance < amount) error = "Не хватает денег";
        if (error != null) {
            tell(player, error);
            return;
        }
        Wallet target = data.wallet(to);
        from.balance -= amount;
        target.balance += amount;
        from.log("-" + amount + " для " + data.accounts.get(to).name());
        target.log("+" + amount + " от " + data.accounts.get(me).name());
        tell(player, "Переведено: " + amount + " mk");
        notify(player, data, to, "Перевод " + amount + " mk от " + data.accounts.get(me).name());
    }

    private static void apply(ServerPlayer player, Action a) {
        PhoneData data = PhoneData.get(player.server);
        // сервер не доверяет клиенту: без прошитого телефона ничего не делаем
        UUID me = a.laptop() != null ? laptopAccount(player, data, a.laptop()) : data.activeAccount(player);
        if (me == null) return;

        if (a.type() == PHOTO_GET) { // фото отправляются по одному, только когда их смотрят
            byte[] image = data.image(a.postId(), me);
            if (image != null && isImage(image)) {
                CHANNEL.send(PacketDistributor.PLAYER.with(() -> player), new Photo(a.postId(), image));
            }
            return;
        }
        if (a.type() == CALL_START) {
            Calls.start(player, me, a.target(), data);
            return;
        }
        if (a.type() == VOICE_START) {
            VoiceNet.startRecording(player);
            return;
        }
        if (a.type() == VOICE_GET) {
            VoiceNet.sendClip(player, me, data, a.postId());
            return;
        }

        if (a.type() == UPLOAD) {
            if (a.postId() == 0) UPLOADS.put(player.getUUID(), new java.io.ByteArrayOutputStream());
            java.io.ByteArrayOutputStream out = UPLOADS.get(player.getUUID());
            if (out != null && a.postId() == out.size() && out.size() + a.photo().length <= PHOTO_BYTES + MAX_VIDEO) {
                out.writeBytes(a.photo());
            } else {
                UPLOADS.remove(player.getUUID());
            }
            return;
        }
        if (a.type() == VIDEO_GET) {
            byte[] video = null;
            if (a.postId() > 0) {
                PhoneData.Post p = data.find(a.postId());
                if (p != null) video = p.video;
            } else {
                PhoneData.Media own = data.media(me, a.postId());
                if (own != null) video = own.video();
                for (PhoneData.Msg m : data.messages) {
                    if (m.voiceId() == a.postId() && (m.from().equals(me) || m.to().equals(me))) video = m.voice();
                }
            }
            if (video != null && video.length > 0) sendClip(player, a.postId(), video);
            return;
        }

        byte[] blob = NO_PHOTO; // загруженная перед этим действием картинка или видео
        if (a.type() == PHOTO || a.type() == VIDEO_POST || a.type() == SET_WALL_PHOTO || a.type() == SET_AVATAR
                || a.type() == VIDEO_SEND || a.type() == SAVE_PHOTO || a.type() == SAVE_VIDEO
                || a.type() == EDIT_PHOTO || a.type() == PHOTO_SEND) {
            java.io.ByteArrayOutputStream upload = UPLOADS.remove(player.getUUID());
            if (upload != null) blob = upload.toByteArray();
        }

        String myName = data.accounts.get(me).name();
        String text = a.text().trim();

        switch (a.type()) {
            case POST, PHOTO -> {
                boolean isPhoto = a.type() == PHOTO;
                if (isPhoto ? blob.length != PHOTO_BYTES : text.isEmpty()) break;
                if (tooFast(player.getUUID())) break;
                if (isPhoto && text.length() > MAX_CAPTION) text = text.substring(0, MAX_CAPTION);
                data.addPost(me, text, isPhoto ? blob : NO_PHOTO);
                data.follows.forEach((who, list) -> {
                    if (list.contains(me)) notify(player, data, who, "Новый пост от " + myName);
                });
            }
            case VIDEO_POST -> {
                if (blob.length <= PHOTO_BYTES || tooFast(player.getUUID())) break;
                data.addVideo(me, cut(text, MAX_CAPTION), Arrays.copyOf(blob, PHOTO_BYTES),
                        Arrays.copyOfRange(blob, PHOTO_BYTES, blob.length));
                data.follows.forEach((who, list) -> {
                    if (list.contains(me)) notify(player, data, who, "Новое видео от " + myName);
                });
            }
            case VACANCY_ADD -> {
                String[] parts = a.text().split("\n", 3);
                if (parts.length != 3 || parts[0].isBlank() || parts[2].isBlank()) break;
                if (data.vacancies.stream().filter(v -> v.author().equals(me)).count() >= PhoneData.MAX_OWN_VACANCIES) {
                    tell(player, "Можно не больше " + PhoneData.MAX_OWN_VACANCIES + " вакансий");
                    break;
                }
                if (tooFast(player.getUUID())) break;
                data.addVacancy(me, cut(parts[0].trim(), MAX_TITLE), cut(parts[1].trim(), MAX_PAY),
                        cut(parts[2].trim(), MAX_TEXT));
            }
            case VACANCY_DEL -> data.vacancies.removeIf(v -> v.id() == a.postId()
                    && (v.author().equals(me) || adminOnLaptop(player, data, me)));
            case LIKE -> {
                PhoneData.Post p = data.find(a.postId());
                if (p != null && !p.likes.remove(me)) p.likes.add(me);
            }
            case DELETE -> {
                PhoneData.Post p = data.find(a.postId());
                if (p != null && (p.author.equals(me) || adminOnLaptop(player, data, me))) data.posts.remove(p);
            }
            case FOLLOW -> {
                if (a.target().equals(me) || !data.accounts.containsKey(a.target())) break;
                Set<UUID> set = data.follows.computeIfAbsent(me, k -> new HashSet<>());
                if (!set.remove(a.target())) set.add(a.target());
            }
            case MESSAGE -> {
                if (text.isEmpty() || !data.accounts.containsKey(a.target()) || tooFast(player.getUUID())) break;
                data.addMessage(me, a.target(), text);
                forward(player, data, me, a.target());
                notify(player, data, a.target(), "Новое сообщение от " + myName);
                ding(player, data, a.target());
            }
            case LINK -> {
                if (me.equals(laptopAccount(player, data, a.laptop()))) link(player, data, me, text);
            }
            case UNLINK -> {
                if (me.equals(laptopAccount(player, data, a.laptop()))
                        && data.accounts.get(me).owner().equals(player.getUUID())) data.links.remove(me);
            }
            case VOICE_SEND -> {
                byte[] voice = VoiceNet.finishRecording(player);
                if (voice == null || !data.accounts.containsKey(a.target())) break;
                data.addVoice(me, a.target(), voice);
                forward(player, data, me, a.target());
                notify(player, data, a.target(), "Голосовое сообщение от " + myName);
                ding(player, data, a.target());
            }
            case SET_PIN -> {
                // задать или сменить PIN может только сам хозяин аккаунта
                if (!data.accounts.get(me).owner().equals(player.getUUID())) tell(player, "Это не твой аккаунт");
                else if (!text.matches("[0-9]{4}")) tell(player, "PIN: 4 цифры");
                else {
                    data.wallet(me).pin = text;
                    tell(player, "PIN сохранён");
                }
            }
            case TRANSFER -> transfer(player, data, me, a.target(), a.postId(), text);
            case TOP_UP -> {
                if (!adminOnLaptop(player, data, me) || !data.accounts.containsKey(a.target())
                        || a.postId() <= 0 || a.postId() > Wallet.MAX_AMOUNT) break;
                Wallet w = data.wallet(a.target());
                w.balance += a.postId();
                w.log("+" + a.postId() + " от дата-центра");
                notify(player, data, a.target(), "Счёт пополнен на " + a.postId() + " mk");
            }
            case FREEZE -> {
                if (!adminOnLaptop(player, data, me) || !data.accounts.containsKey(a.target()) || a.target().equals(me)) break;
                Wallet w = data.wallet(a.target());
                w.frozen = !w.frozen;
                w.log(w.frozen ? "Счёт заморожен" : "Счёт разморожен");
                notify(player, data, a.target(), w.frozen ? "Твой счёт заморожен" : "Твой счёт разморожен");
            }
            case DELETE_ACCOUNT -> {
                if (!adminOnLaptop(player, data, me) || !data.accounts.containsKey(a.target()) || a.target().equals(me)) break;
                data.deleteAccount(a.target());
                tell(player, "Аккаунт удалён");
            }
            case SET_PATTERN -> {
                if (a.postId() < 0 || a.postId() >= PATTERNS) break;
                data.patterns.put(me, a.postId());
                data.wallPhotos.remove(me);
            }
            case SET_WALL_PHOTO -> {
                if (blob.length == PHOTO_BYTES && !tooFast(player.getUUID())) {
                    data.wallPhotos.put(me, data.newImage(blob));
                }
            }
            case SET_AVATAR -> {
                if (blob.length == PHOTO_BYTES && !tooFast(player.getUUID())) {
                    data.avatars.put(me, data.newImage(blob));
                }
            }
            case APP_INSTALL -> {
                int i = a.postId();
                if (i < 0 || i >= Apps.ALL.length) break;
                int mask = data.apps.getOrDefault(me, 0);
                int free = data.free(me);
                if ((mask & 1 << i) != 0) break;
                Apps.App app = Apps.ALL[i];
                if (app.size() > free) {
                    tell(player, "Не хватает памяти");
                    break;
                }
                int bought = data.owned.getOrDefault(me, 0);
                if (app.price() > 0 && (bought & 1 << i) == 0) { // за повторную установку не платим
                    String error = data.pay(player, me, app.price(), app.name());
                    if (error != null) {
                        tell(player, error);
                        break;
                    }
                    data.owned.put(me, bought | 1 << i);
                }
                data.apps.put(me, mask | 1 << i);
            }
            case APP_REMOVE -> {
                if (a.postId() < 0 || a.postId() >= Apps.ALL.length) break;
                data.apps.put(me, data.apps.getOrDefault(me, 0) & ~(1 << a.postId()));
            }
            case STORAGE_UP -> {
                int level = data.storage.getOrDefault(me, 0);
                // postId = уровень, который видит игрок: двойной клик не купит два раза
                if (a.postId() != level || level >= Apps.PRICE.length) break;
                String error = data.pay(player, me, Apps.PRICE[level], "память телефона");
                if (error != null) tell(player, error);
                else data.storage.put(me, level + 1);
            }
            case VIDEO_SEND -> {
                if (blob.length <= PHOTO_BYTES || !data.accounts.containsKey(a.target()) || tooFast(player.getUUID())) break;
                data.addChatVideo(me, a.target(), Arrays.copyOfRange(blob, PHOTO_BYTES, blob.length));
                forward(player, data, me, a.target());
                notify(player, data, a.target(), "Видео от " + myName);
                ding(player, data, a.target());
            }
            case SAVE_PHOTO -> {
                if (blob.length == PHOTO_BYTES) {
                    tell(player, data.addMedia(me, blob, NO_PHOTO) ? "Сохранено в галерее" : "Не хватает памяти");
                }
            }
            case SAVE_VIDEO -> {
                if (blob.length > PHOTO_BYTES) {
                    boolean ok = data.addMedia(me, Arrays.copyOf(blob, PHOTO_BYTES),
                            Arrays.copyOfRange(blob, PHOTO_BYTES, blob.length));
                    tell(player, ok ? "Сохранено в галерее" : "Не хватает памяти");
                }
            }
            case GAL_DEL -> data.gallery.getOrDefault(me, new ArrayList<>()).removeIf(m -> m.id() == a.postId());
            case GAL_POST -> {
                PhoneData.Media m = data.media(me, a.postId());
                if (m == null || tooFast(player.getUUID())) break;
                if (m.video().length > 0) data.addVideo(me, "", m.photo(), m.video());
                else data.addPost(me, "", m.photo());
                tell(player, "Опубликовано в Inet");
            }
            case GAL_SEND -> {
                PhoneData.Media m = data.media(me, a.postId());
                if (m == null || !data.accounts.containsKey(a.target()) || tooFast(player.getUUID())) break;
                boolean video = m.video().length > 0;
                if (video) data.addChatVideo(me, a.target(), m.video());
                else data.addChatPhoto(me, a.target(), m.photo());
                forward(player, data, me, a.target());
                notify(player, data, a.target(), (video ? "Видео от " : "Фото от ") + myName);
                ding(player, data, a.target());
            }
            case PHOTO_SEND -> {
                if (blob.length != PHOTO_BYTES || !data.accounts.containsKey(a.target()) || tooFast(player.getUUID())) break;
                data.addChatPhoto(me, a.target(), blob);
                forward(player, data, me, a.target());
                notify(player, data, a.target(), "Фото от " + myName);
                ding(player, data, a.target());
            }
            case EDIT_POST -> {
                PhoneData.Post p = data.find(a.postId());
                if (p != null && p.author.equals(me) && (!text.isEmpty() || p.photo.length > 0)) {
                    p.text = cut(text, MAX_TEXT);
                }
            }
            case EDIT_PHOTO -> {
                PhoneData.Post p = data.find(a.postId());
                if (p != null && p.author.equals(me) && p.video.length == 0 && blob.length == PHOTO_BYTES
                        && !tooFast(player.getUUID())) {
                    p.photo = blob;
                    p.image = data.newImage(blob).id();
                }
            }
            case EDIT_MSG -> {
                // postId = сколько своих сообщений этому человеку отправлено после нужного
                int skip = a.postId();
                for (int i = data.messages.size() - 1; i >= 0 && !text.isEmpty(); i--) {
                    PhoneData.Msg m = data.messages.get(i);
                    if (!m.from().equals(me) || !m.to().equals(a.target()) || skip-- > 0) continue;
                    if (m.voiceId() == 0) data.messages.set(i, new PhoneData.Msg(me, m.to(), text, 0, m.voice()));
                    break;
                }
            }
            default -> { }
        }
        data.setDirty();

        if (a.type() == OPEN) {
            sync(player, me, data);
        } else {
            for (ServerPlayer p : player.server.getPlayerList().getPlayers()) {
                UUID account = laptopAccount(p, data, LAPTOPS.get(p.getUUID()));
                if (account == null) account = data.activeAccount(p);
                if (account != null) sync(p, account, data);
            }
        }
    }

    private static Map<UUID, Integer> followers(PhoneData data) {
        Map<UUID, Integer> count = new HashMap<>();
        data.follows.values().forEach(set -> set.forEach(id -> count.merge(id, 1, Integer::sum)));
        return count;
    }

    private static String linkedName(PhoneData data, UUID pc) {
        PhoneData.Account phone = data.accounts.get(data.links.get(pc));
        return phone == null ? "" : phone.name();
    }

    /** Привязка ПК: игрок у своего ноутбука, телефон в руке, код от кошелька этого телефона. */
    private static void link(ServerPlayer player, PhoneData data, UUID pc, String code) {
        UUID phone = PhoneItem.account(player.getMainHandItem());
        if (phone == null) phone = PhoneItem.account(player.getOffhandItem());
        String error = null;
        if (!data.accounts.get(pc).owner().equals(player.getUUID())) error = "Это не твой компьютер";
        else if (phone == null || !data.accounts.containsKey(phone)) error = "Возьми свой телефон в руку";
        else if (!data.accounts.get(phone).owner().equals(player.getUUID())) error = "Это не твой телефон";
        else if (phone.equals(pc)) error = "Этот ПК и телефон уже на одном аккаунте";
        else if (data.wallet(phone).pin.isEmpty()) error = "Сначала задай код в Кошельке на телефоне";
        else error = data.wallet(phone).checkPin(code);
        if (error != null) {
            tell(player, error);
            return;
        }
        data.links.put(pc, phone);
        tell(player, "Телефон @" + data.accounts.get(phone).name() + " привязан к ПК");
    }

    /** Копия только что пришедшего на ПК сообщения уходит на привязанный телефон. */
    private static void forward(ServerPlayer from, PhoneData data, UUID sender, UUID pc) {
        UUID phone = data.links.get(pc);
        if (phone == null || !data.accounts.containsKey(phone) || phone.equals(sender) || phone.equals(pc)) return;
        PhoneData.Msg last = data.messages.get(data.messages.size() - 1);
        String who = data.accounts.get(sender).name();
        if (last.voiceId() == 0) {
            data.addMessage(pc, phone, cut("От " + who + ": " + last.text(), MAX_TEXT));
        } else { // голосовое или видео: подпись и сама запись
            data.addMessage(pc, phone, "От " + who + ":");
            data.messages.add(new PhoneData.Msg(pc, phone, last.text(), last.voiceId(), last.voice()));
        }
        String text = "Сообщение на твой ПК от " + who;
        for (ServerPlayer p : from.server.getPlayerList().getPlayers()) {
            if (data.carries(p, phone)) p.displayClientMessage(Component.literal(text), true);
        }
        ding(from, data, phone);
    }

    private static String cut(String s, int max) {
        return s.length() > max ? s.substring(0, max) : s;
    }

    private static void sync(ServerPlayer player, UUID me, PhoneData data) {
        List<PostView> posts = new ArrayList<>();
        for (PhoneData.Post p : data.posts) {
            posts.add(new PostView(p.id, p.author, p.text, p.likes.size(), p.likes.contains(me), p.photo.length > 0,
                    p.video.length > 0, p.image));
        }
        List<MsgView> messages = new ArrayList<>();
        for (int i = data.messages.size() - 1; i >= 0 && messages.size() < 200; i--) {
            PhoneData.Msg m = data.messages.get(i);
            if (m.from().equals(me) || m.to().equals(me)) {
                messages.add(0, new MsgView(m.from(), m.to(), m.text(), m.voiceId(), m.isPhoto() ? -1 : m.voiceId() > 0 ? VoiceNet.seconds(m.voice()) : 0));
            }
        }
        Wallet w = data.wallet(me);
        boolean admin = adminOnLaptop(player, data, me);
        Set<UUID> frozen = new HashSet<>();
        Map<UUID, Long> balances = new HashMap<>();
        if (admin) {
            for (UUID id : data.accounts.keySet()) {
                Wallet other = data.wallet(id);
                balances.put(id, other.balance);
                if (other.frozen) frozen.add(id);
            }
        }
        Map<UUID, Integer> avatars = new HashMap<>();
        data.avatars.forEach((id, image) -> avatars.put(id, image.id()));
        PhoneData.Image wall = data.wallPhotos.get(me);
        List<VacancyView> vacancies = new ArrayList<>();
        for (PhoneData.Vacancy v : data.vacancies) {
            vacancies.add(new VacancyView(v.id(), v.author(), v.title(), v.pay(), v.text()));
        }
        Sync msg = new Sync(posts, messages, data.follows.getOrDefault(me, Set.of()), data.names(), me,
                w.balance, w.frozen, !w.pin.isEmpty(), List.copyOf(w.history), admin, frozen, balances,
                avatars, data.patterns.getOrDefault(me, 0), wall == null ? 0 : wall.id(), vacancies,
                data.apps.getOrDefault(me, 0), data.storage.getOrDefault(me, 0),
                data.gallery.getOrDefault(me, List.of()).stream().map(PhoneData.Media::id).toList(),
                followers(data), linkedName(data, me));
        CHANNEL.send(PacketDistributor.PLAYER.with(() -> player), msg);
    }
}
