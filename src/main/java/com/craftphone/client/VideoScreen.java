package com.craftphone.client;

import com.craftphone.Net;
import com.craftphone.VoiceNet;
import com.mojang.blaze3d.platform.NativeImage;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.renderer.texture.DynamicTexture;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;

/** Проигрыватель видео; после съёмки ещё и публикация в Inet. */
public class VideoScreen extends PhoneScreen {
    private static final int FRAME_MS = 125;

    private final Screen parent;      // null после съёмки
    private final int postId;
    private final String text;
    private final byte[] data, thumbnail; // только после съёмки
    private VideoCodec.Clip clip;
    private boolean broken;
    private long began;
    private DynamicTexture picture;
    private ResourceLocation texture;
    private int shown = -1;
    private EditBox caption;

    /** Просмотр видео из ленты. */
    public VideoScreen(Screen parent, int postId, String text) {
        super("Видео");
        this.parent = parent;
        this.postId = postId;
        this.text = text;
        data = thumbnail = null;
    }

    /** Только что снятое видео. */
    public VideoScreen(byte[] data, byte[] thumbnail) {
        super("Новое видео");
        parent = null;
        postId = 0;
        text = "";
        this.data = data;
        this.thumbnail = thumbnail;
        load(data);
    }

    private void load(byte[] bytes) {
        clip = VideoCodec.unpack(bytes);
        broken = clip == null;
        began = 0;
    }

    void accept(int id, byte[] video) {
        if (parent != null && id == postId && clip == null) load(video);
    }

    @Override
    protected void init() {
        super.init();
        if (parent == null) {
            String draft = caption == null ? "" : caption.getValue();
            caption = new EditBox(font, left + 6, top + H - 44, W - 12, 16, Component.literal("Подпись"));
            caption.setMaxLength(Net.MAX_CAPTION);
            caption.setValue(draft);
            addRenderableWidget(caption);
            setInitialFocus(caption);
        } else if (clip == null) {
            Net.send(Net.VIDEO_GET, postId, null, "");
        }
    }

    @Override
    public void tick() {
        if (caption != null) caption.tick();
    }

    @Override
    protected void back() {
        if (parent != null) minecraft.setScreen(parent); else super.back();
    }

    @Override
    public void removed() {
        Speaker.stop(Speaker.VIDEO);
        if (texture != null) minecraft.getTextureManager().release(texture);
        texture = null;
        picture = null;
        shown = -1;
        began = 0;
    }

    private void play() {
        Speaker.stop(Speaker.VIDEO);
        for (int i = 0; i + VoiceNet.FRAME <= clip.sound().length; i += VoiceNet.FRAME) {
            Speaker.push(Speaker.VIDEO, Adpcm.decode(clip.sound(), i, Voice.volume()));
        }
        began = System.currentTimeMillis();
    }

    @Override
    protected void content(GuiGraphics g, int mx, int my) {
        int vw = W - 12, vh = vw * 9 / 16, x = left + 6, y = top + 22;
        g.fill(x, y, x + vw, y + vh, 0xFF10151F);
        if (clip == null) {
            g.drawCenteredString(font, broken ? "Видео повреждено" : "Загрузка...",
                    left + W / 2, y + vh / 2 - 4, 0xAAAAAA);
            return;
        }
        if (began == 0) play();
        long elapsed = System.currentTimeMillis() - began;
        int count = clip.frames().size();
        int frame = (int) Math.min(count - 1, elapsed / FRAME_MS);
        if (texture == null) {
            picture = new DynamicTexture(new NativeImage(Net.VIDEO_W, Net.VIDEO_H, false));
            texture = minecraft.getTextureManager().register("craftphone_video", picture);
        }
        if (frame != shown) {
            int[] pixels = clip.frames().get(frame);
            for (int i = 0; i < pixels.length; i++) {
                picture.getPixels().setPixelRGBA(i % Net.VIDEO_W, i / Net.VIDEO_W, pixels[i]);
            }
            picture.upload();
            shown = frame;
        }
        g.blit(texture, x, y, vw, vh, 0f, 0f, Net.PHOTO_W, Net.PHOTO_H, Net.PHOTO_W, Net.PHOTO_H);
        g.fill(x, y + vh + 2, x + vw, y + vh + 5, 0xFF10151F);
        g.fill(x, y + vh + 2, x + (int) Math.min(vw, vw * elapsed / ((long) count * FRAME_MS)), y + vh + 5, 0xFF5B7BD5);
        button(g, mx, my, x, y + vh + 8, vw, 16, "↻ Сначала", this::play);
        if (parent == null) {
            int half = (W - 16) / 2;
            button(g, mx, my, left + 6, top + H - 22, half, 18, "Опубликовать", this::publish);
            button(g, mx, my, left + 10 + half, top + H - 22, half, 18, "Переснять", Camera::startVideo);
            button(g, mx, my, left + 6, top + 142, half, 16, "В галерею", () -> {
                Net.sendVideo(Net.SAVE_VIDEO, null, "", thumbnail, data);
                minecraft.setScreen(new HomeScreen());
            });
            button(g, mx, my, left + 10 + half, top + 142, half, 16, "Другу", () -> minecraft.setScreen(
                    new SendScreen(this, to -> {
                        Net.sendVideo(Net.VIDEO_SEND, to, "", thumbnail, data);
                        minecraft.setScreen(new ChatScreen(to, ""));
                    })));
        } else if (!text.isEmpty()) {
            int ty = y + vh + 30;
            for (var line : font.split(Component.literal(text), vw)) {
                g.drawString(font, line, x, ty, 0xFFFFFF);
                ty += 10;
            }
        }
    }

    private void publish() {
        Net.sendVideo(Net.VIDEO_POST, null, caption.getValue(), thumbnail, data);
        minecraft.setScreen(new FeedScreen());
    }

    @Override
    public boolean keyPressed(int key, int scan, int mods) {
        if ((key == 257 || key == 335) && parent == null && clip != null) {
            publish();
            return true;
        }
        return super.keyPressed(key, scan, mods);
    }
}
