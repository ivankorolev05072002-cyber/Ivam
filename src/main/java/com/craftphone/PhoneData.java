package com.craftphone;

import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.Tag;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.saveddata.SavedData;

import java.util.*;

/** Всё, что должно переживать перезапуск сервера. */
public class PhoneData extends SavedData {
    public static final int MAX_POSTS = 100;
    public static final int MAX_MESSAGES = 1000;
    public static final int MAX_VOICE_MESSAGES = 50; // чтобы мир не разрастался

    public static class Post {
        public final int id;
        public final UUID author;
        public String text;
        public byte[] photo; // пустой массив, если пост без фото
        public byte[] video = new byte[0]; // тогда photo — это обложка
        public final Set<UUID> likes = new HashSet<>();
        public int image; // номер картинки: меняется после редактирования фото
        Post(int id, UUID author, String text, byte[] photo) {
            this.id = id;
            this.author = author;
            this.text = text;
            this.photo = photo;
            this.image = id;
        }
    }

    public static final int MAX_VIDEOS = 12, MAX_CHAT_VIDEOS = 10, MAX_GALLERY = 12; // чтобы мир не разрастался
    public static final int MAX_VACANCIES = 50, MAX_OWN_VACANCIES = 5;
    public record Vacancy(int id, UUID author, String title, String pay, String text) {}
    public final List<Vacancy> vacancies = new ArrayList<>(); // новые в начале

    public record Media(int id, byte[] photo, byte[] video) {} // id < 0 у видео
    public final Map<UUID, List<Media>> gallery = new HashMap<>();
    public record Msg(UUID from, UUID to, String text, int voiceId, byte[] voice) {
        /** Фото в чате: номер как у голосового, но с пометкой в тексте, а в voice лежит картинка. */
        public boolean isPhoto() { return voiceId > 0 && PHOTO_MARK.equals(text); }
    }
    static final String PHOTO_MARK = "photo";
    private static final int MAX_CHAT_PHOTOS = 40;

    public final List<Post> posts = new ArrayList<>();       // новые в начале
    public final List<Msg> messages = new ArrayList<>();     // новые в конце
    public final Map<UUID, Set<UUID>> follows = new HashMap<>();
    public record Account(String name, UUID owner) {}
    /** Привязки: аккаунт ПК -> аккаунт телефона, куда пересылать сообщения. */
    public final Map<UUID, UUID> links = new HashMap<>();
    public final Map<UUID, Account> accounts = new HashMap<>();
    private int nextId = 1;
    public static final String ADMIN_NAME = "Kontibia";
    public UUID adminPlayer; // игрок, первым поставивший дата-центр
    public final Map<UUID, Wallet> wallets = new HashMap<>();

    public record Image(int id, byte[] data) {}
    public final Map<UUID, Image> avatars = new HashMap<>();
    public final Map<UUID, Image> wallPhotos = new HashMap<>();
    public final Map<UUID, Integer> patterns = new HashMap<>(); // узор фона, 0 по умолчанию

    public final Map<UUID, Integer> apps = new HashMap<>();    // скачанные приложения, по битам
    public final Map<UUID, Integer> storage = new HashMap<>(); // уровень памяти телефона
    public final Map<UUID, Integer> owned = new HashMap<>();   // купленные игры, по битам

    /** Новый номер на каждую загрузку, чтобы клиенты не показывали старую картинку из кэша. */
    public Image newImage(byte[] data) { return new Image(nextId++, data); }

    /** Картинка по номеру: фото поста, аватар или собственный фон. */
    public byte[] image(int id, UUID viewer) {
        for (Post p : posts) if (p.image == id) return p.photo;
        for (Media m : gallery.getOrDefault(viewer, List.of())) if (m.id() == id) return m.photo();
        for (Image a : avatars.values()) if (a.id() == id) return a.data();
        for (Msg m : messages) { // фото из чата видят только двое
            if (m.isPhoto() && m.voiceId() == id && (m.from().equals(viewer) || m.to().equals(viewer))) return m.voice();
        }
        Image wall = wallPhotos.get(viewer);
        return wall != null && wall.id() == id ? wall.data() : null;
    }

