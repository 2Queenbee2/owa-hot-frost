package com.queenbee.hotfrost;

import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.Container;
import net.minecraft.world.SimpleContainer;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.ContainerLevelAccess;
import net.minecraft.world.inventory.ResultContainer;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.ArmorItem;
import net.minecraft.world.item.ItemStack;

import java.util.ArrayList;
import java.util.List;

/** Sewing Table: armor + one insulating material = the armor with it sewn on. Button 0 unpicks the armor's insulation. */
public class SewingMenu extends AbstractContainerMenu {
    public static final int ARMOR = 0, MATERIAL = 1, RESULT = 2;
    private final Container input = new SimpleContainer(2) {
        @Override public void setChanged() { super.setChanged(); SewingMenu.this.slotsChanged(this); }
    };
    private final ResultContainer result = new ResultContainer();
    private final ContainerLevelAccess access;
    private final Player player;

    public SewingMenu(int id, Inventory inv) { this(id, inv, ContainerLevelAccess.NULL); }

    public SewingMenu(int id, Inventory inv, ContainerLevelAccess access) {
        super(Survival.SEWING_MENU.get(), id);
        this.access = access;
        this.player = inv.player;
        addSlot(new Slot(input, 0, 27, 35) {
            @Override public boolean mayPlace(ItemStack s) { return s.getItem() instanceof ArmorItem; }
            @Override public int getMaxStackSize() { return 1; }
        });
        addSlot(new Slot(input, 1, 76, 35) {
            @Override public boolean mayPlace(ItemStack s) { return Insulation.material(s) != null; }
        });
        addSlot(new Slot(result, 0, 134, 35) {
            @Override public boolean mayPlace(ItemStack s) { return false; }
            @Override public void onTake(Player p, ItemStack taken) {
                input.removeItemNoUpdate(0);
                ItemStack m = input.getItem(1);
                m.shrink(1);
                input.setItem(1, m.isEmpty() ? ItemStack.EMPTY : m);
                access.execute((lvl, pos) -> lvl.playSound(null, pos, SoundEvents.WOOL_PLACE, SoundSource.BLOCKS, 1f, 1f));
                slotsChanged(input);
                super.onTake(p, taken);
            }
        });
        for (int r = 0; r < 3; r++) for (int c = 0; c < 9; c++) addSlot(new Slot(inv, c + r * 9 + 9, 8 + c * 18, 84 + r * 18));
        for (int c = 0; c < 9; c++) addSlot(new Slot(inv, c, 8 + c * 18, 142));
    }

    @Override
    public void slotsChanged(Container c) {
        super.slotsChanged(c);
        ItemStack armor = input.getItem(0), mat = input.getItem(1);
        ItemStack out = ItemStack.EMPTY;
        if (armor.getItem() instanceof ArmorItem && Insulation.material(mat) != null) {
            List<String> sewn = Insulation.sewn(armor);
            if (sewn.size() < Insulation.slots(armor)) {
                List<String> next = new ArrayList<>(sewn);
                next.add(BuiltInRegistries.ITEM.getKey(mat.getItem()).toString());
                out = armor.copy();
                out.set(Survival.INSULATION.get(), List.copyOf(next));
            }
        }
        result.setItem(0, out);
        broadcastChanges();
    }

    /** The armor in the armor slot (the screen reads its sewn materials). */
    public ItemStack armor() { return getSlot(ARMOR).getItem(); }

    @Override
    public boolean clickMenuButton(Player p, int id) {
        if (id != 0) return false;
        ItemStack armor = input.getItem(0);
        List<String> sewn = Insulation.sewn(armor);
        if (sewn.isEmpty()) return false;
        for (String s : sewn) {
            ItemStack back = new ItemStack(BuiltInRegistries.ITEM.get(ResourceLocation.tryParse(s)));
            if (!back.isEmpty() && !p.getInventory().add(back)) p.drop(back, false);
        }
        ItemStack bare = armor.copy();
        bare.remove(Survival.INSULATION.get());
        input.setItem(0, bare);
        access.execute((lvl, pos) -> lvl.playSound(null, pos, SoundEvents.SHEEP_SHEAR, SoundSource.BLOCKS, 0.8f, 1.2f));
        slotsChanged(input);
        return true;
    }

    @Override
    public ItemStack quickMoveStack(Player p, int index) {
        Slot slot = slots.get(index);
        if (!slot.hasItem()) return ItemStack.EMPTY;
        ItemStack st = slot.getItem(), copy = st.copy();
        int invStart = 3, invEnd = slots.size();
        if (index == RESULT) {
            if (!moveItemStackTo(st, invStart, invEnd, true)) return ItemStack.EMPTY;
            slot.onTake(p, copy);
            return copy;
        }
        if (index < 3) {
            if (!moveItemStackTo(st, invStart, invEnd, false)) return ItemStack.EMPTY;
        } else if (st.getItem() instanceof ArmorItem && !slots.get(ARMOR).hasItem()) {
            if (!moveItemStackTo(st, ARMOR, ARMOR + 1, false)) return ItemStack.EMPTY;
        } else if (Insulation.material(st) != null) {
            if (!moveItemStackTo(st, MATERIAL, MATERIAL + 1, false)) return ItemStack.EMPTY;
        } else return ItemStack.EMPTY;
        if (st.isEmpty()) slot.setByPlayer(ItemStack.EMPTY); else slot.setChanged();
        return copy;
    }

    @Override
    public void removed(Player p) {
        super.removed(p);
        access.execute((lvl, pos) -> clearContainer(p, input));
    }

    @Override
    public boolean stillValid(Player p) { return stillValid(access, p, Survival.SEWING_TABLE.get()); }
}
