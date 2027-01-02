package com.kontib.reg.client;

import com.kontib.reg.Appearance;
import com.kontib.reg.KontibMod;
import com.kontib.reg.Net;
import com.mojang.authlib.minecraft.MinecraftProfileTexture;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.PlayerInfo;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.player.Player;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.event.ClientPlayerNetworkEvent;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.fml.loading.FMLPaths;

import java.lang.reflect.Field;
import java.lang.reflect.Modifier;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.*;

@Mod.EventBusSubscriber(modid = KontibMod.ID, value = Dist.CLIENT)
public class ClientHandler {
    private static final Map<UUID, Net.Profile> PROFILES = new HashMap<>();
    private static Net.AuthState waiting; // не null, пока вход не выполнен
    private static AuthScreen screen;

    public static String login(UUID id) {
        Net.Profile p = PROFILES.get(id);
        return p == null ? null : p.login();
    }

    /** ID этой установки игры: config/kontibreg-device.txt */
    private static String deviceId() {
        Path file = FMLPaths.CONFIGDIR.get().resolve("kontibreg-device.txt");
        try {
            if (Files.exists(file)) {
                String s = Files.readString(file).trim();
                if (s.length() == 36) return s;
            }
            String s = UUID.randomUUID().toString();
            Files.writeString(file, s);
            return s;
        } catch (Exception e) {
            throw new IllegalStateException("Не удалось сохранить ID устройства", e);
        }
    }

    public static void sendHello() {
        Net.toServer(new Net.Hello(deviceId()));
    }

    public static void auth(Net.AuthState state) {
        Minecraft mc = Minecraft.getInstance();
        if (state.done()) {
            waiting = null;
            screen = null;
            mc.setScreen(null);
            return;
        }
        waiting = state;
        if (screen == null) screen = new AuthScreen(state);
        else screen.update(state);
        mc.setScreen(screen);
    }

    public static void profile(Net.Profile p) {
        PROFILES.put(p.uuid(), p);
        Minecraft mc = Minecraft.getInstance();
        if (mc.level != null) {
            Player player = mc.level.getPlayerByUUID(p.uuid());
            if (player != null) player.refreshDisplayName();
        }
    }

    public static void admin(Net.AdminList list) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.screen instanceof AdminScreen s) s.update(list);
        else mc.setScreen(new AdminScreen(list));
    }

    @SubscribeEvent
    public static void onLogout(ClientPlayerNetworkEvent.LoggingOut e) {
        PROFILES.clear();
        waiting = null;
        screen = null;
    }

    @SubscribeEvent
    public static void onTick(TickEvent.ClientTickEvent e) {
        Minecraft mc = Minecraft.getInstance();
        if (e.phase != TickEvent.Phase.END || mc.level == null || mc.getConnection() == null) return;
        if (waiting != null && mc.screen == null && screen != null) mc.setScreen(screen);
        for (Player player : mc.level.players()) {
            Net.Profile p = PROFILES.get(player.getUUID());
            PlayerInfo info = mc.getConnection().getPlayerInfo(player.getUUID());
            if (info != null) applySkin(info, p == null ? Appearance.DEFAULT : p.look());
            if (p != null && !player.getDisplayName().getString().contains(p.login())) player.refreshDisplayName();
        }
    }

    /**
     * Подменяет скин в PlayerInfo. Поля ищутся по типу (в 1.20.1 там по одному
     * полю Map, boolean и String), поэтому не зависят от обфусцированных имён.
     */
    @SuppressWarnings("unchecked")
    private static void applySkin(PlayerInfo info, Appearance look) {
        try {
            for (Field f : PlayerInfo.class.getDeclaredFields()) {
                if (Modifier.isStatic(f.getModifiers())) continue;
                f.setAccessible(true);
                if (f.getType() == Map.class) {
                    Map<MinecraftProfileTexture.Type, ResourceLocation> map =
                            (Map<MinecraftProfileTexture.Type, ResourceLocation>) f.get(info);
                    map.put(MinecraftProfileTexture.Type.SKIN, SkinFactory.get(look));
                } else if (f.getType() == boolean.class) {
                    f.setBoolean(info, true); // не загружать скин Mojang
                } else if (f.getType() == String.class) {
                    f.set(info, look.female() ? "slim" : "default");
                }
            }
        } catch (ReflectiveOperationException e) {
            throw new IllegalStateException(e);
        }
    }
}
