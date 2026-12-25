package com.arsthaumaturgia;

import com.arsthaumaturgia.block.AurelianSourcelinkBlockEntity;
import com.arsthaumaturgia.block.SourceStabilizerPylonBlockEntity;
import com.arsthaumaturgia.data.ATDataTables;
import com.arsthaumaturgia.registry.ATRegistry;
import com.hollingsworth.arsnouveau.api.spell.Spell;
import com.hollingsworth.arsnouveau.common.block.tile.SourceJarTile;
import com.hollingsworth.arsnouveau.common.spell.effect.EffectHarm;
import com.hollingsworth.arsnouveau.common.spell.method.MethodTouch;
import com.leclowndu93150.thaumaturge.api.aspect.AspectIndexAccess;
import com.leclowndu93150.thaumaturge.api.aspect.AspectInstance;
import com.leclowndu93150.thaumaturge.api.aspect.IAspectContainer;
import com.leclowndu93150.thaumaturge.content.infusion.BlockEntityInfusionMatrix;
import com.leclowndu93150.thaumaturge.content.infusion.BlockEntityPedestal;
import com.leclowndu93150.thaumaturge.content.infusion.InfusionRecipe;
import com.leclowndu93150.thaumaturge.content.wands.WandParts;
import com.leclowndu93150.thaumaturge.content.wands.WandVisHelper;
import com.leclowndu93150.thaumaturge.registry.TTBlocks;
import com.leclowndu93150.thaumaturge.registry.TTDataComponents;
import com.leclowndu93150.thaumaturge.registry.TTItems;
import com.leclowndu93150.thaumaturge.registry.TTRecipeTypes;
import com.leclowndu93150.thaumaturge.registry.TTWandParts;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.MinecraftServer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.crafting.Ingredient;
import net.minecraft.world.item.crafting.RecipeHolder;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;
import net.neoforged.fml.ModList;

import java.lang.reflect.Field;
import java.util.ArrayList;
import java.util.List;

/** Real infusions on a built altar, started with a wand: their Source, the bursts they give and the pylons beside them. */
final class AltarSelfTest extends WorkshopStage {
    private static final int[][] PEDESTALS = {{4, 0}, {-4, 0}, {0, 4}, {0, -4}, {3, 3}, {-3, -3}, {3, -3}, {-3, 3}, {5, 2}, {-5, -2}};

    private final Field stability;
    private final List<IAspectContainer> jars = new ArrayList<>();
    private BlockEntityInfusionMatrix matrix;

    private AltarSelfTest(MinecraftServer server, List<String> failures) throws Exception {
        super(server, failures);
        stability = BlockEntityInfusionMatrix.class.getDeclaredField("stability");
        stability.setAccessible(true);
    }

    static void run(MinecraftServer server, List<String> failures) {
        try {
            new AltarSelfTest(server, failures).all();
        } catch (Exception e) {
            failures.add("AltarSelfTest: " + e);
        }
    }

    @Override
    protected void scenes() {
        scene("every infusion that takes Source", this::everyInfusion);
        scene("an infusion short of Source, then reloaded", this::shortOfSource);
        scene("a matrix broken in the middle of an infusion", this::brokenMatrix);
        scene("infusion bursts", this::bursts);
        scene("Stabilizer Pylons on a wild infusion", this::pylons);
        scene("the Archmage Source Focus keeps its spell", this::archmageSpell);
    }

    // --- the altar ---

    /** A matrix over a pedestal, on Eldritch pillars and speed stones so a craft cycle runs every tick. */
    private void build() {
        put(at, TTBlocks.PEDESTAL_ARCANE.get());
        for (int x = -1; x <= 1; x += 2) for (int z = -1; z <= 1; z += 2) {
            put(at.offset(x, -1, z), TTBlocks.MATRIX_SPEED.get());
            put(at.offset(x, 0, z), TTBlocks.PILLAR_ELDRITCH.get());
        }
        for (int[] p : PEDESTALS) put(at.offset(p[0], 0, p[1]), TTBlocks.PEDESTAL_ARCANE.get());
        put(at.above(2), TTBlocks.INFUSION_MATRIX.get());
        matrix = be(at.above(2));
        player.setHealth(player.getMaxHealth());
        stand(player, at.offset(0, 0, 7));
        wand();
        check(matrix.isActive(), "the wand did not wake the matrix");
    }

