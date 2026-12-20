package com.queenbee.hotfrost;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.*;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;

import java.util.ArrayDeque;
import java.util.HashSet;
import java.util.Set;

/**
 * A closed room: walls, a roof and a floor all round (the air inside can't reach the sky or leak out),
 * with at least one door or window in its walls. Enough lanterns/torches in it make it warm;
 * enough soul lanterns/torches make it cool.
 */
public final class Room {
    /** Floor the last checked room has / its lights cover (for the hint message). */
    public static int lastNeed, lastWarm, lastCool;

    /** 0 = not a room, 1 = a room, flags: 2 warm, 4 cool. */
    public static int check(ServerLevel lvl, BlockPos start, SurvivalConfig.Settings c) {
        if (!c.rooms) return 0;
        int max = Math.max(8, c.roomMaxSize);
        Set<BlockPos> inside = new HashSet<>(), walls = new HashSet<>();
        ArrayDeque<BlockPos> todo = new ArrayDeque<>();
        BlockPos s = passable(lvl.getBlockState(start)) ? start : start.above();
        if (!passable(lvl.getBlockState(s))) return 0;
        todo.add(s.immutable()); inside.add(s.immutable());
        while (!todo.isEmpty()) {
            BlockPos at = todo.poll();
            if (lvl.canSeeSky(at)) return 0;                       // no roof
            for (Direction d : Direction.values()) {
                BlockPos n = at.relative(d);
                if (inside.contains(n) || walls.contains(n)) continue;
                if (!lvl.isLoaded(n)) return 0;
                if (passable(lvl.getBlockState(n))) {
                    inside.add(n);
                    if (inside.size() > max) return 0;              // too big, or it leaks outside
                    todo.add(n);
                } else walls.add(n);
            }
        }
        boolean opening = false;
        int warm = 0, cool = 0;   // floor blocks covered
        for (BlockPos w : walls) {
            BlockState st = lvl.getBlockState(w);
            if (isOpening(st)) opening = true;
            int k = light(st, c); if (k > 0) warm += k; else if (k < 0) cool -= k;
        }
        if (!opening) return 0;
        for (BlockPos in : inside) { int k = light(lvl.getBlockState(in), c); if (k > 0) warm += k; else if (k < 0) cool -= k; }
        Set<Long> floor = new HashSet<>();
        for (BlockPos in : inside) floor.add(((long) in.getX() << 32) ^ (in.getZ() & 0xffffffffL));
        int need = floor.size();
        lastNeed = need; lastWarm = warm; lastCool = cool;
        return 1 | (warm >= need ? 2 : 0) | (cool >= need ? 4 : 0);
    }

    /** Air can pass: empty space, torches, carpets' cell above, plants... anything you can walk through. */
    static boolean passable(BlockState st) { return !st.blocksMotion() && !(st.getBlock() instanceof DoorBlock); }

    static boolean isOpening(BlockState st) {
        Block b = st.getBlock();
        return b instanceof DoorBlock || b instanceof TrapDoorBlock || b instanceof FenceGateBlock
                || b instanceof TransparentBlock || b instanceof IronBarsBlock;   // glass, stained/tinted glass, panes, bars
    }

    /** Floor blocks a light covers: + warm, - cool, 0 neither. Campfires/fires must be lit. */
    static int light(BlockState st, SurvivalConfig.Settings c) {
        if (st.isAir()) return 0;
        if (st.hasProperty(BlockStateProperties.LIT) && !st.getValue(BlockStateProperties.LIT)) return 0;
        String id = BuiltInRegistries.BLOCK.getKey(st.getBlock()).toString();
        Integer v = c.roomWarmLights == null ? null : c.roomWarmLights.get(id);
        if (v != null) return Math.max(1, v);
        v = c.roomCoolLights == null ? null : c.roomCoolLights.get(id);
        if (v != null) return -Math.max(1, v);
        return 0;
    }

    private Room() {}
}
