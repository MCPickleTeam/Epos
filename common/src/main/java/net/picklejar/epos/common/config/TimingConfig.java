package net.picklejar.epos.common.config;

import dev.ua.theroer.magicutils.config.annotations.Comment;
import dev.ua.theroer.magicutils.config.annotations.ConfigFile;
import dev.ua.theroer.magicutils.config.annotations.ConfigValue;
import lombok.Getter;
import lombok.Setter;

import java.util.Map;

@Getter
@ConfigFile("epos/timing.yml")
public final class TimingConfig {

    @ConfigValue("enabled")
    @Comment("Enable the interaction timing system. When false, all interactions are instant.")
    @Setter
    private boolean enabled = true;

    @ConfigValue("holdToUse")
    @Comment("Require holding right-click to progress. If false, progress starts on click and continues without holding.")
    @Setter
    private boolean holdToUse = true;

    @ConfigValue("skipInCreative")
    @Comment("Skip timing for players in creative mode.")
    @Setter
    private boolean skipInCreative = true;

    @ConfigValue("globalMultiplier")
    @Comment("Multiplier for interaction times (1.0 = normal, 0.5 = half time, 2.0 = double time)")
    @Setter
    private double globalMultiplier = 1.0;

    @ConfigValue("timedItems")
    @Comment("""
            Items without a universal interface that should be timed on any useOn interaction.
            Key = item ID (e.g. "minecraft:armor_stand"), Value = timer class ID (e.g. "epos:hang").
            This allows timing items from any mod that don't have a detectable interface.
            Example:
              minecraft:armor_stand: epos:hang
              some_mod:custom_item: epos:place_block
            """)
    private Map<String, String> timedItems = Map.of(
            "minecraft:armor_stand", "epos:hang",
            "minecraft:bone_meal", "epos:bone_meal"
    );

    @ConfigValue("timerMultipliers")
    @Comment("Duration of each kind of interaction (1.0 = normal, 0.5 = half, 0 = instant). hew = stripping a log with an axe, chop = splitting wood on a chopping block, gather = picking things up from the ground, kindle = lighting something with flint and steel, beat = beating out a smoking block by hand, stir = stirring a vat with a stick, weave = a stroke on a loom, scrape = one patch of a hide on a hide frame.")
    @Setter
    private Map<String, Double> timerMultipliers = new java.util.TreeMap<>(Map.ofEntries(Map.entry("container", 1.0), Map.entry("workstation", 1.0),
            Map.entry("bed", 1.0), Map.entry("mount", 1.0), Map.entry("till", 1.0), Map.entry("path", 1.0), Map.entry("plant", 1.0),
            Map.entry("bone_meal", 1.0), Map.entry("harvest", 1.0), Map.entry("hang", 1.0), Map.entry("shear", 1.0), Map.entry("milk", 1.0),
            Map.entry("place_block", 1.0), Map.entry("bucket", 1.0), Map.entry("hew", 1.0), Map.entry("chop", 1.0), Map.entry("gather", 1.0), Map.entry("kindle", 1.0), Map.entry("beat", 1.0), Map.entry("stir", 1.0), Map.entry("weave", 1.0), Map.entry("scrape", 1.0)));

    @ConfigValue("resultAt")
    @Comment("When within its time an action does what it is for: 0 = at once, then the hands stay busy for the rest; 0.5 = halfway; 1 = at the very end. Kinds not listed: 1.")
    private Map<String, Double> resultAt = new java.util.TreeMap<>(Map.of("container", 0.0, "workstation", 0.0, "place_block", 0.0, "bucket", 0.0, "gather", 0.5));

    @ConfigValue("strikeTicks")
    @Comment("Ticks between axe blows while stripping or chopping.")
    private int strikeTicks = 12;

    @ConfigValue("skillPerLevel")
    @Comment("Each level above the first takes this part from interaction time: strength for hewing, chopping, tilling and digging paths, agility for the rest.")
    @Setter
    private double skillPerLevel = 0.025;

    @ConfigValue("workExperience")
    @Comment("Strength experience for splitting a piece on a chopping block or breaking an ordinary block. 0 = work teaches nothing.")
    @Setter
    private double workExperience = 2.0;

    @ConfigValue("choppingStamina")
    @Comment("Stamina splitting one piece on a chopping block costs. What splits into what, and how many, is data: data/<ns>/data_maps/item/chops_into.json.")
    private double choppingStamina = 3.0;

    @ConfigValue("choppingWear")
    @Comment("Axe durability splitting one piece takes.")
    private int choppingWear = 1;

    @ConfigValue("breakingEnabled")
    @Comment("Break blocks by blows: hold attack, the ring fills, the blow takes some of the block's health. When false, vanilla mining.")
    @Setter
    private boolean breakingEnabled = true;