    private void wand() {
        ItemStack wand = new ItemStack(TTItems.WAND.get());
        wand.set(TTDataComponents.WAND_PARTS.get(), new WandParts(TTWandParts.CAP_VOID.get(), TTWandParts.ROD_SILVERWOOD.get(), false));
        WandVisHelper.fill(wand);
        player.setItemInHand(InteractionHand.MAIN_HAND, wand);
        BlockPos pos = matrix.getBlockPos();
        player.gameMode.useItemOn(player, level, wand, InteractionHand.MAIN_HAND, new BlockHitResult(Vec3.atCenterOf(pos), Direction.SOUTH, pos, false));
    }

    private static ItemStack one(Ingredient ingredient) {
        return ingredient.getItems()[0].copyWithCount(1);
    }

    private BlockEntityPedestal pedestal(int[] spot) {
        return be(at.offset(spot[0], 0, spot[1]));
    }

    /** Lays out a recipe with enough essentia for it, and starts it. */
    private void start(InfusionRecipe recipe) {
        start(recipe, one(recipe.catalyst()));
    }

    private void start(InfusionRecipe recipe, ItemStack catalyst) {
        this.<BlockEntityPedestal>be(at).setItem(catalyst);
        for (int i = 0; i < PEDESTALS.length; i++) {
            pedestal(PEDESTALS[i]).setItem(i < recipe.components().size() ? one(recipe.components().get(i)) : ItemStack.EMPTY);
        }
        jars.clear();
        for (int i = 0; i < 6; i++) put(at.offset(-5 + i * 2, 0, -7), Blocks.AIR);
        int i = 0;
        for (AspectInstance need : recipe.aspects().entries()) {
            jars.add(essentiaJar(at.offset(-5 + i++ * 2, 0, -7), need.aspect().getKey().location().getPath(), 200));
        }
        calm(25);
        wand();
        check(matrix.isCrafting(), "the wand did not start the infusion");
    }

    private int essentiaLeft() {
        return jars.stream().mapToInt(j -> j.getAspects().totalAmount()).sum();
    }

    private void calm(float value) {
        try {
            stability.setFloat(matrix, value);
        } catch (IllegalAccessException e) {
            throw new IllegalStateException(e);
        }
    }

    /** Runs the craft to its end on a calm altar. */
    private boolean finish(int max) {
        return until(max, () -> {
            calm(25);
            return !matrix.isCrafting();
        });
    }

    private List<RecipeHolder<InfusionRecipe>> recipes() {
        return level.getRecipeManager().getAllRecipesFor(TTRecipeTypes.INFUSION.get());
    }

    private InfusionRecipe recipe(String path) {
        return recipes().stream().filter(r -> r.id().equals(ArsThaumaturgia.id("infusion/" + path))).findFirst().orElseThrow().value();
    }

    private static int points(ItemStack stack) {
        return stack.isEmpty() ? 0 : AspectIndexAccess.of(stack).totalAmount() * stack.getCount();
    }

    // --- Source ---

    private void everyInfusion() {
        build();
        SourceJarTile first = sourceJar(at.offset(7, 0, -2), 0), second = sourceJar(at.offset(7, 0, 2), 0);
        int done = 0;
        for (var holder : recipes()) {
            if (!holder.id().getNamespace().equals(ArsThaumaturgia.MODID)) continue;
            String name = holder.id().getPath();
            int cost = ATDataTables.infusionSourceCost(holder.id());
            check(cost > 0, name + " asks for no Source");
            first.setSource(10000);
            second.setSource(10000);
            InfusionRecipe recipe = holder.value();
            start(recipe);
            check(finish(600), name + " never finished");
            ItemStack made = this.<BlockEntityPedestal>be(at).getItem();
            check(ItemStack.matches(made, recipe.resultItem()), name + " made " + made + ", wanted " + recipe.resultItem());
            int took = 20000 - first.getSource() - second.getSource();
            check(took == cost, name + " took " + took + " Source, wanted " + cost);
            for (int i = 0; i < recipe.components().size(); i++) {
                ItemStack left = pedestal(PEDESTALS[i]).getItem();
                check(left.isEmpty() || one(recipe.components().get(i)).hasCraftingRemainingItem(), name + " left " + left + " on a pedestal");
            }
            done++;
        }
        int wanted = ModList.get().isLoaded("thaumaturgicbases") ? 18 : 14;
        check(done == wanted, done + " infusions take Source, wanted " + wanted);
    }

