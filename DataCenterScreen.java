package com.craftphone.client;

import com.craftphone.CraftPhone;
import com.craftphone.DataCenterMenu;
import com.craftphone.Net;
import com.craftphone.PhoneItem;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.screens.MenuScreens;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.inventory.Slot;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.fml.event.lifecycle.FMLClientSetupEvent;

public class DataCenterScreen extends AbstractContainerScreen<DataCenterMenu> {
    private EditBox name;

    public DataCenterScreen(DataCenterMenu menu, Inventory inventory, Component title) {
        super(menu, inventory, title);
    }

    @Mod.EventBusSubscriber(modid = CraftPhone.ID, value = Dist.CLIENT, bus = Mod.EventBusSubscriber.Bus.MOD)
    public static class Setup {
        @SubscribeEvent
        public static void setup(FMLClientSetupEvent event) {
            event.enqueueWork(() -> MenuScreens.register(CraftPhone.DATACENTER_MENU.get(), DataCenterScreen::new));
        }
    }

    @Override
    protected void init() {
        super.init();
        String draft = name == null ? "" : name.getValue();
        name = new EditBox(font, leftPos + 44, topPos + 35, 76, 16, Component.literal("Имя"));
        name.setMaxLength(16);
        name.setValue(draft);
        addRenderableWidget(name);
        setInitialFocus(name);
        addRenderableWidget(Button.builder(Component.literal("Прошить"), b -> flash())
                .bounds(leftPos + 124, topPos + 33, 46, 20).build());
    }

    private void flash() {
        Net.send(Net.FLASH, 0, null, name.getValue());
    }

    @Override
    protected void containerTick() { name.tick(); }

    @Override
    public void render(GuiGraphics g, int mx, int my, float partial) {
        renderBackground(g);
        super.render(g, mx, my, partial);
        renderTooltip(g, mx, my);
    }

    @Override
    protected void renderBg(GuiGraphics g, float partial, int mx, int my) {
        g.fill(leftPos, topPos, leftPos + imageWidth, topPos + imageHeight, 0xFFC6C6C6);
        for (Slot slot : menu.slots) {
            g.fill(leftPos + slot.x - 1, topPos + slot.y - 1, leftPos + slot.x + 17, topPos + slot.y + 17, 0xFF8B8B8B);
        }
        g.drawString(font, "Имя аккаунта:", leftPos + 44, topPos + 23, 0x404040, false);
        String status = PhoneItem.deviceAccount(menu.phone()) != null
                ? "Аккаунт: " + menu.phone().getTag().getString("accountName")
                : menu.phone().isEmpty() ? "Положи устройство" : "Устройство пустое";
        g.drawString(font, status, leftPos + 44, topPos + 58, 0x404040, false);
    }

    @Override
    public boolean keyPressed(int key, int scan, int mods) {
        if (name.isFocused() && key != 256) { // чтобы буква E не закрывала окно
            if (key == 257 || key == 335) flash();
            else name.keyPressed(key, scan, mods);
            return true;
        }
        return super.keyPressed(key, scan, mods);
    }
}
