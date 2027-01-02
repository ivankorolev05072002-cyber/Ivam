package com.craftphone.client;

import com.craftphone.Calls;
import com.craftphone.CraftPhone;
import com.craftphone.Net;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.network.chat.Component;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.event.ClientPlayerNetworkEvent;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

/** Экран звонка. Клавиша J открывает его снова. */
@Mod.EventBusSubscriber(modid = CraftPhone.ID, value = Dist.CLIENT)
public class CallScreen extends PhoneScreen {
    private static int state, ticks;
    private static String name = "";
    private static long since;

    public CallScreen() { super("Звонок"); }

    public static boolean talking() { return state == Calls.TALKING; }

    public static void accept(Calls.State msg) {
        Minecraft mc = Minecraft.getInstance();
        if (msg.state() == Calls.MESSAGE) {
            Sounds.play(VoiceSettings.messageSound);
            return;
        }
        Speaker.stop(Sounds.RING);
        if ((state == Calls.TALKING) != (msg.state() == Calls.TALKING)) Voice.reopen();
        state = msg.state();
        name = msg.name();
        ticks = 0;
        since = System.currentTimeMillis();
        if (state == Calls.NONE) {
            if (mc.screen instanceof CallScreen) mc.setScreen(null);
        } else if (state != Calls.INCOMING && mc.screen == null) {
            mc.setScreen(new CallScreen());
        }
    }

    @SubscribeEvent
    public static void onTick(TickEvent.ClientTickEvent event) {
        if (event.phase != TickEvent.Phase.END) return;
        Minecraft mc = Minecraft.getInstance();
        while (Voice.CALL.consumeClick()) {
            if (state != Calls.NONE && mc.screen == null) mc.setScreen(new CallScreen());
        }
        if (state == Calls.OUTGOING && ticks++ % 80 == 0) Sounds.beep();
        if (state == Calls.INCOMING && mc.player != null && ticks++ % 50 == 0) {
            Sounds.ring(VoiceSettings.ringSound);
            mc.player.displayClientMessage(Component.literal("☎ Звонит " + name + ": нажми J"), true);
        }
    }

    @SubscribeEvent
    public static void onLogout(ClientPlayerNetworkEvent.LoggingOut event) { state = Calls.NONE; }

    @Override
    protected void back() { minecraft.setScreen(null); }

    @Override
    protected void content(GuiGraphics g, int mx, int my) {
        g.drawCenteredString(font, name, left + W / 2, top + 60, 0xFFD866);
        long s = (System.currentTimeMillis() - since) / 1000;
        String status = state == Calls.TALKING ? String.format("%d:%02d из 5:00", s / 60, s % 60)
                : state == Calls.INCOMING ? "Входящий звонок"
                : state == Calls.OUTGOING ? "Гудки..." : "Звонок окончен";
        g.drawCenteredString(font, status, left + W / 2, top + 80, 0xFFFFFF);
        if (state == Calls.TALKING) {
            g.drawCenteredString(font, VoiceSettings.muted ? "Микрофон выключен (N)" : "Микрофон включён (N)",
                    left + W / 2, top + 100, 0xAAB4C8);
        }
        if (state == Calls.INCOMING) {
            button(g, mx, my, left + 20, top + 150, W - 40, 20, "Ответить",
                    () -> Net.send(Net.CALL_ANSWER, 0, null, ""));
        }
        if (state != Calls.NONE) {
            button(g, mx, my, left + 20, top + 180, W - 40, 20, "Сбросить",
                    () -> Net.send(Net.CALL_END, 0, null, ""));
        }
    }
}