    private void archmageSpell() {
        build();
        sourceJar(at.offset(7, 0, -2), 10000);
        sourceJar(at.offset(7, 0, 2), 10000);
        Spell spell = new Spell(MethodTouch.INSTANCE, EffectHarm.INSTANCE);
        ItemStack adept = new ItemStack(ATRegistry.SOURCE_FOCUS_ADEPT.get());
        adept.set(ATRegistry.BOUND_ARS_SPELL.get(), spell);
        start(recipe("source_focus_archmage"), adept);
        check(finish(600), "the infusion never finished");
        ItemStack made = this.<BlockEntityPedestal>be(at).getItem();
        check(made.is(ATRegistry.SOURCE_FOCUS_ARCHMAGE.get()), "the infusion made " + made);
        check(spell.equals(made.get(ATRegistry.BOUND_ARS_SPELL.get())), "the Archmage Source Focus holds " + made.get(ATRegistry.BOUND_ARS_SPELL.get()));
    }

    private void shortOfSource() {
        build();
        SourceJarTile jar = sourceJar(at.offset(7, 0, 0), 1050);
        InfusionRecipe recipe = recipe("wand_rod_sourcewood");
        start(recipe);
        // 2,500 Source in chunks of 125: eight fit in 1,050.
        finish(60);
        check(matrix.isCrafting() && jar.getSource() == 50, "with 1,050 Source the craft " + (matrix.isCrafting() ? "goes on" : "ended") + " and left " + jar.getSource());
        int essentia = essentiaLeft();
        calm(20);
        tick(10);
        check(essentiaLeft() == essentia, "a craft with no Source still used " + (essentia - essentiaLeft()) + " essentia");
        check(matrix.stability() < 20, "waiting for Source cost no stability");
        check(ItemStack.matches(this.<BlockEntityPedestal>be(at).getItem(), one(recipe.catalyst())), "the waiting craft changed its catalyst");

        matrix = reload(matrix.getBlockPos());
        check(matrix.isCrafting(), "a reload ended the infusion");
        jar.setSource(5000);
        check(finish(600), "the infusion did not go on once there was Source");
        check(5000 - jar.getSource() == 1500, "after the reload it took " + (5000 - jar.getSource()) + " Source, wanted the 1,500 still owed");
        check(ItemStack.matches(this.<BlockEntityPedestal>be(at).getItem(), recipe.resultItem()), "it made " + this.<BlockEntityPedestal>be(at).getItem());
    }

    private void brokenMatrix() {
        build();
        SourceJarTile jar = sourceJar(at.offset(7, 0, 0), 10000);
        InfusionRecipe recipe = recipe("wand_rod_sourcewood");
        start(recipe);
        finish(10);
        int source = jar.getSource(), essentia = essentiaLeft();
        check(source < 10000 && source > 7500, "ten ticks took " + (10000 - source) + " Source");
        mine(matrix.getBlockPos(), id("minecraft:iron_pickaxe").stack());
        tick(20);
        check(jar.getSource() == source && essentiaLeft() == essentia, "a broken matrix went on drawing");
        check(ItemStack.matches(this.<BlockEntityPedestal>be(at).getItem(), one(recipe.catalyst())), "the catalyst became " + this.<BlockEntityPedestal>be(at).getItem());
        for (int i = 0; i < recipe.components().size(); i++) check(!pedestal(PEDESTALS[i]).getItem().isEmpty(), "a broken matrix ate a component");
        // The same altar starts again from the full price.
        put(at.above(2), TTBlocks.INFUSION_MATRIX.get());
        matrix = be(at.above(2));
        wand();
        jar.setSource(10000);
        start(recipe);
        check(finish(600) && jar.getSource() == 7500, "the second try took " + (10000 - jar.getSource()) + " Source, wanted 2,500");
    }

    // --- bursts ---

    /** Points an infusion loses here, before the essentia is really drawn. */
    private static int lost(InfusionRecipe recipe) {
        int n = recipe.aspects().entries().stream().mapToInt(a -> (int) (a.amount() * 1.09f)).sum();
        for (Ingredient c : recipe.components()) n += points(one(c));
        return n + points(one(recipe.catalyst())) - points(recipe.resultItem());
    }

