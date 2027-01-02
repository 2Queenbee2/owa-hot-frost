package com.queenbee.hotfrost;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;

import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.neoforged.fml.loading.FMLPaths;

import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/** config/owa_hot_frost.json: temperature and thirst. Edit it and run /survival admin reload. */
public final class SurvivalConfig {
    private static final Gson GSON = new GsonBuilder().setPrettyPrinting().disableHtmlEscaping().create();

    public static class Settings {
        public String _readme = "Temperature and thirst. Body temperature runs from -100 (freezing) to 100 (overheating); 0 is comfortable. "
                + "Thirst runs 0-20 like hunger. Run /survival admin reload after editing.";
        public boolean temperature = true;
        public boolean thirst = true;

        public String _climateReadme = "Climate uses each biome's vanilla temperature (snowy ~0, plains 0.8, desert 2.0). Between comfortLow and comfortHigh "
                + "you slowly return to 0; outside it your body temperature moves by (distance outside) x driveScale per second, capped at maxDrivePerSecond.";
        public float comfortLow = 0.35f, comfortHigh = 1.05f, driveScale = 4f, maxDrivePerSecond = 5f, recoverPercent = 8f;
        public String _dimensionReadme = "Added to the air temperature in a whole dimension. The Nether is already hot (2.0); the End's biomes are only mild (0.5), so it's pushed cold.";
        public Map<String, Float> dimensionOffsets = new LinkedHashMap<>(Map.of("minecraft:the_nether", 0.4f, "minecraft:the_end", -0.8f));
        public float nightCooling = 0.25f, rainCooling = 0.2f, waterCooling = 0.3f, caveTemperature = 0.7f, altitudeCoolingPer100 = 0.6f;

        public String _moreReadme = "sunWarming: open sky on a clear day, strongest at noon. Snow layers / powder snow at your feet cool you. "
                + "After water or rain you stay wet for wetSeconds, cooling by up to wetCooling as you dry. heldItems: item id -> warmth (+) or cold (-) while held in either hand.";
        public float sunWarming = 0.2f, snowCooling = 0.1f, powderSnowCooling = 0.3f, wetCooling = 0.2f, onFireHeat = 1.0f;
        public int wetSeconds = 30;
        public Map<String, Float> heldItems = new LinkedHashMap<>(Map.ofEntries(
                Map.entry("minecraft:torch", 0.12f), Map.entry("minecraft:soul_torch", -0.1f), Map.entry("minecraft:lantern", 0.1f),
                Map.entry("minecraft:soul_lantern", -0.1f), Map.entry("minecraft:lava_bucket", 0.4f), Map.entry("minecraft:blaze_rod", 0.2f),
                Map.entry("minecraft:magma_block", 0.15f), Map.entry("minecraft:campfire", 0.1f), Map.entry("minecraft:ice", -0.1f),
                Map.entry("minecraft:packed_ice", -0.15f), Map.entry("minecraft:blue_ice", -0.2f), Map.entry("minecraft:snowball", -0.04f),
                Map.entry("minecraft:snow_block", -0.06f), Map.entry("minecraft:powder_snow_bucket", -0.2f)));

        public String _sourcesReadme = "Blocks near you (within sourceRadius) warm (+) or cool (-) the air, fading with distance. Furnaces and campfires only count while lit.";
        public int sourceRadius = 4;
        public float waterBlockCooling = -0.015f, waterCoolingCap = -0.25f;
        public int configVersion = 0;   // set by load(); older files (0) get updated
        public Map<String, Float> heatSources = new LinkedHashMap<>(Map.ofEntries(
                Map.entry("minecraft:lava", 0.6f), Map.entry("minecraft:fire", 0.4f), Map.entry("minecraft:soul_fire", -0.25f),
                Map.entry("minecraft:campfire", 0.5f), Map.entry("minecraft:soul_campfire", -0.35f),
                Map.entry("minecraft:torch", 0.06f), Map.entry("minecraft:wall_torch", 0.06f), Map.entry("minecraft:lantern", 0.05f),
                Map.entry("minecraft:soul_torch", -0.06f), Map.entry("minecraft:soul_wall_torch", -0.06f), Map.entry("minecraft:soul_lantern", -0.06f),
                Map.entry("minecraft:snow", -0.02f),
                Map.entry("minecraft:magma_block", 0.15f), Map.entry("minecraft:furnace", 0.25f), Map.entry("minecraft:blast_furnace", 0.3f),
                Map.entry("minecraft:smoker", 0.2f), Map.entry("minecraft:ice", -0.04f), Map.entry("minecraft:packed_ice", -0.06f),
                Map.entry("minecraft:blue_ice", -0.09f), Map.entry("minecraft:snow_block", -0.03f), Map.entry("minecraft:powder_snow", -0.06f)));

