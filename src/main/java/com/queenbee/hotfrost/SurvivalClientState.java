package com.queenbee.hotfrost;

/** The client's copy of its own temperature and thirst (plain data; safe to load on a server). */
public final class SurvivalClientState {
    public static volatile float temp, air;
    public static volatile int thirst = 20, flags;
    public static volatile boolean known;

    static void set(SurvivalNet.Sync s) { temp = s.temp(); air = s.air(); thirst = s.thirst(); flags = s.flags(); known = true; }
    public static void clear() { known = false; temp = 0; thirst = 20; flags = 0; }

    public static boolean tempOn() { return known && (flags & 1) != 0; }
    public static boolean thirstOn() { return known && (flags & 2) != 0; }
    public static boolean sick() { return (flags & 4) != 0; }
    public static boolean blood() { return (flags & 8) != 0; }

    private SurvivalClientState() {}
}
