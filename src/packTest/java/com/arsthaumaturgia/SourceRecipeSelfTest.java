package com.arsthaumaturgia;

import net.minecraft.resources.ResourceLocation;
import net.minecraft.core.Holder;
import com.leclowndu93150.thaumaturge.api.aspect.TTAspects;
import com.leclowndu93150.thaumaturge.api.aspect.IAspect;
import com.arsthaumaturgia.critter.CritterJarBehaviors;
import com.arsthaumaturgia.config.ATConfig;
import com.arsthaumaturgia.data.ATDataTables;
import com.hollingsworth.arsnouveau.common.crafting.recipes.EnchantingApparatusRecipe;
import com.hollingsworth.arsnouveau.common.crafting.recipes.GlyphRecipe;
import com.hollingsworth.arsnouveau.common.crafting.recipes.ImbuementRecipe;
import com.leclowndu93150.thaumaturge.api.aspect.AspectIndexAccess;
import com.leclowndu93150.thaumaturge.api.aspect.AspectInstance;
import com.leclowndu93150.thaumaturge.api.aspect.AspectList;
import com.leclowndu93150.thaumaturge.content.infusion.InfusionRecipe;
import com.leclowndu93150.thaumaturge.content.recipe.crucible.CrucibleRecipe;
import com.leclowndu93150.thaumaturge.content.recipe.workbench.ArcaneCraftingRecipe;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.crafting.Ingredient;
import net.minecraft.world.item.crafting.Recipe;
import net.minecraft.world.item.crafting.RecipeHolder;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.TreeMap;

/**
 * No recipe with Source in it, or with something made from Source, may give a result that pays back more Source than it
 * cost once it is smelted into an Essentia Sourcelink or dissolved for its flux. Reads every recipe the server has
 * loaded, the aspects items really have and the tables in use, so new recipes and new numbers are covered by themselves.
 */
final class SourceRecipeSelfTest {
    /** What the best smelter keeps; the rest of the points go into the air as flux. */
    private static final double SMELTER = 0.95;
    /** Source an arcane craft's vis would have made in an Aurelian Sourcelink, with half off for discount gear. */
    private static final double VIS_SHARE = 0.5;
    private static final double NONE = Double.POSITIVE_INFINITY;

    /** Source spent on one thing, and what the rest of what went in would have paid by itself. */
    private record Cost(double source, double other) {
        static final Cost UNKNOWN = new Cost(NONE, NONE);
        Cost plus(Cost c) { return new Cost(source + c.source, other + c.other); }
        boolean below(Cost c) { return source < c.source - 1e-6 || source <= c.source + 1e-6 && other < c.other - 1e-6; }
        double total() { return source + other; }
    }

    private record Craft(String id, List<Ingredient> in, double source, double other, ItemStack out) {}

    private final double flux;
    private final Map<Item, Cost> costs = new HashMap<>();

    static void run(ServerLevel level, List<String> failures) {
        new SourceRecipeSelfTest(level).check(level, failures);
    }

    private void check(ServerLevel level, List<String> failures) {
        List<Craft> crafts = new ArrayList<>();
        Map<String, Integer> skipped = new TreeMap<>();
        for (RecipeHolder<?> holder : level.getRecipeManager().getRecipes()) {
            Craft craft = read(level, holder);
            if (craft != null) crafts.add(craft);
            else skipped.merge(String.valueOf(BuiltInRegistries.RECIPE_TYPE.getKey(holder.value().getType())), 1, Integer::sum);
        }
        Set<Item> made = new HashSet<>();
        for (Craft c : crafts) made.add(c.out.getItem());
        for (Item item : made) costs.put(item, Cost.UNKNOWN);
        settle(crafts);
        // Whatever only comes out of a circle of recipes is found in the world.
        costs.values().removeIf(c -> c.source == NONE);
        settle(crafts);

        int withSource = 0, over = 0;
        double worst = 0;
        String worstId = "";
        for (Craft c : crafts) {
            Cost cost = cost(c);
            if (cost.source <= 0 || cost.source == NONE) continue;
            withSource++;
            double pays = Math.max(smelted(c.out), dissolved(c.out));
            double ratio = (pays - cost.other) / cost.source;
            if (ratio > worst) {
                worst = ratio;
                worstId = c.id;
            }
            if (pays > cost.total()) {
                over++;
                failures.add(String.format("%s costs %.0f Source (%.0f of it Source, %.0f what the rest is worth) but %s pays back %.0f", c.id,
                        cost.total(), cost.source, cost.other, c.out, pays));
            }
        }
        ArsThaumaturgia.LOGGER.info("SELFTEST scene Source recipes: {} read, {} with Source in them, {} pay back more than they cost, worst {} at {} of its Source; one flux is worth {}; not read {}",
                crafts.size(), withSource, over, worstId, String.format("%.2f", worst), String.format("%.1f", flux), skipped);
        if (withSource < 60) failures.add("Only " + withSource + " recipes with Source in them were found");
    }

