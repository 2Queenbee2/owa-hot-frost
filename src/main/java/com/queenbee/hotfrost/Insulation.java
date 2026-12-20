package com.queenbee.hotfrost;

import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.tags.ItemTags;
import net.minecraft.tags.TagKey;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ArmorItem;
import net.minecraft.world.item.ArmorMaterials;
import net.minecraft.world.item.ItemStack;

import java.util.List;
import java.util.Map;

/**
 * Armor insulation. Materials are sewn onto armor at the Sewing Table and stored on the armor as a list of item ids.
 * Warmth keeps out the cold, cooling keeps out the heat. Each point slows heating up or cooling down by
 * insulationPercentPerPoint, down to insulationFloorPercent.
 */
public final class Insulation {
    public static final EquipmentSlot[] ARMOR = {EquipmentSlot.HEAD, EquipmentSlot.CHEST, EquipmentSlot.LEGS, EquipmentSlot.FEET};

    /** {warmth, cooling} of one material, or null if it isn't one. */
    public static int[] material(ItemStack st) {
        if (st.isEmpty()) return null;
        SurvivalConfig.Settings c = SurvivalConfig.get();
        String id = BuiltInRegistries.ITEM.getKey(st.getItem()).toString();
        Map<String, String> m = c.insulators;
        if (m != null) {
            String v = m.get(id);
            if (v == null) for (Map.Entry<String, String> e : m.entrySet()) {
                if (!e.getKey().startsWith("#")) continue;
                ResourceLocation tag = ResourceLocation.tryParse(e.getKey().substring(1));
                if (tag != null && st.is(TagKey.create(net.minecraft.core.registries.Registries.ITEM, tag))) { v = e.getValue(); break; }
            }
            if (v != null) return parse(v);
        }
        String n = id.substring(id.indexOf(':') + 1);
        if (n.contains("fur") || n.contains("pelt")) return new int[]{3, 0};
        if (n.contains("silk") || n.contains("linen") || n.contains("cloth")) return new int[]{0, 2};
        return null;
    }

    static int[] parse(String v) {
        String[] a = v.split(",");
        try { return new int[]{Integer.parseInt(a[0].trim()), a.length > 1 ? Integer.parseInt(a[1].trim()) : 0}; }
        catch (Exception e) { return null; }
    }

    /** How many materials this piece can hold. */
    public static int slots(ItemStack armor) {
        if (!(armor.getItem() instanceof ArmorItem a)) return 0;
        SurvivalConfig.Settings c = SurvivalConfig.get();
        return switch (a.getEquipmentSlot()) {
            case HEAD -> c.slotsHelmet; case CHEST -> c.slotsChest; case LEGS -> c.slotsLegs; case FEET -> c.slotsBoots; default -> 0;
        };
    }

    public static List<String> sewn(ItemStack armor) {
        List<String> l = armor.get(Survival.INSULATION.get());
        return l == null ? List.of() : l;
    }

    /** {warmth, cooling} of one armor piece: its sewn materials, plus leather's own warmth. */
    public static int[] of(ItemStack armor) {
        int w = 0, c = 0;
        for (String id : sewn(armor)) {
            var item = BuiltInRegistries.ITEM.get(ResourceLocation.tryParse(id));
            int[] m = material(new ItemStack(item));
            if (m != null) { w += m[0]; c += m[1]; }
        }
        if (armor.getItem() instanceof ArmorItem a && a.getMaterial().is(ArmorMaterials.LEATHER)) w += Math.round(SurvivalConfig.get().leatherWarmthPerPiece);
        return new int[]{w, c};
    }

    private static int[] total(Player p) {
        int w = 0, c = 0;
        for (EquipmentSlot s : ARMOR) { int[] v = of(p.getItemBySlot(s)); w += v[0]; c += v[1]; }
        return new int[]{w, c};
    }

    public static float warmth(ServerPlayer p) { return total(p)[0]; }
    public static float cooling(ServerPlayer p) { return total(p)[1]; }

    /** How much of the heating or cooling still gets through with this many points (1 = all of it). */
    public static float letThrough(float points) {
        SurvivalConfig.Settings c = SurvivalConfig.get();
        return Math.max(c.insulationFloorPercent / 100f, 1f - points * c.insulationPercentPerPoint / 100f);
    }

    private Insulation() {}
}
