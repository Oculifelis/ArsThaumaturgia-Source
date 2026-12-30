package com.arsthaumaturgia;

import com.arsthaumaturgia.block.AurelianSourcelinkBlockEntity;
import com.arsthaumaturgia.block.EssentiaSourcelinkBlockEntity;
import com.arsthaumaturgia.block.PrismaticVisCondenserBlockEntity;
import com.arsthaumaturgia.block.SourceScribingPrismBlockEntity;
import com.arsthaumaturgia.block.SourceStabilizerPylonBlockEntity;
import com.arsthaumaturgia.block.ThaumicSpellPrismBlockEntity;
import com.arsthaumaturgia.registry.ATRegistry;
import com.hollingsworth.arsnouveau.api.source.ISourceCap;
import com.hollingsworth.arsnouveau.common.block.tile.SourcelinkTile;
import com.hollingsworth.arsnouveau.common.items.data.BlockFillContents;
import com.hollingsworth.arsnouveau.setup.registry.BlockRegistry;
import com.hollingsworth.arsnouveau.setup.registry.CapabilityRegistry;
import com.leclowndu93150.thaumaturge.api.aspect.AspectIndexAccess;
import com.leclowndu93150.thaumaturge.api.aspect.AspectInstance;
import com.leclowndu93150.thaumaturge.api.aspect.AspectList;
import com.leclowndu93150.thaumaturge.api.aspect.IAspect;
import com.leclowndu93150.thaumaturge.api.aspect.TTAspects;
import com.leclowndu93150.thaumaturge.api.aura.AuraHelper;
import com.leclowndu93150.thaumaturge.content.crucible.BlockEntityCrucible;
import com.leclowndu93150.thaumaturge.content.recipe.crucible.CrucibleRecipe;
import com.leclowndu93150.thaumaturge.content.research.ResearchManager;
import com.leclowndu93150.thaumaturge.registry.TTBlocks;
import com.leclowndu93150.thaumaturge.registry.TTItems;
import com.leclowndu93150.thaumaturge.registry.TTRecipeTypes;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.Holder;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.material.Fluids;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.capabilities.Capabilities;
import net.neoforged.neoforge.fluids.FluidStack;
import net.neoforged.neoforge.fluids.capability.IFluidHandler;
import net.neoforged.neoforge.fluids.capability.templates.FluidTank;

import java.util.ArrayList;
import java.util.List;

/** Source machines placed in a running level and left to work. */
final class MachineFaultsSelfTest {
    private final CritterFaultsSelfTest t;

    MachineFaultsSelfTest(CritterFaultsSelfTest t) {
        this.t = t;
    }

    void all() {
        t.scene("labelled jar, tube, Essentia Sourcelink", () -> labelled(true));
        t.scene("labelled jar, tube, Spell Prism", () -> labelled(false));
        t.scene("full Essentia Sourcelink on a shared tube line", this::sharedLine);
        t.scene("machines on three part-full jars", this::threeJars);
        t.scene("ten Aurelian links beside a crucible, wasteful craft", () -> crucible(true));
        t.scene("ten Aurelian links beside a crucible, nuggets for nuggets", () -> crucible(false));
        t.scene("Volcanic Sourcelink with an urn", this::urn);
        t.scene("machines broken and placed keep their Source", this::storedSource);
    }

    /** Every machine that holds Source keeps it on its item, and an empty one drops a plain item that stacks. */
    private void storedSource() {
        for (String id : List.of("aurelian_sourcelink", "essentia_sourcelink", "umbral_sourcelink", "prismatic_vis_condenser",
                "hex_prismatic_vis_condenser", "source_scribing_prism", "source_stabilizer_pylon")) {
            var found = BuiltInRegistries.BLOCK.getOptional(ArsThaumaturgia.id(id));
            if (found.isEmpty()) continue;
            Block block = found.get();
            BlockPos pos = t.at.offset(-3, 0, 0);
            t.put(pos, block.defaultBlockState());
            var empty = Block.getDrops(t.level.getBlockState(pos), t.level, pos, t.level.getBlockEntity(pos));
            t.check(empty.size() == 1 && ItemStack.isSameItemSameComponents(empty.getFirst(), new ItemStack(block)), "An empty " + id + " dropped " + empty);
            ISourceCap cap = source(pos);
            if (!t.check(cap != null, id + " holds no Source")) continue;
            cap.setSource(150);
            var drops = Block.getDrops(t.level.getBlockState(pos), t.level, pos, t.level.getBlockEntity(pos));
            t.put(pos, Blocks.AIR.defaultBlockState());
            if (!t.check(drops.size() == 1 && BlockFillContents.get(drops.getFirst()) == 150, id + " with 150 Source dropped " + drops)) continue;
            t.use(pos.below(), drops.getFirst());
            cap = source(pos);
            t.check(cap != null && cap.getSource() == 150, id + " placed again holds " + (cap == null ? "nothing" : cap.getSource()) + ", not 150 Source");
            t.put(pos, Blocks.AIR.defaultBlockState());
        }
    }

