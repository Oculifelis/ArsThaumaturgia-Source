package com.arsthaumaturgia.config;

import net.neoforged.neoforge.common.ModConfigSpec;

public final class ATConfig {
    public static final ModConfigSpec SERVER_SPEC;

    public static final ModConfigSpec.BooleanValue REQUIRE_RESEARCH_GATING;
    public static final ModConfigSpec.DoubleValue AURELIAN_AURA_FLOOR_RATIO;
    public static final ModConfigSpec.IntValue AURELIAN_SOURCE_PER_VIS;
    public static final ModConfigSpec.IntValue AURELIAN_SOURCE_PER_FLUX;
    public static final ModConfigSpec.DoubleValue AURELIAN_GROVE_MULTIPLIER;
    public static final ModConfigSpec.IntValue STABILIZER_SOURCE_PER_SURGE;
    public static final ModConfigSpec.IntValue SCRIBING_PRISM_SOURCE_COST;
    public static final ModConfigSpec.BooleanValue ENABLE_AMBIENT_FX;
    public static final ModConfigSpec.BooleanValue INFUSION_SOURCE_ENABLED;
    public static final ModConfigSpec.DoubleValue INFUSION_SOURCE_MULTIPLIER;
    public static final ModConfigSpec.IntValue INFUSION_SOURCE_RANGE;
    public static final ModConfigSpec.IntValue INFUSION_RINGS_SOURCE;
    public static final ModConfigSpec.IntValue INFUSION_RINGS_RANGE;

    /** Feature switches, read once at game start (file ars_thaumaturgia-common.toml). */
    public static final ModConfigSpec FEATURES_SPEC;
    public static final String FEATURES_FILE = "ars_thaumaturgia-common.toml";
    public static final ModConfigSpec.BooleanValue MACHINES;
    public static final ModConfigSpec.BooleanValue GLYPHS;
    public static final ModConfigSpec.BooleanValue RITUALS;
    public static final ModConfigSpec.BooleanValue WEAPONS;
    public static final ModConfigSpec.BooleanValue ROBES;
    public static final ModConfigSpec.BooleanValue FOCI;
    public static final ModConfigSpec.BooleanValue CRITTERS;
    public static final ModConfigSpec.BooleanValue FAMILIARS;
    public static final ModConfigSpec.BooleanValue WAND_PARTS;
    public static final ModConfigSpec.BooleanValue GOLEMS;
    public static final ModConfigSpec.BooleanValue GOLEM_SEALS;
    public static final ModConfigSpec.BooleanValue THREADS;
    public static final ModConfigSpec.BooleanValue BULWARK;
    public static final ModConfigSpec.BooleanValue BOSSES;
    public static final ModConfigSpec.BooleanValue SUMMONS;
    public static final ModConfigSpec.BooleanValue COMPAT_BASES;
    public static final ModConfigSpec.BooleanValue COMPAT_TAINTED;
    public static final ModConfigSpec.BooleanValue COMPAT_EXPLORATION;
    public static final ModConfigSpec.BooleanValue COMPAT_TINKERER;
    public static final ModConfigSpec.BooleanValue COMPAT_JADE;
    public static final ModConfigSpec.BooleanValue COMPAT_JEI;