        public String _shelterReadme = "Multipliers on how fast you heat up or cool down. Lower = gentler. Sheltered = no sky above you.";
        public float shelterFactor = 0.6f, ownLandFactor = 0.75f;
        public String _roomReadme = "A room = walls, a roof and a floor all round, with at least one door, trapdoor, gate, glass or pane. "
                + "Each light heats (or cools) this many blocks of floor: torch 4 (2x2), lantern 9 (3x3), campfire 36 (6x6). The room counts once its lights cover its whole floor. With that many roomWarmLights in it (placed on walls/ceiling/floor) the air is at least roomWarmAir; "
                + "with that many roomCoolLights it is at most roomCoolAir. Rooms bigger than roomMaxSize air blocks don't count.";
        public boolean rooms = true;
        public int roomMaxSize = 400;
        public float roomWarmAir = 0.7f, roomCoolAir = 0.9f;
        public Map<String, Integer> roomWarmLights = new LinkedHashMap<>(Map.ofEntries(
                Map.entry("minecraft:torch", 4), Map.entry("minecraft:wall_torch", 4), Map.entry("minecraft:lantern", 9),
                Map.entry("minecraft:fire", 9), Map.entry("minecraft:furnace", 9), Map.entry("minecraft:smoker", 9),
                Map.entry("minecraft:blast_furnace", 9), Map.entry("minecraft:campfire", 36)));
        public Map<String, Integer> roomCoolLights = new LinkedHashMap<>(Map.ofEntries(
                Map.entry("minecraft:soul_torch", 4), Map.entry("minecraft:soul_wall_torch", 4), Map.entry("minecraft:soul_lantern", 9),
                Map.entry("minecraft:soul_fire", 9), Map.entry("minecraft:soul_campfire", 36)));
        public float steelHeatFactor = 0.75f, beastColdFactor = 0.75f, werewolfColdFactor = 0.7f, vampireColdFactor = 0.6f;
        public float leatherWarmthPerPiece = 1f;

        public String _insulationReadme = "Armor insulation, sewn on at the Sewing Table. insulators: item id or #tag -> \"warmth,cooling\". "
                + "Items with fur/pelt in their name count as 3 warmth, silk/linen/cloth as 2 cooling. Each point lets insulationPercentPerPoint less "
                + "heat or cold through, down to insulationFloorPercent. Leather armor also counts as leatherWarmthPerPiece warmth.";
        public float insulationPercentPerPoint = 5f, insulationFloorPercent = 15f;
        public int slotsHelmet = 2, slotsChest = 3, slotsLegs = 3, slotsBoots = 2;
        public Map<String, String> insulators = new LinkedHashMap<>(Map.ofEntries(
                Map.entry("#minecraft:wool", "2,0"), Map.entry("#minecraft:wool_carpets", "1,0"),
                Map.entry("minecraft:leather", "1,1"), Map.entry("minecraft:rabbit_hide", "1,1"), Map.entry("minecraft:feather", "1,1"),
                Map.entry("#minecraft:leaves", "0,2"), Map.entry("minecraft:phantom_membrane", "0,2"), Map.entry("minecraft:kelp", "0,1"),
                Map.entry("minecraft:string", "0,1")));

        public String _effectsReadme = "At +/-50 you start to suffer (thirst or hunger drain), at +/-75 you slow down, at +/-100 you take 1 damage every damageEverySeconds.";
        public int damageEverySeconds = 3;

        public String _thirstReadme = "Seconds to lose 1 thirst point when resting. Sprinting, fighting, heat and sickness drain it faster. At noSprintAt or below you can't sprint; at 0 you take damage like starving.";
        public float thirstSecondsPerPoint = 40f, sprintThirst = 0.06f, hotThirstMultiplier = 2f, sicknessThirst = 0.08f, attackThirst = 0.05f;
        public int noSprintAt = 6;
        public List<String> noThirstRaces = new java.util.ArrayList<>();
        public String _bloodReadme = "Races in bloodThirstRaces drink blood instead of water: their thirst drains at bloodThirstMultiplier and only refills "
                + "when their Vampirism blood bar goes up (biting), bloodToThirst thirst per point of blood, or bloodBottleThirst for drinking any blood bottle. Water and other drinks don't help them.";
        public List<String> bloodThirstRaces = new java.util.ArrayList<>(List.of("vampire"));
        public float bloodThirstMultiplier = 0.5f, bloodToThirst = 1f;
        public int bloodFlaskBlood = 4;   // Vampirism blood a vampire gets from each sip of a Blood Flask (their blood bar is 20)
        public int bloodFlaskNauseaSeconds = 10;   // Nausea for anyone else who drinks from a Blood Flask
        public int bloodBottleThirst = 6;   // thirst a vampire gets from drinking any blood bottle (Vampirism, Butchery...), on top of the blood bar

