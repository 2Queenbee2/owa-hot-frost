package com.queenbee.hotfrost;


import net.minecraft.core.registries.Registries;
import net.minecraft.world.effect.MobEffect;
import net.minecraft.world.effect.MobEffectCategory;
import net.minecraft.world.item.CreativeModeTabs;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.Items;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.neoforge.attachment.AttachmentType;
import net.neoforged.neoforge.event.BuildCreativeModeTabContentsEvent;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredItem;
import net.neoforged.neoforge.registries.DeferredRegister;
import net.neoforged.neoforge.registries.NeoForgeRegistries;

import java.util.function.Supplier;

/** Registries for the survival module: player data, the purified water bottle, the leather flask, and the three status effects. */
public final class Survival {
    public static final DeferredRegister<AttachmentType<?>> ATTACH = DeferredRegister.create(NeoForgeRegistries.ATTACHMENT_TYPES, HotFrost.MODID);
    public static final Supplier<AttachmentType<Stats>> STATS = ATTACH.register("survival",
            () -> AttachmentType.builder(Stats::new).serialize(new Stats.Serializer()).build());

    public static final DeferredRegister.Items ITEMS = DeferredRegister.createItems(HotFrost.MODID);
    public static final DeferredItem<Item> PURIFIED_WATER = ITEMS.register("purified_water_bottle",
            () -> new PurifiedWaterItem(new Item.Properties().stacksTo(16).craftRemainder(Items.GLASS_BOTTLE)));

    public static final DeferredRegister.DataComponents COMPONENTS = DeferredRegister.createDataComponents(HotFrost.MODID);
    /** Insulation sewn onto a piece of armor: the item ids of the materials, in order. */
    public static final java.util.function.Supplier<net.minecraft.core.component.DataComponentType<java.util.List<String>>> INSULATION =
            COMPONENTS.registerComponentType("insulation", b -> b.persistent(com.mojang.serialization.Codec.STRING.listOf())
                    .networkSynchronized(net.minecraft.network.codec.ByteBufCodecs.STRING_UTF8.apply(net.minecraft.network.codec.ByteBufCodecs.list())));

    public static final DeferredRegister.Blocks BLOCKS = DeferredRegister.createBlocks(HotFrost.MODID);
    public static final DeferredItem<Item> WATER_FLASK = ITEMS.register("water_flask", () -> new WaterFlaskItem(new Item.Properties()));
    public static final DeferredItem<Item> BLOOD_FLASK = ITEMS.register("blood_flask", () -> new BloodFlaskItem(new Item.Properties()));
    public static final net.neoforged.neoforge.registries.DeferredBlock<SewingTableBlock> SEWING_TABLE = BLOCKS.register("sewing_table",
            () -> new SewingTableBlock(net.minecraft.world.level.block.state.BlockBehaviour.Properties.of()
                    .mapColor(net.minecraft.world.level.material.MapColor.WOOD).strength(2.5f).sound(net.minecraft.world.level.block.SoundType.WOOD)));
    public static final DeferredItem<net.minecraft.world.item.BlockItem> SEWING_TABLE_ITEM = ITEMS.registerSimpleBlockItem("sewing_table", SEWING_TABLE);

    public static final DeferredRegister<net.minecraft.world.inventory.MenuType<?>> MENUS = DeferredRegister.create(Registries.MENU, HotFrost.MODID);
    public static final DeferredHolder<net.minecraft.world.inventory.MenuType<?>, net.minecraft.world.inventory.MenuType<SewingMenu>> SEWING_MENU =
            MENUS.register("sewing_table", () -> new net.minecraft.world.inventory.MenuType<>(SewingMenu::new, net.minecraft.world.flag.FeatureFlags.DEFAULT_FLAGS));

    public static final DeferredRegister<MobEffect> EFFECTS = DeferredRegister.create(Registries.MOB_EFFECT, HotFrost.MODID);
    static final class Plain extends MobEffect { Plain(MobEffectCategory c, int color) { super(c, color); } }
    public static final DeferredHolder<MobEffect, MobEffect> SICK = EFFECTS.register("thirst_sickness", () -> new Plain(MobEffectCategory.HARMFUL, 0x7A8F2B));
    public static final DeferredHolder<MobEffect, MobEffect> WARMED = EFFECTS.register("warmed", () -> new Plain(MobEffectCategory.BENEFICIAL, 0xE07A2E));
    public static final DeferredHolder<MobEffect, MobEffect> COOLED = EFFECTS.register("cooled", () -> new Plain(MobEffectCategory.BENEFICIAL, 0x6EC6FF));

    public static void register(IEventBus modBus) {
        ATTACH.register(modBus);
        COMPONENTS.register(modBus);
        BLOCKS.register(modBus);
        MENUS.register(modBus);
        ITEMS.register(modBus);
        EFFECTS.register(modBus);
        modBus.addListener(Survival::tabs);
    }

    static void tabs(BuildCreativeModeTabContentsEvent e) {
        if (e.getTabKey() == CreativeModeTabs.FOOD_AND_DRINKS) {
            e.accept(PURIFIED_WATER.get());
            net.minecraft.world.item.ItemStack flask = new net.minecraft.world.item.ItemStack(WATER_FLASK.get());
            flask.setDamageValue(WaterFlaskItem.SIPS);   // starts empty
            e.accept(flask);
            if (net.neoforged.fml.ModList.get().isLoaded("vampirism")) e.accept(BLOOD_FLASK.get());
        }
        if (e.getTabKey() == CreativeModeTabs.FUNCTIONAL_BLOCKS) e.accept(SEWING_TABLE_ITEM.get());
    }

    public static Stats of(net.minecraft.world.entity.player.Player p) { return p.getData(STATS); }

    private Survival() {}
}
