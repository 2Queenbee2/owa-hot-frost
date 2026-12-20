package com.queenbee.hotfrost;


import net.minecraft.client.DeltaTracker;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.tags.FluidTags;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.neoforge.client.event.ClientPlayerNetworkEvent;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import net.neoforged.neoforge.client.event.InputEvent;
import net.neoforged.neoforge.client.event.RegisterGuiLayersEvent;
import net.neoforged.neoforge.client.gui.VanillaGuiLayers;
import net.neoforged.neoforge.network.PacketDistributor;

/**
 * Client side of survival: the thirst drops and the thermometer. Inside the Steel / Beast hotbar they sit just above
 * the frame (drawn by FactionHud through inFrame); on the normal hotbar they stack above hunger and health like vanilla bars.
 */
public final class SurvivalHud {
    private static final ResourceLocation ICONS = ResourceLocation.fromNamespaceAndPath(HotFrost.MODID, "textures/gui/survival_icons.png");
    private static final ResourceLocation LAYER = ResourceLocation.fromNamespaceAndPath(HotFrost.MODID, "survival_hud");
    // icon strip (9x9 each): 0 drop full, 1 drop half, 2 drop empty, 3 sick full, 4 sick half, 5 cold, 6 ok, 7 hot, 8 blood full, 9 blood half
    private static final int TEX_W = 90, TEX_H = 9;

    private static final ResourceLocation HEAT = ResourceLocation.fromNamespaceAndPath(HotFrost.MODID, "textures/gui/heat_overlay.png");
    private static final ResourceLocation COLD = ResourceLocation.fromNamespaceAndPath(HotFrost.MODID, "textures/gui/cold_overlay.png");
    private static final ResourceLocation DANGER = ResourceLocation.fromNamespaceAndPath(HotFrost.MODID, "textures/gui/danger_overlay.png");

    /** Little embers drifting up the glowing edges: more and brighter the hotter it gets. */
    private static void embers(GuiGraphics g, float danger) {
        int w = g.guiWidth(), h = g.guiHeight();
        int count = 18 + (int) (32 * danger);
        double time = (System.currentTimeMillis() % 1_000_000L) / 1000.0;
        int band = Math.max(12, w / 7);
        for (int i = 0; i < count; i++) {
            long seed = i * 2654435761L;
            double r1 = ((seed >>> 8) & 1023) / 1023.0, r2 = ((seed >>> 18) & 1023) / 1023.0, r3 = ((seed >>> 28) & 1023) / 1023.0;
            double speed = 18 + 30 * r2;                                   // pixels a second
            double travel = (time * speed + r3 * (h + 40)) % (h + 40);
            int y = (int) (h + 10 - travel);
            boolean bottom = i % 4 == 3;                                   // a few rise from the bottom edge
            int x;
            if (bottom) {
                x = (int) (r1 * w);
                if (travel > h * 0.35) continue;                           // bottom ones fade out low
            } else {
                double off = r1 * band;
                x = (int) (i % 2 == 0 ? off : w - 1 - off);
            }
            x += (int) (Math.sin(time * (1.5 + r2) + i) * 3);
            float life = (float) (travel / (bottom ? h * 0.35 : h));       // 0 just born, 1 gone
            int alpha = (int) (255 * Math.max(0, 1 - life) * (0.55f + 0.45f * danger));
            if (alpha <= 8) continue;
            int col = r2 > 0.5 ? 0xFFD060 : 0xFF8A30;
            int size = r3 > 0.7 ? 2 : 1;
            g.fill(x, y, x + size, y + size, (alpha << 24) | col);
            if (size == 2) g.fill(x, y + 2, x + 1, y + 4, ((alpha / 3) << 24) | col);   // a faint trail
        }
    }

    /** A quick rise and fall centred on c (for the heartbeat). */
    private static float bump(float x, float c) { float d = Math.abs(x - c) / 0.12f; return d >= 1 ? 0 : 1 - d * d; }

    private static final ResourceLocation HEAT_LAYER = ResourceLocation.fromNamespaceAndPath(HotFrost.MODID, "heat_overlay");

    public static void layers(RegisterGuiLayersEvent e) {
        e.registerAbove(VanillaGuiLayers.FOOD_LEVEL, LAYER, SurvivalHud::vanilla);
        e.registerAbove(VanillaGuiLayers.CAMERA_OVERLAYS, HEAT_LAYER, SurvivalHud::heat);
    }

