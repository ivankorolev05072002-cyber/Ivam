package com.craftphone.client;

import com.craftphone.Net;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.network.chat.Component;
import net.minecraft.util.FormattedCharSequence;

import java.util.List;
import java.util.Map;
import java.util.UUID;

public class ChatScreen extends PhoneScreen {
    private UUID peer;
    private int scroll;
    private int editing = -1; // какое своё сообщение меняем (с конца)
    private EditBox input;

    private String draft = "";
    private int viewing; // номер фото, открытого во весь экран

    public ChatScreen() { super("Сообщения"); }

    /** Сразу открытый чат с готовым текстом (отклик на вакансию). */
    public ChatScreen(UUID peer, String draft) {
        this();
        this.peer = peer;
        this.draft = draft;
    }

    @Override
    protected void init() {
        super.init();
        String text = input == null ? draft : input.getValue();
        input = new EditBox(font, left + 4, top + H - 20, W - 76, 16, Component.literal("Сообщение"));
        input.setMaxLength(Net.MAX_TEXT);
        input.setValue(text);
        addRenderableWidget(input);
        if (peer != null) setInitialFocus(input);
    }

    @Override
    public void tick() { input.tick(); }

    @Override
    protected void back() {
        if (viewing != 0) {
            viewing = 0;
        } else if (peer == null) {
            super.back();
        } else {
            Voice.cancelMessage();
            peer = null;
            editing = -1;
            scroll = 0;
            input.setValue("");
        }
    }

    @Override
    protected void content(GuiGraphics g, int mx, int my) {
        input.visible = peer != null && !Voice.recording() && viewing == 0;
        UUID me = ClientState.data.me();
        if (viewing != 0) {
            photoView(g, mx, my);
            return;
        }
        if (peer == null) {
            List<UUID> people = ClientState.data.names().entrySet().stream()
                    .filter(e -> !e.getKey().equals(me))
                    .sorted(Map.Entry.comparingByValue(String.CASE_INSENSITIVE_ORDER))
                    .map(Map.Entry::getKey).toList();
            if (people.isEmpty()) g.drawCenteredString(font, "Других игроков пока нет", left + W / 2, top + 50, 0x888888);
            scroll = Math.max(0, Math.min(scroll, people.size() - 1));
            int y = top + 22;
            for (int i = scroll; i < people.size() && y < top + H - 18; i++, y += 18) {
                UUID id = people.get(i);
                avatar(g, id, left + 4, y, 16);
                button(g, mx, my, left + 22, y, W - 26, 16, ClientState.name(id), () -> {
                    peer = id;
                    scroll = 0;
                    setFocused(input);
                });
            }
            return;
        }

        g.drawCenteredString(font, ClientState.name(peer), left + W / 2, top + 22, 0xFFD866);
        avatar(g, peer, left + W / 2 - font.width(ClientState.name(peer)) / 2 - 15, top + 20, 11);
        List<Net.MsgView> chat = ClientState.data.messages().stream()
                .filter(m -> (m.from().equals(me) && m.to().equals(peer)) || (m.from().equals(peer) && m.to().equals(me)))
                .toList();
        scroll = Math.max(0, Math.min(scroll, chat.size() - 1));
        button(g, mx, my, left + 4, top + 20, 20, 12, "☎", () -> {
            Net.send(Net.CALL_START, 0, peer, "");
            minecraft.setScreen(null); // экран звонка откроется, когда сервер соединит
        });
        button(g, mx, my, left + W - 24, top + 20, 20, 12, "▣",
                () -> minecraft.setScreen(new GalleryScreen(peer)));
        int bottom = top + H - 24;
        int myCount = 0; // своих сообщений ниже текущего
        for (int i = chat.size() - 1 - scroll; i >= 0; i--) {
            Net.MsgView m = chat.get(i);
            boolean mine = m.from().equals(me);
            List<FormattedCharSequence> lines = font.split(Component.literal(
                    m.voiceId() == 0 ? m.text() : m.voiceId() < 0 ? "▶ Видео" : "▶ Голосовое, " + m.seconds() + " с"), W - 46);
            int nth = mine ? myCount++ : 0;
            boolean photo = m.seconds() < 0;
            int height = photo ? 60 : lines.size() * 10 + 4;
            int y = bottom - height;
            if (y < top + 33) break;
            int w = photo ? 102 : lines.stream().mapToInt(font::width).max().orElse(0) + 6;
            int x = mine ? left + W - 4 - w : left + 18;
            if (!mine) avatar(g, peer, left + 4, bottom - 11, 11);
            g.fill(x, y, x + w, bottom, mine ? 0xFF3D6B4F : 0xFF3A4152);
            if (photo) {
                var texture = ClientState.photo(m.voiceId());
                if (texture != null) {
                    g.blit(texture, x + 3, y + 3, 96, 54, 0f, 0f, Net.PHOTO_W, Net.PHOTO_H, Net.PHOTO_W, Net.PHOTO_H);
                }
                hit(x, y, w, height, () -> viewing = m.voiceId(), null);
            } else if (m.voiceId() > 0) {
                hit(x, y, w, height, () -> Net.send(Net.VOICE_GET, m.voiceId(), null, ""), null);
            } else if (m.voiceId() < 0) {
                hit(x, y, w, height, () -> minecraft.setScreen(new VideoScreen(this, m.voiceId(), "")), null);
            } else if (mine) {
                hit(x, y, w, height, null, () -> { // ПКМ: изменить своё сообщение
                    editing = nth;
                    input.setValue(m.text());
                    setFocused(input);
                });
            }
            for (int j = 0; !photo && j < lines.size(); j++) g.drawString(font, lines.get(j), x + 3, y + 3 + j * 10, 0xFFFFFF);
            bottom = y - 3;
        }
        int by = top + H - 20;
        if (Voice.recording()) {
            g.drawString(font, "● " + Voice.recordedSeconds() + "/10 с", left + 6, by + 4, 0xFF6666);
            button(g, mx, my, left + 62, by, 52, 16, "Отмена", Voice::cancelMessage);
            button(g, mx, my, left + 118, by, 54, 16, "Отпр.", Voice::sendMessage);
        } else {
            button(g, mx, my, left + W - 69, by, 24, 16, editing < 0 ? "OK" : "✎", this::sendMessage);
            button(g, mx, my, left + W - 42, by, 39, 16, "Голос", () -> Voice.startMessage(peer));
        }
    }

