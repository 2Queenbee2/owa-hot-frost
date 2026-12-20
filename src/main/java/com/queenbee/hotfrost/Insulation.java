package com.queenbee.hotfrost;

import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.item.ArmorItem;
import net.minecraft.world.item.ArmorMaterials;
import net.minecraft.world.item.ItemStack;

/**
 * How much the player's armor keeps out cold (warmth) and heat (cooling). Each point slows heating up or
 * cooling down by 8%, down to 10%. For now leather counts as warm; sewn-on insulation comes in the next update.
 */
public final class Insulation {
    private static final EquipmentSlot[] ARMOR = {EquipmentSlot.HEAD, EquipmentSlot.CHEST, EquipmentSlot.LEGS, EquipmentSlot.FEET};

    public static float warmth(ServerPlayer p) {
        float w = 0;
        for (EquipmentSlot slot : ARMOR) {
            ItemStack st = p.getItemBySlot(slot);
            if (st.getItem() instanceof ArmorItem a && a.getMaterial().is(ArmorMaterials.LEATHER)) w += SurvivalConfig.get().leatherWarmthPerPiece;
        }
        return w;
    }

    public static float cooling(ServerPlayer p) { return 0; }

    private Insulation() {}
}
