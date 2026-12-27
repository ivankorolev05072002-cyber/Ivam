package com.craftphone;

import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.SimpleMenuProvider;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.ContainerLevelAccess;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.BlockHitResult;

import java.util.UUID;

public class DataCenterBlock extends Block {
    public DataCenterBlock(Properties properties) { super(properties); }

    @Override
    public void setPlacedBy(Level level, BlockPos pos, BlockState state, LivingEntity placer, ItemStack stack) {
        if (level.isClientSide || !(placer instanceof ServerPlayer player)) return;
        PhoneData data = PhoneData.get(player.server);
        if (data.adminPlayer == null) {
            data.adminPlayer = player.getUUID();
            player.displayClientMessage(Component.literal("Ты владелец сети. Имя Kontibia теперь твоё"), false);
        }
        // Сразу создаём банковский аккаунт, чтобы оплаты приложений и улучшений
        // не исчезали, если владелец ещё не прошил своё устройство вручную.
        if (player.getUUID().equals(data.adminPlayer) && data.findAccount(PhoneData.ADMIN_NAME) == null) {
            UUID bank = UUID.randomUUID();
            data.accounts.put(bank, new PhoneData.Account(PhoneData.ADMIN_NAME, player.getUUID()));
        }
        data.setDirty();
    }

    @Override
    public InteractionResult use(BlockState state, Level level, BlockPos pos, Player player,
                                 InteractionHand hand, BlockHitResult hit) {
        if (!level.isClientSide) {
            player.openMenu(new SimpleMenuProvider(
                    (id, inventory, p) -> new DataCenterMenu(id, inventory, ContainerLevelAccess.create(level, pos)),
                    Component.literal("Дата-центр")));
        }
        return InteractionResult.sidedSuccess(level.isClientSide);
    }
}
