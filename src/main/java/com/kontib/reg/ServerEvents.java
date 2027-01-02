package com.kontib.reg;

import com.mojang.brigadier.arguments.StringArgumentType;
import net.minecraft.commands.Commands;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.player.Player;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.event.*;
import net.minecraftforge.event.entity.item.ItemTossEvent;
import net.minecraftforge.event.entity.living.LivingAttackEvent;
import net.minecraftforge.event.entity.player.*;
import net.minecraftforge.event.level.BlockEvent;
import net.minecraftforge.event.server.ServerStartedEvent;
import net.minecraftforge.event.server.ServerStoppedEvent;
import net.minecraftforge.eventbus.api.Event;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.DistExecutor;
import net.minecraftforge.fml.common.Mod;
import org.slf4j.Logger;
import com.mojang.logging.LogUtils;

@Mod.EventBusSubscriber(modid = KontibMod.ID)
public class ServerEvents {
    private static final Logger LOG = LogUtils.getLogger();

    private static boolean locked(Object entity) {
        return entity instanceof ServerPlayer p && Auth.PENDING.containsKey(p.getUUID());
    }

    private static void block(Event e, Object entity) {
        if (e.isCancelable() && locked(entity)) e.setCanceled(true);
    }

    @SubscribeEvent
    public static void onStarted(ServerStartedEvent e) {
        AccountData data = AccountData.get(e.getServer());
        if (!data.adminClaimed) {
            LOG.warn("=== Ключ Главного администратора: /Konadmin {} ===", data.ensureAdminKey());
        }
    }

    @SubscribeEvent
    public static void onStopped(ServerStoppedEvent e) {
        Auth.PENDING.clear();
        Auth.ONLINE.clear();
    }

    @SubscribeEvent
    public static void onJoin(PlayerEvent.PlayerLoggedInEvent e) {
        if (e.getEntity() instanceof ServerPlayer p) Auth.start(p);
    }

    @SubscribeEvent
    public static void onLeave(PlayerEvent.PlayerLoggedOutEvent e) {
        Auth.PENDING.remove(e.getEntity().getUUID());
        Auth.ONLINE.remove(e.getEntity().getUUID());
    }

    @SubscribeEvent
    public static void onTick(TickEvent.PlayerTickEvent e) {
        if (e.phase != TickEvent.Phase.END || !(e.player instanceof ServerPlayer p)) return;
        Auth.Pending pending = Auth.PENDING.get(p.getUUID());
        if (pending == null) return;
        if (p.containerMenu != p.inventoryMenu) p.closeContainer();
        if (p.position().distanceToSqr(pending.pos) > 0.01) {
            p.connection.teleport(pending.pos.x, pending.pos.y, pending.pos.z, p.getYRot(), p.getXRot());
        }
        p.setRemainingFireTicks(0);
        p.setAirSupply(p.getMaxAirSupply());
        if (++pending.ticks > 20 * 180) p.connection.disconnect(Component.literal("Время на вход истекло"));
    }

    @SubscribeEvent public static void onHurt(LivingAttackEvent e) { block(e, e.getEntity()); }
    @SubscribeEvent public static void onAttack(AttackEntityEvent e) { block(e, e.getEntity()); }
    @SubscribeEvent public static void onBreak(BlockEvent.BreakEvent e) { block(e, e.getPlayer()); }
    @SubscribeEvent public static void onPickup(EntityItemPickupEvent e) { block(e, e.getEntity()); }
    @SubscribeEvent public static void onRightBlock(PlayerInteractEvent.RightClickBlock e) { block(e, e.getEntity()); }
    @SubscribeEvent public static void onRightItem(PlayerInteractEvent.RightClickItem e) { block(e, e.getEntity()); }
    @SubscribeEvent public static void onLeftBlock(PlayerInteractEvent.LeftClickBlock e) { block(e, e.getEntity()); }
    @SubscribeEvent public static void onEntity(PlayerInteractEvent.EntityInteract e) { block(e, e.getEntity()); }
    @SubscribeEvent public static void onChat(ServerChatEvent e) { block(e, e.getPlayer()); }

    @SubscribeEvent
    public static void onToss(ItemTossEvent e) {
        if (locked(e.getPlayer())) {
            e.setCanceled(true);
            e.getPlayer().getInventory().add(e.getEntity().getItem()); // вернуть, чтобы не пропал
        }
    }

    @SubscribeEvent
    public static void onCommand(CommandEvent e) {
        block(e, e.getParseResults().getContext().getSource().getEntity());
    }

    @SubscribeEvent
    public static void onName(PlayerEvent.NameFormat e) {
        Player p = e.getEntity();
        String login = p instanceof ServerPlayer ? Auth.ONLINE.get(p.getUUID())
                : DistExecutor.unsafeCallWhenOn(Dist.CLIENT, () -> () -> com.kontib.reg.client.ClientHandler.login(p.getUUID()));
        if (login != null) e.setDisplayname(Component.literal(login));
    }

    @SubscribeEvent
    public static void onTabName(PlayerEvent.TabListNameFormat e) {
        String login = Auth.ONLINE.get(e.getEntity().getUUID());
        if (login != null) e.setDisplayName(Component.literal(login));
    }

    @SubscribeEvent
    public static void onCommands(RegisterCommandsEvent e) {
        for (String name : new String[]{"Konadmin", "konadmin"}) {
            e.getDispatcher().register(Commands.literal(name)
                    .then(Commands.argument("key", StringArgumentType.word()).executes(ctx -> {
                        ServerPlayer p = ctx.getSource().getPlayerOrException();
                        AccountData data = AccountData.get(p.server);
                        AccountData.Account me = Auth.account(p);
                        if (me == null || data.adminClaimed || !data.adminKey.equals(StringArgumentType.getString(ctx, "key"))) {
                            p.sendSystemMessage(Component.literal("Команда недоступна"));
                            return 0;
                        }
                        me.owner = true;
                        data.adminClaimed = true;
                        data.adminKey = "";
                        data.setDirty();
                        p.sendSystemMessage(Component.literal("Вы — Главный администратор. Панель: /konpanel"));
                        return 1;
                    })));
        }
        e.getDispatcher().register(Commands.literal("konpanel").executes(ctx -> {
            Auth.openPanel(ctx.getSource().getPlayerOrException());
            return 1;
        }));
    }
}
