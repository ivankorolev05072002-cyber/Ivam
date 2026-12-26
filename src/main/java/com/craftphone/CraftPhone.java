package com.craftphone;

import net.minecraft.world.inventory.MenuType;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.CreativeModeTabs;
import net.minecraft.world.item.Item;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.SoundType;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraftforge.common.extensions.IForgeMenuType;
import net.minecraftforge.event.BuildCreativeModeTabContentsEvent;
import net.minecraftforge.eventbus.api.IEventBus;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.fml.javafmlmod.FMLJavaModLoadingContext;
import net.minecraftforge.registries.DeferredRegister;
import net.minecraftforge.registries.ForgeRegistries;
import net.minecraftforge.registries.RegistryObject;

@Mod(CraftPhone.ID)
public class CraftPhone {
    public static final String ID = "craftphone";
    private static final DeferredRegister<Item> ITEMS = DeferredRegister.create(ForgeRegistries.ITEMS, ID);
    private static final DeferredRegister<Block> BLOCKS = DeferredRegister.create(ForgeRegistries.BLOCKS, ID);
    private static final DeferredRegister<MenuType<?>> MENUS = DeferredRegister.create(ForgeRegistries.MENU_TYPES, ID);

    public static final RegistryObject<Item> PHONE =
            ITEMS.register("phone", () -> new PhoneItem(new Item.Properties().stacksTo(1)));
    public static final RegistryObject<Block> DATACENTER = BLOCKS.register("datacenter",
            () -> new DataCenterBlock(BlockBehaviour.Properties.of().strength(2.5f).sound(SoundType.METAL)));
    public static final RegistryObject<Item> DATACENTER_ITEM = ITEMS.register("datacenter",
            () -> new BlockItem(DATACENTER.get(), new Item.Properties()));
    public static final RegistryObject<MenuType<DataCenterMenu>> DATACENTER_MENU = MENUS.register("datacenter",
            () -> IForgeMenuType.create((id, inventory, buf) -> new DataCenterMenu(id, inventory)));

    public static final RegistryObject<Block> LAPTOP = BLOCKS.register("laptop",
            () -> new LaptopBlock(BlockBehaviour.Properties.of().strength(1.0f).sound(SoundType.METAL).noOcclusion()));
    public static final RegistryObject<Item> LAPTOP_ITEM = ITEMS.register("laptop",
            () -> new LaptopItem(LAPTOP.get(), new Item.Properties().stacksTo(1)));
    private static final DeferredRegister<BlockEntityType<?>> ENTITIES =
            DeferredRegister.create(ForgeRegistries.BLOCK_ENTITY_TYPES, ID);
    public static final RegistryObject<BlockEntityType<LaptopBlockEntity>> LAPTOP_ENTITY = ENTITIES.register("laptop",
            () -> BlockEntityType.Builder.of(LaptopBlockEntity::new, LAPTOP.get()).build(null));

    public CraftPhone() {
        IEventBus bus = FMLJavaModLoadingContext.get().getModEventBus();
        BLOCKS.register(bus);
        ITEMS.register(bus);
        MENUS.register(bus);
        ENTITIES.register(bus);
        bus.addListener(this::creativeTab);
        Net.register();
    }

    private void creativeTab(BuildCreativeModeTabContentsEvent event) {
        if (event.getTabKey() == CreativeModeTabs.TOOLS_AND_UTILITIES) {
            event.accept(PHONE);
            event.accept(DATACENTER_ITEM);
            event.accept(LAPTOP_ITEM);
        }
    }
}