    static {
        ModConfigSpec.Builder f = new ModConfigSpec.Builder();
        f.comment("Feature groups. Read once when the game starts, so a change needs a restart.",
                "A switched-off group registers no blocks, items or block entities and does nothing in the game.",
                "One exception: what golems carried when their seals were switched off is still given back.",
                "Its recipes and loot tables are left out too. Research that leads to other entries stays in the book.",
                "Blocks and items of a switched-off group vanish from worlds that had them.",
                "A server and every player joining it need the same switches.",
                "Aspect values, focus pricing, conversions, prism colors, reactions and other tables are datapack JSON,",
                "so datapacks control those and they have no switch here.")
                .push("features");
        MACHINES = f.comment("The Aurelian and Essentia Sourcelinks, Prismatic and Hex Prismatic Vis Condensers, Hex Prism Upgrade,",
                        "Source Stabilizer Pylon, Source Scribing Prism and Thaumic Spell Prism.")
                .define("machines", true);
        GLYPHS = f.comment("The crossover Ars Nouveau glyphs (Aspectize, Seal Command, Essentia Siphon, Purify Aura, Flux Lance,",
                        "Runic Ward, Vis-Tapped, Warped, Infuse Aspect and Summon Wisp).",
                        "When this is off, Ars Nouveau turns these glyphs into Break in every saved spell, and they stay Break.",
                        "To turn off one glyph on a running world, use that glyph's own switch in Ars Nouveau's config.")
                .define("glyphs", true);
        RITUALS = f.comment("The Rituals of Flux Cleansing, Warp Soothing and Eldritch Scrying.",
                        "The offerings for the Summoning Ritual and the candles around a brazier stay when this is off.")
                .define("rituals", true);
        WEAPONS = f.comment("The Spell Whip, Sourcewood Lance, Oathbound Spear, Trail Chakram, Spellguard Blade and the weapons the four bosses drop.",
                        "The boss weapons also need the bosses switch.")
                .define("weapons", true);
        ROBES = f.comment("The Brass Mage Robes armour set (Magister Circlet, robe, leggings and boots).")
                .define("robes", true);
        FOCI = f.comment("The Novice, Adept and Archmage Source Foci, the woven focus effects and Glyph Echo.")
                .define("foci", true);
        CRITTERS = f.comment("Budding Vis Crystals, the Praecantatio crystal cluster, the three sifting blocks, the Wixie Crucible Cap,",
                        "the Essentia Courier Starbuncle and the Thaumaturge creatures in Containment Jars.")
                .define("critters", true);
        FAMILIARS = f.comment("The Wisp and Pech familiars and their bound scripts.")
                .define("familiars", true);
        WAND_PARTS = f.comment("The Ring of Dual Resonance, the Archwood and Sourcewood wand rods, the Sourcewood staff rod and the Source Gem caps.",
                        "When this is off, wands already built with these rods or caps lose their parts and do not get them back.",
                        "The Thaumaturgic Bases casting bracelet is made with a Source Gem cap, so it cannot be crafted while this is off.")
                .define("wand_parts", true);
        GOLEMS = f.comment("The Sourcewood, Archwood and Sourcestone golem bodies, the Reagent Core golem part, the Mage Hat and the Drygmy Mask.",
                        "When this is off, golems already built with these bodies lose them.")
                .define("golems", true);
        GOLEM_SEALS = f.comment("The Source Ferry and Ritual golem seals.")
                .define("golem_seals", true);
        THREADS = f.comment("The Revealing, Aura Siphoning, Runic Warding and Warp Warding Threads.")
                .define("threads", true);
        BULWARK = f.comment("The Sourcestone Bulwark guardian and its item. The Sourcestone golem body belongs to the golems switch.")
                .define("bulwark", true);
        BOSSES = f.comment("The Archwood Serpent, Auric Loom-Warden, Runebound Golem and Unwritten Hierophant, with their drops.",
                "Boss weapons also need the weapons switch, and turning this off also turns those weapons and the summons off.")
                .define("bosses", true);
        SUMMONS = f.comment("The Archwood Stag and Manuscript Moth familiars, the Infusion Rings block, and the Archwood Tortoise and Page Scholar glyphs.",
                "They are made from boss drops, so they need the bosses switch. The two glyphs also need the glyphs switch.")
                .define("summons", true);
        f.pop();
        f.comment("Crossovers with other mods. Each one only runs when its mod is installed and its switch is on.",
                "Block and item tags are datapack files, so they stay when a switch is off.").push("compat");
        COMPAT_BASES = f.comment("Thaumaturgic Bases: thauminite Source jar, relay and spell turret, the casting bracelet, gun frames and node focus.")
                .define("thaumaturgicbases", true);
        COMPAT_TAINTED = f.comment("Tainted Thaumaturgy adds the Umbral Sourcelink and Shadowmetal Spell Katana.")
                .define("taintedmagic", true);
        COMPAT_EXPLORATION = f.comment("Thaumaturgic Exploration: spells and threads on Meteor and Comet Boots, and Everburn Urns and floating candles around Ars blocks.")
                .define("thaumaturgicexploration", true);
        COMPAT_TINKERER = f.comment("Thaumaturgic Tinkerer: Soul Siphon on mob jars, crop and enchanter hooks, and the Deep Reserve and Wellspring enchantments.")
                .define("thaumaturgictinkerer", true);
        COMPAT_JADE = f.comment("Jade tooltips for the machines and the Source blocks from the crossovers.")
                .define("jade", true);
        COMPAT_JEI = f.comment("JEI pages for the summoning ritual recipes, and ingredient aliases.")
                .define("jei", true);
        f.pop();
        FEATURES_SPEC = f.build();

        ModConfigSpec.Builder b = new ModConfigSpec.Builder();

        b.push("progression");
        REQUIRE_RESEARCH_GATING = b
                .comment("When true, addon glyphs, Source Foci, crossover apparatus recipes, crossover rituals, wisp binding, Starbuncle couriers, and thaumic mob jar placement require matching Thaumonomicon research. A ritual started by redstone or by a golem goes by the player who placed the Ritual Brazier or used it last.")
                .define("requireResearchGating", true);
        b.pop();

        b.push("energy_bridges");
        AURELIAN_AURA_FLOOR_RATIO = b
                .comment("Minimum share of a chunk's base Aura the Aurelian Sourcelink preserves unless redstone-overdriven.")
                .defineInRange("aurelianAuraFloorRatio", 0.40, 0.0, 0.95);
        AURELIAN_SOURCE_PER_VIS = b
                .comment("Source produced per 1.0 ambient Vis drawn by the Aurelian Sourcelink.")
                .defineInRange("aurelianSourcePerVis", 40, 1, 1000);
        AURELIAN_SOURCE_PER_FLUX = b
                .comment("Source produced per 1.0 chunk Flux burned by the Aurelian Sourcelink.")
                .defineInRange("aurelianFluxSource", 5, 1, 1000);
        AURELIAN_GROVE_MULTIPLIER = b
                .comment("Source multiplier for an Aurelian Sourcelink inside an Aura Grove: an Aura Node and at least four Archwood trunk blocks within 8 blocks.")
                .defineInRange("aurelianGroveMultiplier", 1.5, 1.0, 10.0);
        STABILIZER_SOURCE_PER_SURGE = b
                .comment("Source spent by each pylon in one mirrored pair when absorbing a Runic Matrix instability surge. Zero keeps passive stabilization and disables surge absorption.")
                .defineInRange("stabilizerSourcePerSurge", 150, 0, 2000);
        SCRIBING_PRISM_SOURCE_COST = b
                .comment("Source the Source Scribing Prism spends each time it gives a research table its chance to keep an aspect.")
                .defineInRange("scribingPrismSourceCost", 50, 0, 1000);
        b.pop();

        b.push("infusion_source");
        INFUSION_SOURCE_ENABLED = b
                .comment("When true, infusion recipes listed in the ars_thaumaturgia/infusion_source data table also cost Source, drawn from Source Jars near the Infusion Matrix. A shortage stalls the infusion.")
                .define("infusionSourceEnabled", true);
        INFUSION_SOURCE_MULTIPLIER = b
                .comment("Multiplier applied to every infusion Source cost from the data table.")
                .defineInRange("infusionSourceMultiplier", 1.0, 0.0, 100.0);
        INFUSION_SOURCE_RANGE = b
                .comment("How far from the Infusion Matrix, in blocks, Source Jars are searched for infusion Source.")
                .defineInRange("infusionSourceRange", 8, 1, 16);
        b.pop();

        b.push("infusion_rings");
        INFUSION_RINGS_SOURCE = b
                .comment("Source the Infusion Rings spend on each item they take from a chest and set on a pedestal. The infusion itself costs its usual Source on top.")
                .defineInRange("infusionRingsSourcePerItem", 100, 0, 10000);
        INFUSION_RINGS_RANGE = b
                .comment("How far from the Runic Matrix, in blocks, the Infusion Rings use chests. The block tag ars_thaumaturgia:infusion_rings_chests says which blocks count as chests.")
                .defineInRange("infusionRingsChestRange", 8, 1, 16);
        b.pop();

        b.push("fx");
        ENABLE_AMBIENT_FX = b
                .comment("Enable ambient Source streams, Aura rings, Essentia bubbles, and stabilizer arcs.")
                .define("enableAmbientFx", true);
        b.pop();

        com.arsthaumaturgia.piece.PieceData.config(b);

        SERVER_SPEC = b.build();
    }

    private ATConfig() {}
}