    private static CompoundTag images(Map<UUID, Image> map) {
        CompoundTag tag = new CompoundTag();
        map.forEach((id, image) -> {
            CompoundTag t = new CompoundTag();
            t.putInt("id", image.id());
            t.putByteArray("data", image.data());
            tag.put(id.toString(), t);
        });
        return tag;
    }

    private static void loadImages(CompoundTag tag, Map<UUID, Image> map) {
        for (String key : tag.getAllKeys()) {
            CompoundTag t = tag.getCompound(key);
            map.put(UUID.fromString(key), new Image(t.getInt("id"), t.getByteArray("data")));
        }
    }

    public Wallet wallet(UUID account) {
        return wallets.computeIfAbsent(account, k -> new Wallet());
    }

    /** Удаляет аккаунт вместе с постами, сообщениями, подписками и кошельком. */
    public void deleteAccount(UUID id) {
        accounts.remove(id);
        wallets.remove(id);
        avatars.remove(id);
        wallPhotos.remove(id);
        patterns.remove(id);
        gallery.remove(id);
        owned.remove(id);
        apps.remove(id);
        storage.remove(id);
        posts.removeIf(p -> p.author.equals(id));
        vacancies.removeIf(v -> v.author().equals(id));
        posts.forEach(p -> p.likes.remove(id));
        messages.removeIf(m -> m.from().equals(id) || m.to().equals(id));
        links.remove(id);
        links.values().removeIf(id::equals);
        follows.remove(id);
        follows.values().forEach(set -> set.remove(id));
        setDirty();
    }

    /** Права админа: аккаунт Kontibia в руках самого владельца сети. */
    public boolean isAdmin(ServerPlayer player, UUID account) {
        Account a = accounts.get(account);
        return a != null && a.name().equalsIgnoreCase(ADMIN_NAME)
                && a.owner().equals(player.getUUID()) && player.getUUID().equals(adminPlayer);
    }

    public static PhoneData get(MinecraftServer server) {
        return server.overworld().getDataStorage().computeIfAbsent(PhoneData::load, PhoneData::new, "craftphone");
    }

    public void addPost(UUID author, String text, byte[] photo) {
        posts.add(0, new Post(nextId++, author, text, photo));
        while (posts.size() > MAX_POSTS) posts.remove(posts.size() - 1);
    }

    public void addVideo(UUID author, String text, byte[] thumbnail, byte[] video) {
        addPost(author, text, thumbnail);
        posts.get(0).video = video;
        int count = 0;
        for (Iterator<Post> it = posts.iterator(); it.hasNext(); ) {
            if (it.next().video.length > 0 && ++count > MAX_VIDEOS) it.remove();
        }
    }

    public void addVacancy(UUID author, String title, String pay, String text) {
        vacancies.add(0, new Vacancy(nextId++, author, title, pay, text));
        while (vacancies.size() > MAX_VACANCIES) vacancies.remove(vacancies.size() - 1);
    }

    public void addMessage(UUID from, UUID to, String text) {
        add(new Msg(from, to, text, 0, new byte[0]));
    }

    public void addVoice(UUID from, UUID to, byte[] voice) {
        add(new Msg(from, to, "", nextId++, voice));
        long count = messages.stream().filter(m -> m.voiceId() > 0 && !m.isPhoto()).count();
        for (int i = 0; count > MAX_VOICE_MESSAGES; i++) {
            if (messages.get(i).voiceId() > 0 && !messages.get(i).isPhoto()) {
                messages.remove(i--);
                count--;
            }
        }
    }

    public void addChatPhoto(UUID from, UUID to, byte[] photo) {
        add(new Msg(from, to, PHOTO_MARK, nextId++, photo));
        long count = messages.stream().filter(Msg::isPhoto).count();
        for (int i = 0; count > MAX_CHAT_PHOTOS; i++) {
            if (messages.get(i).isPhoto()) {
                messages.remove(i--);
                count--;
            }
        }
    }

