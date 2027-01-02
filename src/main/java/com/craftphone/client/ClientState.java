package com.craftphone.client;

import com.craftphone.Net;
import com.mojang.blaze3d.platform.NativeImage;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.texture.DynamicTexture;
import net.minecraft.core.BlockPos;
import net.minecraft.resources.ResourceLocation;

import java.util.*;

public class ClientState {
    static final Net.Sync EMPTY = new Net.Sync(List.of(), List.of(), Set.of(), Map.of(), new UUID(0, 0),
            0, false, false, List.of(), false, Set.of(), Map.of(),
            Map.of(), 0, 0, List.of(), 0, 0,
            List.of(), Map.of(), "");
    public static Net.Sync data = EMPTY;
    public static BlockPos laptop; // null, если открыт телефон

    public static void accept(Net.Sync sync) { data = sync; }

    private static final Map<Integer, ResourceLocation> PHOTOS = new HashMap<>();
    private static final Set<Integer> REQUESTED = new HashSet<>();

    private static final Map<Integer, byte[]> BYTES = new HashMap<>();
    static byte[] bytes(int id) { return BYTES.get(id); }
    private static java.io.ByteArrayOutputStream clip;

    /** Картинка поста или null, пока сервер её не прислал. */
    public static ResourceLocation photo(int postId) {
        ResourceLocation texture = PHOTOS.get(postId);
        if (texture == null && REQUESTED.add(postId)) Net.send(Net.PHOTO_GET, postId, null, "");
        return texture;
    }

    public static void acceptPhoto(Net.Photo photo) {
        if (!Net.isImage(photo.data())) return;
        BYTES.put(photo.postId(), photo.data());
        PHOTOS.put(photo.postId(), createTexture(photo.data()));
    }

    public static void acceptVideo(Net.Video video) {
        if (video.at() == 0) clip = new java.io.ByteArrayOutputStream();
        if (clip == null || video.at() != clip.size() || video.total() > Net.MAX_VIDEO) return;
        clip.writeBytes(video.data());
        if (clip.size() >= video.total() && Minecraft.getInstance().screen instanceof VideoScreen screen) {
            screen.accept(video.postId(), clip.toByteArray());
        }
    }

    public static ResourceLocation createTexture(byte[] rgb565) {
        boolean old = rgb565.length == Net.OLD_BYTES;
        int width = old ? Net.PHOTO_W : Net.IMG_W, height = old ? Net.PHOTO_H : Net.IMG_H;
        NativeImage image = new NativeImage(width, height, false);
        for (int i = 0; i < width * height; i++) {
            int v = (rgb565[i * 2] & 255) << 8 | (rgb565[i * 2 + 1] & 255);
            int r = v >> 11 & 31, g = v >> 5 & 63, b = v & 31;
            r = r << 3 | r >> 2;
            g = g << 2 | g >> 4;
            b = b << 3 | b >> 2;
            // NativeImage хранит цвет в порядке ABGR
            image.setPixelRGBA(i % width, i / width, 0xFF000000 | b << 16 | g << 8 | r);
        }
        return Minecraft.getInstance().getTextureManager().register("craftphone_photo", new DynamicTexture(image));
    }

    /** При выходе из мира: номера постов в другом мире начинаются заново. */
    public static void clear() {
        PHOTOS.values().forEach(Minecraft.getInstance().getTextureManager()::release);
        PHOTOS.clear();
        REQUESTED.clear();
        BYTES.clear();
        data = EMPTY;
        laptop = null;
    }

    static int followers(UUID id) { return data.followers().getOrDefault(id, 0); }

    public static String name(UUID id) { return data.names().getOrDefault(id, "???"); }
}