    /** Heat haze: a soft orange glow from the edges, fading in from 60, strongest at 100, gently breathing. */
    private static void heat(GuiGraphics g, DeltaTracker dt) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.player == null || !SurvivalClientState.tempOn()) return;
        float t = SurvivalClientState.temp;
        if (mc.gameMode == null || !mc.gameMode.canHurtPlayer()) return;
        if (t <= -30) {   // cold: a soft blue glow from the edges, growing as you get colder (the frost border sits on top)
            float cold = Mth.clamp((-t - 30f) / 70f, 0f, 1f);
            float breath = 0.9f + 0.1f * Mth.sin((System.currentTimeMillis() % 100000L) / 1000f * 1.2f);
            com.mojang.blaze3d.systems.RenderSystem.enableBlend();
            g.setColor(1f, 1f, 1f, (0.15f + 0.75f * cold) * breath);
            g.blit(COLD, 0, 0, -90, 0f, 0f, g.guiWidth(), g.guiHeight(), g.guiWidth(), g.guiHeight());
            g.setColor(1f, 1f, 1f, 1f);
            return;
        }
        if (t < 60) return;
        float strength = Mth.clamp((t - 60f) / 40f, 0f, 1f);
        float flicker = 0.88f + 0.12f * Mth.sin((System.currentTimeMillis() % 100000L) / 1000f * 1.6f);   // a slow breath
        com.mojang.blaze3d.systems.RenderSystem.enableBlend();
        g.setColor(1f, 1f, 1f, (0.3f + 0.7f * strength) * flicker);
        g.blit(HEAT, 0, 0, -90, 0f, 0f, g.guiWidth(), g.guiHeight(), g.guiWidth(), g.guiHeight());
        // too hot: a red danger edge that beats like a heart, fading in from 85
        if (t >= 85) {
            float danger = Mth.clamp((t - 85f) / 15f, 0f, 1f);
            float beat = (System.currentTimeMillis() % 1000L) / 1000f;   // one beat a second: lub-dub
            float pulse = Math.max(bump(beat, 0.05f), 0.7f * bump(beat, 0.28f));
            g.setColor(1f, 1f, 1f, (0.35f + 0.65f * danger) * (0.35f + 0.65f * pulse));
            g.blit(DANGER, 0, 0, -90, 0f, 0f, g.guiWidth(), g.guiHeight(), g.guiWidth(), g.guiHeight());
            g.setColor(1f, 1f, 1f, 1f);
            embers(g, danger);
        }
        g.setColor(1f, 1f, 1f, 1f);
    }

    private static boolean show() {
        Minecraft mc = Minecraft.getInstance();
        return mc.player != null && mc.gameMode != null && mc.gameMode.canHurtPlayer() && !mc.options.hideGui;
    }

    /** Normal hotbar: drops above hunger (right), thermometer above health (left). */
    private static void vanilla(GuiGraphics g, DeltaTracker dt) {
        if (!show()) return;
        Minecraft mc = Minecraft.getInstance();
        int w = g.guiWidth(), h = g.guiHeight();
        float[] f = Links.hudFrame(w, h);
        if (f != null) {   // faction hotbar showing: sit just above its frame
            var pose = g.pose();
            pose.pushPose();
            pose.translate(f[0], f[1], 0);
            pose.scale(f[2], f[2], 1);
            inFrame(g, f[3], f[4], f[5], f[6], f.length > 7 && f[7] == 1);
            pose.popPose();
            return;
        }
        if (SurvivalClientState.thirstOn()) {
            int y = h - mc.gui.rightHeight;
            drops(g, w / 2 + 91 - 9, y, 9, 8);
            mc.gui.rightHeight += 10;
        }
        if (SurvivalClientState.tempOn()) {
            int y = h - mc.gui.leftHeight;
            tempIcon(g, w / 2 - 91, y - 1, 10);
            mc.gui.leftHeight += 10;
        }
    }

    /** Faction hotbar: drawn in the frame's texture space (660 x 188 frame, drawn at half size by default). */
    static void inFrame(GuiGraphics g, float foodRight, float foodTop, float heartLeft, float heartTop, boolean beast) {
        if (!show()) return;
        if (SurvivalClientState.thirstOn()) {
            // a copy of the frame's own food pill (bark or iron) under it, then the drops on top
            ResourceLocation frame = ResourceLocation.fromNamespaceAndPath("origins_factions", "textures/gui/hud/" + (beast ? "beast" : "steel") + "_frame.png");
            g.blit(frame, 470, 64, 155, 27, 470, 32, 155, 34, 660, 188);
            drops(g, (int) (foodRight - 20), 70, 15, 13);
        }
        // the temperature icon at the top centre: snowflakes when cold, a leaf when comfortable, flames when hot
        if (SurvivalClientState.tempOn()) tempIcon(g, 330 - 15, 2, 30);
    }

    private static final ResourceLocation TEMP = ResourceLocation.fromNamespaceAndPath(HotFrost.MODID, "textures/gui/temp_icons.png");

    /** 0 freezing, 1 cold, 2 chilly, 3 comfortable, 4 warm, 5 hot, 6 burning. */
    static int tempStage(float t) {
        if (t <= -75) return 0; if (t <= -50) return 1; if (t <= -20) return 2;
        if (t < 20) return 3; if (t < 50) return 4; if (t < 75) return 5; return 6;
    }

    private static void tempIcon(GuiGraphics g, int x, int y, int size) {
        int st = tempStage(SurvivalClientState.temp);
        g.blit(TEMP, x, y, size, size, st * 16, 0, 16, 16, 112, 16);
    }

    /** 10 drops, filling from the right like hunger. x = the rightmost drop. */
    private static void drops(GuiGraphics g, int x, int y, int size, int step) {
        int t = SurvivalClientState.thirst;
        boolean sick = SurvivalClientState.sick(), blood = SurvivalClientState.blood();
        for (int i = 0; i < 10; i++) {
            int dx = x - i * step;
            icon(g, 2, dx, y, size);
            if (i * 2 + 1 < t) icon(g, blood ? 8 : sick ? 3 : 0, dx, y, size);
            else if (i * 2 + 1 == t) icon(g, blood ? 9 : sick ? 4 : 1, dx, y, size);
        }
    }

    /** An icon (cold / comfortable / hot) and a bar from blue to red with a marker at your body temperature. */
    private static void thermometer(GuiGraphics g, int x, int y, int size, int barW, int bh) {
        float t = SurvivalClientState.temp;
        icon(g, t <= -50 ? 5 : t >= 50 ? 7 : 6, x, y, size);
        int bx = x + size + 3, by = y + (size - bh) / 2;
        g.fill(bx - 1, by - 1, bx + barW + 1, by + bh + 1, 0xFF1A1410);
        for (int i = 0; i < barW; i++) {
            float f = i / (float) (barW - 1);          // 0 = freezing, 1 = burning
            int col = f < 0.5f ? lerp(0x3A7BD5, 0xE8E4DA, f * 2) : lerp(0xE8E4DA, 0xD8432B, (f - 0.5f) * 2);
            g.fill(bx + i, by, bx + i + 1, by + bh, 0xFF000000 | col);
        }
        int mx = bx + Mth.clamp((int) ((t + 100f) / 200f * (barW - 1)), 0, barW - 1);
        g.fill(mx - 1, by - 2, mx + 2, by + bh + 2, 0xFF000000);
        g.fill(mx, by - 1, mx + 1, by + bh + 1, 0xFFFFFFFF);
    }

    private static void icon(GuiGraphics g, int i, int x, int y, int size) {
        g.blit(ICONS, x, y, size, size, i * 9, 0, 9, 9, TEX_W, TEX_H);
    }

    private static int lerp(int a, int b, float f) {
        int r = (int) Mth.lerp(f, (a >> 16) & 255, (b >> 16) & 255), gg = (int) Mth.lerp(f, (a >> 8) & 255, (b >> 8) & 255), bl = (int) Mth.lerp(f, a & 255, b & 255);
        return (r << 16) | (gg << 8) | bl;
    }

    // ---------- client behaviour ----------

    @SubscribeEvent
    public static void clientTick(ClientTickEvent.Post e) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.player != null && SurvivalClientState.thirstOn() && SurvivalClientState.thirst <= SurvivalConfig.get().noSprintAt
                && mc.gameMode != null && mc.gameMode.canHurtPlayer() && mc.player.isSprinting()) mc.player.setSprinting(false);
    }

    /** Sneak + use with an empty hand while looking at water: ask the server for a sip. */
    @SubscribeEvent
    public static void use(InputEvent.InteractionKeyMappingTriggered e) {
        if (!e.isUseItem() || e.getHand() != InteractionHand.MAIN_HAND) return;
        Minecraft mc = Minecraft.getInstance();
        if (mc.player == null || !mc.player.isShiftKeyDown() || !mc.player.getMainHandItem().isEmpty() || !SurvivalClientState.thirstOn()) return;
        if (mc.hitResult != null && mc.hitResult.getType() == HitResult.Type.ENTITY) return;
        HitResult hit = mc.player.pick(5.0, 0f, true);
        if (hit instanceof BlockHitResult bh && hit.getType() == HitResult.Type.BLOCK && mc.level.getFluidState(bh.getBlockPos()).is(FluidTags.WATER)) {
            PacketDistributor.sendToServer(new SurvivalNet.Sip());
            e.setSwingHand(true);
        }
    }

    /** Armor shows its insulation; materials show what they'd add. */
    @SubscribeEvent
    public static void tooltip(net.neoforged.neoforge.event.entity.player.ItemTooltipEvent e) {
        var st = e.getItemStack();
        var tip = e.getToolTip();
        if (st.getItem() instanceof net.minecraft.world.item.ArmorItem) {
            int[] v = Insulation.of(st);
            int used = Insulation.sewn(st).size(), max = Insulation.slots(st);
            if (v[0] > 0 || v[1] > 0 || used > 0)
                tip.add(net.minecraft.network.chat.Component.literal("🔥 " + v[0] + " warmth   ❄ " + v[1] + " cooling").withStyle(net.minecraft.ChatFormatting.GOLD));
            if (max > 0) tip.add(net.minecraft.network.chat.Component.literal("Insulation " + used + " / " + max + " (Sewing Table)").withStyle(net.minecraft.ChatFormatting.DARK_GRAY));
            return;
        }
        int[] m = Insulation.material(st);
        if (m != null) tip.add(net.minecraft.network.chat.Component.literal("Insulation: +" + m[0] + " warmth, +" + m[1] + " cooling").withStyle(net.minecraft.ChatFormatting.DARK_AQUA));
    }

    @SubscribeEvent
    public static void loggedOut(ClientPlayerNetworkEvent.LoggingOut e) { SurvivalClientState.clear(); }

    private SurvivalHud() {}
}
