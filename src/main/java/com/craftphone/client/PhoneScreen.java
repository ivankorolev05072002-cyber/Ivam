package com.craftphone.client;

import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;

import java.util.ArrayList;
import java.util.List;

/** Корпус телефона и простые кнопки. От него наследуются все приложения. */
public abstract class PhoneScreen extends Screen {
    protected int W, H; // размер экрана: у ноутбука будет шире
    protected int left, top;
    private final List<Hit> hits = new ArrayList<>();
    private int clipTop = Integer.MIN_VALUE, clipBottom = Integer.MAX_VALUE;
    private final long openedAt = System.nanoTime();
    private int renderOffsetX;
    private static final long TRANSITION_NS = 240_000_000L;

    private record Hit(int x, int y, int w, int h, Runnable left, Runnable right) {}

    protected PhoneScreen(String title) { this(title, ClientState.laptop == null ? 176 : 300, 230); }

    protected PhoneScreen(String title, int width, int height) {
        super(Component.literal(title));
        W = width;
        H = height;
    }

    @Override
    protected void init() {
        left = (width - W) / 2;
        top = (height - H) / 2;
    }

    @Override
    public void render(GuiGraphics g, int mx, int my, float partial) {
        // GTA-style overlay: keep the game world visible behind the phone.
        g.fill(0, 0, width, height, 0x66050910);
        long elapsed = Math.max(0, System.nanoTime() - openedAt);
        float t = Math.min(1f, elapsed / (float) TRANSITION_NS);
        float eased = 1f - (float) Math.pow(1f - t, 3);
        renderOffsetX = Math.round((1f - eased) * Math.min(54, width * 0.12f));
        g.pose().pushPose();
        g.pose().translate(renderOffsetX, 0, 0);

        // Dark glass body, metallic rim and status/navigation details.
        g.fill(left - 7, top - 7, left + W + 7, top + H + 7, 0xFF07090E);
        g.fill(left - 5, top - 5, left + W + 5, top + H + 5, 0xFF354052);
        g.fill(left - 3, top - 3, left + W + 3, top + H + 3, 0xFF101722);
        g.fill(left, top, left + W, top + H, 0xFF1E2430);
        g.fill(left, top, left + W, top + 18, 0xDD151C29);
        g.drawString(font, "●", left + 7, top + 5, 0xFF63D69B, false);
        g.drawCenteredString(font, title, left + W / 2, top + 5, 0xFFFFFFFF);
        g.drawString(font, "▮▮  ▰", left + W - 34, top + 5, 0xFFE7EDF8, false);

        hits.clear();
        noClip(g, false);
        int shiftedMouseX = mx - renderOffsetX;
        if (!(this instanceof HomeScreen))
            button(g, shiftedMouseX, my, left + 2, top + 2, 18, 14, "‹", this::back);
        content(g, shiftedMouseX, my);
        // Gesture bar: tap to return to the launcher.
        int barW = 34, barX = left + (W - barW) / 2, barY = top + H - 5;
        g.fill(barX, barY, barX + barW, barY + 2, 0xCCFFFFFF);
        hit(barX - 10, top + H - 13, barW + 20, 13,
                this instanceof HomeScreen ? () -> minecraft.setScreen(null) : this::back, null);
        super.render(g, shiftedMouseX, my, partial);
        g.pose().popPose();
    }

    @Override
    public boolean keyPressed(int key, int scan, int mods) {
        if (key == 256) {
            back();
            return true;
        }
        return super.keyPressed(key, scan, mods);
    }

    /** Квадратный аватар из середины фото; без фото — первая буква имени. */
    protected void avatar(GuiGraphics g, java.util.UUID id, int x, int y, int size) {
        Integer image = ClientState.data.avatars().get(id);
        net.minecraft.resources.ResourceLocation texture = image == null ? null : ClientState.photo(image);
        if (texture != null) {
            int side = com.craftphone.Net.PHOTO_H;
            g.blit(texture, x, y, size, size, (com.craftphone.Net.PHOTO_W - side) / 2f, 0f,
                    side, side, com.craftphone.Net.PHOTO_W, com.craftphone.Net.PHOTO_H);
            return;
        }
        g.fill(x, y, x + size, y + size, 0xFF4A5570);
        String name = ClientState.name(id);
        g.drawCenteredString(font, name.substring(0, 1).toUpperCase(), x + size / 2, y + (size - 8) / 2, 0xFFFFFF);
    }

    /** Всё дальше рисуется и нажимается только между y1 и y2. */
    protected void clip(GuiGraphics g, int y1, int y2) {
        clipTop = y1;
        clipBottom = y2;
        g.enableScissor(left, y1, left + W, y2);
    }

    protected void noClip(GuiGraphics g, boolean scissor) {
        clipTop = Integer.MIN_VALUE;
        clipBottom = Integer.MAX_VALUE;
        if (scissor) g.disableScissor();
    }

    protected abstract void content(GuiGraphics g, int mx, int my);

    protected void back() { minecraft.setScreen(new HomeScreen()); }

    protected void button(GuiGraphics g, int mx, int my, int x, int y, int w, int h, String label, Runnable action) {
        boolean hover = mx >= x && mx < x + w && my >= y && my < y + h && my >= clipTop && my < clipBottom;
        g.fill(x, y, x + w, y + h, hover ? 0xFF5B7BD5 : 0xFF3A4766);
        g.drawCenteredString(font, label, x + w / 2, y + (h - 8) / 2, 0xFFFFFF);
        hit(x, y, w, h, action, null);
    }

    protected void hit(int x, int y, int w, int h, Runnable leftClick, Runnable rightClick) {
        int y1 = Math.max(y, clipTop), y2 = Math.min(y + h, clipBottom);
        if (y2 > y1) hits.add(new Hit(x, y1, w, y2 - y1, leftClick, rightClick));
    }

    @Override
    public boolean mouseClicked(double mx, double my, int button) {
        mx -= renderOffsetX;
        for (Hit h : List.copyOf(hits)) {
            if (mx >= h.x && mx < h.x + h.w && my >= h.y && my < h.y + h.h) {
                Runnable r = button == 1 ? h.right : h.left;
                if (r != null) r.run();
                return true;
            }
        }
        return super.mouseClicked(mx, my, button);
    }

    @Override
    public boolean isPauseScreen() { return false; }
}
