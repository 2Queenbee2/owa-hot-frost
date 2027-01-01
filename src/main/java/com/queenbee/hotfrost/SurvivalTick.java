package com.queenbee.hotfrost;

import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.component.DataComponents;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.tags.FluidTags;
import net.minecraft.world.Difficulty;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.item.ArmorItem;
import net.minecraft.world.item.ArmorMaterials;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.UseAnim;
import net.minecraft.world.item.alchemy.PotionContents;
import net.minecraft.world.item.alchemy.Potions;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.neoforge.event.entity.living.LivingEntityUseItemEvent;
import net.neoforged.neoforge.event.entity.player.AttackEntityEvent;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;
import net.neoforged.neoforge.event.tick.PlayerTickEvent;
import net.neoforged.neoforge.network.PacketDistributor;

import java.util.Locale;

/** Every second, per player: move body temperature toward the air, drain thirst, apply the effects, tell the client. */
public final class SurvivalTick {

    static boolean exempt(ServerPlayer p) { return p.isCreative() || p.isSpectator(); }

    /** Vampires (by default): thirst is for blood, not water. */
    static boolean bloodDrinker(ServerPlayer p) {
        SurvivalConfig.Settings c = SurvivalConfig.get();
        String race = Links.race(p);
        return race != null && c.bloodThirstRaces != null && c.bloodThirstRaces.contains(race);
    }

    static boolean thirstFor(ServerPlayer p) {
        SurvivalConfig.Settings c = SurvivalConfig.get();
        if (!c.thirst) return false;
        String race = Links.race(p);
        return race == null || c.noThirstRaces == null || !c.noThirstRaces.contains(race);
    }

    @SubscribeEvent
    public static void tick(PlayerTickEvent.Post e) {
        if (!(e.getEntity() instanceof ServerPlayer p)) return;
        SurvivalConfig.Settings c = SurvivalConfig.get();
        Stats s = Survival.of(p);
        boolean drinks = thirstFor(p);
        if (drinks && s.thirst <= c.noSprintAt && p.isSprinting() && !exempt(p)) p.setSprinting(false);
        if (p.tickCount % 20 != 0) return;
        if (exempt(p)) { send(p, s, drinks); return; }
        if (c.temperature) temperature(p, s, c); else s.temp = 0;
        if (drinks) thirst(p, s, c); else s.thirst = 20;
        send(p, s, drinks);
    }