    public void addChatVideo(UUID from, UUID to, byte[] video) {
        add(new Msg(from, to, "", -(nextId++), video));
        long count = messages.stream().filter(m -> m.voiceId() < 0).count();
        for (int i = 0; count > MAX_CHAT_VIDEOS; i++) {
            if (messages.get(i).voiceId() < 0) {
                messages.remove(i--);
                count--;
            }
        }
    }

    public int used(UUID account) {
        return Apps.total(apps.getOrDefault(account, 0),
                gallery.getOrDefault(account, List.of()).stream().map(Media::id).toList());
    }

    public int free(UUID account) {
        return Apps.STORAGE[storage.getOrDefault(account, 0)] - used(account);
    }

    public boolean addMedia(UUID account, byte[] photo, byte[] video) {
        List<Media> list = gallery.computeIfAbsent(account, k -> new ArrayList<>());
        boolean isVideo = video.length > 0;
        if (list.size() >= MAX_GALLERY || free(account) < (isVideo ? Apps.VIDEO_MB : Apps.PHOTO_MB)) return false;
        int id = nextId++;
        list.add(0, new Media(isVideo ? -id : id, photo, video));
        return true;
    }

    public Media media(UUID account, int id) {
        for (Media m : gallery.getOrDefault(account, List.of())) if (m.id() == id) return m;
        return null;
    }

    /** Покупка: деньги уходят на счёт Kontibia. Возвращает причину отказа или null. */
    public String pay(ServerPlayer player, UUID account, int price, String what) {
        if (!accounts.get(account).owner().equals(player.getUUID())) return "Это не твой аккаунт";
        Wallet from = wallet(account);
        if (from.frozen) return "Счёт заморожен";
        if (from.balance < price) return "Не хватает марок";
        from.balance -= price;
        from.log("-" + price + " mk: " + what);
        UUID bank = findAccount(ADMIN_NAME);
        if (bank != null && accounts.get(bank).owner().equals(adminPlayer)) {
            Wallet to = wallet(bank);
            to.balance += price;
            to.log("+" + price + " mk: " + what);
        }
        return null;
    }

    private void add(Msg msg) {
        messages.add(msg);
        while (messages.size() > MAX_MESSAGES) messages.remove(0);
    }

    public Map<UUID, String> names() {
        Map<UUID, String> names = new HashMap<>();
        accounts.forEach((id, account) -> names.put(id, account.name()));
        return names;
    }

    public UUID findAccount(String name) {
        for (Map.Entry<UUID, Account> e : accounts.entrySet()) {
            if (e.getValue().name().equalsIgnoreCase(name)) return e.getKey();
        }
        return null;
    }

    private UUID accountIn(ItemStack stack) {
        UUID id = PhoneItem.account(stack);
        return id != null && accounts.containsKey(id) ? id : null;
    }

    /** Аккаунт телефона в руке, а если руки пустые, то первого прошитого в инвентаре. */
    public UUID activeAccount(ServerPlayer player) {
        UUID id = accountIn(player.getMainHandItem());
        if (id == null) id = accountIn(player.getOffhandItem());
        for (int i = 0; id == null && i < player.getInventory().getContainerSize(); i++) {
            id = accountIn(player.getInventory().getItem(i));
        }
        return id;
    }

    public boolean carries(ServerPlayer player, UUID account) {
        for (int i = 0; i < player.getInventory().getContainerSize(); i++) {
            if (account.equals(PhoneItem.account(player.getInventory().getItem(i)))) return true;
        }
        return false;
    }

    public Post find(int id) {
        for (Post p : posts) if (p.id == id) return p;
        return null;
    }

    private static ListTag uuids(Set<UUID> set) {
        ListTag list = new ListTag();
        for (UUID id : set) {
            CompoundTag t = new CompoundTag();
            t.putUUID("id", id);
            list.add(t);
        }
        return list;
    }