        public String _drinkReadme = "Thirst from drinks. Water bottles and sips from rivers can make you sick (dirtyChancePercent) unless purified (cook a water bottle) "
                + "or it's rain. drinks: item id -> \"thirst\" or \"thirst,warm\" / \"thirst,cool\". Items not listed get a guess from their name (juice, tea, soup...).";
        public int waterBottleThirst = 3, purifiedThirst = 6, sourceSipThirst = 1, dirtyChancePercent = 50, sicknessSeconds = 30;
        public int drinkEffectSeconds = 120;
        public float drinkWarmth = 0.35f;
        public Map<String, String> drinks = new LinkedHashMap<>(Map.ofEntries(
                Map.entry("minecraft:milk_bucket", "5"), Map.entry("minecraft:honey_bottle", "2"), Map.entry("minecraft:melon_slice", "2,cool"),
                Map.entry("minecraft:sweet_berries", "1"), Map.entry("minecraft:glow_berries", "1"), Map.entry("minecraft:apple", "1"),
                Map.entry("minecraft:mushroom_stew", "4,warm"), Map.entry("minecraft:rabbit_stew", "4,warm"), Map.entry("minecraft:beetroot_soup", "4,warm"),
                Map.entry("minecraft:suspicious_stew", "4,warm")));
    }

    private static Settings settings = new Settings();
    private static Map<Block, Float> sources = new HashMap<>();

    public static Settings get() { return settings; }
    public static Map<Block, Float> sources() { return sources; }

    private static Path file() { return FMLPaths.CONFIGDIR.get().resolve("owa_hot_frost.json"); }

    public static void load() {
        Path f = file();
        try {
            if (Files.exists(f)) {
                com.google.gson.JsonObject raw = com.google.gson.JsonParser.parseString(Files.readString(f, StandardCharsets.UTF_8)).getAsJsonObject();
                // before configVersion 6 the room lights were plain lists; drop them so the new area map loads
                for (String k : new String[]{"roomWarmLights", "roomCoolLights"})
                    if (raw.has(k) && !raw.get(k).isJsonObject()) raw.remove(k);
                Settings s = GSON.fromJson(raw, Settings.class);
                if (s != null) settings = s;
                if (settings.configVersion < 2) {   // soul fire, torches and lanterns are cold now; snow layers count
                    Settings d = new Settings();
                    for (String k : new String[]{"minecraft:soul_fire", "minecraft:soul_campfire", "minecraft:soul_torch", "minecraft:soul_wall_torch", "minecraft:soul_lantern", "minecraft:snow"})
                        if (d.heatSources.containsKey(k)) settings.heatSources.put(k, d.heatSources.get(k));
                    if (settings.heldItems != null) for (String k : new String[]{"minecraft:soul_torch", "minecraft:soul_lantern"}) settings.heldItems.put(k, d.heldItems.get(k));
                    settings.configVersion = 2;
                }
                if (settings.configVersion < 6) { settings.roomWarmLights = new Settings().roomWarmLights; settings.roomCoolLights = new Settings().roomCoolLights; }   // lights cover floor area
                if (settings.configVersion < 3) {   // vampires now drink blood instead of having no thirst
                    if (settings.noThirstRaces != null) { settings.noThirstRaces = new java.util.ArrayList<>(settings.noThirstRaces); settings.noThirstRaces.remove("vampire"); }
                    if (settings.bloodThirstRaces == null) settings.bloodThirstRaces = new java.util.ArrayList<>(List.of("vampire"));
                }
            }
            settings.configVersion = 6;
            Files.createDirectories(f.getParent());
            Files.writeString(f, GSON.toJson(settings), StandardCharsets.UTF_8);
        } catch (Exception e) {
            HotFrost.LOG.error("Couldn't read config/owa_hot_frost.json (fix the file or delete it to get a fresh one); using defaults for now", e);
            settings = new Settings();
        }
        sources = new HashMap<>();
    }

    /** Resolves block ids once the registries exist. */
    public static void resolveBlocks() {
        Map<Block, Float> m = new HashMap<>();
        if (settings.heatSources != null) settings.heatSources.forEach((id, v) -> {
            Block b = BuiltInRegistries.BLOCK.get(ResourceLocation.tryParse(id));
            if (b != null && b != Blocks.AIR) m.put(b, v);
        });
        sources = m;
    }

    private SurvivalConfig() {}
}
