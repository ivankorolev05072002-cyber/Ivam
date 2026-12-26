package com.craftphone.client;

import com.craftphone.CraftPhone;
import com.craftphone.Net;
import com.mojang.blaze3d.platform.NativeImage;
import net.minecraft.client.Minecraft;
import net.minecraft.client.Screenshot;
import net.minecraft.network.chat.Component;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.event.ClientPlayerNetworkEvent;
import net.minecraftforge.client.event.InputEvent;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

/** Режим камеры: ЛКМ делает снимок без интерфейса и руки, ПКМ выходит. */
@Mod.EventBusSubscriber(modid = CraftPhone.ID, value = Dist.CLIENT)
public class Camera {
    private static boolean active, oldHideGui;
    private static int shot; // 0 ждём клик, 1 клик был, 2 рисуется чистый кадр

    /** Куда пойдёт снимок. */
    public enum Purpose { POST, WALLPAPER, AVATAR }
    private static Purpose purpose = Purpose.POST;

    public static void start() {
        start(Purpose.POST);
    }

    public static void start(Purpose target) {
        purpose = target;
        active = true;
        shot = 0;
        Minecraft.getInstance().setScreen(null);
    }

    private static void stop() {
        if (shot != 0) Minecraft.getInstance().options.hideGui = oldHideGui;
        active = false;
        shot = 0;
    }

    @SubscribeEvent
    public static void onClick(InputEvent.InteractionKeyMappingTriggered event) {
        if (!active) return;
        event.setCanceled(true); // в режиме камеры блоки не ломаются
        event.setSwingHand(false);
        if (shot != 0) return;
        if (event.isAttack()) {
            Minecraft mc = Minecraft.getInstance();
            oldHideGui = mc.options.hideGui;
            mc.options.hideGui = true;
            shot = 1;
        } else if (event.isUseItem()) {
            stop();
        }
    }

    @SubscribeEvent
    public static void onTick(TickEvent.ClientTickEvent event) {
        if (!active || event.phase != TickEvent.Phase.END) return;
        Minecraft mc = Minecraft.getInstance();
        if (mc.player == null || mc.screen != null) {
            stop();
        } else if (shot == 0) {
            mc.player.displayClientMessage(Component.literal("Камера: ЛКМ снять, ПКМ выйти"), true);
        }
    }

    @SubscribeEvent
    public static void onRender(TickEvent.RenderTickEvent event) {
        if (!active) return;
        if (event.phase == TickEvent.Phase.START && shot == 1) {
            shot = 2;
        } else if (event.phase == TickEvent.Phase.END && shot == 2) {
            byte[] photo = capture();
            stop();
            Minecraft.getInstance().setScreen(new PhotoScreen(photo, purpose));
        }
    }

    @SubscribeEvent
    public static void onLogout(ClientPlayerNetworkEvent.LoggingOut event) {
        stop();
        ClientState.clear();
    }

    /** Снимок экрана, обрезанный до 16:9 и уменьшенный до 128x72. */
    private static byte[] capture() {
        byte[] out = new byte[Net.PHOTO_BYTES];
        try (NativeImage full = Screenshot.takeScreenshot(Minecraft.getInstance().getMainRenderTarget());
             NativeImage small = new NativeImage(Net.PHOTO_W, Net.PHOTO_H, false)) {
            int w = full.getWidth(), h = full.getHeight();
            int cw = Math.min(w, h * 16 / 9), ch = Math.min(h, w * 9 / 16);
            full.resizeSubRectTo((w - cw) / 2, (h - ch) / 2, cw, ch, small);
            for (int i = 0; i < Net.PHOTO_W * Net.PHOTO_H; i++) {
                int p = small.getPixelRGBA(i % Net.PHOTO_W, i / Net.PHOTO_W);
                int r = p & 255, g = p >> 8 & 255, b = p >> 16 & 255;
                int v = (r >> 3) << 11 | (g >> 2) << 5 | b >> 3;
                out[i * 2] = (byte) (v >> 8);
                out[i * 2 + 1] = (byte) v;
            }
        }
        return out;
    }
}
