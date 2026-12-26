package com.craftphone.client;

import com.craftphone.Net;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.FormattedCharSequence;

import java.util.List;
import java.util.UUID;

/** Общая лента, подписки и личные страницы (на странице пишет только её владелец). */
public class FeedScreen extends PhoneScreen {
    private static final int ALL = 0, SUBS = 1, PAGE = 2;
    private int tab = ALL;
    private UUID page;          // чья страница открыта
    private int scroll;
    private EditBox input;

    public FeedScreen() { super("Inet"); }

    private UUID me() { return ClientState.data.me(); }

    @Override
    protected void init() {
        super.init();
        String draft = input == null ? "" : input.getValue();
        input = new EditBox(font, left + 4, top + H - 20, W - 44, 16, Component.literal("Пост"));
        input.setMaxLength(Net.MAX_TEXT);
        input.setValue(draft);
        addRenderableWidget(input);
        setInitialFocus(input);
    }

    @Override
    public void tick() { input.tick(); }

    private void open(int newTab, UUID newPage) {
        tab = newTab;
        page = newPage;
        scroll = 0;
    }

    @Override
    protected void content(GuiGraphics g, int mx, int my) {
        button(g, mx, my, left + 2, top + 21, 46, 14, "Все", () -> open(ALL, null));
        button(g, mx, my, left + 50, top + 21, 62, 14, "Подписки", () -> open(SUBS, null));
        button(g, mx, my, left + 114, top + 21, 60, 14, "Моя стр.", () -> open(PAGE, me()));

        int y = top + 39;
        if (tab == PAGE && !page.equals(me())) {
            UUID target = page;
            g.drawString(font, ClientState.name(target), left + 5, y + 3, 0xFFD866);
            String label = ClientState.data.follows().contains(target) ? "Отписаться" : "Подписаться";
            button(g, mx, my, left + W - 78, y, 74, 14, label, () -> Net.send(Net.FOLLOW, 0, target, ""));
            y += 18;
        }

        List<Net.PostView> posts = ClientState.data.posts().stream().filter(p -> switch (tab) {
            case SUBS -> ClientState.data.follows().contains(p.author());
            case PAGE -> p.author().equals(page);
            default -> true;
        }).toList();
        scroll = Math.max(0, Math.min(scroll, posts.size() - 1));
        if (posts.isEmpty()) g.drawCenteredString(font, "Пока пусто", left + W / 2, y + 30, 0x888888);

        for (int i = scroll; i < posts.size(); i++) {
            Net.PostView p = posts.get(i);
            List<FormattedCharSequence> lines = font.split(Component.literal(p.text()), W - 12);
            int height = 28 + lines.size() * 10 + (p.photo() ? Net.PHOTO_H + 2 : 0);
            if (y + height > top + H - 23) break;
            g.fill(left + 3, y, left + W - 3, y + height - 2, 0xFF2A3142);
            avatar(g, p.author(), left + 5, y + 1, 11);
            g.drawString(font, ClientState.name(p.author()), left + 19, y + 3, 0xFFD866);
            hit(left + 5, y + 1, font.width(ClientState.name(p.author())) + 14, 11, () -> open(PAGE, p.author()), null);
            int ty = y + 13;
            if (p.photo()) {
                int px = left + (W - Net.PHOTO_W) / 2;
                g.fill(px, ty, px + Net.PHOTO_W, ty + Net.PHOTO_H, 0xFF10151F);
                ResourceLocation texture = ClientState.photo(p.id());
                if (texture != null) {
                    g.blit(texture, px, ty, Net.PHOTO_W, Net.PHOTO_H, 0f, 0f,
                            Net.PHOTO_W, Net.PHOTO_H, Net.PHOTO_W, Net.PHOTO_H);
                }
                ty += Net.PHOTO_H + 2;
            }
            for (FormattedCharSequence line : lines) {
                g.drawString(font, line, left + 6, ty, 0xFFFFFF);
                ty += 10;
            }
            button(g, mx, my, left + 6, ty, 40, 12, (p.liked() ? "♥ " : "♡ ") + p.likes(),
                    () -> Net.send(Net.LIKE, p.id(), null, ""));
            if (p.author().equals(me()) || ClientState.data.admin()) {
                button(g, mx, my, left + W - 50, ty, 44, 12, "Удал.", () -> Net.send(Net.DELETE, p.id(), null, ""));
            }
            y += height;
        }

        boolean canWrite = tab == ALL || (tab == PAGE && page.equals(me()));
        input.visible = canWrite;
        if (canWrite) button(g, mx, my, left + W - 37, top + H - 20, 34, 16, "OK", this::publish);
    }

    private void publish() {
        if (input.getValue().isBlank()) return;
        Net.send(Net.POST, 0, null, input.getValue());
        input.setValue("");
        scroll = 0;
    }

    @Override
    public boolean keyPressed(int key, int scan, int mods) {
        if ((key == 257 || key == 335) && input.visible) {
            publish();
            return true;
        }
        return super.keyPressed(key, scan, mods);
    }

    @Override
    public boolean mouseScrolled(double mx, double my, double delta) {
        scroll -= (int) Math.signum(delta);
        return true;
    }
}
