package com.craftphone;

import com.craftphone.client.ClientHooks;
import net.minecraft.ChatFormatting;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResultHolder;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.level.Level;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.fml.DistExecutor;

import javax.annotation.Nullable;
import java.util.List;
import java.util.UUID;

public class PhoneItem extends Item {
    public PhoneItem(Properties properties) { super(properties); }

    /** Аккаунт, прошитый в телефон, или null для пустого. */
    public static UUID account(ItemStack stack) {
        CompoundTag tag = stack.getTag();
        return stack.getItem() instanceof PhoneItem && tag != null && tag.hasUUID("account")
                ? tag.getUUID("account") : null;
    }

    /** Аккаунт телефона или ноутбука. */
    public static UUID deviceAccount(ItemStack stack) {
        CompoundTag tag = stack.getTag();
        boolean device = stack.getItem() instanceof PhoneItem || stack.getItem() instanceof LaptopItem;
        return device && tag != null && tag.hasUUID("account") ? tag.getUUID("account") : null;
    }

    @Override
    public InteractionResultHolder<ItemStack> use(Level level, Player player, InteractionHand hand) {
        ItemStack stack = player.getItemInHand(hand);
        if (account(stack) == null) {
            if (level.isClientSide) {
                player.displayClientMessage(Component.literal("Телефон пустой. Прошей его в Дата-центре"), true);
            }
            return InteractionResultHolder.fail(stack);
        }
        if (level.isClientSide) DistExecutor.unsafeRunWhenOn(Dist.CLIENT, () -> ClientHooks::openPhone);
        return InteractionResultHolder.sidedSuccess(stack, level.isClientSide);
    }

    @Override
    public void appendHoverText(ItemStack stack, @Nullable Level level, List<Component> lines, TooltipFlag flag) {
        lines.add(account(stack) == null
                ? Component.literal("Пустой: нужна прошивка").withStyle(ChatFormatting.RED)
                : Component.literal("Аккаунт: " + stack.getTag().getString("accountName"))
                        .withStyle(ChatFormatting.GREEN));
    }
}
