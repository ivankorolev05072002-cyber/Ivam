package com.craftphone;

import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;

import javax.annotation.Nullable;
import java.util.List;

public class LaptopItem extends BlockItem {
    public LaptopItem(Block block, Properties properties) { super(block, properties); }

    @Override
    public void appendHoverText(ItemStack stack, @Nullable Level level, List<Component> lines, TooltipFlag flag) {
        lines.add(PhoneItem.deviceAccount(stack) == null
                ? Component.literal("Пустой: нужна прошивка").withStyle(ChatFormatting.RED)
                : Component.literal("Аккаунт: " + stack.getTag().getString("accountName"))
                        .withStyle(ChatFormatting.GREEN));
    }
}
