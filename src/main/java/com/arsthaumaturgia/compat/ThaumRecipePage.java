package com.arsthaumaturgia.compat;

import com.arsthaumaturgia.infusion.InfusionSource;
import com.google.gson.JsonObject;
import com.hollingsworth.arsnouveau.api.documentation.DocAssets;
import com.hollingsworth.arsnouveau.api.documentation.DocClientUtils;
import com.hollingsworth.arsnouveau.api.documentation.SinglePageCtor;
import com.hollingsworth.arsnouveau.api.documentation.SinglePageWidget;
import com.hollingsworth.arsnouveau.api.documentation.export.DocExporter;
import com.hollingsworth.arsnouveau.client.gui.documentation.BaseDocScreen;
import com.hollingsworth.arsnouveau.setup.registry.Documentation;
import com.leclowndu93150.thaumaturge.api.aspect.AspectComponents;
import com.leclowndu93150.thaumaturge.api.aspect.AspectInstance;
import com.leclowndu93150.thaumaturge.api.aspect.AspectList;
import com.leclowndu93150.thaumaturge.api.recipe.IArcaneRecipe;
import com.leclowndu93150.thaumaturge.api.recipe.IInfusionRecipe;
import com.leclowndu93150.thaumaturge.client.render.aspect.AspectTagRenderer;
import com.leclowndu93150.thaumaturge.content.recipe.crucible.CrucibleRecipe;
import com.leclowndu93150.thaumaturge.content.recipe.workbench.ArcaneShapedCraftingRecipe;
import com.leclowndu93150.thaumaturge.content.taint.item.EssentiaCrystalFactory;
import java.util.List;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.crafting.Ingredient;
import net.minecraft.world.item.crafting.Recipe;
import net.minecraft.world.item.crafting.RecipeHolder;

/**
 * A Worn Notebook page for the Thaumaturge recipes Ars Nouveau has no page for: Arcane Workbench,
 * infusion and crucible.
 */
public final class ThaumRecipePage extends SinglePageWidget {
    private static final int TEXT = 0x3F2A1D;
    private static final int STRIDE = 18;
    private static final int RADIUS = 34;

    private final RecipeHolder<?> recipe;
    private AspectInstance hovered;

    private ThaumRecipePage(RecipeHolder<?> recipe, BaseDocScreen parent, int x, int y, int width, int height) {
        super(parent, x, y, width, height);
        this.recipe = recipe;
    }

    /** The pages that show a recipe, drawn by Ars where it can. Empty when the recipe is not loaded. */
    public static List<SinglePageCtor> pages(ResourceLocation id) {
        var level = Minecraft.getInstance().level;
        if (level == null) return List.of();
        RecipeHolder<?> holder = level.getRecipeManager().byKey(id).orElse(null);
        if (holder == null) return List.of();
        if (!draws(holder.value())) return Documentation.getRecipePages(id);
        return List.of((parent, x, y, width, height) -> new ThaumRecipePage(holder, parent, x, y, width, height));
    }

    private static boolean draws(Recipe<?> recipe) {
        return recipe instanceof IArcaneRecipe || recipe instanceof IInfusionRecipe || recipe instanceof CrucibleRecipe;
    }

    @Override
    protected void renderWidget(GuiGraphics graphics, int mouseX, int mouseY, float partialTick) {
        super.renderWidget(graphics, mouseX, mouseY, partialTick);
        hovered = null;
        if (recipe.value() instanceof IArcaneRecipe arcane) arcane(graphics, mouseX, mouseY, partialTick, arcane);
        else if (recipe.value() instanceof IInfusionRecipe infusion) infusion(graphics, mouseX, mouseY, partialTick, infusion);
        else if (recipe.value() instanceof CrucibleRecipe crucible) crucible(graphics, mouseX, mouseY, partialTick, crucible);
    }

    private void arcane(GuiGraphics graphics, int mouseX, int mouseY, float partialTick, IArcaneRecipe arcane) {
        header(graphics, "block.thaumaturge.arcane_workbench", mouseX, mouseY, partialTick);
        int gridX = getX() + 14;
        int gridY = getY() + 18;
        DocClientUtils.blit(graphics, DocAssets.CRAFTING_ENTRY_1, gridX, gridY);
        List<Ingredient> ingredients = arcane.getIngredients();
        int columns = arcane instanceof ArcaneShapedCraftingRecipe shaped ? shaped.getWidth() : 3;
        for (int i = 0; i < ingredients.size(); i++) {
            ingredient(graphics, gridX + 3 + i % columns * 21, gridY + 3 + i / columns * 21, mouseX, mouseY, ingredients.get(i));
        }
        stack(graphics, gridX + 86, gridY + 24, mouseX, mouseY, output(arcane));
        text(graphics, Component.translatable("ars_thaumaturgia.notebook.vis", arcane.visCost()), getX() + 14, getY() + 90);
        List<AspectInstance> crystals = arcane.crystalCost().entries();
        int left = getX() + (width - crystals.size() * STRIDE) / 2;
        for (int i = 0; i < crystals.size(); i++) {
            AspectInstance crystal = crystals.get(i);
            stack(graphics, left + i * STRIDE, getY() + 104, mouseX, mouseY, EssentiaCrystalFactory.of(crystal.aspect(), crystal.amount()));
        }
    }

