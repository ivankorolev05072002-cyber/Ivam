package com.craftphone;

import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.SimpleContainer;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.ContainerLevelAccess;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.ItemStack;

import java.util.UUID;

/** Один слот для телефона плюс инвентарь игрока. */
public class DataCenterMenu extends AbstractContainerMenu {
    private final SimpleContainer container = new SimpleContainer(1);
    private final ContainerLevelAccess access;

    public DataCenterMenu(int id, Inventory inventory) {
        this(id, inventory, ContainerLevelAccess.NULL);
    }

    public DataCenterMenu(int id, Inventory inventory, ContainerLevelAccess access) {
        super(CraftPhone.DATACENTER_MENU.get(), id);
        this.access = access;
        addSlot(new Slot(container, 0, 17, 34) {
            @Override
            public boolean mayPlace(ItemStack stack) { return stack.is(CraftPhone.PHONE.get()) || stack.is(CraftPhone.LAPTOP_ITEM.get()); }
        });
        for (int row = 0; row < 3; row++) {
            for (int col = 0; col < 9; col++) {
                addSlot(new Slot(inventory, col + row * 9 + 9, 8 + col * 18, 84 + row * 18));
            }
        }
        for (int col = 0; col < 9; col++) addSlot(new Slot(inventory, col, 8 + col * 18, 142));
    }

    public ItemStack phone() { return container.getItem(0); }

    private static void tell(ServerPlayer player, String text) {
        player.displayClientMessage(Component.literal(text), false);
    }

    /** Прошивка: новый аккаунт, а своё старое имя можно подключить к телефону снова. */
    void flash(ServerPlayer player, String raw) {
        ItemStack phone = phone();
        String name = raw.trim();
        if (!phone.is(CraftPhone.PHONE.get()) && !phone.is(CraftPhone.LAPTOP_ITEM.get())) {
            tell(player, "Положи телефон или ноутбук в слот");
            return;
        }
        // только латиница или только кириллица, чтобы нельзя было подделать чужое имя
        if (!name.matches("[A-Za-z0-9_]{3,16}|[А-Яа-яЁё0-9_]{3,16}")) {
            tell(player, "Имя: 3-16 символов, только латиница или только русские буквы");
            return;
        }
        PhoneData data = PhoneData.get(player.server);
        if (name.equalsIgnoreCase(PhoneData.ADMIN_NAME) && !player.getUUID().equals(data.adminPlayer)) {
            tell(player, "Это имя только для владельца сети");
            return;
        }
        UUID id = data.findAccount(name);
        if (id != null && !data.accounts.get(id).owner().equals(player.getUUID())) {
            tell(player, "Это имя уже занято");
            return;
        }
        if (id == null) {
            id = UUID.randomUUID();
            data.accounts.put(id, new PhoneData.Account(name, player.getUUID()));
            data.setDirty();
        }
        CompoundTag tag = phone.getOrCreateTag();
        tag.putUUID("account", id);
        tag.putString("accountName", data.accounts.get(id).name());
        container.setChanged();
        broadcastChanges();
        tell(player, "Устройство прошито: " + data.accounts.get(id).name());
    }

    @Override
    public boolean stillValid(Player player) {
        return stillValid(access, player, CraftPhone.DATACENTER.get());
    }

    @Override
    public void removed(Player player) {
        super.removed(player);
        access.execute((level, pos) -> clearContainer(player, container)); // телефон не пропадает
    }

    @Override
    public ItemStack quickMoveStack(Player player, int index) {
        Slot slot = slots.get(index);
        if (!slot.hasItem()) return ItemStack.EMPTY;
        ItemStack stack = slot.getItem();
        ItemStack copy = stack.copy();
        boolean moved = index == 0 ? moveItemStackTo(stack, 1, slots.size(), true)
                : moveItemStackTo(stack, 0, 1, false);
        if (!moved) return ItemStack.EMPTY;
        if (stack.isEmpty()) slot.set(ItemStack.EMPTY); else slot.setChanged();
        return copy;
    }
}
