package com.arsthaumaturgia.config;

import java.util.Locale;
import java.util.Optional;
import net.neoforged.neoforge.common.ModConfigSpec;

/**
 * The feature groups from ars_thaumaturgia-common.toml. The file is a startup config, so it is loaded before any
 * registration and every switch is fixed for the whole run.
 */
public enum ATFeatures {
    MACHINES("machines", ATConfig.MACHINES),
    GLYPHS("glyphs", ATConfig.GLYPHS),
    RITUALS("rituals", ATConfig.RITUALS),
    WEAPONS("weapons", ATConfig.WEAPONS),
    ROBES("robes", ATConfig.ROBES),
    FOCI("foci", ATConfig.FOCI),
    CRITTERS("critters", ATConfig.CRITTERS),
    FAMILIARS("familiars", ATConfig.FAMILIARS),
    WAND_PARTS("wand_parts", ATConfig.WAND_PARTS),
    GOLEMS("golems", ATConfig.GOLEMS),
    GOLEM_SEALS("golem_seals", ATConfig.GOLEM_SEALS),
    THREADS("threads", ATConfig.THREADS),
    BULWARK("bulwark", ATConfig.BULWARK),
    BOSSES("bosses", ATConfig.BOSSES),
    SUMMONS("summons", ATConfig.SUMMONS),
    COMPAT_BASES("compat_thaumaturgicbases", ATConfig.COMPAT_BASES),
    COMPAT_TAINTED("compat_taintedmagic", ATConfig.COMPAT_TAINTED),
    COMPAT_EXPLORATION("compat_thaumaturgicexploration", ATConfig.COMPAT_EXPLORATION),
    COMPAT_TINKERER("compat_thaumaturgictinkerer", ATConfig.COMPAT_TINKERER),
    COMPAT_JADE("compat_jade", ATConfig.COMPAT_JADE),
    COMPAT_JEI("compat_jei", ATConfig.COMPAT_JEI);

    private final String key;
    private final ModConfigSpec.BooleanValue value;

    ATFeatures(String key, ModConfigSpec.BooleanValue value) {
        this.key = key;
        this.value = value;
    }

    /** The name used by the {@code ars_thaumaturgia:feature} data condition. */
    public String key() {
        return this.key;
    }

    /** Whether the group is on. Falls back to the default if the file has not been read (never off by accident). */
    public boolean on() {
        try {
            return this.value.get();
        } catch (IllegalStateException notLoaded) {
            return this.value.getDefault();
        }
    }

    public static Optional<ATFeatures> byKey(String key) {
        String k = key.toLowerCase(Locale.ROOT);
        for (ATFeatures f : values()) if (f.key.equals(k)) return Optional.of(f);
        return Optional.empty();
    }
}
