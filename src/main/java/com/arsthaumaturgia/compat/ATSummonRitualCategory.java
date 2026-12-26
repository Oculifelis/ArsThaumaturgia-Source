package com.arsthaumaturgia.compat;

import com.arsthaumaturgia.ArsThaumaturgia;
import com.hollingsworth.arsnouveau.ArsNouveau;
import com.hollingsworth.arsnouveau.api.registry.RitualRegistry;
import com.hollingsworth.arsnouveau.common.crafting.recipes.SummonRitualRecipe;
import com.hollingsworth.arsnouveau.common.lib.RitualLib;
import com.hollingsworth.arsnouveau.setup.registry.BlockRegistry;
import com.hollingsworth.arsnouveau.setup.registry.RecipeRegistry;
import mezz.jei.api.gui.builder.IRecipeLayoutBuilder;
import mezz.jei.api.gui.placement.HorizontalAlignment;
import mezz.jei.api.gui.placement.VerticalAlignment;
import mezz.jei.api.gui.widgets.IRecipeExtrasBuilder;
import mezz.jei.api.helpers.IGuiHelper;
import mezz.jei.api.recipe.IFocusGroup;
import mezz.jei.api.recipe.RecipeType;
import mezz.jei.api.recipe.category.AbstractRecipeCategory;
import net.minecraft.client.Minecraft;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.SpawnEggItem;
import net.minecraft.world.item.crafting.RecipeHolder;

import java.util.List;

/**
 * The Summon Animals ritual recipes that carry their own mob list: the tablet, the item to add and the chance of each mob.
 * Ars Nouveau has no JEI page for these.
 */
final class ATSummonRitualCategory extends AbstractRecipeCategory<RecipeHolder<SummonRitualRecipe>> {
    static final RecipeType<RecipeHolder<SummonRitualRecipe>> TYPE =
            RecipeType.createRecipeHolderType(ArsThaumaturgia.id("summon_ritual"));
    private static final int WIDTH = 160;
    private static final int TOP = 24;
    private static final int ROW = 18;

    ATSummonRitualCategory(IGuiHelper gui, int rows) {
        super(TYPE, Component.translatable("jei.ars_thaumaturgia.summon_ritual"),
                gui.createDrawableItemStack(tablet()), WIDTH, TOP + ROW * Math.max(1, rows));
    }

    static ItemStack tablet() {
        var tablet = RitualRegistry.getRitualItemMap().get(ArsNouveau.prefix(RitualLib.ANIMAL_SUMMON));
        return tablet == null ? new ItemStack(BlockRegistry.RITUAL_BLOCK.get()) : new ItemStack(tablet);
    }

    static List<RecipeHolder<SummonRitualRecipe>> recipes() {
        var level = Minecraft.getInstance().level;
        if (level == null) return List.of();
        return level.getRecipeManager().getAllRecipesFor(RecipeRegistry.SUMMON_RITUAL_TYPE.get()).stream()
                .filter(r -> r.value().mobSource == SummonRitualRecipe.MobSource.MOB_LIST && !mobs(r).isEmpty()).toList();
    }

    /** The same mobs the ritual rolls among: only those that are installed. */
    static List<SummonRitualRecipe.WeightedMobType> mobs(RecipeHolder<SummonRitualRecipe> recipe) {
        return recipe.value().mobs.unwrap().stream().filter(m -> BuiltInRegistries.ENTITY_TYPE.containsKey(m.mob())).toList();
    }

    @Override
    public ResourceLocation getRegistryName(RecipeHolder<SummonRitualRecipe> recipe) {
        return recipe.id();
    }

    @Override
    public void setRecipe(IRecipeLayoutBuilder builder, RecipeHolder<SummonRitualRecipe> recipe, IFocusGroup focuses) {
        builder.addInputSlot(1, 3).setStandardSlotBackground().addItemStack(tablet());
        builder.addInputSlot(38, 3).setStandardSlotBackground().addIngredients(recipe.value().augment);
        int y = TOP + 1;
        for (var mob : mobs(recipe)) {
            SpawnEggItem egg = SpawnEggItem.byId(type(mob));
            if (egg != null) builder.addOutputSlot(1, y).setStandardSlotBackground().addItemStack(new ItemStack(egg));
            y += ROW;
        }
    }

    @Override
    public void createRecipeExtras(IRecipeExtrasBuilder builder, RecipeHolder<SummonRitualRecipe> recipe, IFocusGroup focuses) {
        builder.addRecipePlusSign().setPosition(21, 5);
        builder.addRecipeArrow().setPosition(59, 3);
        builder.addText(Component.translatable("jei.ars_thaumaturgia.summon_ritual.count", recipe.value().count), WIDTH - 86, 18)
                .setPosition(86, 3).setTextAlignment(VerticalAlignment.CENTER).setColor(0xFF404040);
        var mobs = mobs(recipe);
        int total = Math.max(1, mobs.stream().mapToInt(SummonRitualRecipe.WeightedMobType::weight).sum());
        int y = TOP;
        for (var mob : mobs) {
            builder.addText(type(mob).getDescription(), WIDTH - 54, ROW).setPosition(22, y)
                    .setTextAlignment(VerticalAlignment.CENTER).setColor(0xFF404040);
            builder.addText(Component.translatable("jei.ars_thaumaturgia.summon_ritual.chance", Math.round(mob.weight() * 100f / total)), 30, ROW)
                    .setPosition(WIDTH - 32, y).setTextAlignment(HorizontalAlignment.RIGHT)
                    .setTextAlignment(VerticalAlignment.CENTER).setColor(0xFF404040);
            y += ROW;
        }
    }

    private static EntityType<?> type(SummonRitualRecipe.WeightedMobType mob) {
        return BuiltInRegistries.ENTITY_TYPE.get(mob.mob());
    }
}