    private void infusion(GuiGraphics graphics, int mouseX, int mouseY, float partialTick, IInfusionRecipe infusion) {
        header(graphics, "block.thaumaturge.infusion_matrix", mouseX, mouseY, partialTick);
        int centerX = getX() + width / 2;
        int centerY = getY() + 65;
        List<Ingredient> around = infusion.components();
        for (int i = 0; i < around.size(); i++) {
            double angle = Math.PI * 2 * i / around.size() - Math.PI / 2;
            framed(graphics, centerX + (int) Math.round(Math.cos(angle) * RADIUS) - 8,
                    centerY + (int) Math.round(Math.sin(angle) * RADIUS) - 8, mouseX, mouseY, around.get(i));
        }
        framed(graphics, centerX - 8, centerY - 8, mouseX, mouseY, infusion.catalyst());

        small(graphics, Component.translatable("ars_thaumaturgia.notebook.instability", infusion.instability()), getX() - 3, getY() + 16);
        int source = InfusionSource.usualCost(recipe.id());
        if (source > 0) {
            Component cost = Component.translatable("ars_thaumaturgia.notebook.source", String.format(java.util.Locale.ROOT, "%,d", source));
            small(graphics, cost, getX() + width - 6 - (int) (font().width(cost) * 0.7F), getY() + 16);
        }

        frame(graphics, getX() + 3, getY() + 119);
        stack(graphics, getX() + 3, getY() + 119, mouseX, mouseY, infusion.resultItem());
        aspects(graphics, getX() + 28, getY() + 111, mouseX, mouseY, infusion.aspects(), 5);
    }

    private void crucible(GuiGraphics graphics, int mouseX, int mouseY, float partialTick, CrucibleRecipe crucible) {
        header(graphics, "block.thaumaturge.crucible", mouseX, mouseY, partialTick);
        int middle = getX() + width / 2;
        framed(graphics, middle - 38, getY() + 34, mouseX, mouseY, crucible.catalyst());
        text(graphics, Component.literal(">"), middle - 2, getY() + 38);
        frame(graphics, middle + 22, getY() + 34);
        stack(graphics, middle + 22, getY() + 34, mouseX, mouseY, output(crucible));
        int perRow = Math.min(5, Math.max(1, crucible.aspects().entries().size()));
        aspects(graphics, middle - perRow * STRIDE / 2, getY() + 68, mouseX, mouseY, crucible.aspects(), perRow);
    }

    private void header(GuiGraphics graphics, String key, int mouseX, int mouseY, float partialTick) {
        DocClientUtils.drawHeader(Component.translatable(key), graphics, getX(), getY(), width, mouseX, mouseY, partialTick);
    }

    private static ItemStack output(Recipe<?> recipe) {
        if (recipe instanceof IInfusionRecipe infusion) return infusion.resultItem();
        return recipe.getResultItem(Minecraft.getInstance().level.registryAccess());
    }

    private void framed(GuiGraphics graphics, int x, int y, int mouseX, int mouseY, Ingredient ingredient) {
        frame(graphics, x, y);
        ingredient(graphics, x, y, mouseX, mouseY, ingredient);
    }

    private static void frame(GuiGraphics graphics, int x, int y) {
        DocClientUtils.blit(graphics, DocAssets.PEDESTAL_FRAME, x - 3, y - 3);
    }

    private void ingredient(GuiGraphics graphics, int x, int y, int mouseX, int mouseY, Ingredient ingredient) {
        setTooltipIfHovered(DocClientUtils.renderIngredient(graphics, x, y, mouseX, mouseY, ingredient));
    }

    private void stack(GuiGraphics graphics, int x, int y, int mouseX, int mouseY, ItemStack stack) {
        setTooltipIfHovered(DocClientUtils.renderItemStack(graphics, x, y, mouseX, mouseY, stack));
    }

    private void aspects(GuiGraphics graphics, int x, int y, int mouseX, int mouseY, AspectList aspects, int perRow) {
        List<AspectInstance> entries = aspects.entries();
        for (int i = 0; i < entries.size(); i++) {
            AspectInstance entry = entries.get(i);
            int tagX = x + i % perRow * STRIDE;
            int tagY = y + i / perRow * STRIDE;
            AspectTagRenderer.render(graphics, font(), tagX, tagY, entry.aspect(), entry.amount());
            if (mouseX >= tagX && mouseX < tagX + 16 && mouseY >= tagY && mouseY < tagY + 16) hovered = entry;
        }
    }

    private static Font font() {
        return Minecraft.getInstance().font;
    }

    private static void text(GuiGraphics graphics, Component text, int x, int y) {
        graphics.drawString(font(), text, x, y, TEXT, false);
    }

    private static void small(GuiGraphics graphics, Component text, int x, int y) {
        DocClientUtils.drawStringScaled(graphics, text, x, y, TEXT, 0.7F, false);
    }

    @Override
    public void gatherTooltips(GuiGraphics graphics, int mouseX, int mouseY, List<Component> tooltip) {
        super.gatherTooltips(graphics, mouseX, mouseY, tooltip);
        if (hovered != null) {
            tooltip.add(AspectComponents.name(hovered.aspect()));
            tooltip.add(AspectComponents.description(hovered.aspect()));
        }
    }

    @Override
    public void addExportProperties(JsonObject object) {
        super.addExportProperties(object);
        object.addProperty(DocExporter.RECIPE_PROPERTY, recipe.id().toString());
    }
}