    /** Фото из чата крупно; его можно сохранить себе. */
    private void photoView(GuiGraphics g, int mx, int my) {
        int w = W - 12, h = w * 9 / 16, x = left + 6, y = top + 30;
        var texture = ClientState.photo(viewing);
        if (texture != null) g.blit(texture, x, y, w, h, 0f, 0f, Net.PHOTO_W, Net.PHOTO_H, Net.PHOTO_W, Net.PHOTO_H);
        byte[] bytes = ClientState.bytes(viewing);
        if (bytes != null && bytes.length == Net.PHOTO_BYTES) {
            button(g, mx, my, x, y + h + 8, w, 18, "В галерею", () -> Net.sendImage(Net.SAVE_PHOTO, bytes));
        }
    }

    private void sendMessage() {
        if (peer == null || input.getValue().isBlank()) return;
        if (editing < 0) Net.send(Net.MESSAGE, 0, peer, input.getValue());
        else Net.send(Net.EDIT_MSG, editing, peer, input.getValue());
        editing = -1;
        input.setValue("");
        scroll = 0;
    }

    @Override
    public boolean keyPressed(int key, int scan, int mods) {
        if ((key == 257 || key == 335) && peer != null && viewing == 0) {
            sendMessage();
            return true;
        }
        return super.keyPressed(key, scan, mods);
    }

    @Override
    public boolean mouseScrolled(double mx, double my, double delta) {
        // в чате колёсико вверх листает к старым сообщениям
        scroll += (int) Math.signum(delta) * (peer == null ? -1 : 1);
        return true;
    }
}
