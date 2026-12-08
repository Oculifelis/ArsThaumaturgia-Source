package com.arsthaumaturgia.mixin;

import com.hollingsworth.arsnouveau.api.ritual.AbstractRitual;
import com.hollingsworth.arsnouveau.common.crafting.recipes.SummonRitualRecipe;
import com.hollingsworth.arsnouveau.common.ritual.RitualAnimalSummoning;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.item.crafting.RecipeHolder;
import net.minecraft.world.level.Level;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

import java.util.Optional;

/**
 * The Summoning Ritual only spawns vanilla spawner entries, so a summon_ritual recipe with a mob list
 * (the taint and Crimson Cult summons) never spawned anything and never finished. This spawns the
 * recipe's own mob list on the same 60 tick rhythm and finishes after the recipe's count.
 */
@Mixin(value = RitualAnimalSummoning.class, remap = false)
abstract class SummonRitualMobsMixin extends AbstractRitual {
    @Shadow private Optional<RecipeHolder<SummonRitualRecipe>> recipe;

    @Shadow
    private Optional<RecipeHolder<SummonRitualRecipe>> getRecipe() {
        throw new AssertionError();
    }

    @Inject(method = "tick", at = @At("HEAD"), cancellable = true)
    private void arsThaumaturgia$summonRecipeMobs(CallbackInfo ci) {
        Level world = getWorld();
        if (world == null || getPos() == null) return;
        if (recipe == null) recipe = getRecipe();
        if (recipe.isEmpty()) return;
        SummonRitualRecipe r = recipe.get().value();
        if (r.mobSource != SummonRitualRecipe.MobSource.MOB_LIST || r.mobs.isEmpty()) return;
        ci.cancel();
        if (world.isClientSide || world.getGameTime() % 60L != 0L) return;

        BlockPos summonPos = getPos().above()
                .east(rand.nextInt(3) - rand.nextInt(6))
                .north(rand.nextInt(3) - rand.nextInt(6));
        r.mobs.getRandom(rand).ifPresent(entry -> {
            EntityType<?> type = BuiltInRegistries.ENTITY_TYPE.getOptional(entry.mob()).orElse(null);
            Entity mob = type == null ? null : type.create(world);
            if (mob != null) ((RitualAnimalSummoning) (Object) this).summon(mob, summonPos);
            // a missing mob still counts, so the ritual cannot hang forever
            incrementProgress();
        });
        if (getProgress() >= r.count) setFinished();
    }
}
