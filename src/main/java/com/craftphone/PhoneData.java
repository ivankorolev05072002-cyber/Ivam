package com.craftphone;

import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.Tag;
import net.minecraft.server.MinecraftServer;
import net.minecraft.world.level.saveddata.SavedData;

import java.util.*;

/** Всё, что должно переживать перезапуск сервера. */
public class PhoneData extends SavedData {
    public static final int MAX_POSTS = 100;
    public static final int MAX_MESSAGES = 1000;

    public static class Post {
        public final int id;
        public final UUID author;
        public final String text;
        public final byte[] photo; // пустой массив, если пост без фото
        public final Set<UUID> likes = new HashSet<>();
        Post(int id, UUID author, String text, byte[] photo) {
            this.id = id;
            this.author = author;
            this.text = text;
            this.photo = photo;
        }
    }

    public record Msg(UUID from, UUID to, String text) {}

    public final List<Post> posts = new ArrayList<>();       // новые в начале
    public final List<Msg> messages = new ArrayList<>();     // новые в конце
    public final Map<UUID, Set<UUID>> follows = new HashMap<>();
    public final Map<UUID, String> names = new HashMap<>();
    private int nextId = 1;

    public static PhoneData get(MinecraftServer server) {
        return server.overworld().getDataStorage().computeIfAbsent(PhoneData::load, PhoneData::new, "craftphone");
    }

    public void addPost(UUID author, String text, byte[] photo) {
        posts.add(0, new Post(nextId++, author, text, photo));
        while (posts.size() > MAX_POSTS) posts.remove(posts.size() - 1);
    }

    public void addMessage(UUID from, UUID to, String text) {
        messages.add(new Msg(from, to, text));
        while (messages.size() > MAX_MESSAGES) messages.remove(0);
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
            t.put("likes", uuids(post.likes));
            p.add(t);
        }
        tag.put("posts", p);
        ListTag m = new ListTag();
        for (Msg msg : messages) {
            CompoundTag t = new CompoundTag();
            t.putUUID("from", msg.from());
            t.putUUID("to", msg.to());
            t.putString("text", msg.text());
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
        CompoundTag n = new CompoundTag();
        names.forEach((id, name) -> n.putString(id.toString(), name));
        tag.put("names", n);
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
            d.posts.add(post);
        }
        ListTag m = tag.getList("messages", Tag.TAG_COMPOUND);
        for (int i = 0; i < m.size(); i++) {
            CompoundTag t = m.getCompound(i);
            d.messages.add(new Msg(t.getUUID("from"), t.getUUID("to"), t.getString("text")));
        }
        ListTag f = tag.getList("follows", Tag.TAG_COMPOUND);
        for (int i = 0; i < f.size(); i++) {
            CompoundTag t = f.getCompound(i);
            d.follows.put(t.getUUID("id"), uuids(t.getList("list", Tag.TAG_COMPOUND)));
        }
        CompoundTag n = tag.getCompound("names");
        for (String key : n.getAllKeys()) d.names.put(UUID.fromString(key), n.getString(key));
        return d;
    }
}
