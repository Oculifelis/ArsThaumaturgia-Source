package com.arsthaumaturgia.compat;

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

    public static void init(IEventBus modBus, IEventBus gameBus) {
        com.arsthaumaturgia.item.SpellboundGear.init(gameBus);
        if (loaded(BASES)) com.arsthaumaturgia.compat.bases.BasesCompat.init(modBus);
        if (loaded(TAINTED)) com.arsthaumaturgia.compat.tainted.TaintedCompat.init(modBus, gameBus);
        if (loaded(EXPLORATION)) com.arsthaumaturgia.compat.exploration.ExplorationCompat.init(modBus, gameBus);
        if (loaded(TINKERER)) com.arsthaumaturgia.compat.tinkerer.TinkererCompat.init(modBus, gameBus);
    }
}
