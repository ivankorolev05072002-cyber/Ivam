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

import java.util.ArrayList;
import java.util.List;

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

    private static final int FRAME_MS = 125, MAX_SHOTS = 240; // 8 кадров в секунду, до 30 секунд
    private static boolean video, released;
    private static final List<byte[]> frames = new ArrayList<>();
    private static long began;
    private static byte[] cover; // обложка видео в качестве фото

    public static void startVideo() {
        start(Purpose.POST);
        video = true;
    }

    public static void start(Purpose target) {
        purpose = target;
        video = false;
        released = false;
        frames.clear();
        active = true;
        shot = 0;
        zoom = 1;
        Minecraft.getInstance().setScreen(null);
    }

    private static void stop() {
        if (video) Voice.stopFilm();
        frames.clear();
        if (shot != 0) Minecraft.getInstance().options.hideGui = oldHideGui;
        active = false;
        shot = 0;
    }

    @SubscribeEvent
    public static void onClick(InputEvent.InteractionKeyMappingTriggered event) {
        if (!active) return;
        event.setCanceled(true); // в режиме камеры блоки не ломаются
        event.setSwingHand(false);
        if (shot != 0) {
            // второй щелчок заканчивает видео (удержание кнопки не считается)
            if (video && event.isAttack() && released && !frames.isEmpty()) finishVideo();
            return;
        }
        if (event.isAttack()) {
            Minecraft mc = Minecraft.getInstance();
            oldHideGui = mc.options.hideGui;
            mc.options.hideGui = true;
            shot = 1;
            released = false;
        } else if (event.isUseItem()) {
            stop();
        }
    }

    private static double zoom = 1;

    @SubscribeEvent
    public static void onScroll(InputEvent.MouseScrollingEvent event) {
        if (!active) return;
        zoom = Math.max(1, Math.min(10, zoom + Math.signum(event.getScrollDelta())));
        event.setCanceled(true); // не переключаем предметы
    }

    /** Зум через угол обзора: игра рисует кадр в полном разрешении. */
    @SubscribeEvent
    public static void onFov(net.minecraftforge.client.event.ViewportEvent.ComputeFov event) {
        if (active) event.setFOV(event.getFOV() / zoom);
    }

    @SubscribeEvent
    public static void onTick(TickEvent.ClientTickEvent event) {
        if (!active || event.phase != TickEvent.Phase.END) return;
        Minecraft mc = Minecraft.getInstance();
        if (!mc.options.keyAttack.isDown()) released = true;
        if (mc.player == null || mc.screen != null) {
            stop();
        } else if (shot == 0) {
            mc.player.displayClientMessage(Component.literal(video ? "Видео: ЛКМ начать и ещё раз ЛКМ закончить (до 30 с), колёсико зум, ПКМ выйти"
                    : "Камера: ЛКМ снять, колёсико зум, ПКМ выйти"), true);
        }
    }

    @SubscribeEvent
    public static void onRender(TickEvent.RenderTickEvent event) {
        if (!active) return;
        if (event.phase == TickEvent.Phase.START && shot == 1) {
            shot = 2;
        } else if (event.phase == TickEvent.Phase.END && shot == 2 && video) {
            record();
        } else if (event.phase == TickEvent.Phase.END && shot == 2) {
            byte[] photo = capture(Net.IMG_W, Net.IMG_H);
            stop();
            Minecraft.getInstance().setScreen(new PhotoScreen(photo, purpose));
        }
    }

    private static void record() {
        long now = System.currentTimeMillis();
        if (frames.isEmpty()) {
            began = now;
            Voice.startFilm();
        }
        int due = (int) Math.min(MAX_SHOTS, (now - began) / FRAME_MS + 1);
        if (frames.size() < due) {
            if (frames.isEmpty()) cover = capture(Net.IMG_W, Net.IMG_H);
            byte[] image = capture(Net.VIDEO_W, Net.VIDEO_H);
            while (frames.size() < due) frames.add(image); // при лагах картинка не отстаёт от звука
        }
        if (now - began >= (long) FRAME_MS * MAX_SHOTS) finishVideo();
    }

    private static void finishVideo() {
        byte[] sound = Voice.stopFilm();
        byte[] thumbnail = cover;
        byte[] data = VideoCodec.pack(frames, sound);
        stop();
        Minecraft.getInstance().setScreen(new VideoScreen(data, thumbnail));
    }

    @SubscribeEvent
    public static void onLogout(ClientPlayerNetworkEvent.LoggingOut event) {
        stop();
        ClientState.clear();
    }

    /** Снимок экрана, обрезанный до 16:9 и уменьшенный до width x height. */
    private static byte[] capture(int width, int height) {
        byte[] out = new byte[width * height * 2];
        try (NativeImage full = Screenshot.takeScreenshot(Minecraft.getInstance().getMainRenderTarget());
             NativeImage small = new NativeImage(width, height, false)) {
            int w = full.getWidth(), h = full.getHeight();
            int cw = Math.min(w, h * 16 / 9), ch = Math.min(h, w * 9 / 16);
            full.resizeSubRectTo((w - cw) / 2, (h - ch) / 2, cw, ch, small);
            for (int i = 0; i < width * height; i++) {
                int p = small.getPixelRGBA(i % width & ~1, i / width & ~1);
                int r = p & 255, g = p >> 8 & 255, b = p >> 16 & 255;
                int v = (r >> 3) << 11 | (g >> 2) << 5 | b >> 3;
                out[i * 2] = (byte) (v >> 8);
                out[i * 2 + 1] = (byte) v;
            }
        }
        return out;
    }
}
