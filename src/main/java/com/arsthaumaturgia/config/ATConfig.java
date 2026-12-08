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

    static {
        ModConfigSpec.Builder b = new ModConfigSpec.Builder();

        b.push("progression");
        REQUIRE_RESEARCH_GATING = b
                .comment("When true, addon glyphs, Source Foci, crossover apparatus recipes, wisp binding, and thaumic mob jar placement require matching Thaumonomicon research.")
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
                .defineInRange("aurelianSourcePerFlux", 65, 1, 1000);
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

        b.push("fx");
        ENABLE_AMBIENT_FX = b
                .comment("Enable ambient Source streams, Aura rings, Essentia bubbles, and stabilizer arcs.")
                .define("enableAmbientFx", true);
        b.pop();

        SERVER_SPEC = b.build();
    }

    private ATConfig() {}
}