    private ISourceCap source(BlockPos pos) {
        return t.level.getCapability(CapabilityRegistry.SOURCE_CAPABILITY, pos, null);
    }

    private Holder<IAspect> aspect(ResourceKey<IAspect> key) {
        return t.level.registryAccess().registryOrThrow(IAspect.REGISTRY_KEY).getHolderOrThrow(key);
    }

    private void labelled(boolean link) {
        BlockPos jar = t.at.offset(-3, 0, 0), tube = jar.above(), end = tube.above();
        t.put(jar, TTBlocks.JAR_NORMAL.get().defaultBlockState());
        t.storage(jar).insert(aspect(TTAspects.IGNIS), 20, false);
        t.use(jar, new ItemStack(TTItems.LABEL.get()));
        var be = (com.leclowndu93150.thaumaturge.content.essentia.jar.AbstractBlockEntityJar) t.level.getBlockEntity(jar);
        if (!t.check(be.aspectFilterKey() != null, "The jar did not take its label")) return;
        t.put(tube, TTBlocks.TUBE.get().defaultBlockState());
        t.put(end, (link ? ATRegistry.ESSENTIA_SOURCELINK.get() : ATRegistry.THAUMIC_SPELL_PRISM.get()).defaultBlockState());
        t.ticks(600);
        int left = be.amount();
        t.check(left <= 4, "The labelled jar still holds " + left + " of 20 Ignis after 30 seconds");
        if (link) t.check(((EssentiaSourcelinkBlockEntity) t.level.getBlockEntity(end)).getSource() > 0, "The Essentia Sourcelink made no Source");
        else t.check(((ThaumicSpellPrismBlockEntity) t.level.getBlockEntity(end)).getStoredAmount() >= 14, "The Spell Prism holds "
                + ((ThaumicSpellPrismBlockEntity) t.level.getBlockEntity(end)).getStoredAmount() + " Ignis");
    }

    /** An alembic feeds a nearly full link and an essentia jar through two tubes. */
    private void sharedLine() {
        BlockPos link = t.at.offset(-2, 0, 0), near = link.west(), far = near.west(), alembic = far.west(), jar = far.below();
        ISourceCap store = t.sourceJar(link.offset(0, 0, 3), 10000);
        t.put(link, ATRegistry.ESSENTIA_SOURCELINK.get().defaultBlockState());
        var be = (EssentiaSourcelinkBlockEntity) t.level.getBlockEntity(link);
        be.getSourceStorage().receiveSource(1180, false);
        t.put(jar, TTBlocks.JAR_NORMAL.get().defaultBlockState());
        t.put(near, TTBlocks.TUBE.get().defaultBlockState());
        t.put(far, TTBlocks.TUBE.get().defaultBlockState());
        t.put(alembic, TTBlocks.ALEMBIC.get().defaultBlockState());
        var still = (com.leclowndu93150.thaumaturge.content.essentia.smeltery.BlockEntityAlembic) t.level.getBlockEntity(alembic);
        var full = (com.leclowndu93150.thaumaturge.content.essentia.jar.AbstractBlockEntityJar) t.level.getBlockEntity(jar);
        still.setAspects(AspectList.of(new AspectInstance(aspect(TTAspects.PRAECANTATIO), 10)));
        t.until(800, () -> full.amount() == 10);
        t.check(full.amount() == 10 && still.amount() == 0, "Behind a full Sourcelink the jar got " + full.amount() + " of 10 Praecantatio, the alembic kept " + still.amount());
        t.check(be.getSource() == 1180 && store.getSource() == 10000, "The full Sourcelink went from 1180 to " + be.getSource() + " Source");
        t.check(be.getSuctionAmount(Direction.WEST) == 0, "The full Sourcelink still pulls with " + be.getSuctionAmount(Direction.WEST));
        store.extractSource(2000, false);
        t.ticks(20);
        t.check(be.getSuctionAmount(Direction.WEST) > 0, "The Sourcelink did not start again when its Source went down");
        still.setAspects(AspectList.of(new AspectInstance(aspect(TTAspects.PRAECANTATIO), 5)));
        int want = 8000 + 1180 + 5 * 26;
        t.until(600, () -> be.getSource() + store.getSource() == want);
        t.check(be.getSource() + store.getSource() == want, "5 Praecantatio made " + (be.getSource() + store.getSource() - 9180) + " Source, wanted 130");
    }

