package com.craftphone.client;

import com.craftphone.Net;
import net.minecraft.resources.ResourceLocation;
import java.util.List;
import java.util.UUID;
import net.minecraft.client.gui.GuiGraphics;

/** Фото и видео, сохранённые в памяти телефона. peer != null: выбираем файл для чата. */
public class GalleryScreen extends PhoneScreen {
    private final UUID peer;
    private int open; // номер открытого файла, 0 — показан список

    public GalleryScreen() { this(null); }

    public GalleryScreen(UUID peer) {
        super("Галерея");
        this.peer = peer;
    }

    @Override
    protected void back() {
        if (open != 0) open = 0;
        else if (peer != null) minecraft.setScreen(new ChatScreen(peer, ""));
        else super.back();
    }

    @Override
    protected void content(GuiGraphics g, int mx, int my) {
        List<Integer> items = ClientState.data.gallery();
        if (!items.contains(open)) open = 0;
        if (open != 0) {
            detail(g, mx, my);
            return;
        }
        if (items.isEmpty()) g.drawCenteredString(font, "Пока пусто", left + W / 2, top + 50, 0x888888);
        int x0 = left + (W - 164) / 2;
        for (int i = 0; i < items.size(); i++) {
            int id = items.get(i), x = x0 + i % 3 * 56, y = top + 24 + i / 3 * 36;
            thumb(g, id, x, y, 52, 30);
            hit(x, y, 52, 30, () -> {
                if (peer == null) open = id;
                else {
                    Net.send(Net.GAL_SEND, id, peer, "");
                    minecraft.setScreen(new ChatScreen(peer, ""));
                }
            }, null);
        }
        if (peer != null) g.drawCenteredString(font, "Нажми, чтобы отправить", left + W / 2, top + H - 14, 0xAAB4C8);
    }

    private void thumb(GuiGraphics g, int id, int x, int y, int w, int h) {
        g.fill(x, y, x + w, y + h, 0xFF10151F);
        ResourceLocation texture = ClientState.photo(id);
        if (texture != null) {
            g.blit(texture, x, y, w, h, 0f, 0f, Net.PHOTO_W, Net.PHOTO_H, Net.PHOTO_W, Net.PHOTO_H);
        }
        if (id < 0) g.drawCenteredString(font, "▶", x + w / 2, y + h / 2 - 4, 0xFFFFFF);
    }

    private void detail(GuiGraphics g, int mx, int my) {
        int id = open, x = left + (W - 160) / 2;
        thumb(g, id, x, top + 24, 160, 90);
        int y = top + 120;
        if (id < 0) {
            button(g, mx, my, x, y, 160, 16, "Смотреть",
                    () -> minecraft.setScreen(new VideoScreen(this, id, "")));
            button(g, mx, my, x, y + 20, 160, 16, "Отправить другу", () -> minecraft.setScreen(
                    new SendScreen(this, to -> {
                        Net.send(Net.GAL_SEND, id, to, "");
                        minecraft.setScreen(new ChatScreen(to, ""));
                    })));
        } else {
            button(g, mx, my, x, y + 20, 160, 16, "Отправить другу", () -> minecraft.setScreen(
                    new SendScreen(this, to -> {
                        Net.send(Net.GAL_SEND, id, to, "");
                        minecraft.setScreen(new ChatScreen(to, ""));
                    })));
            button(g, mx, my, x, y, 160, 16, "Редактировать", () -> {
                byte[] bytes = ClientState.bytes(id);
                if (bytes != null && bytes.length == Net.PHOTO_BYTES) {
                    minecraft.setScreen(new PhotoScreen(bytes, Camera.Purpose.POST));
                }
            });
        }
        button(g, mx, my, x, y + 40, 160, 16, "Опубликовать в Inet", () -> {
            Net.send(Net.GAL_POST, id, null, "");
            minecraft.setScreen(new FeedScreen());
        });
        button(g, mx, my, x, y + 60, 160, 16, "Удалить", () -> Net.send(Net.GAL_DEL, id, null, ""));
    }
}
