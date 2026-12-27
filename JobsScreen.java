package com.craftphone.client;

import com.craftphone.Net;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.network.chat.Component;
import net.minecraft.util.FormattedCharSequence;

import java.util.List;

/** «РК» — Работа Контибии: вакансии и отклики. */
public class JobsScreen extends PhoneScreen {
    private final Smooth scroll = new Smooth();
    private boolean creating;
    private EditBox title_, pay, about;

    public JobsScreen() { super("РК · Работа Контибии"); }

    @Override
    protected void init() {
        H = Math.max(230, Math.min(height - 12, 360));
        super.init();
        title_ = box(title_, top + 36, Net.MAX_TITLE);
        pay = box(pay, top + 72, Net.MAX_PAY);
        about = box(about, top + 108, Net.MAX_TEXT);
        show(creating);
    }

    private EditBox box(EditBox old, int y, int max) {
        EditBox box = new EditBox(font, left + 6, y, W - 12, 16, Component.empty());
        box.setMaxLength(max);
        if (old != null) box.setValue(old.getValue());
        addRenderableWidget(box);
        return box;
    }

    private void show(boolean form) {
        creating = form;
        title_.visible = pay.visible = about.visible = form;
        setFocused(form ? title_ : null);
    }

    @Override
    public void tick() {
        title_.tick();
        pay.tick();
        about.tick();
    }

    @Override
    protected void back() {
        if (creating) show(false); else super.back();
    }

    @Override
    protected void content(GuiGraphics g, int mx, int my) {
        if (creating) {
            g.drawString(font, "Должность:", left + 6, top + 25, 0xAAAAAA);
            g.drawString(font, "Оплата:", left + 6, top + 61, 0xAAAAAA);
            g.drawString(font, "Что нужно делать:", left + 6, top + 97, 0xAAAAAA);
            button(g, mx, my, left + 6, top + 132, W - 12, 18, "Опубликовать", this::publish);
            return;
        }
        button(g, mx, my, left + 4, top + 21, W - 8, 16, "+ Создать вакансию", () -> show(true));

        int viewTop = top + 40, viewBottom = top + H - 2;
        List<Net.VacancyView> list = ClientState.data.vacancies();
        if (list.isEmpty()) g.drawCenteredString(font, "Вакансий пока нет", left + W / 2, viewTop + 30, 0x888888);
        int total = 0;
        for (Net.VacancyView v : list) total += cardHeight(v);
        float pos = scroll.update(total - (viewBottom - viewTop));
        int base = (int) pos;

        clip(g, viewTop, viewBottom);
        g.pose().pushPose();
        g.pose().translate(0, base - pos, 0);
        int y = viewTop - base;
        for (Net.VacancyView v : list) {
            int height = cardHeight(v);
            if (y + height > viewTop && y < viewBottom) card(g, mx, my, v, y, height);
            y += height;
        }
        g.pose().popPose();
        noClip(g, true);
    }

    private List<FormattedCharSequence> wrap(String text) {
        return font.split(Component.literal(text), W - 14);
    }

    private int cardHeight(Net.VacancyView v) {
        return 44 + wrap(v.title()).size() * 10 + wrap(v.text()).size() * 10 + (v.pay().isEmpty() ? 0 : 10);
    }

    private void card(GuiGraphics g, int mx, int my, Net.VacancyView v, int y, int height) {
        g.fill(left + 3, y, left + W - 3, y + height - 4, 0xFF2A3142);
        int ty = y + 4;
        for (FormattedCharSequence line : wrap(v.title())) {
            g.drawString(font, line, left + 7, ty, 0xFFD866);
            ty += 10;
        }
        if (!v.pay().isEmpty()) {
            g.drawString(font, "Оплата: " + v.pay(), left + 7, ty, 0x7CE07C);
            ty += 10;
        }
        for (FormattedCharSequence line : wrap(v.text())) {
            g.drawString(font, line, left + 7, ty, 0xFFFFFF);
            ty += 10;
        }
        g.drawString(font, "от @" + ClientState.name(v.author()), left + 7, ty + 2, 0x999999);
        ty += 13;

        boolean mine = v.author().equals(ClientState.data.me());
        if (!mine) {
            button(g, mx, my, left + 7, ty, 80, 14, "Откликнуться", () -> minecraft.setScreen(
                    new ChatScreen(v.author(), "Здравствуйте! Откликаюсь на вакансию «" + v.title() + "»")));
        }
        if (mine || ClientState.data.admin()) {
            button(g, mx, my, left + W - 51, ty, 44, 14, "Удал.", () -> Net.send(Net.VACANCY_DEL, v.id(), null, ""));
        }
    }

    private void publish() {
        if (title_.getValue().isBlank() || about.getValue().isBlank()) return;
        Net.send(Net.VACANCY_ADD, 0, null, title_.getValue() + "\n" + pay.getValue() + "\n" + about.getValue());
        title_.setValue("");
        pay.setValue("");
        about.setValue("");
        show(false);
        scroll.toTop();
    }

    @Override
    public boolean keyPressed(int key, int scan, int mods) {
        if ((key == 257 || key == 335) && creating) {
            publish();
            return true;
        }
        return super.keyPressed(key, scan, mods);
    }

    @Override
    public boolean mouseScrolled(double mx, double my, double delta) {
        if (!creating) scroll.wheel(delta);
        return true;
    }

    @Override
    public boolean mouseDragged(double mx, double my, int button, double dx, double dy) {
        if (!creating && button == 0 && my > top + 40) {
            scroll.drag(dy);
            return true;
        }
        return super.mouseDragged(mx, my, button, dx, dy);
    }
}