    private void threeJars() {
        BlockPos spot = t.at.offset(-4, 0, 0);
        List<ISourceCap> jars = new ArrayList<>();
        for (int i = -1; i <= 1; i++) jars.add(t.sourceJar(spot.offset(3, 0, i * 2), 150));
        t.put(spot, ATRegistry.PRISMATIC_VIS_CONDENSER.get().defaultBlockState());
        t.ticks(60);
        int got = ((PrismaticVisCondenserBlockEntity) t.level.getBlockEntity(spot)).getSource();
        t.check(got == 450 && jars.stream().allMatch(j -> j.getSource() == 0), "The Vis Condenser took " + got + " of 450 Source in three jars");
        t.put(spot, Blocks.AIR.defaultBlockState());
        for (ISourceCap j : jars) j.receiveSource(100, false);
        t.put(spot, ATRegistry.SOURCE_STABILIZER_PYLON.get().defaultBlockState());
        t.ticks(80);
        got = ((SourceStabilizerPylonBlockEntity) t.level.getBlockEntity(spot)).getSource();
        t.check(got == 300, "The Stabilizer Pylon took " + got + " of 300 Source in three jars");
        t.put(spot, Blocks.AIR.defaultBlockState());
        for (ISourceCap j : jars) j.receiveSource(70, false);
        t.put(spot, ATRegistry.SOURCE_SCRIBING_PRISM.get().defaultBlockState());
        t.ticks(80);
        got = ((SourceScribingPrismBlockEntity) t.level.getBlockEntity(spot)).getSource();
        t.check(got == 210, "The Scribing Prism took " + got + " of 210 Source in three jars");
    }

    /** Empties the air around the machines so the links have only the craft to live on. */
    private void clearAura() {
        for (int x = -1; x <= 1; x++) for (int z = -1; z <= 1; z++) {
            BlockPos p = t.at.offset(x * 16, 0, z * 16);
            AuraHelper.drainVis(t.level, p, 100000f, false);
            AuraHelper.drainFlux(t.level, p, 100000f, false);
        }
    }

    private void crucible(boolean wasteful) throws Exception {
        ResearchManager.complete(t.player, ResourceLocation.parse("thaumaturge:metal_purification"));
        BlockPos pot = t.at.offset(-4, 1, 0);
        t.put(pot.below(), Blocks.MAGMA_BLOCK.defaultBlockState());
        t.put(pot, TTBlocks.CRUCIBLE.get().defaultBlockState());
        t.use(pot, new ItemStack(Items.WATER_BUCKET));
        var crucible = (BlockEntityCrucible) t.level.getBlockEntity(pot);
        t.check(t.until(600, () -> crucible.getHeat() >= 180), "The crucible never boiled");
        List<BlockPos> links = new ArrayList<>();
        for (int i = 0; i < 10; i++) {
            BlockPos p = pot.offset(i % 5 - 2, -1, i < 5 ? -3 : 3);
            links.add(p);
            t.put(p, ATRegistry.AURELIAN_SOURCELINK.get().defaultBlockState());
        }
        ItemStack catalyst = new ItemStack(Items.IRON_NUGGET), result = new ItemStack(Items.IRON_NUGGET, 3);
        int lost = 0;
        if (wasteful) {
            CrucibleRecipe best = null;
            for (var holder : t.level.getRecipeManager().getAllRecipesFor(TTRecipeTypes.CRUCIBLE.get())) {
                CrucibleRecipe r = holder.value();
                if (r.catalyst().getItems().length != 1) continue;
                int now = r.aspects().totalAmount() + points(r.catalyst().getItems()[0].copyWithCount(1)) - points(r.rawResult());
                if (now > lost) {
                    lost = now;
                    best = r;
                }
            }
            best.researchGate().ifPresent(gate -> ResearchManager.complete(t.player, gate.entry()));
            catalyst = best.catalyst().getItems()[0].copyWithCount(1);
            result = best.rawResult();
            fill(crucible, best);
        } else {
            // What this craft needs differs between Thaumaturge versions, so read it from the recipe.
            var nuggets = (CrucibleRecipe) t.level.getRecipeManager()
                    .byKey(ResourceLocation.parse("thaumaturge:crucible/iron_nugget_transmutation")).orElseThrow().value();
            lost = Math.max(0, nuggets.aspects().totalAmount() + points(catalyst) - points(result));
            fill(crucible, nuggets);
        }
        clearAura();
        int before = sum(links);
        toss(pot, catalyst);
        ItemStack want = result;
        boolean made = t.until(60, () -> t.lying(s -> ItemStack.isSameItem(s, want)) >= want.getCount());
        t.check(made, "Nothing came out for " + catalyst + ", heat " + crucible.getHeat());
        int paid = sum(links) - before, fed = 0;
        for (BlockPos p : links) if (((AurelianSourcelinkBlockEntity) t.level.getBlockEntity(p)).getSource() > 10) fed++;
        ArsThaumaturgia.LOGGER.info("SELFTEST scene crucible craft of {} lost {} points and paid {} Source to {} of ten links", want, lost, paid, fed);
        int most = Math.min(120, lost * 4);
        t.check(paid <= most + 12 && (lost == 0 || paid >= most), "A craft that lost " + lost + " points paid " + paid + " Source to ten links, wanted " + most);
        if (wasteful) t.check(fed == 1, "The craft fed " + fed + " links");
    }

