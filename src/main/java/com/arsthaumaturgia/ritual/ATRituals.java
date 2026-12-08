package com.arsthaumaturgia.ritual;

import com.hollingsworth.arsnouveau.api.registry.RitualRegistry;

/** Ars rituals; Ars registers each tablet item under the ritual id. */
public final class ATRituals {
    public static void registerAll() {
        RitualRegistry.registerRitual(new RitualFluxCleansing());
        RitualRegistry.registerRitual(new RitualWarpSoothing());
        RitualRegistry.registerRitual(new RitualEldritchScrying());
    }

    private ATRituals() {}
}
