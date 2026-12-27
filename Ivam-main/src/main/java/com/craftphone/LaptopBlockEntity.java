package com.craftphone;

import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;

import java.util.UUID;

public class LaptopBlockEntity extends BlockEntity {
    UUID account;
    private String accountName = "";

    public LaptopBlockEntity(BlockPos pos, BlockState state) {
        super(CraftPhone.LAPTOP_ENTITY.get(), pos, state);
    }

    void readFrom(ItemStack stack) {
        account = PhoneItem.deviceAccount(stack);
        accountName = account == null ? "" : stack.getTag().getString("accountName");
        setChanged();
    }

    void writeTo(ItemStack stack) {
        if (account == null) return;
        stack.getOrCreateTag().putUUID("account", account);
        stack.getOrCreateTag().putString("accountName", accountName);
    }

    @Override
    public void load(CompoundTag tag) {
        super.load(tag);
        account = tag.hasUUID("account") ? tag.getUUID("account") : null;
        accountName = tag.getString("accountName");
    }

    @Override
    protected void saveAdditional(CompoundTag tag) {
        super.saveAdditional(tag);
        if (account == null) return;
        tag.putUUID("account", account);
        tag.putString("accountName", accountName);
    }
}
