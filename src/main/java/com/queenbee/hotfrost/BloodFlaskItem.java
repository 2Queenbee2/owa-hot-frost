package com.queenbee.hotfrost;

import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResultHolder;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.ItemUtils;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.UseAnim;
import net.minecraft.world.level.Level;

import java.util.List;

/**
 * Blood Flask: a Leather Flask filled with blood (crafted from a flask and a Vampirism human heart; the recipe only
 * exists when Vampirism is installed). Holds SIPS drinks. Each sip fills a vampire's blood like a blood bottle;
 * anyone else gets Nausea. An empty Blood Flask refills at a Blood Container, or with another human heart.
 * Hot & Frost thirst for vampires is handled with the other blood drinks in SurvivalTick.drank.
 */
public class BloodFlaskItem extends Item {
    public static final int SIPS = 5;

    public BloodFlaskItem(Properties p) { super(p.stacksTo(1).durability(SIPS)); }

    static int sips(ItemStack s) { return s.getMaxDamage() - s.getDamageValue(); }

    @Override public UseAnim getUseAnimation(ItemStack s) { return UseAnim.DRINK; }
    @Override public int getUseDuration(ItemStack s, LivingEntity e) { return 32; }
    @Override public boolean isEnchantable(ItemStack s) { return false; }
    @Override public boolean isBookEnchantable(ItemStack s, ItemStack book) { return false; }
    @Override public boolean isValidRepairItem(ItemStack s, ItemStack repair) { return false; }

    /** An empty Blood Flask refills at a Blood Container (or anything holding Vampirism blood). */
    @Override
    public net.minecraft.world.InteractionResult useOn(net.minecraft.world.item.context.UseOnContext ctx) {
        ItemStack s = ctx.getItemInHand();
        Level level = ctx.getLevel();
        if (sips(s) > 0) return net.minecraft.world.InteractionResult.PASS;   // only when empty
        if (level.isClientSide) return net.minecraft.world.InteractionResult.SUCCESS;
        int got = BloodFill.drain(level, ctx.getClickedPos(), ctx.getClickedFace(), SIPS);
        if (got <= 0) return net.minecraft.world.InteractionResult.PASS;
        s.setDamageValue(SIPS - got);
        level.playSound(null, ctx.getClickedPos(), net.minecraft.sounds.SoundEvents.BOTTLE_FILL, net.minecraft.sounds.SoundSource.PLAYERS, 1f, 0.8f);
        return net.minecraft.world.InteractionResult.CONSUME;
    }

    @Override
    public InteractionResultHolder<ItemStack> use(Level level, Player p, InteractionHand hand) {
        ItemStack s = p.getItemInHand(hand);
        if (sips(s) <= 0) return InteractionResultHolder.fail(s);
        return ItemUtils.startUsingInstantly(level, p, hand);
    }

    @Override
    public ItemStack finishUsingItem(ItemStack s, Level level, LivingEntity e) {
        if (e instanceof ServerPlayer p) {
            SurvivalConfig.Settings c = SurvivalConfig.get();
            if (Links.VAMPIRE.equals(Links.race(p))) {
                if (!Links.drinkBlood(p, c.bloodFlaskBlood, 0.3f))
                    p.displayClientMessage(Component.literal("The blood does nothing for you right now."), true);
            } else {
                p.addEffect(new MobEffectInstance(MobEffects.CONFUSION, c.bloodFlaskNauseaSeconds * 20, 0));
                p.displayClientMessage(Component.literal("Ugh. That was blood.").withStyle(ChatFormatting.DARK_RED), true);
            }
        }
        if (e instanceof Player p && p.getAbilities().instabuild) return s;
        s.setDamageValue(Math.min(SIPS, s.getDamageValue() + 1));   // stays a Blood Flask when empty, ready to refill
        return s;
    }

    @Override
    public void appendHoverText(ItemStack s, TooltipContext ctx, List<Component> lines, TooltipFlag flag) {
        lines.add(sips(s) <= 0 ? Component.literal("Empty").withStyle(ChatFormatting.GRAY) : Component.literal(sips(s) + " / " + SIPS + " sips of blood").withStyle(ChatFormatting.DARK_RED));
        lines.add(Component.literal("Feeds vampires. Don't drink it if you're not one.").withStyle(ChatFormatting.DARK_GRAY));
        lines.add(Component.literal("When empty, refill the flask at a Blood Container.").withStyle(ChatFormatting.DARK_GRAY));
    }
}
