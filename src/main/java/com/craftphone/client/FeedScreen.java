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
    private final Smooth scroll = new Smooth();
    private EditBox input;
    private int editing;        // номер поста, текст которого меняем
    private boolean composing;  // строка ввода открыта только по кнопке «+», чтобы не занимать место

    public FeedScreen() { super("Inet"); }

    private UUID me() { return ClientState.data.me(); }

    @Override
    protected void init() {
        H = Math.max(230, Math.min(height - 12, 360)); // лента во всю высоту окна
        super.init();
        String draft = input == null ? "" : input.getValue();
        input = new EditBox(font, left + 4, top + H - 20, W - 44, 16, Component.literal("Пост"));
        input.setMaxLength(Net.MAX_TEXT);
        input.setValue(draft);
        input.visible = composing;
        addRenderableWidget(input);
    }

    @Override
    public void tick() { input.tick(); }

    private void open(int newTab, UUID newPage) {
        tab = newTab;
        page = newPage;
        compose(false);
        scroll.reset();
    }

    private void compose(boolean on) {
        composing = on;
        if (!on && editing != 0) {
            editing = 0;
            input.setValue("");
        }
        input.visible = on;
        setFocused(on ? input : null);
    }

    @Override
    protected void content(GuiGraphics g, int mx, int my) {
        button(g, mx, my, left + 2, top + 21, 34, 14, "Все", () -> open(ALL, null));
        button(g, mx, my, left + 38, top + 21, 56, 14, "Подписки", () -> open(SUBS, null));
        button(g, mx, my, left + 96, top + 21, 56, 14, "Моя стр.", () -> open(PAGE, me()));
        boolean canWrite = tab == ALL || (tab == PAGE && page.equals(me()));
        if (canWrite) button(g, mx, my, left + W - 20, top + 21, 18, 14, composing ? "×" : "+", () -> compose(!composing));

        int viewTop = top + 38;
        if (tab == PAGE) {
            UUID target = page;
            g.drawString(font, ClientState.name(target), left + 5, viewTop + 1, 0xFFD866);
            g.drawString(font, "Подписчиков: " + ClientState.followers(target), left + 5, viewTop + 11, 0xAAB4C8);
            if (!target.equals(me())) {
                String label = ClientState.data.follows().contains(target) ? "Отписаться" : "Подписаться";
                button(g, mx, my, left + W - 78, viewTop + 3, 74, 14, label, () -> Net.send(Net.FOLLOW, 0, target, ""));
            }
            viewTop += 22;
        }
        int viewBottom = top + H - (composing ? 23 : 2);

        List<Net.PostView> posts = ClientState.data.posts().stream().filter(p -> switch (tab) {
            case SUBS -> ClientState.data.follows().contains(p.author());
            case PAGE -> p.author().equals(page);
            default -> true;
        }).toList();
        if (posts.isEmpty()) g.drawCenteredString(font, "Пока пусто", left + W / 2, viewTop + 30, 0x888888);

        int pw = W >= 250 ? 192 : Net.PHOTO_W, ph = pw * 9 / 16;
        int total = 0;
        for (Net.PostView p : posts) total += cardHeight(p, ph);
        float pos = scroll.update(total - (viewBottom - viewTop));
        int base = (int) pos;

        clip(g, viewTop, viewBottom);
        g.pose().pushPose();
        g.pose().translate(0, base - pos, 0); // дробная часть: движение без рывков
        int y = viewTop - base;
        for (Net.PostView p : posts) {
            int height = cardHeight(p, ph);
            if (y + height > viewTop && y < viewBottom) card(g, mx, my, p, y, height, pw, ph);
            y += height;
        }
        g.pose().popPose();
        noClip(g, true);

        if (composing) button(g, mx, my, left + W - 37, top + H - 20, 34, 16, "OK", this::publish);
    }

    private List<FormattedCharSequence> lines(Net.PostView p) {
        return font.split(Component.literal(p.text()), W - 12);
    }

    private int cardHeight(Net.PostView p, int ph) {
        return 31 + lines(p).size() * 10 + (p.photo() ? ph + 2 : 0);
    }

    private void card(GuiGraphics g, int mx, int my, Net.PostView p, int y, int height, int pw, int ph) {
        g.fill(left + 3, y, left + W - 3, y + height - 3, 0xFF2A3142);
        avatar(g, p.author(), left + 5, y + 1, 11);
        g.drawString(font, ClientState.name(p.author()), left + 19, y + 3, 0xFFD866);
        g.drawString(font, ClientState.followers(p.author()) + " подп.",
                left + 23 + font.width(ClientState.name(p.author())), y + 3, 0x8892A8);
        hit(left + 5, y + 1, font.width(ClientState.name(p.author())) + 14, 11, () -> open(PAGE, p.author()), null);
        int ty = y + 13;
        if (p.photo()) {
            int px = left + (W - pw) / 2;
            g.fill(px, ty, px + pw, ty + ph, 0xFF10151F);
            ResourceLocation texture = ClientState.photo(p.image());
            if (texture != null) {
                g.blit(texture, px, ty, pw, ph, 0f, 0f, Net.PHOTO_W, Net.PHOTO_H, Net.PHOTO_W, Net.PHOTO_H);
            }
            if (p.video()) {
                g.fill(px + pw / 2 - 12, ty + ph / 2 - 10, px + pw / 2 + 12, ty + ph / 2 + 10, 0xB0000000);
                g.drawCenteredString(font, "▶", px + pw / 2, ty + ph / 2 - 4, 0xFFFFFF);
                hit(px, ty, pw, ph, () -> minecraft.setScreen(new VideoScreen(this, p.id(), p.text())), null);
            }
            ty += ph + 2;
        }
        for (FormattedCharSequence line : lines(p)) {
            g.drawString(font, line, left + 6, ty, 0xFFFFFF);
            ty += 10;
        }
        button(g, mx, my, left + 6, ty, 40, 12, (p.liked() ? "♥ " : "♡ ") + p.likes(),
                () -> Net.send(Net.LIKE, p.id(), null, ""));
        if (p.author().equals(me())) {
            button(g, mx, my, left + 50, ty, 32, 12, "Изм.", () -> {
                compose(true);
                editing = p.id();
                input.setValue(p.text());
            });
            byte[] photo = p.photo() && !p.video() ? ClientState.bytes(p.image()) : null;
            if (photo != null && photo.length == Net.PHOTO_BYTES) {
                button(g, mx, my, left + 86, ty, 32, 12, "Фото",
                        () -> minecraft.setScreen(new PhotoScreen(photo, p.id())));
            }
        }
        if (p.author().equals(me()) || ClientState.data.admin()) {
            button(g, mx, my, left + W - 50, ty, 44, 12, "Удал.", () -> Net.send(Net.DELETE, p.id(), null, ""));
        }
    }

    private void publish() {
        if (editing != 0) {
            Net.send(Net.EDIT_POST, editing, null, input.getValue());
            compose(false);
            return;
        }
        if (input.getValue().isBlank()) return;
        Net.send(Net.POST, 0, null, input.getValue());
        input.setValue("");
        compose(false);
        scroll.toTop();
    }

    @Override
    public boolean keyPressed(int key, int scan, int mods) {
        if ((key == 257 || key == 335) && composing) {
            publish();
            return true;
        }
        return super.keyPressed(key, scan, mods);
    }

    @Override
    public boolean mouseScrolled(double mx, double my, double delta) {
        scroll.wheel(delta);
        return true;
    }

    @Override
    public boolean mouseDragged(double mx, double my, int button, double dx, double dy) {
        if (button == 0 && my > top + 38 && my < top + H - 23) {
            scroll.drag(dy); // ленту можно тянуть мышкой, как пальцем
            return true;
        }
        return super.mouseDragged(mx, my, button, dx, dy);
    }
}
