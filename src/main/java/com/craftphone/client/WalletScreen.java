package com.craftphone.client;

import com.craftphone.Net;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.network.chat.Component;

import java.util.List;
import java.util.Map;
import java.util.UUID;

/** Баланс, история, переводы. */
public class WalletScreen extends PhoneScreen {
    private UUID peer;
    private int scroll;
    private EditBox amount, pin;

    public WalletScreen() { super("Кошелёк"); }

    @Override
    protected void init() {
        super.init();
        String a = amount == null ? "" : amount.getValue();
        String p = pin == null ? "" : pin.getValue();
        amount = box(top + 80, 9, "Сумма", a);
        pin = box(top + 108, 4, "PIN", p);
    }

    private EditBox box(int y, int max, String label, String value) {
        EditBox box = new EditBox(font, left + 60, y, 108, 16, Component.literal(label));
        box.setMaxLength(max);
        box.setFilter(s -> s.matches("[0-9]*"));
        box.setValue(value);
        addRenderableWidget(box);
        return box;
    }

    @Override
    public void tick() {
        amount.tick();
        pin.tick();
    }

    @Override
    protected void back() {
        if (peer == null) {
            super.back();
            return;
        }
        peer = null;
        scroll = 0;
        amount.setValue("");
        pin.setValue("");
    }

    @Override
    protected void content(GuiGraphics g, int mx, int my) {
        Net.Sync d = ClientState.data;
        g.drawCenteredString(font, "Баланс: " + d.balance() + " mk", left + W / 2, top + 24, 0xFFD866);
        if (d.frozen()) g.drawCenteredString(font, "Счёт заморожен", left + W / 2, top + 35, 0xFF6666);

        else if (peer == null) g.drawCenteredString(font, "PIN = код для привязки ПК", left + W / 2, top + 35, 0x8892A8);

        amount.visible = peer != null;
        pin.visible = peer != null || !d.hasPin();

        if (peer != null) {
            g.drawCenteredString(font, ClientState.name(peer), left + W / 2, top + 58, 0xFFFFFF);
            g.drawString(font, "Сумма:", left + 8, top + 84, 0xAAAAAA);
            g.drawString(font, "PIN:", left + 8, top + 112, 0xAAAAAA);
            button(g, mx, my, left + 6, top + 134, W - 12, 18, "Перевести", () -> pay());
            return;
        }
        if (!d.hasPin()) {
            g.drawString(font, "Придумай код:", left + 8, top + 96, 0xAAAAAA);
            button(g, mx, my, left + 6, top + 134, W - 12, 18, "Сохранить PIN", () -> {
                Net.send(Net.SET_PIN, 0, null, pin.getValue());
                pin.setValue("");
            });
            return;
        }

        int y = top + 46;
        for (String line : d.history().stream().limit(4).toList()) {
            g.drawString(font, font.plainSubstrByWidth(line, W - 12), left + 6, y, 0xAAAAAA);
            y += 10;
        }
        List<UUID> people = d.names().entrySet().stream()
                .filter(e -> !e.getKey().equals(d.me()))
                .sorted(Map.Entry.comparingByValue(String.CASE_INSENSITIVE_ORDER))
                .map(Map.Entry::getKey).toList();
        scroll = Math.max(0, Math.min(scroll, people.size() - 1));
        g.drawString(font, "Кому перевести:", left + 6, top + 92, 0xFFFFFF);
        y = top + 104;
        for (int i = scroll; i < people.size() && y < top + H - 18; i++, y += 18) {
            UUID id = people.get(i);
            button(g, mx, my, left + 4, y, W - 8, 16, ClientState.name(id), () -> peer = id);
        }
    }

    private void pay() {
        if (amount.getValue().isEmpty()) return;
        Net.send(Net.TRANSFER, Integer.parseInt(amount.getValue()), peer, pin.getValue());
        amount.setValue("");
        pin.setValue("");
    }

    @Override
    public boolean mouseScrolled(double mx, double my, double delta) {
        scroll -= (int) Math.signum(delta);
        return true;
    }
}
