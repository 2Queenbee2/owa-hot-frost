package com.queenbee.hotfrost;

import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.neoforged.neoforge.attachment.IAttachmentHolder;
import net.neoforged.neoforge.attachment.IAttachmentSerializer;

/** A player's survival state, saved with the player. Reset on death. */
public final class Stats {
    public float temp;          // body temperature, -100..100
    public int thirst = 20;     // 0..20
    public float exhaustion;    // builds to 1, then 1 thirst is lost
    public int damageTimer, thirstTimer;
    public float lastLevel;     // last air temperature (for the HUD)
    public long lastSip;
    public int wet;
    public int lastBlood = -1;
    public transient int room;   // last room flags, for the "this room is warm" message  // vampires: last seen Vampirism blood level             // seconds left of being wet (after water or rain)

    public static final class Serializer implements IAttachmentSerializer<CompoundTag, Stats> {
        @Override
        public Stats read(IAttachmentHolder holder, CompoundTag t, HolderLookup.Provider reg) {
            Stats s = new Stats();
            s.temp = t.getFloat("temp");
            s.thirst = t.contains("thirst") ? t.getInt("thirst") : 20;
            s.exhaustion = t.getFloat("ex");
            return s;
        }

        @Override
        public CompoundTag write(Stats s, HolderLookup.Provider reg) {
            CompoundTag t = new CompoundTag();
            t.putFloat("temp", s.temp);
            t.putInt("thirst", s.thirst);
            t.putFloat("ex", s.exhaustion);
            return t;
        }
    }
}