    private static Set<UUID> uuids(ListTag list) {
        Set<UUID> set = new HashSet<>();
        for (int i = 0; i < list.size(); i++) set.add(list.getCompound(i).getUUID("id"));
        return set;
    }

    @Override
    public CompoundTag save(CompoundTag tag) {
        tag.putInt("nextId", nextId);
        ListTag p = new ListTag();
        for (Post post : posts) {
            CompoundTag t = new CompoundTag();
            t.putInt("id", post.id);
            t.putUUID("author", post.author);
            t.putString("text", post.text);
            t.putByteArray("photo", post.photo);
            t.putByteArray("video", post.video);
            t.put("likes", uuids(post.likes));
            t.putInt("image", post.image);
            p.add(t);
        }
        tag.put("posts", p);
        ListTag vl = new ListTag();
        for (Vacancy v : vacancies) {
            CompoundTag t = new CompoundTag();
            t.putInt("id", v.id());
            t.putUUID("author", v.author());
            t.putString("title", v.title());
            t.putString("pay", v.pay());
            t.putString("text", v.text());
            vl.add(t);
        }
        tag.put("vacancies", vl);
        ListTag m = new ListTag();
        for (Msg msg : messages) {
            CompoundTag t = new CompoundTag();
            t.putUUID("from", msg.from());
            t.putUUID("to", msg.to());
            t.putString("text", msg.text());
            t.putInt("voiceId", msg.voiceId());
            t.putByteArray("voice", msg.voice());
            m.add(t);
        }
        tag.put("messages", m);
        ListTag f = new ListTag();
        follows.forEach((who, list) -> {
            CompoundTag t = new CompoundTag();
            t.putUUID("id", who);
            t.put("list", uuids(list));
            f.add(t);
        });
        tag.put("follows", f);
        CompoundTag ln = new CompoundTag();
        links.forEach((pc, phone) -> ln.putUUID(pc.toString(), phone));
        tag.put("links", ln);
        ListTag a = new ListTag();
        accounts.forEach((id, account) -> {
            CompoundTag t = new CompoundTag();
            t.putUUID("id", id);
            t.putString("name", account.name());
            t.putUUID("owner", account.owner());
            a.add(t);
        });
        tag.put("accounts", a);
        if (adminPlayer != null) tag.putUUID("admin", adminPlayer);
        CompoundTag w = new CompoundTag();
        wallets.forEach((id, wallet) -> w.put(id.toString(), wallet.save()));
        tag.put("wallets", w);
        tag.put("avatars", images(avatars));
        tag.put("wallPhotos", images(wallPhotos));
        CompoundTag pt = new CompoundTag();
        patterns.forEach((id, pattern) -> pt.putInt(id.toString(), pattern));
        tag.put("patterns", pt);
        CompoundTag ap = new CompoundTag();
        apps.forEach((id, mask) -> ap.putInt(id.toString(), mask));
        tag.put("apps", ap);
        CompoundTag st = new CompoundTag();
        storage.forEach((id, level) -> st.putInt(id.toString(), level));
        tag.put("storage", st);
        CompoundTag gal = new CompoundTag();
        gallery.forEach((id, list) -> {
            ListTag items = new ListTag();
            for (Media media : list) {
                CompoundTag t = new CompoundTag();
                t.putInt("id", media.id());
                t.putByteArray("photo", media.photo());
                t.putByteArray("video", media.video());
                items.add(t);
            }
            gal.put(id.toString(), items);
        });
        tag.put("gallery", gal);
        CompoundTag ow = new CompoundTag();
        owned.forEach((id, mask) -> ow.putInt(id.toString(), mask));
        tag.put("owned", ow);
        return tag;
    }

