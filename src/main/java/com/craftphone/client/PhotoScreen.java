package com.craftphone.client;

import com.craftphone.Net;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;

/** Редактор снимка: текст на фото, затем пост в Inet, фон или аватар. */
public class PhotoScreen extends PhoneScreen {
    private static final String[] PLACES = {"Сверху", "По центру", "Снизу"};
    private static final String[] COLOR_NAMES = {"Белый", "Жёлтый", "Красный", "Голубой"};
    private static final int[] COLORS = {0xFFFFFF, 0xFFD800, 0xFF4040, 0x40D0FF};

    private final byte[] photo;
    private final Camera.Purpose purpose;
    private byte[] edited;
    private String drawn; // с какими настройками построена картинка
    private ResourceLocation texture;
    private EditBox overlay, caption;
    private int place = 2, color;
    private int editId; // не 0: меняем фото уже опубликованного поста

    public PhotoScreen(byte[] photo, Camera.Purpose purpose) {
        super("Новое фото");
        this.photo = photo;
        this.edited = photo;
        this.purpose = purpose;
    }

    /** Редактирование фото поста. */
    public PhotoScreen(byte[] photo, int editId) {
        this(photo, Camera.Purpose.POST);
        this.editId = editId;
    }

    @Override
    protected void back() {
        if (editId != 0) minecraft.setScreen(new FeedScreen()); else super.back();
    }

    @Override
    protected void init() {
        super.init();
        overlay = box(overlay, top + 108, 24, "Текст на фото");
        caption = box(caption, top + 158, Net.MAX_CAPTION, "Подпись");
        caption.visible = purpose == Camera.Purpose.POST && editId == 0;
        setInitialFocus(overlay);
    }

    private EditBox box(EditBox old, int y, int max, String label) {
        EditBox box = new EditBox(font, left + 6, y, W - 12, 16, Component.literal(label));
        box.setMaxLength(max);
        if (old != null) box.setValue(old.getValue());
        addRenderableWidget(box);
        return box;
    }

    @Override
    public void tick() {
        overlay.tick();
        caption.tick();
    }

    @Override
    public void removed() {
        release();
    }

    private void release() {
        if (texture != null) minecraft.getTextureManager().release(texture);
        texture = null;
    }

    private void refresh() {
        String key = place + ":" + color + ":" + overlay.getValue();
        if (texture != null && key.equals(drawn)) return;
        release();
        edited = PhotoText.apply(photo, Net.IMG_W, Net.IMG_H, overlay.getValue(), place, COLORS[color]);
        texture = ClientState.createTexture(edited);
        drawn = key;
    }

    @Override
    protected void content(GuiGraphics g, int mx, int my) {
        refresh();
        g.blit(texture, left + (W - Net.PHOTO_W) / 2, top + 22, Net.PHOTO_W, Net.PHOTO_H, 0f, 0f,
                Net.PHOTO_W, Net.PHOTO_H, Net.PHOTO_W, Net.PHOTO_H);
        g.drawString(font, "Текст на фото:", left + 6, top + 97, 0xAAAAAA);
        int half = (W - 16) / 2;
        button(g, mx, my, left + 6, top + 128, half, 16, PLACES[place], () -> place = (place + 1) % PLACES.length);
        button(g, mx, my, left + 10 + half, top + 128, half, 16, COLOR_NAMES[color],
                () -> color = (color + 1) % COLORS.length);
        if (caption.visible) g.drawString(font, "Подпись к посту:", left + 6, top + 147, 0xAAAAAA);
        String done = switch (purpose) {
            case POST -> editId != 0 ? "Сохранить" : "Опубликовать";
            case WALLPAPER -> "На фон";
            case AVATAR -> "Аватар";
        };
        button(g, mx, my, left + 6, top + 180, editId != 0 ? W - 12 : half, 18, done, this::finish);
        if (editId != 0) return;
        button(g, mx, my, left + 10 + half, top + 180, half, 18, "Другу", () -> {
            refresh();
            byte[] result = edited;
            minecraft.setScreen(new SendScreen(this, to -> {
                Net.sendImageTo(Net.PHOTO_SEND, to, result);
                minecraft.setScreen(new ChatScreen(to, ""));
            }));
        });
        button(g, mx, my, left + 6, top + 202, half, 18, "Переснять", () -> Camera.start(purpose));
        button(g, mx, my, left + 10 + half, top + 202, half, 18, "В галерею", () -> {
            refresh();
            Net.sendImage(Net.SAVE_PHOTO, edited);
            minecraft.setScreen(new HomeScreen());
        });
    }

    private void finish() {
        refresh();
        byte[] result = edited;
        switch (purpose) {
            case POST -> {
                if (editId != 0) Net.sendImage(Net.EDIT_PHOTO, editId, result);
                else Net.sendPhoto(caption.getValue(), result);
                minecraft.setScreen(new FeedScreen());
            }
            case WALLPAPER -> {
                Net.sendImage(Net.SET_WALL_PHOTO, result);
                minecraft.setScreen(new HomeScreen());
            }
            case AVATAR -> {
                Net.sendImage(Net.SET_AVATAR, result);
                minecraft.setScreen(new AvatarScreen());
            }
        }
    }

    @Override
    public boolean keyPressed(int key, int scan, int mods) {
        if (key == 257 || key == 335) {
            finish();
            return true;
        }
        return super.keyPressed(key, scan, mods);
    }
}
