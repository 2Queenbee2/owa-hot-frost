package com.queenbee.hotfrost;

import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.ItemInteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ArmorItem;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.BlockHitResult;

import java.util.ArrayList;
import java.util.List;

/**
 * Sewing Table: hold armor in your main hand and an insulating material in your off hand, then use the table to sew it on.
 * Shears in the off hand unpick everything and give the materials back.
 */
public class SewingTableBlock extends Block {
    public SewingTableBlock(Properties p) { super(p); }

    @Override
    protected ItemInteractionResult useItemOn(ItemStack held, BlockState state, Level level, BlockPos pos, Player player, InteractionHand hand, BlockHitResult hit) {
        if (hand != InteractionHand.MAIN_HAND) return ItemInteractionResult.PASS_TO_DEFAULT_BLOCK_INTERACTION;
        ItemStack armor = player.getMainHandItem(), off = player.getOffhandItem();
        if (!(armor.getItem() instanceof ArmorItem)) {
            if (!level.isClientSide) say(player, "Hold armor in your main hand and insulation (wool, leather, leaves...) in your off hand.", ChatFormatting.GRAY);
            return ItemInteractionResult.sidedSuccess(level.isClientSide);
        }
        if (level.isClientSide) return ItemInteractionResult.SUCCESS;
        List<String> sewn = new ArrayList<>(Insulation.sewn(armor));

        if (off.is(Items.SHEARS)) {
            if (sewn.isEmpty()) { say(player, "There's nothing sewn onto this.", ChatFormatting.GRAY); return ItemInteractionResult.SUCCESS; }
            for (String id : sewn) {
                ItemStack back = new ItemStack(BuiltInRegistries.ITEM.get(net.minecraft.resources.ResourceLocation.tryParse(id)));
                if (!back.isEmpty() && !player.getInventory().add(back)) player.drop(back, false);
            }
            armor.remove(Survival.INSULATION.get());
            off.hurtAndBreak(1, player, net.minecraft.world.entity.EquipmentSlot.OFFHAND);
            level.playSound(null, pos, SoundEvents.SHEEP_SHEAR, SoundSource.BLOCKS, 0.8f, 1.2f);
            say(player, "Unpicked the insulation.", ChatFormatting.YELLOW);
            return ItemInteractionResult.SUCCESS;
        }

        int[] m = Insulation.material(off);
        if (m == null) { say(player, "Put an insulating material in your off hand (wool, leather, leaves, phantom membrane...).", ChatFormatting.GRAY); return ItemInteractionResult.SUCCESS; }
        int max = Insulation.slots(armor);
        if (sewn.size() >= max) { say(player, "This piece is full (" + max + " of " + max + "). Use shears to unpick it.", ChatFormatting.RED); return ItemInteractionResult.SUCCESS; }
        sewn.add(BuiltInRegistries.ITEM.getKey(off.getItem()).toString());
        armor.set(Survival.INSULATION.get(), List.copyOf(sewn));
        if (!player.getAbilities().instabuild) off.shrink(1);
        level.playSound(null, pos, SoundEvents.WOOL_PLACE, SoundSource.BLOCKS, 1f, 1f);
        int[] t = Insulation.of(armor);
        say(player, "Sewn on (" + sewn.size() + " / " + max + "). This piece: " + t[0] + " warmth, " + t[1] + " cooling.", ChatFormatting.GREEN);
        return ItemInteractionResult.SUCCESS;
    }

    private static void say(Player p, String s, ChatFormatting c) { p.displayClientMessage(Component.literal(s).withStyle(c), true); }
}
