package com.queenbee.hotfrost;

import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.biome.Biome;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;

import java.util.Map;

/** The air temperature around a player, on the vanilla biome scale (snow ~0, plains 0.8, desert 2). */
public final class Climate {

    public static float air(ServerPlayer p, SurvivalConfig.Settings c, Stats st) {
        ServerLevel lvl = p.serverLevel();
        BlockPos pos = p.blockPosition();
        Biome biome = lvl.getBiome(pos).value();
        float t = biome.getBaseTemperature();
        if (c.dimensionOffsets != null) {
            Float off = c.dimensionOffsets.get(lvl.dimension().location().toString());
            if (off != null) t += off;
        }
        boolean skyWorld = lvl.dimensionType().hasSkyLight();
        boolean sky = lvl.canSeeSky(pos.above());
        int sea = lvl.getSeaLevel();

        if (skyWorld && pos.getY() > 100) t -= (pos.getY() - 100) / 100f * c.altitudeCoolingPer100;
        if (skyWorld && !sky && pos.getY() < sea - 8) {
            float depth = Math.min(1f, (sea - 8 - pos.getY()) / 24f);
            t = t * (1 - depth) + c.caveTemperature * depth;
        }
        if (skyWorld && sky) {
            long time = lvl.getDayTime() % 24000L;
            if (time > 13000 && time < 23000) t -= c.nightCooling;
            if (lvl.isRainingAt(pos.above())) t -= c.rainCooling;
            else if (lvl.isRaining() && biome.coldEnoughToSnow(pos)) t -= c.rainCooling * 1.5f;
        }
        if (skyWorld && sky && !lvl.isRaining()) {   // sunshine: strongest at noon
            long time = lvl.getDayTime() % 24000L;
            if (time < 12000) t += c.sunWarming * (float) Math.sin(Math.PI * time / 12000.0);
        }
        if (p.isInWaterOrBubble()) t -= c.waterCooling;
        else if (st != null && st.wet > 0) t -= c.wetCooling * st.wet / (float) Math.max(1, c.wetSeconds);
        var feet = lvl.getBlockState(pos);
        if (feet.is(net.minecraft.world.level.block.Blocks.POWDER_SNOW)) t -= c.powderSnowCooling;
        else if (feet.is(net.minecraft.world.level.block.Blocks.SNOW)) t -= c.snowCooling;
        if (p.isOnFire()) t += c.onFireHeat;
        t += held(p, c);
        t += sources(lvl, pos, c);
        int room = Room.check(lvl, pos, c);
        if ((room & 2) != 0) t = Math.max(t, c.roomWarmAir);
        if ((room & 4) != 0) t = Math.min(t, c.roomCoolAir);
        if (st != null && room != st.room) {
            String msg = (room & 6) == 6 ? "This room is comfortable." : (room & 2) != 0 ? "This room is warm." : (room & 4) != 0 ? "This room is cool." : null;
            if (msg == null && room != 0 && Room.lastNeed > 0) {
                boolean hot = t > c.comfortHigh;
                int have = hot ? Room.lastCool : Room.lastWarm;
                int more = (int) Math.ceil((Room.lastNeed - have) / 9.0);   // in lanterns (3x3 each)
                if (hot || t < c.comfortLow) msg = "This room needs " + more + " more " + (hot ? "soul lantern" : "lantern") + (more == 1 ? "" : "s") + " (or a " + (hot ? "soul campfire" : "campfire") + ") to stay " + (hot ? "cool." : "warm.");
            }
            if (msg != null) p.displayClientMessage(net.minecraft.network.chat.Component.literal(msg).withStyle(
                    (room & 4) != 0 && (room & 2) == 0 ? net.minecraft.ChatFormatting.AQUA : net.minecraft.ChatFormatting.GOLD), true);
            st.room = room;
        }
        return t;
    }

    /** Warm or cold things in either hand. */
    static float held(ServerPlayer p, SurvivalConfig.Settings c) {
        if (c.heldItems == null || c.heldItems.isEmpty()) return 0;
        float sum = 0;
        for (var st : new net.minecraft.world.item.ItemStack[]{p.getMainHandItem(), p.getOffhandItem()}) {
            if (st.isEmpty()) continue;
            Float v = c.heldItems.get(net.minecraft.core.registries.BuiltInRegistries.ITEM.getKey(st.getItem()).toString());
            if (v != null) sum += v;
        }
        return sum;
    }

    /** Warmth or cold from blocks nearby, fading with distance. */
    static float sources(ServerLevel lvl, BlockPos at, SurvivalConfig.Settings c) {
        Map<Block, Float> map = SurvivalConfig.sources();
        int r = Math.max(1, Math.min(8, c.sourceRadius));
        float sum = 0, water = 0;
        BlockPos.MutableBlockPos m = new BlockPos.MutableBlockPos();
        for (int dx = -r; dx <= r; dx++) for (int dy = -r; dy <= r; dy++) for (int dz = -r; dz <= r; dz++) {
            m.set(at.getX() + dx, at.getY() + dy, at.getZ() + dz);
            BlockState st = lvl.getBlockState(m);
            if (c.waterBlockCooling != 0 && st.getFluidState().is(net.minecraft.tags.FluidTags.WATER)) { water += c.waterBlockCooling; continue; }
            Float v = map.get(st.getBlock());
            if (v == null) continue;
            if (st.hasProperty(BlockStateProperties.LIT) && !st.getValue(BlockStateProperties.LIT)) continue;
            float d = (float) Math.sqrt(dx * dx + dy * dy + dz * dz);
            float w = 1f - d / (r + 1f);
            if (w > 0) sum += v * w;
        }
        sum += Math.max(c.waterCoolingCap, water);
        return Math.max(-1f, Math.min(1.2f, sum));
    }

    static boolean onOwnLand(ServerPlayer p) { return Links.onOwnLand(p); }

    /** Debug readout: what the source scan sees around a position. */
    static String debugSources(ServerLevel lvl, BlockPos at, SurvivalConfig.Settings c) {
        Map<Block, Float> map = SurvivalConfig.sources();
        int r = Math.max(1, Math.min(8, c.sourceRadius));
        float sum = 0; int matched = 0, unlit = 0;
        java.util.Map<String, Integer> names = new java.util.TreeMap<>();
        BlockPos.MutableBlockPos m = new BlockPos.MutableBlockPos();
        for (int dx = -r; dx <= r; dx++) for (int dy = -r; dy <= r; dy++) for (int dz = -r; dz <= r; dz++) {
            m.set(at.getX() + dx, at.getY() + dy, at.getZ() + dz);
            BlockState st = lvl.getBlockState(m);
            Float v = map.get(st.getBlock());
            if (v == null) continue;
            if (st.hasProperty(BlockStateProperties.LIT) && !st.getValue(BlockStateProperties.LIT)) { unlit++; continue; }
            float d = (float) Math.sqrt(dx * dx + dy * dy + dz * dz);
            float w = 1f - d / (r + 1f);
            if (w > 0) {
                sum += v * w; matched++;
                names.merge(net.minecraft.core.registries.BuiltInRegistries.BLOCK.getKey(st.getBlock()).toString(), 1, Integer::sum);
            }
        }
        return "table=" + map.size() + " radius=" + r + " matched=" + matched + " unlit=" + unlit
                + " sum=" + String.format("%.2f", sum) + " scan=" + String.format("%.2f", sources(lvl, at, c)) + " " + names;
    }

    private Climate() {}
}
