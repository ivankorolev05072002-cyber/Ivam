package com.kontib.reg.client;

import com.kontib.reg.AccountData;
import com.kontib.reg.Net;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;

public class AdminScreen extends Screen {
    private static final int PER_PAGE = 7;
    private Net.AdminList data;
    private String selected;
    private int page;
    private boolean confirmDelete;

    public AdminScreen(Net.AdminList data) {
        super(Component.literal("Админ-панель"));
        this.data = data;
    }

    public void update(Net.AdminList next) {
        data = next;
        confirmDelete = false;
        rebuildWidgets();
    }

    private Button add(String text, int x, int y, int w, boolean active, Runnable action) {
        Button b = Button.builder(Component.literal(text), btn -> action.run()).bounds(x, y, w, 20).build();
        b.active = active;
        return addRenderableWidget(b);
    }

    @Override
    protected void init() {
        int x = width / 2 - 155;
        int pages = Math.max(1, (data.entries().size() + PER_PAGE - 1) / PER_PAGE);
        page = Math.min(page, pages - 1);
        Net.Entry target = null;
        for (int i = 0; i < data.entries().size(); i++) {
            Net.Entry e = data.entries().get(i);
            if (e.login().equals(selected)) target = e;
            if (i / PER_PAGE != page) continue;
            String label = (e.login().equals(selected) ? "> " : "") + e.login()
                    + (e.owner() ? " [Главный]" : e.perms() != 0 ? " [Админ]" : "") + (e.banned() ? " [бан]" : "");
            add(label, x, 35 + (i % PER_PAGE) * 22, 150, true, () -> {
                selected = e.login();
                confirmDelete = false;
                rebuildWidgets();
            });
        }
        add("<", x, 195, 30, page > 0, () -> { page--; rebuildWidgets(); });
        add(">", x + 120, 195, 30, page < pages - 1, () -> { page++; rebuildWidgets(); });

        Net.Entry t = target;
        boolean ok = t != null && !t.owner() && (data.iAmOwner() || t.perms() == 0);
        int r = x + 160;
        add(t != null && t.banned() ? "Разбанить" : "Забанить", r, 35, 150, ok && has(AccountData.BAN),
                () -> send(t, 0, 0));
        add(confirmDelete ? "Точно удалить?" : "Удалить аккаунт", r, 57, 150, ok && has(AccountData.DELETE), () -> {
            if (confirmDelete) send(t, 1, 0);
            else { confirmDelete = true; rebuildWidgets(); }
        });
        String[] names = {"Право бана", "Право удаления", "Право выдачи прав"};
        int[] bits = {AccountData.BAN, AccountData.DELETE, AccountData.GRANT};
        for (int i = 0; i < 3; i++) {
            int bit = bits[i];
            boolean on = t != null && (t.perms() & bit) != 0;
            add(names[i] + (on ? ": да" : ": нет"), r, 90 + i * 22, 150,
                    ok && has(AccountData.GRANT) && has(bit), () -> send(t, 2, bit));
        }
        add("Закрыть", r, 195, 150, true, this::onClose);
    }

    private boolean has(int bit) { return (data.myPerms() & bit) != 0; }

    private void send(Net.Entry t, int action, int bit) {
        Net.toServer(new Net.AdminAction(t.login(), action, bit));
    }

    @Override
    public void render(GuiGraphics g, int mouseX, int mouseY, float partial) {
        renderBackground(g);
        g.drawCenteredString(font, title, width / 2, 15, 0xFFFFFF);
        super.render(g, mouseX, mouseY, partial);
    }

    @Override public boolean isPauseScreen() { return false; }
}
