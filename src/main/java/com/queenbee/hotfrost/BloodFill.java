package com.queenbee.hotfrost;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.tags.TagKey;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.material.Fluid;
import net.neoforged.neoforge.capabilities.Capabilities;
import net.neoforged.neoforge.fluids.FluidStack;
import net.neoforged.neoforge.fluids.capability.IFluidHandler;

/**
 * Fills Blood Flasks from any block holding Vampirism blood (the Blood Container, and anything else that stores it).
 * Uses NeoForge's fluid capability and Vampirism's fluid tag by name, so there's no Vampirism code dependency.
 */
final class BloodFill {
    private BloodFill() {}

    static final TagKey<Fluid> BLOOD = TagKey.create(Registries.FLUID, ResourceLocation.fromNamespaceAndPath("vampirism", "vampirism_blood"));
    /** Vampirism: 1 point of blood = 100 mB. */
    static final int MB_PER_BLOOD = 100;

    static int mbPerSip() { return Math.max(1, SurvivalConfig.get().bloodFlaskBlood) * MB_PER_BLOOD; }

    /** Drains up to {@code sips} sips of blood from the block; returns how many whole sips it took. */
    static int drain(Level level, BlockPos pos, Direction side, int sips) {
        if (sips <= 0) return 0;
        IFluidHandler h = level.getCapability(Capabilities.FluidHandler.BLOCK, pos, side);
        if (h == null) h = level.getCapability(Capabilities.FluidHandler.BLOCK, pos, null);
        if (h == null) return 0;
        int per = mbPerSip();
        for (int t = 0; t < h.getTanks(); t++) {
            FluidStack in = h.getFluidInTank(t);
            if (in.isEmpty() || !in.getFluid().is(BLOOD)) continue;
            int can = Math.min(sips, h.drain(in.copyWithAmount(sips * per), IFluidHandler.FluidAction.SIMULATE).getAmount() / per);
            if (can <= 0) return 0;
            h.drain(in.copyWithAmount(can * per), IFluidHandler.FluidAction.EXECUTE);
            return can;
        }
        return 0;
    }
}