    public static PhoneData load(CompoundTag tag) {
        PhoneData d = new PhoneData();
        d.nextId = Math.max(1, tag.getInt("nextId"));
        ListTag p = tag.getList("posts", Tag.TAG_COMPOUND);
        for (int i = 0; i < p.size(); i++) {
            CompoundTag t = p.getCompound(i);
            Post post = new Post(t.getInt("id"), t.getUUID("author"), t.getString("text"), t.getByteArray("photo"));
            post.likes.addAll(uuids(t.getList("likes", Tag.TAG_COMPOUND)));
            post.video = t.getByteArray("video");
            if (t.contains("image")) post.image = t.getInt("image");
            d.posts.add(post);
        }
        ListTag vl = tag.getList("vacancies", Tag.TAG_COMPOUND);
        for (int i = 0; i < vl.size(); i++) {
            CompoundTag t = vl.getCompound(i);
            d.vacancies.add(new Vacancy(t.getInt("id"), t.getUUID("author"), t.getString("title"),
                    t.getString("pay"), t.getString("text")));
        }
        ListTag m = tag.getList("messages", Tag.TAG_COMPOUND);
        for (int i = 0; i < m.size(); i++) {
            CompoundTag t = m.getCompound(i);
            d.messages.add(new Msg(t.getUUID("from"), t.getUUID("to"), t.getString("text"),
                    t.getInt("voiceId"), t.getByteArray("voice")));
        }
        ListTag f = tag.getList("follows", Tag.TAG_COMPOUND);
        for (int i = 0; i < f.size(); i++) {
            CompoundTag t = f.getCompound(i);
            d.follows.put(t.getUUID("id"), uuids(t.getList("list", Tag.TAG_COMPOUND)));
        }
        ListTag a = tag.getList("accounts", Tag.TAG_COMPOUND);
        for (int i = 0; i < a.size(); i++) {
            CompoundTag t = a.getCompound(i);
            d.accounts.put(t.getUUID("id"), new Account(t.getString("name"), t.getUUID("owner")));
        }
        CompoundTag ln = tag.getCompound("links");
        for (String key : ln.getAllKeys()) d.links.put(UUID.fromString(key), ln.getUUID(key));
        if (tag.hasUUID("admin")) d.adminPlayer = tag.getUUID("admin");
        CompoundTag w = tag.getCompound("wallets");
        for (String key : w.getAllKeys()) d.wallets.put(UUID.fromString(key), Wallet.load(w.getCompound(key)));
        loadImages(tag.getCompound("avatars"), d.avatars);
        loadImages(tag.getCompound("wallPhotos"), d.wallPhotos);
        CompoundTag pt = tag.getCompound("patterns");
        for (String key : pt.getAllKeys()) d.patterns.put(UUID.fromString(key), pt.getInt(key));
        CompoundTag ap = tag.getCompound("apps");
        for (String key : ap.getAllKeys()) d.apps.put(UUID.fromString(key), ap.getInt(key));
        CompoundTag st = tag.getCompound("storage");
        for (String key : st.getAllKeys()) d.storage.put(UUID.fromString(key), st.getInt(key));
        CompoundTag gal = tag.getCompound("gallery");
        for (String key : gal.getAllKeys()) {
            ListTag items = gal.getList(key, Tag.TAG_COMPOUND);
            List<Media> list = new ArrayList<>();
            for (int i = 0; i < items.size(); i++) {
                CompoundTag t = items.getCompound(i);
                list.add(new Media(t.getInt("id"), t.getByteArray("photo"), t.getByteArray("video")));
            }
            d.gallery.put(UUID.fromString(key), list);
        }
        CompoundTag ow = tag.getCompound("owned");
        for (String key : ow.getAllKeys()) d.owned.put(UUID.fromString(key), ow.getInt(key));
        // мир из старой версии: ник становится аккаунтом, и его можно прошить в телефон
        CompoundTag n = tag.getCompound("names");
        for (String key : n.getAllKeys()) {
            UUID id = UUID.fromString(key);
            d.accounts.put(id, new Account(n.getString(key), id));
        }
        return d;
    }
}
