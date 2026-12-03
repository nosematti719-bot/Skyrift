package com.skyrift;

import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.MobCategory;
import net.minecraft.world.item.CreativeModeTabs;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.Rarity;
import net.minecraftforge.eventbus.api.IEventBus;
import net.minecraftforge.event.BuildCreativeModeTabContentsEvent;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.fml.javafmlmod.FMLJavaModLoadingContext;
import net.minecraftforge.registries.DeferredRegister;
import net.minecraftforge.registries.ForgeRegistries;
import net.minecraftforge.registries.RegistryObject;

@Mod(SkyRiftMod.MODID)
public class SkyRiftMod {
    public static final String MODID = "skyrift";

    public static final DeferredRegister<EntityType<?>> ENTITIES =
            DeferredRegister.create(ForgeRegistries.ENTITY_TYPES, MODID);
    public static final DeferredRegister<Item> ITEMS =
            DeferredRegister.create(ForgeRegistries.ITEMS, MODID);

    public static final RegistryObject<EntityType<SkyRiftEntity>> SKY_RIFT = ENTITIES.register("sky_rift",
            () -> EntityType.Builder.<SkyRiftEntity>of(SkyRiftEntity::new, MobCategory.MISC)
                    .sized(1f, 1f)
                    .clientTrackingRange(64)
                    .updateInterval(20)
                    .fireImmune()
                    .noSave()
                    .build("sky_rift"));

    public static final RegistryObject<Item> RIFT_SCEPTER = ITEMS.register("rift_scepter",
            () -> new RiftScepterItem(new Item.Properties().stacksTo(1).rarity(Rarity.EPIC)));

    public SkyRiftMod() {
        IEventBus bus = FMLJavaModLoadingContext.get().getModEventBus();
        ENTITIES.register(bus);
        ITEMS.register(bus);
        bus.addListener(this::addCreative);
    }

    private void addCreative(BuildCreativeModeTabContentsEvent e) {
        if (e.getTabKey() == CreativeModeTabs.TOOLS_AND_UTILITIES) e.accept(RIFT_SCEPTER);
    }
}
