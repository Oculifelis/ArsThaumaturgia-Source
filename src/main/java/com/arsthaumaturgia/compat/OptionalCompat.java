package com.arsthaumaturgia.compat;

import com.arsthaumaturgia.config.ATFeatures;
import net.minecraft.resources.ResourceLocation;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.ModList;

/** Crossovers with other Thaumaturge add-ons. Each one only runs when its mod is installed. */
public final class OptionalCompat {
    public static final String BASES = "thaumaturgicbases";
    public static final String TAINTED = "taintedmagic";
    public static final String EXPLORATION = "thaumaturgicexploration";
    public static final String TINKERER = "thaumaturgictinkerer";

    private OptionalCompat() {}

    public static boolean loaded(String modid) {
        return ModList.get() != null && ModList.get().isLoaded(modid);
    }

    /** True when the mod is installed and its compat switch in ars_thaumaturgia-common.toml is on. */
    public static boolean active(String modid) {
        if (!loaded(modid)) return false;
        return switch (modid) {
            case BASES -> ATFeatures.COMPAT_BASES.on();
            case TAINTED -> ATFeatures.COMPAT_TAINTED.on();
            case EXPLORATION -> ATFeatures.COMPAT_EXPLORATION.on();
            case TINKERER -> ATFeatures.COMPAT_TINKERER.on();
            case "jade" -> ATFeatures.COMPAT_JADE.on();
            case "jei" -> ATFeatures.COMPAT_JEI.on();
            default -> true;
        };
    }

    /** True for a block or item of one of these mods while that mod's compat switch is off. */
    public static boolean switchedOff(ResourceLocation id) {
        String modid = id.getNamespace();
        return loaded(modid) && !active(modid);
    }

    public static void init(IEventBus modBus, IEventBus gameBus) {
        com.arsthaumaturgia.item.SpellboundGear.init(gameBus);
        if (active(BASES)) com.arsthaumaturgia.compat.bases.BasesCompat.init(modBus);
        if (active(TAINTED)) com.arsthaumaturgia.compat.tainted.TaintedCompat.init(modBus, gameBus);
        if (active(EXPLORATION)) com.arsthaumaturgia.compat.exploration.ExplorationCompat.init(modBus, gameBus);
        if (active(TINKERER)) com.arsthaumaturgia.compat.tinkerer.TinkererCompat.init(modBus, gameBus);
    }
}
