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

/** Registries for the survival module: player data, the purified water bottle, and the three status effects. */
public final class Survival {
    public static final DeferredRegister<AttachmentType<?>> ATTACH = DeferredRegister.create(NeoForgeRegistries.ATTACHMENT_TYPES, HotFrost.MODID);
    public static final Supplier<AttachmentType<Stats>> STATS = ATTACH.register("survival",
            () -> AttachmentType.builder(Stats::new).serialize(new Stats.Serializer()).build());

    public static final DeferredRegister.Items ITEMS = DeferredRegister.createItems(HotFrost.MODID);
    public static final DeferredItem<Item> PURIFIED_WATER = ITEMS.register("purified_water_bottle",
            () -> new PurifiedWaterItem(new Item.Properties().stacksTo(16).craftRemainder(Items.GLASS_BOTTLE)));

    public static final DeferredRegister<MobEffect> EFFECTS = DeferredRegister.create(Registries.MOB_EFFECT, HotFrost.MODID);
    static final class Plain extends MobEffect { Plain(MobEffectCategory c, int color) { super(c, color); } }
    public static final DeferredHolder<MobEffect, MobEffect> SICK = EFFECTS.register("thirst_sickness", () -> new Plain(MobEffectCategory.HARMFUL, 0x7A8F2B));
    public static final DeferredHolder<MobEffect, MobEffect> WARMED = EFFECTS.register("warmed", () -> new Plain(MobEffectCategory.BENEFICIAL, 0xE07A2E));
    public static final DeferredHolder<MobEffect, MobEffect> COOLED = EFFECTS.register("cooled", () -> new Plain(MobEffectCategory.BENEFICIAL, 0x6EC6FF));

    public static void register(IEventBus modBus) {
        ATTACH.register(modBus);
        ITEMS.register(modBus);
        EFFECTS.register(modBus);
        modBus.addListener(Survival::tabs);
    }

    static void tabs(BuildCreativeModeTabContentsEvent e) {
        if (e.getTabKey() == CreativeModeTabs.FOOD_AND_DRINKS) e.accept(PURIFIED_WATER.get());
    }

    public static Stats of(net.minecraft.world.entity.player.Player p) { return p.getData(STATS); }

    private Survival() {}
}