    private void bursts() {
        build();
        BlockPos near = at.offset(-6, 0, 1), far = at.offset(6, 0, 1);
        InfusionRecipe small = null, big = null;
        for (var holder : recipes()) {
            InfusionRecipe r = holder.value();
            if (ATDataTables.infusionSourceCost(holder.id()) > 0 || r.components().size() > PEDESTALS.length || r.aspects().size() > 6) continue;
            if (r.catalyst().getItems().length != 1 || r.components().stream().anyMatch(c -> c.getItems().length != 1 || one(c).hasCraftingRemainingItem())) continue;
            if (points(r.resultItem()) == 0) continue;
            int lost = lost(r);
            if (small == null && lost > 5 && lost < 80) small = r;
            if (big == null && lost > 100) big = r;
        }
        check(big != null, "no infusion loses more than 100 aspect points");
        for (InfusionRecipe r : new InfusionRecipe[] {small, big}) {
            if (r == null) continue;
            put(near, Blocks.AIR);
            put(far, Blocks.AIR);
            put(near, ATRegistry.AURELIAN_SOURCELINK.get());
            put(far, ATRegistry.AURELIAN_SOURCELINK.get());
            // One step nearer than the other link.
            BlockPos closest = at.offset(-5, 0, 0);
            put(closest, ATRegistry.AURELIAN_SOURCELINK.get());
            AurelianSourcelinkBlockEntity paid = be(closest), other = be(near), third = be(far);
            start(r);
            int essentia = essentiaLeft();
            boolean done = until(800, () -> {
                calm(25);
                setAura(0, 0);
                return !matrix.isCrafting();
            });
            ItemStack made = this.<BlockEntityPedestal>be(at).getItem();
            if (!check(done && ItemStack.isSameItem(made, r.resultItem()), "the infusion of " + r.resultItem() + " ended with " + made)) continue;
            int points = essentia - essentiaLeft() + points(one(r.catalyst())) - points(made);
            for (Ingredient c : r.components()) points += points(one(c));
            int wanted = Math.min(350, points * 4);
            log("infusion of {} lost {} points and paid {} Source", made, points, paid.getSource());
            check(paid.getSource() == wanted, "an infusion that lost " + points + " points paid " + paid.getSource() + " Source, wanted " + wanted);
            check(other.getSource() == 0 && third.getSource() == 0, "links farther off got " + other.getSource() + " and " + third.getSource() + " Source");
            put(closest, Blocks.AIR);
        }
    }

    // --- pylons ---

    /** Runs a stalled craft at its worst until a surge comes. False when none came. */
    private boolean surge(int max) {
        calm(-100);
        return until(max, () -> {
            boolean came = matrix.stability() > -97;
            if (!came) calm(-100);
            return came;
        });
    }

    private void pylons() {
        build();
        // No Source for it, so the craft waits and stays wild.
        start(recipe("staff_rod_sourcewood"));
        BlockPos west = at.offset(-7, 0, 1), east = at.offset(7, 0, -1);
        put(west, ATRegistry.SOURCE_STABILIZER_PYLON.get());
        put(east, ATRegistry.SOURCE_STABILIZER_PYLON.get());
        SourceStabilizerPylonBlockEntity a = be(west), b = be(east);
        a.getSourceStorage().setSource(2000);
        b.getSourceStorage().setSource(2000);
        for (int i = 1; i <= 6; i++) {
            if (!check(surge(600), "no surge in 600 ticks at the lowest stability")) return;
            check(a.getSource() == 2000 - 150 * i && b.getSource() == 2000 - 150 * i,
                    i + " surges left the pylons " + a.getSource() + " and " + b.getSource() + " of 2,000 Source, wanted 150 off each");
        }
        check(matrix.isCrafting() && !this.<BlockEntityPedestal>be(at).getItem().isEmpty(), "a surge the pylons took still hurt the craft");
        for (int i = 0; i < 6; i++) check(!pedestal(PEDESTALS[i]).getItem().isEmpty(), "a surge the pylons took threw an item off");

        a = reload(west);
        check(a.getSource() == 1100, "a reload left " + a.getSource() + " of 1,100 Source");
        a.getSourceStorage().setSource(149);
        check(surge(600), "no surge in 600 ticks at the lowest stability");
        check(a.getSource() == 149 && b.getSource() == 1100, "a pylon with 149 Source made the pair pay " + (1249 - a.getSource() - b.getSource()));

        // A surge that gets through may do anything to the altar, so the lone pylon has a fresh one.
        put(west, Blocks.AIR);
        put(matrix.getBlockPos(), Blocks.AIR);
        build();
        start(recipe("staff_rod_sourcewood"));
        if (level.getBlockEntity(east) instanceof SourceStabilizerPylonBlockEntity alone) {
            int before = alone.getSource();
            check(surge(600), "no surge in 600 ticks at the lowest stability");
            check(alone.getSource() == before, "a lone pylon paid " + (before - alone.getSource()) + " Source");
        }
        put(matrix.getBlockPos(), Blocks.AIR);
        put(east, Blocks.AIR);
        put(east, ATRegistry.SOURCE_STABILIZER_PYLON.get());
        SourceStabilizerPylonBlockEntity filling = be(east);
        SourceJarTile jar = sourceJar(east.offset(0, 0, 4), 1000);
        tick(40);
        check(filling.getSource() == 500 && jar.getSource() == 500, "two seconds drew " + filling.getSource() + " Source, wanted 500");
    }
}
