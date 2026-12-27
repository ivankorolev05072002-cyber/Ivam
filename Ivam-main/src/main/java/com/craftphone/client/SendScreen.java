package com.craftphone.client;

import java.util.List;
import java.util.UUID;
import java.util.function.Consumer;
import net.minecraft.client.gui.GuiGraphics;

/** Выбор, кому отправить. */
public class SendScreen extends PhoneScreen {
    private final PhoneScreen parent;
    private final Consumer<UUID> send;
    private int scroll;

    public SendScreen(PhoneScreen parent, Consumer<UUID> send) {
        super("Кому отправить");
        this.parent = parent;
        this.send = send;
    }

    @Override
    protected void back() { minecraft.setScreen(parent); }

    @Override
    protected void content(GuiGraphics g, int mx, int my) {
        List<UUID> people = ClientState.data.names().keySet().stream()
                .filter(id -> !id.equals(ClientState.data.me())).toList();
        if (people.isEmpty()) g.drawCenteredString(font, "Других игроков пока нет", left + W / 2, top + 50, 0x888888);
        scroll = Math.max(0, Math.min(scroll, people.size() - 1));
        int y = top + 22;
        for (int i = scroll; i < people.size() && y < top + H - 18; i++, y += 18) {
            UUID id = people.get(i);
            button(g, mx, my, left + 6, y, W - 12, 16, ClientState.name(id), () -> send.accept(id));
        }
    }

    @Override
    public boolean mouseScrolled(double mx, double my, double delta) {
        scroll -= (int) Math.signum(delta);
        return true;
    }
}
