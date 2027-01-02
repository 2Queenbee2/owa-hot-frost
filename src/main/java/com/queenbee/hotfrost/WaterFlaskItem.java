package com.queenbee.hotfrost;

import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.component.DataComponents;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.tags.FluidTags;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.InteractionResultHolder;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.ItemUtils;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.UseAnim;
import net.minecraft.world.item.component.CustomData;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.CampfireBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;

import java.util.List;

/**
 * Leather Flask: holds SIPS drinks of water. The durability bar shows how full it is.
 * Right-click a water source to fill it (river water is dirty, like a water bottle).
 * Right-click a lit campfire to boil it clean (like Purified Water).
 * Thirst for each sip is handled with the other drinks in SurvivalTick.drank.
 */
public class WaterFlaskItem extends Item {
    public static final int SIPS = 5;

    public WaterFlaskItem(Properties p) { super(p.stacksTo(1).durability(SIPS)); }

    public static int sips(ItemStack s) { return s.getMaxDamage() - s.getDamageValue(); }

    public static boolean purified(ItemStack s) {
        CustomData d = s.get(DataComponents.CUSTOM_DATA);
        return d != null && d.copyTag().getBoolean("purified");
    }

    static void setPurified(ItemStack s, boolean clean) {
        CompoundTag t = s.getOrDefault(DataComponents.CUSTOM_DATA, CustomData.EMPTY).copyTag();
        t.putBoolean("purified", clean);
        s.set(DataComponents.CUSTOM_DATA, CustomData.of(t));
    }

    @Override public UseAnim getUseAnimation(ItemStack s) { return UseAnim.DRINK; }
    @Override public int getUseDuration(ItemStack s, LivingEntity e) { return 32; }
    @Override public boolean isEnchantable(ItemStack s) { return false; }
    @Override public boolean isBookEnchantable(ItemStack s, ItemStack book) { return false; }
    @Override public boolean isValidRepairItem(ItemStack s, ItemStack repair) { return false; }

    /** Boil it on a lit campfire. */
    @Override
    public InteractionResult useOn(UseOnContext ctx) {
        Level level = ctx.getLevel();
        BlockPos pos = ctx.getClickedPos();
        BlockState bs = level.getBlockState(pos);
        // An empty flask on a Blood Container becomes a Blood Flask.
        if (!(bs.getBlock() instanceof CampfireBlock) && sips(ctx.getItemInHand()) <= 0 && ctx.getPlayer() != null) {
            if (level.isClientSide) return InteractionResult.PASS;
            int got = BloodFill.drain(level, pos, ctx.getClickedFace(), BloodFlaskItem.SIPS);
            if (got > 0) {
                ItemStack blood = new ItemStack(Survival.BLOOD_FLASK.get());
                blood.setDamageValue(BloodFlaskItem.SIPS - got);
                ctx.getPlayer().setItemInHand(ctx.getHand(), blood);
                level.playSound(null, pos, SoundEvents.BOTTLE_FILL, SoundSource.PLAYERS, 1f, 0.8f);
                return InteractionResult.CONSUME;
            }
            return InteractionResult.PASS;
        }
        if (!(bs.getBlock() instanceof CampfireBlock) || !bs.getValue(CampfireBlock.LIT)) return InteractionResult.PASS;
        ItemStack s = ctx.getItemInHand();
        Player p = ctx.getPlayer();
        if (sips(s) <= 0) {
            if (p != null && !level.isClientSide) p.displayClientMessage(Component.literal("The flask is empty. Fill it at some water first."), true);
            return InteractionResult.sidedSuccess(level.isClientSide);
        }
        if (purified(s)) {
            if (p != null && !level.isClientSide) p.displayClientMessage(Component.literal("This water is already clean."), true);
            return InteractionResult.sidedSuccess(level.isClientSide);
        }
        if (!level.isClientSide) {
            setPurified(s, true);
            level.playSound(null, pos, SoundEvents.FIRE_EXTINGUISH, SoundSource.PLAYERS, 0.5f, 1.6f);
            if (p != null) p.displayClientMessage(Component.literal("You boil the water. It's safe to drink now.").withStyle(ChatFormatting.AQUA), true);
        }
        return InteractionResult.sidedSuccess(level.isClientSide);
    }

    /** Fill at a water source when looking at one; otherwise drink. */
    @Override
    public InteractionResultHolder<ItemStack> use(Level level, Player p, InteractionHand hand) {
        ItemStack s = p.getItemInHand(hand);
        BlockHitResult hit = getPlayerPOVHitResult(level, p, ClipContext.Fluid.SOURCE_ONLY);
        if (hit.getType() == HitResult.Type.BLOCK && level.getFluidState(hit.getBlockPos()).is(FluidTags.WATER)
                && level.mayInteract(p, hit.getBlockPos())) {
            if (sips(s) >= SIPS && !purified(s)) return InteractionResultHolder.pass(s);
            if (!level.isClientSide) {
                s.setDamageValue(0);
                setPurified(s, false);   // fresh water from the world is dirty, and mixes into what was there
                level.playSound(null, p.getX(), p.getY(), p.getZ(), SoundEvents.BOTTLE_FILL, SoundSource.PLAYERS, 1f, 1f);
            }
            return InteractionResultHolder.sidedSuccess(s, level.isClientSide);
        }
        if (sips(s) <= 0) return InteractionResultHolder.fail(s);
        return ItemUtils.startUsingInstantly(level, p, hand);
    }

    @Override
    public ItemStack finishUsingItem(ItemStack s, Level level, LivingEntity e) {
        if (!(e instanceof Player p && p.getAbilities().instabuild)) {
            s.setDamageValue(Math.min(SIPS, s.getDamageValue() + 1));
            if (sips(s) <= 0) setPurified(s, false);
        }
        return s;
    }

    @Override
    public void appendHoverText(ItemStack s, TooltipContext ctx, List<Component> lines, TooltipFlag flag) {
        int n = sips(s);
        if (n <= 0) lines.add(Component.literal("Empty").withStyle(ChatFormatting.GRAY));
        else lines.add(Component.literal(n + " / " + SIPS + " sips, " + (purified(s) ? "clean" : "dirty"))
                .withStyle(purified(s) ? ChatFormatting.AQUA : ChatFormatting.GRAY));
        lines.add(Component.literal("Fill at water. Boil on a lit campfire.").withStyle(ChatFormatting.DARK_GRAY));
    }
}
