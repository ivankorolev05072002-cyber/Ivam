package com.craftphone.client;

import com.craftphone.Net;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.network.chat.Component;

import java.util.List;
import java.util.Map;
import java.util.UUID;

/** Банк владельца сети: все счета, пополнение, заморозка и удаление аккаунтов. */
public class BankScreen extends PhoneScreen {
    private UUID client;
    private int scroll;
    private boolean confirmDelete;
    private EditBox amount;

    public BankScreen() { super("Банк дата-центра"); }

    @Override
    protected void init() {
        super.init();
        String draft = amount == null ? "" : amount.getValue();
        amount = new EditBox(font, left + 70, top + 66, W - 78, 16, Component.literal("Сумма"));
        amount.setMaxLength(9);
        amount.setFilter(s -> s.matches("[0-9]*"));
        amount.setValue(draft);
        addRenderableWidget(amount);
    }

    @Override
    public void tick() { amount.tick(); }

    @Override
    protected void back() {
        if (client == null) {
            super.back();
            return;
        }
        client = null;
        confirmDelete = false;
        amount.setValue("");
    }

    @Override
    protected void content(GuiGraphics g, int mx, int my) {
        Net.Sync d = ClientState.data;
        amount.visible = d.admin() && client != null;
        if (!d.admin()) return;

        if (client != null && d.names().containsKey(client)) {
            UUID id = client;
            boolean frozen = d.frozenAccounts().contains(id);
            g.drawCenteredString(font, ClientState.name(id), left + W / 2, top + 26, 0xFFFFFF);
            g.drawCenteredString(font, "Баланс: " + d.balances().getOrDefault(id, 0L) + " mk"
                    + (frozen ? " (заморожен)" : ""), left + W / 2, top + 40, 0xFFD866);
            g.drawString(font, "Сумма:", left + 8, top + 70, 0xAAAAAA);
            button(g, mx, my, left + 6, top + 92, W - 12, 18, "Пополнить счёт", () -> {
                if (amount.getValue().isEmpty()) return;
                Net.send(Net.TOP_UP, Integer.parseInt(amount.getValue()), id, "");
                amount.setValue("");
            });
            if (id.equals(d.me())) return; // себя нельзя заморозить или удалить
            button(g, mx, my, left + 6, top + 118, W - 12, 18, frozen ? "Разморозить" : "Заморозить",
                    () -> Net.send(Net.FREEZE, 0, id, ""));
            button(g, mx, my, left + 6, top + 180, W - 12, 18,
                    confirmDelete ? "Точно удалить? Нажми ещё раз" : "Удалить аккаунт", () -> {
                        if (!confirmDelete) {
                            confirmDelete = true;
                            return;
                        }
                        Net.send(Net.DELETE_ACCOUNT, 0, id, "");
                        back();
                    });
            return;
        }

        long total = d.balances().values().stream().mapToLong(Long::longValue).sum();
        g.drawCenteredString(font, "Всего на счетах: " + total, left + W / 2, top + 23, 0xFFD866);
        List<UUID> people = d.names().entrySet().stream()
                .sorted(Map.Entry.comparingByValue(String.CASE_INSENSITIVE_ORDER))
                .map(Map.Entry::getKey).toList();
        scroll = Math.max(0, Math.min(scroll, people.size() - 1));
        int y = top + 36;
        for (int i = scroll; i < people.size() && y < top + H - 18; i++, y += 18) {
            UUID id = people.get(i);
            String row = ClientState.name(id) + ": " + d.balances().getOrDefault(id, 0L) + " mk"
                    + (d.frozenAccounts().contains(id) ? " (заморожен)" : "");
            button(g, mx, my, left + 4, y, W - 8, 16, row, () -> {
                client = id;
                confirmDelete = false;
            });
        }
    }

    @Override
    public boolean mouseScrolled(double mx, double my, double delta) {
        scroll -= (int) Math.signum(delta);
        return true;
    }
}
