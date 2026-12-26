package com.craftphone.client;

import com.craftphone.Net;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;

/** Предпросмотр снимка: подпись и публикация в Крафтграм. */
public class PhotoScreen extends PhoneScreen {
    private final byte[] photo;
    private ResourceLocation texture;
    private EditBox input;

    public PhotoScreen(byte[] photo) {
        super("Новое фото");
        this.photo = photo;
    }

    @Override
    protected void init() {
        super.init();
        if (texture == null) texture = ClientState.createTexture(photo);
        String draft = input == null ? "" : input.getValue();
        input = new EditBox(font, left + 6, top + 118, W - 12, 16, Component.literal("Подпись"));
        input.setMaxLength(Net.MAX_CAPTION);
        input.setValue(draft);
        addRenderableWidget(input);
        setInitialFocus(input);
    }

    @Override
    public void tick() { input.tick(); }

    @Override
    public void removed() {
        if (texture != null) minecraft.getTextureManager().release(texture);
        texture = null;
    }

    @Override
    protected void content(GuiGraphics g, int mx, int my) {
        g.blit(texture, left + (W - Net.PHOTO_W) / 2, top + 26, Net.PHOTO_W, Net.PHOTO_H, 0f, 0f,
                Net.PHOTO_W, Net.PHOTO_H, Net.PHOTO_W, Net.PHOTO_H);
        g.drawString(font, "Подпись:", left + 6, top + 106, 0xAAAAAA);
        button(g, mx, my, left + 6, top + 142, W - 12, 18, "Опубликовать", this::publish);
        button(g, mx, my, left + 6, top + 164, W - 12, 18, "Переснять", Camera::start);
    }

    private void publish() {
        Net.sendPhoto(input.getValue(), photo);
        minecraft.setScreen(new FeedScreen());
    }

    @Override
    public boolean keyPressed(int key, int scan, int mods) {
        if (key == 257 || key == 335) {
            publish();
            return true;
        }
        return super.keyPressed(key, scan, mods);
    }
}
