package com.arsthaumaturgia.ritual;

import com.arsthaumaturgia.data.ATProgression;
import com.hollingsworth.arsnouveau.api.ritual.AbstractRitual;
import com.hollingsworth.arsnouveau.common.ritual.RitualAnimalSummoning;
import com.hollingsworth.arsnouveau.setup.registry.RecipeRegistry;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.level.Level;

import java.util.Optional;

/** The offering on a summoning ritual picks its recipe, and that recipe can wait for a chapter. */
public final class SummonResearch {
    private SummonResearch() {}

    public static Optional<ResourceLocation> chapter(Level level, AbstractRitual ritual) {
        if (!(ritual instanceof RitualAnimalSummoning)) return Optional.empty();
        return level.getRecipeManager().getAllRecipesFor(RecipeRegistry.SUMMON_RITUAL_TYPE.get()).stream()
                .filter(holder -> holder.value().matches(ritual.getConsumedItems())).findFirst()
                .flatMap(holder -> ATProgression.chapterFor(ATProgression.SUMMONING, holder.id()));
    }
}
