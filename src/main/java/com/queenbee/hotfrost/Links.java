package com.queenbee.hotfrost;

import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.player.Player;

import java.lang.reflect.Method;
import java.util.Optional;
import java.util.UUID;

/**
 * Read-only links to the other OWA mods and the race mods, through reflection, so Hot & Frost doesn't need them to
 * build and keeps working (without the twists) if one is missing: OWA Origins: Factions (Steel / Beast and the
 * faction hotbar), Vampirism / Werewolves (race) and OWA Kingdoms (your own land).
 */
public final class Links {
    public static final String VAMPIRE = "vampire", WEREWOLF = "werewolf";

    private static boolean tried;
    private static Method factionOf, hudFrame;
    private static Method handlerOf, currentFaction, factionId;
    private static Method kingdomOf, landKingdom;
    private static Method vampGet, bloodLevel, drinkBlood;
    private static Object noContext;

    private static void init() {
        if (tried) return;
        tried = true;
        try { factionOf = Class.forName("com.queenbee.originsfactions.Factions").getMethod("of", ServerPlayer.class); } catch (Throwable ignored) {}
        try {
            Class<?> api = Class.forName("de.teamlapen.vampirism.api.VampirismAPI");
            handlerOf = api.getMethod("factionPlayerHandler", Player.class);
            currentFaction = Class.forName("de.teamlapen.vampirism.api.entity.factions.IFactionPlayerHandler").getMethod("getCurrentFaction");
            factionId = Class.forName("de.teamlapen.vampirism.api.entity.factions.IFaction").getMethod("getID");
        } catch (Throwable ignored) {}
        try {
            Class<?> vp = Class.forName("de.teamlapen.vampirism.entity.player.vampire.VampirePlayer");
            vampGet = vp.getMethod("get", Player.class);
            bloodLevel = vp.getMethod("getBloodLevel");
        } catch (Throwable ignored) {}
        try {
            Class<?> ctx = Class.forName("de.teamlapen.vampirism.api.entity.player.vampire.IDrinkBloodContext");
            noContext = ctx.getMethod("none").invoke(null);
            drinkBlood = Class.forName("de.teamlapen.vampirism.api.entity.vampire.IVampire").getMethod("drinkBlood", int.class, float.class, ctx);
        } catch (Throwable ignored) {}
        try { kingdomOf = Class.forName("com.queenbee.owakingdoms.KingdomsBridge").getMethod("of", UUID.class); } catch (Throwable ignored) {}
        try { landKingdom = Class.forName("com.queenbee.owakingdoms.land.Land").getMethod("landKingdom", Entity.class); } catch (Throwable ignored) {}
    }

    /** STEEL, BEAST or NONE. */
    public static String faction(ServerPlayer p) {
        init();
        if (factionOf == null) return "NONE";
        try { Object f = factionOf.invoke(null, p); return f == null ? "NONE" : f.toString(); } catch (Throwable t) { return "NONE"; }
    }

    /** vampire / hunter / werewolf, or null for a human. */
    public static String race(Player p) {
        init();
        if (handlerOf == null) return null;
        try {
            Object h = handlerOf.invoke(null, p);
            Object f = h == null ? null : currentFaction.invoke(h);
            if (f == null) return null;
            ResourceLocation id = (ResourceLocation) factionId.invoke(f);
            return id == null ? null : id.getPath();
        } catch (Throwable t) { return null; }
    }

    /** A vampire's Vampirism blood level (0-20), or -1 if unknown. */
    public static int bloodLevel(Player p) {
        init();
        if (vampGet == null) return -1;
        try { Object v = vampGet.invoke(null, p); return v == null ? -1 : (int) bloodLevel.invoke(v); } catch (Throwable t) { return -1; }
    }

    /** Gives a vampire Vampirism blood, like drinking a blood bottle. False if Vampirism isn't there. */
    public static boolean drinkBlood(Player p, int amount, float saturation) {
        init();
        if (vampGet == null || drinkBlood == null) return false;
        try { Object v = vampGet.invoke(null, p); if (v == null) return false; drinkBlood.invoke(v, amount, saturation, noContext); return true; }
        catch (Throwable t) { return false; }
    }

    /** True when the player stands on their own kingdom's land. */
    public static boolean onOwnLand(ServerPlayer p) {
        init();
        if (kingdomOf == null || landKingdom == null) return false;
        try {
            Optional<?> k = (Optional<?>) kingdomOf.invoke(null, p.getUUID());
            if (k == null || k.isEmpty()) return false;
            Object rec = k.get();
            UUID id = (UUID) rec.getClass().getMethod("id").invoke(rec);
            return id.equals(landKingdom.invoke(null, p));
        } catch (Throwable t) { return false; }
    }

    /**
     * Where the faction hotbar sits this frame, or null when it isn't showing:
     * {x, y, scale, foodRight, foodTop, heartLeft, heartTop} (the last four in the frame's texture pixels).
     */
    private static boolean triedHud;

    public static float[] hudFrame(int guiW, int guiH) {   // client only: never load the hotbar class on a server
        if (!triedHud) {
            triedHud = true;
            try { hudFrame = Class.forName("com.queenbee.originsfactions.FactionHud").getMethod("frame", int.class, int.class); } catch (Throwable ignored) {}
        }
        if (hudFrame == null) return null;
        try { return (float[]) hudFrame.invoke(null, guiW, guiH); } catch (Throwable t) { return null; }
    }

    private Links() {}
}