    @ConfigValue("breakingMultiplier")
    @Comment("Duration of blows (1.0 = normal, 2.0 = twice as long). globalMultiplier is for interactions only.")
    @Setter
    private double breakingMultiplier = 1.0;

    @ConfigValue("breakingStaminaPerPlace")
    @Comment("Stamina placing a block costs. Winded players can neither break nor place.")
    private double breakStaminaPerPlace = 1.0;

    @ConfigValue("breakingBareHandHurts")
    @Comment("Bare fists on wood or stone (block tag epos:hurts_bare_hand) hurt the player a little.")
    @Setter
    private boolean breakingBareHandHurts = true;

    @ConfigValue("breakingBareHandDamage")
    @Comment("Damage of a full blow with a bare fist (cactus = 1.0).")
    private double breakBareHandDamage = 0.5;

    @ConfigValue("breakingBareHandBruiseChance")
    @Comment("Chance a full blow with a bare fist bruises the arms (0..1).")
    private double breakBareHandBruiseChance = 0.05;

    @ConfigValue("breakingSwingTicks")
    @Comment("Ticks of one blow before strength and tools.")
    private int breakSwingTicks = 13;

    @ConfigValue("breakingHealthPerHardness")
    @Comment("Block health = vanilla hardness x this. Datapacks can set health per block in data/<ns>/epos_timers/break/*.json.")
    private double breakHealthPerHardness = 15.0;

    @ConfigValue("breakingHealth")
    @Comment("""
            Health of the hard kinds of blocks, in blows: an iron tool takes 6 a blow. 0 = by hardness alone; a block never gets less than its hardness gives.
            The blocks of a kind are in the block tag epos:breaks_as/<kind>. Datapacks can add kinds with "kind" in data/<ns>/epos_timers/break/*.json.
            """)
    @Setter
    private Map<String, Double> breakingHealth = new java.util.TreeMap<>(Map.of("rock", 66.0, "ores", 66.0, "masonry", 90.0, "planks", 66.0, "doors", 108.0));

    @ConfigValue("breakingPowerPerSpeed")
    @Comment("Damage of a full blow = tool mining speed (1 by hand) x this.")
    private double breakPowerPerSpeed = 1.0;

    @ConfigValue("breakingWrongToolFactor")
    @Comment("Blow damage factor when the block needs another tool to drop.")
    private double breakWrongToolFactor = 0.3;

    @ConfigValue("breakingMinPartial")
    @Comment("A blow let go before this part of the ring does no damage.")
    private double breakMinPartial = 0.5;

    @ConfigValue("breakingStaminaPerBlow")
    @Comment("Stamina a full blow costs.")
    private double breakStaminaPerBlow = 4.0;

    @ConfigValue("breakingHealSeconds")
    @Comment("A damaged block heals after this many seconds without blows. Damage lives only in memory, never in the save.")
    private int breakHealSeconds = 30;

    @ConfigValue("breakingStrengthPerLevel")
    @Comment("Each strength level adds this part to blow damage and takes it from blow time.")
    private double breakStrengthPerLevel = 0.03;

    @ConfigValue("bloomeryTime")
    @Comment("How long a bloomery smelts (1.0 = normal, 2.0 = twice as long).")
    @Setter
    private double bloomeryTime = 1.0;

    @ConfigValue("forgeCharcoalTime")
    @Comment("How long one charcoal burns in a forge (1.0 = normal, 2.0 = twice as long).")
    @Setter
    private double forgeCharcoalTime = 1.0;

    @ConfigValue("fiberDryTime")
    @Comment("How long fiber dries on a rack and leather on a frame (1.0 = normal, 2.0 = twice as long).")
    @Setter
    private double fiberDryTime = 1.0;

    @ConfigValue("craftingEnabled")
    @Comment("Crafting takes time: the arrow fills, closing the screen cancels. When false, vanilla crafting.")
    @Setter
    private boolean craftingEnabled = true;

    @ConfigValue("craftingMultiplier")
    @Comment("Duration of crafts (1.0 = normal, 2.0 = twice as long).")
    @Setter
    private double craftingMultiplier = 1.0;

    @ConfigValue("craftingBaseTicks")
    @Comment("Ticks of a craft before ingredients and skill.")
    private int craftBaseTicks = 12;

    @ConfigValue("craftingTicksPerIngredient")
    @Comment("Ticks each filled grid slot adds. Datapacks can set ticks per item in data/<ns>/epos_timers/craft/*.json.")
    private int craftTicksPerIngredient = 4;

    @ConfigValue("craftingSkillPerLevel")
    @Comment("Each craftsmanship level takes this part from craft time.")
    private double craftSkillPerLevel = 0.02;

}