    private static void temperature(ServerPlayer p, Stats s, SurvivalConfig.Settings c) {
        if (p.isInWaterOrRain()) s.wet = c.wetSeconds; else if (s.wet > 0) s.wet--;
        float air = Climate.air(p, c, s);
        if (p.hasEffect(Survival.WARMED)) air += c.drinkWarmth;
        if (p.hasEffect(Survival.COOLED)) air -= c.drinkWarmth;
        s.lastLevel = air;
        float drive = 0;
        if (air < c.comfortLow) drive = (air - c.comfortLow) * c.driveScale;
        else if (air > c.comfortHigh) drive = (air - c.comfortHigh) * c.driveScale;

        if (drive != 0) {
            String f = Links.faction(p);
            String race = Links.race(p);
            boolean sheltered = !p.serverLevel().canSeeSky(p.blockPosition().above());
            if (sheltered) drive *= c.shelterFactor;
            if (Climate.onOwnLand(p)) drive *= c.ownLandFactor;
            if (drive > 0) {
                if ("STEEL".equals(f)) drive *= c.steelHeatFactor;
                drive *= Insulation.letThrough(Insulation.cooling(p));
            } else {
                if ("BEAST".equals(f)) drive *= c.beastColdFactor;
                if (Links.WEREWOLF.equals(race)) drive *= c.werewolfColdFactor;
                if (Links.VAMPIRE.equals(race)) drive *= c.vampireColdFactor;
                drive *= Insulation.letThrough(Insulation.warmth(p));
            }
            drive = Math.max(-c.maxDrivePerSecond, Math.min(c.maxDrivePerSecond, drive));
            s.temp += drive;
            // being too hot while it pulls you colder (or the reverse) also recovers you
        } else {
            float step = Math.abs(s.temp) * c.recoverPercent / 100f + 0.5f;
            s.temp = Math.abs(s.temp) <= step ? 0 : s.temp - Math.signum(s.temp) * step;
        }
        s.temp = Math.max(-100, Math.min(100, s.temp));

        float t = s.temp;
        if (t <= -50) p.causeFoodExhaustion(0.1f);
        if (t >= 75 || t <= -75) p.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SLOWDOWN, 60, 0, true, false, false));
        if (t <= -75) {
            p.addEffect(new MobEffectInstance(MobEffects.DIG_SLOWDOWN, 60, 0, true, false, false));
            p.setTicksFrozen(Math.max(p.getTicksFrozen(), 139));   // frost on screen, short of vanilla freeze damage
        }
        if (t >= 75) p.addEffect(new MobEffectInstance(MobEffects.WEAKNESS, 60, 0, true, false, false));
        if (Math.abs(t) >= 100 && p.level().getDifficulty() != Difficulty.PEACEFUL) {
            if (++s.damageTimer >= Math.max(1, c.damageEverySeconds)) {
                s.damageTimer = 0;
                p.hurt(t < 0 ? p.damageSources().freeze() : p.damageSources().onFire(), 1f);
            }
        } else s.damageTimer = 0;
    }

    private static void thirst(ServerPlayer p, Stats s, SurvivalConfig.Settings c) {
        Difficulty d = p.level().getDifficulty();
        if (d == Difficulty.PEACEFUL) {
            if (s.thirst < 20 && ++s.thirstTimer >= 6) { s.thirstTimer = 0; s.thirst++; }
            return;
        }
        boolean blood = bloodDrinker(p);
        if (blood) {   // blood refills it: follow Vampirism's blood bar going up
            int lvl = Links.bloodLevel(p);
            if (lvl >= 0) {
                if (s.lastBlood >= 0 && lvl > s.lastBlood) s.thirst = Math.min(20, s.thirst + Math.round((lvl - s.lastBlood) * c.bloodToThirst));
                s.lastBlood = lvl;
            }
        } else s.lastBlood = -1;
        float ex = 1f / Math.max(5f, c.thirstSecondsPerPoint);
        if (blood) ex *= c.bloodThirstMultiplier;
        if (s.temp >= 50) ex *= c.hotThirstMultiplier;
        if (p.isSprinting()) ex += c.sprintThirst;
        if (p.hasEffect(Survival.SICK)) ex += c.sicknessThirst;
        s.exhaustion += ex;
        while (s.exhaustion >= 1f) { s.exhaustion -= 1f; if (s.thirst > 0) s.thirst--; }
        if (s.thirst <= 0) {
            if (++s.thirstTimer >= 4) {
                s.thirstTimer = 0;
                float hp = p.getHealth();
                if (d == Difficulty.HARD || (d == Difficulty.NORMAL && hp > 1f) || (d == Difficulty.EASY && hp > 10f))
                    p.hurt(p.damageSources().dryOut(), 1f);
            }
        } else s.thirstTimer = 0;
    }

    static void send(ServerPlayer p, Stats s, boolean drinks) {
        SurvivalConfig.Settings c = SurvivalConfig.get();
        int flags = (c.temperature ? 1 : 0) | (drinks ? 2 : 0) | (p.hasEffect(Survival.SICK) ? 4 : 0) | (drinks && bloodDrinker(p) ? 8 : 0);
        if (p.connection != null && p.connection.hasChannel(SurvivalNet.Sync.TYPE))
            PacketDistributor.sendToPlayer(p, new SurvivalNet.Sync(s.temp, s.lastLevel, s.thirst, flags));
    }

    @SubscribeEvent
    public static void attack(AttackEntityEvent e) {
        if (e.getEntity() instanceof ServerPlayer p && thirstFor(p) && !exempt(p)) Survival.of(p).exhaustion += SurvivalConfig.get().attackThirst;
    }

    @SubscribeEvent
    public static void respawn(PlayerEvent.PlayerRespawnEvent e) {
        if (e.isEndConquered()) return;   // leaving the End through the exit portal isn't a death
        if (e.getEntity() instanceof ServerPlayer p) { Stats s = Survival.of(p); s.temp = 0; s.thirst = 20; s.exhaustion = 0; s.wet = 0; s.lastBlood = -1; }
    }

    // ---------- drinking ----------

    @SubscribeEvent
    public static void drank(LivingEntityUseItemEvent.Finish e) {
        if (!(e.getEntity() instanceof ServerPlayer p)) return;
        ItemStack st = e.getItem();
        UseAnim anim = st.getUseAnimation();
        if (anim != UseAnim.DRINK && anim != UseAnim.EAT) return;
        SurvivalConfig.Settings c = SurvivalConfig.get();
        int gain = 0; String mode = "";
        boolean dirty = false;
        if (st.is(Survival.PURIFIED_WATER.get())) { gain = c.purifiedThirst; mode = "cool"; }
        else if (st.is(Survival.WATER_FLASK.get())) {   // the stack as it was before the sip
            if (WaterFlaskItem.purified(st)) { gain = c.purifiedThirst; mode = "cool"; }
            else { gain = c.waterBottleThirst; dirty = true; }
        }
        else {
            PotionContents pc = st.get(DataComponents.POTION_CONTENTS);
            if (pc != null && pc.is(Potions.WATER)) { gain = c.waterBottleThirst; dirty = true; }
            else {
                String id = BuiltInRegistries.ITEM.getKey(st.getItem()).toString();
                String v = c.drinks == null ? null : c.drinks.get(id);
                if (v == null) v = guess(id);
                if (v != null) {
                    String[] a = v.split(",");
                    try { gain = Integer.parseInt(a[0].trim()); } catch (Exception ignored) {}
                    if (a.length > 1) mode = a[1].trim().toLowerCase(Locale.ROOT);
                }
            }
        }
        if ("warm".equals(mode)) { p.removeEffect(Survival.COOLED); p.addEffect(new MobEffectInstance(Survival.WARMED, c.drinkEffectSeconds * 20, 0, false, false, true)); }
        if ("cool".equals(mode)) { p.removeEffect(Survival.WARMED); p.addEffect(new MobEffectInstance(Survival.COOLED, c.drinkEffectSeconds * 20, 0, false, false, true)); }
        if (bloodDrinker(p)) {   // water and ordinary drinks do nothing for a vampire; blood bottles (any mod) are a proper drink
            String id = BuiltInRegistries.ITEM.getKey(st.getItem()).getPath();
            gain = id.contains("blood") ? c.bloodBottleThirst : 0;
        }
        if (gain > 0 && thirstFor(p)) {
            Stats s = Survival.of(p);
            s.thirst = Math.min(20, s.thirst + gain);
            if (dirty && p.getRandom().nextInt(100) < c.dirtyChancePercent) sicken(p, c);
            send(p, s, true);
        }
    }

    /** A thirst value for modded drinks and soups, from the item's name. */
    static String guess(String id) {
        String n = id.substring(id.indexOf(':') + 1);
        if (n.contains("bucket") && !n.contains("milk")) return null;
        if (n.contains("ice_cream") || n.contains("popsicle")) return "2,cool";
        if (n.contains("juice") || n.contains("smoothie") || n.contains("lemonade") || n.contains("milkshake") || n.contains("soda")) return "5,cool";
        if (n.contains("cocoa") || n.contains("coffee") || n.contains("tea") && !n.contains("steak") || n.contains("cider") || n.contains("hot_")) return "5,warm";
        if (n.contains("soup") || n.contains("stew") || n.contains("broth") || n.contains("chowder") || n.contains("noodle") || n.contains("ramen")) return "4,warm";
        if (n.contains("milk") || n.contains("water")) return "5";
        if (n.contains("wine") || n.contains("beer") || n.contains("mead") || n.contains("ale")) return "4";
        if (n.contains("melon")) return "2,cool";
        return null;
    }

    static void sicken(ServerPlayer p, SurvivalConfig.Settings c) {
        p.addEffect(new MobEffectInstance(Survival.SICK, c.sicknessSeconds * 20, 0));
        p.addEffect(new MobEffectInstance(MobEffects.HUNGER, c.sicknessSeconds * 20, 0));
    }

    /** Sneak + right-click water with an empty hand: a sip. Rain (open sky, raining) is clean; rivers may make you sick. */
    static void sip(ServerPlayer p) {
        if (!thirstFor(p) || exempt(p) || !p.getMainHandItem().isEmpty() || !p.isShiftKeyDown()) return;
        if (bloodDrinker(p)) { p.displayClientMessage(net.minecraft.network.chat.Component.literal("Water does nothing for you. You thirst for blood.").withStyle(net.minecraft.ChatFormatting.DARK_RED), true); return; }
        Stats s = Survival.of(p);
        long now = p.level().getGameTime();
        if (now - s.lastSip < 15) return;
        HitResult hit = p.pick(5.0, 0f, true);
        if (!(hit instanceof BlockHitResult bh) || hit.getType() != HitResult.Type.BLOCK) return;
        if (!p.level().getFluidState(bh.getBlockPos()).is(FluidTags.WATER)) return;
        s.lastSip = now;
        SurvivalConfig.Settings c = SurvivalConfig.get();
        s.thirst = Math.min(20, s.thirst + c.sourceSipThirst);
        boolean rain = p.level().isRainingAt(bh.getBlockPos().above());
        if (!rain && p.getRandom().nextInt(100) < c.dirtyChancePercent) sicken(p, c);
        p.swing(InteractionHand.MAIN_HAND, true);
        p.level().playSound(null, p.blockPosition(), SoundEvents.GENERIC_DRINK, SoundSource.PLAYERS, 0.5f, 1f);
        send(p, s, true);
    }

    private SurvivalTick() {}
}