    private void settle(List<Craft> crafts) {
        for (boolean changed = true; changed; ) {
            changed = false;
            for (Craft c : crafts) {
                Cost was = costs.get(c.out.getItem());
                if (was == null) continue;
                Cost all = cost(c);
                if (all.source == NONE) continue;
                Cost one = new Cost(all.source / c.out.getCount(), all.other / c.out.getCount());
                if (one.below(was)) {
                    costs.put(c.out.getItem(), one);
                    changed = true;
                }
            }
        }
    }

    private Cost cost(Craft c) {
        Cost sum = new Cost(c.source, c.other);
        for (Ingredient in : c.in) {
            Cost best = Cost.UNKNOWN;
            for (ItemStack stack : in.getItems()) {
                Cost one = costs.getOrDefault(stack.getItem(), new Cost(0, 0));
                if (one.source <= 0) one = new Cost(0, smelted(stack.copyWithCount(1)));
                if (stack.hasCraftingRemainingItem()) one = new Cost(one.source, Math.max(0, one.other - smelted(stack.getCraftingRemainingItem())));
                if (one.below(best)) best = one;
            }
            sum = sum.plus(best);
        }
        return sum;
    }

    /** The recipe's parts, or null when what goes in or comes out is not fixed. */
    private Craft read(ServerLevel level, RecipeHolder<?> holder) {
        Recipe<?> recipe = holder.value();
        List<Ingredient> in = new ArrayList<>();
        double source = 0, other = 0;
        ItemStack out = recipe.getResultItem(level.registryAccess());
        if (recipe instanceof ImbuementRecipe r) {
            in.add(r.getInput()); // the pedestals keep their items
            source = r.getSource();
        } else if (recipe instanceof EnchantingApparatusRecipe r) {
            in.add(r.reagent());
            in.addAll(r.pedestalItems());
            source = r.sourceCost();
        } else if (recipe instanceof GlyphRecipe r) {
            in.addAll(r.getInputs());
        } else if (recipe instanceof CrucibleRecipe r) {
            in.add(r.catalyst());
            other = essentia(r.aspects());
            out = r.rawResult();
        } else if (recipe instanceof InfusionRecipe r) {
            in.add(r.catalyst());
            in.addAll(r.components());
            other = essentia(r.aspects());
            source = ATConfig.INFUSION_SOURCE_ENABLED.get() ? ATDataTables.infusionSourceCost(holder.id()) * ATConfig.INFUSION_SOURCE_MULTIPLIER.get() : 0;
            out = r.resultItem();
        } else {
            in.addAll(recipe.getIngredients());
            if (recipe instanceof ArcaneCraftingRecipe r) {
                other = r.visCost() * VIS_SHARE * ATConfig.AURELIAN_SOURCE_PER_VIS.get() + essentia(r.crystalCost());
            }
        }
        in.removeIf(Ingredient::isEmpty);
        if (out == null || out.isEmpty() || in.isEmpty()) return null;
        for (Ingredient i : in) if (i.getItems().length == 0) return null;
        return new Craft(holder.id().toString(), in, source, other, out);
    }

    private double essentia(AspectList list) {
        double sum = 0;
        for (AspectInstance a : list.entries()) sum += a.amount() * point(a);
        return sum;
    }

    private double point(AspectInstance a) {
        return worth(a.aspect().value(), a.aspect().unwrapKey().orElseThrow().location(), flux);
    }

    private double smelted(ItemStack stack) {
        AspectList list = AspectIndexAccess.of(stack);
        return stack.getCount() * (SMELTER * essentia(list) + (1 - SMELTER) * list.totalAmount() * flux);
    }

    private double dissolved(ItemStack stack) {
        return stack.getCount() * AspectIndexAccess.of(stack).totalAmount() * flux;
    }

    /** The most one point can bring: burned as it is, or split by a Centrifuge into one of its two parts at random, as far down as pays. */
    private static double worth(IAspect aspect, ResourceLocation id, double flux) {
        var value = ATDataTables.aspectValue(id);
        double split = 0;
        for (Holder<IAspect> part : aspect.components()) split += worth(part.value(), part.unwrapKey().orElseThrow().location(), flux) / aspect.components().size();
        return Math.max(value.source() + value.flux() * flux, split);
    }

    /** The most Source one point of flux can bring: burned by an Aurelian Sourcelink, or taken as Vitium and piped or split. */
    private static double bestFlux(ServerLevel level) {
        ResourceLocation id = TTAspects.VITIUM.location();
        IAspect vitium = level.registryAccess().registryOrThrow(IAspect.REGISTRY_KEY).getOrThrow(TTAspects.VITIUM);
        double burned = ATConfig.AURELIAN_SOURCE_PER_FLUX.get(), best = burned;
        for (int i = 0; i < 20; i++) best = Math.max(burned, worth(vitium, id, best) / CritterJarBehaviors.FLUX_PER_VITIUM);
        return best;
    }

    private SourceRecipeSelfTest(ServerLevel level) {
        flux = bestFlux(level);
    }
}
