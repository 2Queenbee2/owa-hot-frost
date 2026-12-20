package com.queenbee.hotfrost;


import net.minecraft.ChatFormatting;
import net.minecraft.core.component.DataComponentType;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.NbtOps;
import net.minecraft.nbt.StringTag;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;

/** The "Surviving the Wilds" Patchouli book: given once on first login, and with /survival guide. */
public final class SurvivalGuide {
    private static final String GIVEN = "owa_hot_frost_guide_given";

    @SuppressWarnings({"unchecked", "rawtypes"})
    static ItemStack stack() {
        Item item = BuiltInRegistries.ITEM.get(ResourceLocation.fromNamespaceAndPath("patchouli", "guide_book"));
        if (item == null || item == Items.AIR) return ItemStack.EMPTY;
        DataComponentType type = BuiltInRegistries.DATA_COMPONENT_TYPE.get(ResourceLocation.fromNamespaceAndPath("patchouli", "book"));
        if (type == null || type.codec() == null) return ItemStack.EMPTY;
        Object value = type.codec().parse(NbtOps.INSTANCE, StringTag.valueOf(HotFrost.MODID + ":survival")).result().orElse(null);
        if (value == null) return ItemStack.EMPTY;
        ItemStack s = new ItemStack(item);
        s.set(type, value);
        return s;
    }

    static int give(ServerPlayer p) {
        ItemStack s = stack();
        if (s.isEmpty()) { p.sendSystemMessage(Component.literal("The guide needs the Patchouli mod.").withStyle(ChatFormatting.RED)); return 0; }
        if (!p.getInventory().add(s)) p.drop(s, false);
        p.sendSystemMessage(Component.literal("You received Surviving the Wilds.").withStyle(ChatFormatting.GOLD));
        return 1;
    }

    @SubscribeEvent
    public static void login(PlayerEvent.PlayerLoggedInEvent e) {
        if (!(e.getEntity() instanceof ServerPlayer p)) return;
        CompoundTag data = p.getPersistentData().getCompound(Player.PERSISTED_NBT_TAG);
        if (data.getBoolean(GIVEN) || stack().isEmpty()) return;
        give(p);
        data.putBoolean(GIVEN, true);
        p.getPersistentData().put(Player.PERSISTED_NBT_TAG, data);
    }

    private SurvivalGuide() {}
}