    private static void fill(BlockEntityCrucible crucible, CrucibleRecipe recipe) throws Exception {
        var held = BlockEntityCrucible.class.getDeclaredField("aspects");
        held.setAccessible(true);
        held.set(crucible, recipe.aspects());
    }

    private static int points(ItemStack stack) {
        return stack.isEmpty() ? 0 : AspectIndexAccess.of(stack).totalAmount() * stack.getCount();
    }

    private void toss(BlockPos pot, ItemStack stack) {
        ItemEntity item = t.drop(stack, Vec3.atCenterOf(pot));
        item.setThrower(t.player);
    }

    private int sum(List<BlockPos> links) {
        int n = 0;
        for (BlockPos p : links) n += ((AurelianSourcelinkBlockEntity) t.level.getBlockEntity(p)).getSource();
        return n;
    }

    private void urn() {
        Block block = BuiltInRegistries.BLOCK.get(ResourceLocation.parse("thaumaturgicexploration:everburn_urn"));
        if (block == Blocks.AIR) {
            ArsThaumaturgia.LOGGER.info("SELFTEST scene urn skipped, Thaumaturgic Exploration is not loaded");
            return;
        }
        BlockPos link = t.at.offset(-4, 0, 0), urn = link.east();
        t.put(link, BlockRegistry.VOLCANIC_BLOCK.get().defaultBlockState());
        t.put(urn, block.defaultBlockState());
        var tank = (FluidTank) t.level.getCapability(Capabilities.FluidHandler.BLOCK, urn, Direction.UP);
        AuraHelper.addVis(t.level, urn, 50f);
        t.until(60, () -> tank.getFluidAmount() > 0);
        int fill = tank.getFluidAmount();
        t.check(fill == 40, "One vis filled the urn with " + fill + " mB, wanted 40");
        // Isolate the link from the urn's own 10-tick refill. Even an emptied chunk regains Vis.
        t.until(100, () -> t.level.getGameTime() % 100 == Math.floorMod(link.hashCode(), 100));
        var volcanic = (SourcelinkTile) t.level.getBlockEntity(link);
        int had = volcanic.getSource();
        tank.setFluid(new FluidStack(Fluids.LAVA, 80));
        volcanic.tick();
        t.check(volcanic.getSource() - had == 50 && tank.getFluidAmount() == 40,
                "The first volcanic pulse must use 40 mB for 50 Source");
        volcanic.tick();
        volcanic.tick();
        int made = volcanic.getSource() - had;
        t.check(made == 100 && tank.getFluidAmount() == 0,
                "Three pulses on 80 mB made " + made + " Source and left " + tank.getFluidAmount() + " mB");
        tank.setFluid(new FluidStack(Fluids.LAVA, 39));
        volcanic.tick();
        t.check(volcanic.getSource() - had == 100 && tank.getFluidAmount() == 39,
                "Volcanic link consumed or credited a partial lava payment");
    }
}
