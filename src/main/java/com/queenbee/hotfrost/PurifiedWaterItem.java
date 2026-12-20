package com.queenbee.hotfrost;

import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResultHolder;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.ItemUtils;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.UseAnim;
import net.minecraft.world.level.Level;

/** Clean water: a water bottle cooked in a furnace or on a campfire. Drinking it never makes you sick. */
public class PurifiedWaterItem extends Item {
    public PurifiedWaterItem(Properties p) { super(p); }

    @Override public UseAnim getUseAnimation(ItemStack s) { return UseAnim.DRINK; }
    @Override public int getUseDuration(ItemStack s, LivingEntity e) { return 32; }
    @Override public InteractionResultHolder<ItemStack> use(Level l, Player p, InteractionHand h) { return ItemUtils.startUsingInstantly(l, p, h); }

    @Override
    public ItemStack finishUsingItem(ItemStack s, Level l, LivingEntity e) {
        if (e instanceof Player p && !p.getAbilities().instabuild) {
            s.shrink(1);
            ItemStack bottle = new ItemStack(Items.GLASS_BOTTLE);
            if (s.isEmpty()) return bottle;
            if (!p.getInventory().add(bottle)) p.drop(bottle, false);
        }
        return s;
    }
}
