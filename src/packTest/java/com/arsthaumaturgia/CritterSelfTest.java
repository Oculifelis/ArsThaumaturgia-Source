package com.arsthaumaturgia;

import net.minecraft.network.chat.Component;
import com.arsthaumaturgia.compat.ATAspectNames;
import com.leclowndu93150.thaumaturge.api.aspect.AspectComponents;
import com.leclowndu93150.thaumaturge.content.research.pool.AspectPools;
import com.mojang.authlib.GameProfile;
import net.neoforged.neoforge.common.util.FakePlayer;
import com.arsthaumaturgia.critter.BuddingVisCrystalBlock;
import com.arsthaumaturgia.critter.CritterEvents;
import com.arsthaumaturgia.critter.CritterJarBehaviors;
import com.arsthaumaturgia.critter.EssentiaCourierBehavior;
import com.arsthaumaturgia.critter.PraecantatioClusterBlock;
import com.arsthaumaturgia.critter.SourceFerrySealBehavior;
import com.arsthaumaturgia.critter.WixieCrucibleCapBlockEntity;
import com.arsthaumaturgia.data.ATCritterTables;
import com.arsthaumaturgia.registry.ATCritters;
import com.hollingsworth.arsnouveau.api.registry.JarBehaviorRegistry;
import com.hollingsworth.arsnouveau.api.registry.FamiliarRegistry;
import com.hollingsworth.arsnouveau.api.source.ISourceCap;
import com.hollingsworth.arsnouveau.common.entity.EntityWixie;
import com.hollingsworth.arsnouveau.common.entity.Starbuncle;
import com.hollingsworth.arsnouveau.setup.registry.BlockRegistry;
import com.hollingsworth.arsnouveau.setup.registry.CapabilityRegistry;
import com.hollingsworth.arsnouveau.setup.registry.ModEntities;
import com.leclowndu93150.thaumaturge.api.aspect.AspectInstance;
import com.leclowndu93150.thaumaturge.api.aspect.IAspect;
import com.leclowndu93150.thaumaturge.api.aspect.TTAspects;
import com.leclowndu93150.thaumaturge.api.essentia.EssentiaCapabilities;
import com.leclowndu93150.thaumaturge.api.essentia.IEssentiaStorage;
import com.leclowndu93150.thaumaturge.api.golems.GolemTrait;
import com.leclowndu93150.thaumaturge.api.golems.accessory.GolemAccessories;
import com.leclowndu93150.thaumaturge.api.golems.parts.GolemMaterial;
import com.leclowndu93150.thaumaturge.api.golems.seals.SealPos;
import com.leclowndu93150.thaumaturge.api.golems.seals.SealType;
import com.leclowndu93150.thaumaturge.api.golems.tasks.Task;
import com.leclowndu93150.thaumaturge.content.golem.seals.SealEntity;
import com.leclowndu93150.thaumaturge.content.crucible.BlockEntityCrucible;
import com.leclowndu93150.thaumaturge.content.golem.EntityThaumaturgeGolem;
import com.leclowndu93150.thaumaturge.content.golem.GolemProperties;
import com.leclowndu93150.thaumaturge.content.recipe.crucible.CrucibleRecipe;
import com.leclowndu93150.thaumaturge.registry.TTBlocks;
import com.leclowndu93150.thaumaturge.registry.TTEntities;
import com.leclowndu93150.thaumaturge.registry.TTRecipeTypes;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.Holder;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.Container;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.crafting.RecipeHolder;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.IntegerProperty;

import java.util.List;

/**
 * 0.3 checks: critter jars, budding crystals, sifting, courier, Wixie cap, golems and the Wisp familiar.
 */
final class CritterSelfTest {
    private CritterSelfTest() {}

    /** Clears the spot first so a reused test world starts from empty blocks. */
    private static void place(ServerLevel level, BlockPos pos, net.minecraft.world.level.block.state.BlockState state) {
        level.removeBlock(pos, false);
        level.setBlock(pos, state, 3);
    }

    static void run(MinecraftServer server, List<String> failures) {
        ServerLevel level = server.overworld();
        var aspects = level.registryAccess().registryOrThrow(IAspect.REGISTRY_KEY);

        var viewer = new FakePlayer(level, new GameProfile(java.util.UUID.randomUUID(), "AspectReader"));
        var vitium = aspects.getHolder(ResourceLocation.parse("thaumaturge:vitium")).orElseThrow();
        if (!ATAspectNames.forPlayer(viewer, vitium).equals(ATAspectNames.unknown())) failures.add("Undiscovered aspect visible");
        AspectPools.discoverForCommand(viewer, List.of(vitium));
        if (!ATAspectNames.forPlayer(viewer, vitium).equals(AspectComponents.trueName(vitium).withColor(vitium.value().color())))
            failures.add("Discovered aspect missing its name or color");

        // 1. Tables
        for (String e : List.of("pech", "thaumic_slime", "firebat", "brainy_zombie", "cultist_cleric")) {
            if (ATCritterTables.mobJar(ResourceLocation.fromNamespaceAndPath("thaumaturge", e)) == null) failures.add("Missing mob_jar table entry: " + e);
        }
        for (String a : ATCritters.BUDDING.keySet()) {
            if (ATCritterTables.budding(ArsThaumaturgia.id("budding_" + a + "_crystal")) == null) failures.add("Missing budding_crystal entry: " + a);
        }
        if (ATCritterTables.courier().maxPerTrip() != 16) failures.add("Unexpected courier max_per_trip " + ATCritterTables.courier().maxPerTrip());
        if (ATCritterTables.wixieCap().sourceCost() != 100) failures.add("Unexpected wixie cap source_cost");
        if (Math.abs(ATCritterTables.wispFamiliar().visDiscount() - 0.10f) > 0.001f) failures.add("Unexpected wisp vis_discount");

        // 2. Recipes and loot
        var recipes = server.getRecipeManager();
        for (String id : List.of("infusion/budding_aer_crystal", "infusion/budding_ignis_crystal", "infusion/budding_aqua_crystal",
                "infusion/budding_terra_crystal", "infusion/budding_ordo_crystal", "infusion/budding_perditio_crystal",
                "infusion/budding_praecantatio_crystal", "arcane_workbench/amber_bearing_sand", "arcane_workbench/eldritch_gravel",
                "arcane_workbench/ancient_dust", "alakarkinos/amber_bearing_sand", "alakarkinos/eldritch_gravel",
                "alakarkinos/ancient_dust", "arcane_workbench/wixie_crucible_cap", "crucible/seal_source_ferry", "crucible/seal_ritual",
                "arcane_workbench/golem_mage_hat", "arcane_workbench/golem_drygmy_mask")) {
            if (recipes.byKey(ArsThaumaturgia.id(id)).isEmpty()) failures.add("Missing recipe: " + id);
        }

        // 3. Jar behaviors registered for all five mobs
        for (EntityType<?> type : List.<EntityType<?>>of(TTEntities.PECH.get(), TTEntities.THAUMIC_SLIME.get(), TTEntities.FIRE_BAT.get(),
                TTEntities.BRAINY_ZOMBIE.get(), TTEntities.CULTIST_CLERIC.get())) {
            Entity e = type.create(level);
            if (e == null || !JarBehaviorRegistry.containsEntity(e)) failures.add("No jar behavior for " + BuiltInRegistries.ENTITY_TYPE.getKey(type));
        }
        var pechCfg = ATCritterTables.mobJar(ResourceLocation.parse("thaumaturge:pech"));
        if (pechCfg != null) {
            boolean any = false;
            for (int i = 0; i < 20 && !any; i++) any = !CritterJarBehaviors.PechJar.roll(level, BlockPos.ZERO, pechCfg).isEmpty();
            if (!any) failures.add("Pech barter loot table gave nothing in 20 rolls");
        }

        // 4. Budding crystal grows a cluster and raises its size
        BlockPos bud = new BlockPos(30, 90, 10);
        place(level, bud.above(), Blocks.AIR.defaultBlockState());
        place(level, bud, ATCritters.BUDDING.get("aer").get().defaultBlockState());
        BuddingVisCrystalBlock budBlock = ATCritters.BUDDING.get("aer").get();
        budBlock.grow(level, bud, Direction.UP, 3);
        BlockState grown = level.getBlockState(bud.above());
        if (!grown.is(TTBlocks.CRYSTAL_AER.get())) {
            failures.add("Budding Aer crystal did not sprout an Aer cluster: " + grown);
        } else {
            IntegerProperty size = BuddingVisCrystalBlock.sizeProperty(grown);
            int before = size == null ? -1 : grown.getValue(size);
            budBlock.grow(level, bud, Direction.UP, 3);
            int after = size == null ? -1 : level.getBlockState(bud.above()).getValue(size);
            if (after <= before) failures.add("Budding Aer cluster did not grow: " + before + " -> " + after);
        }
        BlockPos bud2 = new BlockPos(32, 90, 10);
        place(level, bud2.above(), Blocks.AIR.defaultBlockState());
        place(level, bud2, ATCritters.BUDDING.get("praecantatio").get().defaultBlockState());
        ATCritters.BUDDING.get("praecantatio").get().grow(level, bud2, Direction.UP, 3);
        if (!level.getBlockState(bud2.above()).is(ATCritters.PRAECANTATIO_CLUSTER.get())) failures.add("Budding Praecantatio did not sprout a cluster");
        for (Direction side : Direction.values()) {
            BlockPos at = bud2.relative(side);
            place(level, at, Blocks.AIR.defaultBlockState());
            ATCritters.BUDDING.get("praecantatio").get().grow(level, bud2, side, 3);
            BlockState sprout = level.getBlockState(at);
            if (!sprout.is(ATCritters.PRAECANTATIO_CLUSTER.get()) || sprout.getValue(PraecantatioClusterBlock.FACING) != side)
                failures.add("Praecantatio cluster on the " + side + " face points the wrong way: " + sprout);
        }
        // Without its bud the cluster turns to the next block that holds it, or drops off.
        BlockPos east = bud2.east();
        place(level, east.below(), Blocks.STONE.defaultBlockState());
        level.setBlock(bud2, Blocks.AIR.defaultBlockState(), 3);
        BlockState turned = level.getBlockState(east);
        if (!turned.is(ATCritters.PRAECANTATIO_CLUSTER.get()) || turned.getValue(PraecantatioClusterBlock.FACING) != Direction.UP)
            failures.add("Praecantatio cluster did not turn to the block below it: " + turned);
        if (!level.getBlockState(bud2.north()).isAir()) failures.add("Praecantatio cluster stayed up with nothing to hold it");

        // 5. Starbuncle courier moves essentia jar to jar
        BlockPos jarA = new BlockPos(40, 90, 10);
        BlockPos jarB = new BlockPos(42, 90, 10);
        place(level, jarA, TTBlocks.JAR_NORMAL.get().defaultBlockState());
        place(level, jarB, TTBlocks.JAR_NORMAL.get().defaultBlockState());
        IEssentiaStorage a = EssentiaCourierBehavior.storage(level, jarA);
        IEssentiaStorage b = EssentiaCourierBehavior.storage(level, jarB);
        Holder<IAspect> ordo = aspects.getHolderOrThrow(TTAspects.ORDO);
        if (a == null || b == null) {
            failures.add("Thaumaturge jars expose no essentia storage");
        } else {
            a.insert(ordo, 40, false);
            Starbuncle starby = ModEntities.STARBUNCLE_TYPE.get().create(level);
            EssentiaCourierBehavior courier = new EssentiaCourierBehavior(starby, new CompoundTag());
            courier.from = jarA;
            courier.to = jarB;
            courier.pickUp(level, ATCritterTables.courier().maxPerTrip());
            if (courier.pickUp(level, 1) || courier.carried != 16 || amount(a, ordo) != 24)
                failures.add("Courier overwrote a loaded trip");
            var originalAspect = courier.carriedAspect;
            courier.carriedAspect = ArsThaumaturgia.id("temporarily_absent");
            if (courier.deliver(level) || courier.carried != 16) failures.add("Missing aspect lost courier cargo");
            courier.carriedAspect = originalAspect;
            CompoundTag reused = courier.toTag(new CompoundTag());
            courier.deliver(level);
            if (courier.toTag(reused).contains("at_aspect")) failures.add("Empty courier saved a stale aspect");
            int inB = amount(b, ordo);
            int inA = amount(a, ordo);
            if (inB != 16 || inA != 24) failures.add("Courier trip moved wrong amount: jarA=" + inA + " jarB=" + inB);
            CompoundTag saved = courier.toTag(new CompoundTag());
            EssentiaCourierBehavior reloaded = new EssentiaCourierBehavior(starby, saved);
            if (!jarA.equals(reloaded.from) || !jarB.equals(reloaded.to)) failures.add("Courier links did not survive save");
        }

        // 6. Firebat heats a crucible; Wixie cap crafts from jars, a chest and Source
        BlockPos spawn = level.getSharedSpawnPos();
        BlockPos cru = new BlockPos(spawn.getX() + 2, 100, spawn.getZ() + 2);
        BlockPos cap = cru.above();
        for (BlockPos p : BlockPos.betweenClosed(cru.offset(-6, -1, -4), cru.offset(4, 3, 4))) level.removeBlock(p, false);
        for (EntityWixie old : level.getEntitiesOfClass(EntityWixie.class, new net.minecraft.world.phys.AABB(cru).inflate(8))) old.discard();
        place(level, cru, TTBlocks.CRUCIBLE.get().defaultBlockState());
        place(level, cap, ATCritters.WIXIE_CRUCIBLE_CAP.get().defaultBlockState());
        if (!(level.getBlockEntity(cru) instanceof BlockEntityCrucible crucible) || !(level.getBlockEntity(cap) instanceof WixieCrucibleCapBlockEntity capBe)) {
            failures.add("Crucible or Wixie cap block entity missing");
        } else {
            for (int i = 0; i < 10; i++) CritterJarBehaviors.FirebatJar.warmCrucible(level, crucible, 20, 200);
            if (crucible.getHeat() < WixieCrucibleCapBlockEntity.BOILING_HEAT) failures.add("Firebat warming left crucible at heat " + crucible.getHeat());
            CrucibleRecipe recipe = null;
            for (RecipeHolder<CrucibleRecipe> h : recipes.getAllRecipesFor(TTRecipeTypes.CRUCIBLE.get())) {
                {
                    if (h.value().catalyst().getItems().length > 0 && h.value().aspects().entries().size() <= 3) { recipe = h.value(); break; }
                }
            }
            if (recipe == null) {
                failures.add("No crucible recipe to test the Wixie cap with");
            } else {
                var statusLines = new java.util.ArrayList<Component>();
                capBe.getTooltip(statusLines);
                if (!statusLines.equals(List.of(Component.translatable("ars_nouveau.no_stack_crafting")
                        .withStyle(net.minecraft.ChatFormatting.GOLD)))) failures.add("Wixie cap idle inspection mismatch");
                capBe.setTarget(recipe.rawResult());
                statusLines.clear();
                capBe.getTooltip(statusLines);
                if (!statusLines.equals(List.of(Component.translatable("tooltip.ars_thaumaturgia.wixie_cap.recipe",
                        recipe.rawResult().getHoverName())))) failures.add("Wixie cap recipe inspection mismatch");
                var cfg = ATCritterTables.wixieCap();
                crucible.getTank().setFluid(net.neoforged.neoforge.fluids.FluidStack.EMPTY);
                var r0 = capBe.tryCraft(level, cfg);
                if (r0 != WixieCrucibleCapBlockEntity.CraftResult.NOT_BOILING) failures.add("Wixie cap over a dry crucible gave " + r0);
                crucible.getTank().setFluid(new net.neoforged.neoforge.fluids.FluidStack(net.minecraft.world.level.material.Fluids.WATER, 1000));
                var r1 = capBe.tryCraft(level, cfg);
                if (r1 != WixieCrucibleCapBlockEntity.CraftResult.NO_WIXIE) failures.add("Wixie cap without a Wixie gave " + r1);
                EntityWixie wixie = ModEntities.ENTITY_WIXIE_TYPE.get().create(level);
                wixie.moveTo(cap.getX() + 1.5, cap.getY(), cap.getZ() + 0.5);
                if (!level.addFreshEntity(wixie)) failures.add("Test Wixie could not be added to the world");
                var r2 = capBe.tryCraft(level, cfg);
                if (r2 != WixieCrucibleCapBlockEntity.CraftResult.NO_CATALYST) failures.add("Wixie cap without a catalyst gave " + r2);
                BlockPos chest = cap.north();
                place(level, chest, Blocks.CHEST.defaultBlockState());
                ((Container) level.getBlockEntity(chest)).setItem(0, recipe.catalyst().getItems()[0].copyWithCount(1));
                int dx = 0;
                for (AspectInstance need : recipe.aspects().entries()) {
                    BlockPos jp = cap.offset(-2 - dx, 0, 2);
                    dx++;
                    place(level, jp, TTBlocks.JAR_NORMAL.get().defaultBlockState());
                    IEssentiaStorage js = EssentiaCourierBehavior.storage(level, jp);
                    if (js != null) js.insert(need.aspect(), need.amount(), false);
                }
                var r3 = capBe.tryCraft(level, cfg);
                if (r3 != WixieCrucibleCapBlockEntity.CraftResult.NO_SOURCE) failures.add("Wixie cap without Source gave " + r3);
                BlockPos sj = cap.south();
                place(level, sj, BlockRegistry.SOURCE_JAR.get().defaultBlockState());
                ISourceCap sc = level.getCapability(CapabilityRegistry.SOURCE_CAPABILITY, sj, null);
                if (sc != null) sc.receiveSource(1000, false);
                var r4 = capBe.tryCraft(level, cfg);
                if (r4 != WixieCrucibleCapBlockEntity.CraftResult.CRAFTED) failures.add("Wixie cap with everything ready gave " + r4);
                else if (sc != null && sc.getSource() != 1000 - cfg.sourceCost()) failures.add("Wixie cap took wrong Source: left " + sc.getSource());
                wixie.discard();
            }
        }

        // 7. Golem parts, Source-Fed trait, Source Ferry and accessories
        var traitReg = level.registryAccess().registryOrThrow(GolemTrait.REGISTRY_KEY);
        var matReg = level.registryAccess().registryOrThrow(GolemMaterial.REGISTRY_KEY);
        var sealReg = level.registryAccess().registryOrThrow(SealType.REGISTRY_KEY);
        if (!traitReg.containsKey(ArsThaumaturgia.id("source_fed"))) failures.add("Missing golem trait source_fed");
        if (!matReg.containsKey(ArsThaumaturgia.id("sourcewood"))) failures.add("Missing golem material sourcewood");
        if (!sealReg.containsKey(ArsThaumaturgia.id("source_ferry"))) failures.add("Missing seal source_ferry");
        if (!sealReg.containsKey(ArsThaumaturgia.id("ritual"))) failures.add("Missing seal ritual");
        if (!traitReg.containsKey(ArsThaumaturgia.id("kiln_keeper"))) failures.add("Missing golem trait kiln_keeper");
        if (GolemAccessories.forItem(new ItemStack(ATCritters.GOLEM_MAGE_HAT.get())).isEmpty()) failures.add("Mage Hat not mapped to a golem accessory");
        if (GolemAccessories.forItem(new ItemStack(ATCritters.GOLEM_DRYGMY_MASK.get())).isEmpty()) failures.add("Drygmy Mask not mapped to a golem accessory");
        for (var acc : List.of(ATCritters.MAGE_HAT, ATCritters.DRYGMY_MASK)) {
            if (GolemAccessories.get(acc.id()) != acc) failures.add("Golem accessory not registered: " + acc.id());
            var tex = com.arsthaumaturgia.critter.GolemAccessoryLooks.TEXTURES.get(acc.id());
            if (tex == null) { failures.add("No render texture for golem accessory " + acc.id()); continue; }
            try (var in = ArsThaumaturgia.class.getResourceAsStream("/assets/" + tex.getNamespace() + "/" + tex.getPath())) {
                byte[] head = in == null ? new byte[0] : in.readNBytes(24);
                int w = head.length < 24 ? -1 : java.nio.ByteBuffer.wrap(head, 16, 4).getInt();
                int h = head.length < 24 ? -1 : java.nio.ByteBuffer.wrap(head, 20, 4).getInt();
                if (w != 32 || h != 32) failures.add("Golem accessory texture missing or not 32x32: " + tex + " (" + w + "x" + h + ")");
            } catch (java.io.IOException e) {
                failures.add("Could not read golem accessory texture " + tex + ": " + e);
            }
        }

        EntityThaumaturgeGolem golem = TTEntities.THAUMATURGE_GOLEM.get().create(level);
        if (golem == null) {
            failures.add("Could not create a golem");
        } else {
            golem.setProperties(GolemProperties.createDefault().withMaterial(ATCritters.SOURCEWOOD.get()));
            if (!golem.properties().hasTrait(ATCritters.SOURCE_FED.get())) failures.add("Sourcewood golem lacks the Source-Fed trait");
            BlockPos gp = new BlockPos(60, 90, 10);
            golem.moveTo(gp.getX() + 0.5, gp.getY(), gp.getZ() + 0.5);
            BlockPos from = gp.west(2);
            BlockPos to = gp.west(4);
            place(level, from, BlockRegistry.SOURCE_JAR.get().defaultBlockState());
            place(level, to, BlockRegistry.SOURCE_JAR.get().defaultBlockState());
            BlockPos feedJar = gp.east(2);
            place(level, feedJar, BlockRegistry.SOURCE_JAR.get().defaultBlockState());
            ISourceCap fj = level.getCapability(CapabilityRegistry.SOURCE_CAPABILITY, feedJar, null);
            if (fj != null) fj.receiveSource(500, false);
            golem.setHealth(Math.max(1.0f, golem.getMaxHealth() - 4.0f));
            float hp = golem.getHealth();
            if (CritterEvents.feed(level, golem, new ATCritterTables.SourceFedConfig(6, 50, 0, 20))
                    || fj == null || fj.getSource() != 500) failures.add("Zero healing charged Source");
            if (!CritterEvents.feed(level, golem, ATCritterTables.sourceFed()) || golem.getHealth() <= hp) failures.add("Source-Fed golem did not heal");
            if (fj == null || fj.getSource() != 500 - ATCritterTables.sourceFed().sourcePerPulse()) {
                failures.add("Source-Fed heal did not charge one pulse to the feed jar");
            }

            ISourceCap fromCap = level.getCapability(CapabilityRegistry.SOURCE_CAPABILITY, from, null);
            ISourceCap toCap = level.getCapability(CapabilityRegistry.SOURCE_CAPABILITY, to, null);
            if (fromCap == null || toCap == null) {
                failures.add("Source jars expose no Source capability");
            } else {
                fromCap.receiveSource(800, false);
                if (SourceFerrySealBehavior.collect(level, from, golem, -10) != 0 || fromCap.getSource() != 800)
                    failures.add("Invalid ferry transfer changed Source");
                int took = SourceFerrySealBehavior.collect(level, from, golem, ATCritterTables.sourceFerry().transferPerVisit());
                int put = SourceFerrySealBehavior.deliver(level, to, golem);
                if (took != 800 || put != 800 || toCap.getSource() != 800 || SourceFerrySealBehavior.carried(golem) != 0) {
                    failures.add("Source Ferry moved wrong amount: took=" + took + " put=" + put + " dest=" + toCap.getSource());
                }

                // Through an interface it draws from a jar and still from no machine.
                var face = BuiltInRegistries.BLOCK.get(ResourceLocation.parse("thaumaturgictinkerer:transvector_interface"));
                if (face != Blocks.AIR) try {
                    BlockPos link = from.above(3), chamber = from.above(5);
                    place(level, link, face.defaultBlockState());
                    place(level, chamber, BlockRegistry.IMBUEMENT_BLOCK.get().defaultBlockState());
                    ISourceCap machine = level.getCapability(CapabilityRegistry.SOURCE_CAPABILITY, chamber, null);
                    machine.setSource(50);
                    var be = level.getBlockEntity(link);
                    var bind = be.getClass().getMethod("link", BlockPos.class);
                    bind.invoke(be, chamber);
                    int drawn = SourceFerrySealBehavior.collect(level, link, golem, 50);
                    if (drawn != 0 || machine.getSource() != 50) failures.add("The ferry drew " + drawn + " Source from a machine through an interface");
                    fromCap.setSource(50);
                    bind.invoke(be, from);
                    drawn = SourceFerrySealBehavior.collect(level, link, golem, 50);
                    if (drawn != 50 || SourceFerrySealBehavior.deliver(level, to, golem) != 50) failures.add("The ferry drew " + drawn + " Source from a jar through an interface");
                    level.removeBlock(link, false);
                    level.removeBlock(chamber, false);
                } catch (ReflectiveOperationException e) {
                    failures.add("The interface could not be linked: " + e);
                }

                // Run the actual seal task with 37 units of room and change the destination mid-trip.
                fromCap.setSource(800);
                int capacity = toCap.getMaxSource();
                toCap.setSource(capacity - 37);
                var sealPos = new SealPos(to, Direction.UP);
                var seal = SealEntity.place(sealPos, ArsThaumaturgia.id("source_ferry"),
                        ATCritters.SOURCE_FERRY.get(), golem.getUUID());
                var pickup = Task.atBlock(sealPos, from);
                pickup.setData(SourceFerrySealBehavior.STAGE_COLLECT);
                seal.behavior().completeTask(level, seal, golem, pickup);
                if (fromCap.getSource() != 763 || SourceFerrySealBehavior.carried(golem) != 37) {
                    failures.add("Source Ferry did not limit pickup to the 37 free units");
                }
                toCap.receiveSource(12, false);
                var drop = Task.atBlock(sealPos, to);
                drop.setData(SourceFerrySealBehavior.STAGE_DELIVER);
                seal.behavior().completeTask(level, seal, golem, drop);
                if (toCap.getSource() != capacity || SourceFerrySealBehavior.carried(golem) != 12) {
                    failures.add("Source Ferry lost the 12 units that no longer fit");
                }
                toCap.extractSource(12, false);
                seal.behavior().completeTask(level, seal, golem, drop);
                if (toCap.getSource() != capacity || SourceFerrySealBehavior.carried(golem) != 0
                        || fromCap.getSource() != 763) failures.add("Source Ferry failed to deliver its remainder");
            }
        }

        // 7b. Kiln Keeper trait (Blazing Archwood) and the Ritual seal
        kilnAndRitual(level, failures);

        // 8. Wisp familiar
        if (!FamiliarRegistry.getFamiliarHolderMap().containsKey(ArsThaumaturgia.id("familiar_wisp"))) failures.add("Wisp familiar not registered");
        if (ATCritters.FAMILIAR_WISP.get().create(level) == null) failures.add("Wisp familiar entity cannot be created");

        // 9. New blocks and items present
        for (String id : List.of("praecantatio_crystal_cluster", "amber_bearing_sand", "eldritch_gravel", "ancient_dust", "wixie_crucible_cap",
                "seal_source_ferry", "seal_ritual", "golem_mage_hat", "golem_drygmy_mask")) {
            if (BuiltInRegistries.ITEM.get(ArsThaumaturgia.id(id)) == Items.AIR) failures.add("Missing item: " + id);
        }
        Block cluster = ATCritters.PRAECANTATIO_CLUSTER.get();
        if (cluster.getLootTable().location().getPath().isEmpty()) failures.add("Praecantatio cluster has no loot table");
    }

    private static void kilnAndRitual(ServerLevel level, List<String> failures) {
        EntityThaumaturgeGolem golem = TTEntities.THAUMATURGE_GOLEM.get().create(level);
        if (golem == null) { failures.add("Could not create a Blazing golem"); return; }
        golem.setProperties(GolemProperties.createDefault().withMaterial(ATCritters.BLAZING_ARCHWOOD.get()));
        if (!golem.properties().hasTrait(ATCritters.KILN_KEEPER.get())) failures.add("Blazing Archwood golem lacks Kiln Keeper");
        // Near spawn so the dropped fuel can actually enter the world.
        BlockPos gp = level.getSharedSpawnPos().atY(level.getMaxBuildHeight() - 30).west(12);
        golem.moveTo(gp.getX() + 0.5, gp.getY(), gp.getZ() + 0.5);
        BlockPos furnace = gp.east(2), chest = gp.west(2), link = gp.north(2);
        place(level, furnace, Blocks.FURNACE.defaultBlockState());
        place(level, chest, Blocks.CHEST.defaultBlockState());
        place(level, link, BlockRegistry.VOLCANIC_BLOCK.get().defaultBlockState());
        var chestInv = level.getCapability(net.neoforged.neoforge.capabilities.Capabilities.ItemHandler.BLOCK, chest, null);
        var fuelInv = level.getCapability(net.neoforged.neoforge.capabilities.Capabilities.ItemHandler.BLOCK, furnace, Direction.NORTH);
        if (chestInv == null || fuelInv == null) {
            failures.add("Kiln test blocks expose no item handler");
        } else {
            chestInv.insertItem(0, new ItemStack(Items.DIRT, 4), false);
            chestInv.insertItem(1, new ItemStack(Items.COAL, 16), false);
            var found = com.arsthaumaturgia.critter.KilnKeeperWork.scan(level, golem, com.arsthaumaturgia.data.ATGolemTables.kiln());
            var linkTile = level.getBlockEntity(link);
            ArsThaumaturgia.LOGGER.info("SELFTEST kiln scan: targets={} stores={} link={} coalValue={}", found.get(0), found.get(1), linkTile,
                    linkTile instanceof com.hollingsworth.arsnouveau.common.block.tile.VolcanicSourcelinkTile v ? v.getSourceValue(new ItemStack(Items.COAL)) : -1);
            com.arsthaumaturgia.critter.KilnKeeperWork.pulse(level, golem);
            com.arsthaumaturgia.critter.KilnKeeperWork.pulse(level, golem);
            ArsThaumaturgia.LOGGER.info("SELFTEST kiln after pulse: fuel={} chest0={} chest1={}", fuelInv.getStackInSlot(0), chestInv.getStackInSlot(0), chestInv.getStackInSlot(1));
            int inFurnace = fuelInv.getStackInSlot(0).is(Items.COAL) ? fuelInv.getStackInSlot(0).getCount() : 0;
            int keep = com.arsthaumaturgia.data.ATGolemTables.kiln().keepStocked();
            if (inFurnace != keep) failures.add("Kiln Keeper put " + inFurnace + " coal in the furnace, wanted " + keep);
            com.arsthaumaturgia.critter.KilnKeeperWork.pulse(level, golem);
            com.arsthaumaturgia.critter.KilnKeeperWork.pulse(level, golem);
            com.arsthaumaturgia.critter.KilnKeeperWork.pulse(level, golem);
            var box = new net.minecraft.world.phys.AABB(link).inflate(1.0);
            var drops = level.getEntitiesOfClass(net.minecraft.world.entity.item.ItemEntity.class, box, e -> e.getItem().is(Items.COAL));
            if (drops.size() != 1) failures.add("Kiln Keeper dropped " + drops.size() + " coal on the Volcanic Sourcelink, wanted 1");
            if (chestInv.getStackInSlot(1).getCount() != 16 - keep - 1 || chestInv.getStackInSlot(0).getCount() != 4) {
                failures.add("Kiln Keeper took the wrong items from the chest: coal left " + chestInv.getStackInSlot(1).getCount());
            }
            drops.forEach(Entity::discard);
        }
        for (BlockPos b : List.of(furnace, chest, link)) level.removeBlock(b, false);

        // Ritual seal: filter picks the tablet, the golem fetches it, sets it in the brazier and starts it.
        var tablets = com.hollingsworth.arsnouveau.api.registry.RitualRegistry.getRitualItemMap();
        ResourceLocation healing = tablets.keySet().stream().filter(k -> k.getPath().contains("restoration") || k.getPath().contains("healing")).findFirst().orElse(null);
        ResourceLocation other = tablets.keySet().stream().filter(k -> !k.equals(healing)).findFirst().orElse(null);
        if (healing == null || other == null) { failures.add("No Ars ritual tablets to test the Ritual seal with"); return; }
        BlockPos brazier = new BlockPos(104, 90, 10);
        BlockPos store = brazier.east(2);
        golem.moveTo(brazier.getX() - 0.5, brazier.getY(), brazier.getZ() + 0.5);
        place(level, brazier, BlockRegistry.RITUAL_BLOCK.get().defaultBlockState());
        place(level, store, Blocks.CHEST.defaultBlockState());
        var storeInv = level.getCapability(net.neoforged.neoforge.capabilities.Capabilities.ItemHandler.BLOCK, store, null);
        if (storeInv == null || com.arsthaumaturgia.critter.RitualSealBehavior.brazier(level, brazier) == null) {
            failures.add("Ritual seal test: no brazier tile or chest handler");
            return;
        }
        storeInv.insertItem(0, new ItemStack(tablets.get(other)), false);
        storeInv.insertItem(1, new ItemStack(tablets.get(healing)), false);
        var sealPos = new SealPos(brazier, Direction.UP);
        var seal = SealEntity.place(sealPos, ArsThaumaturgia.id("ritual"), ATCritters.RITUAL.get(), golem.getUUID());
        seal.filter().ifPresentOrElse(f -> f.setStack(0, new ItemStack(tablets.get(healing))), () -> failures.add("Ritual seal has no filter slot"));
        var cfg = ATCritterTables.ritualSeal();
        if (!brazier.equals(com.arsthaumaturgia.critter.RitualSealBehavior.findBrazier(level, seal, cfg))) failures.add("Ritual seal did not find its brazier");
        if (!store.equals(com.arsthaumaturgia.critter.RitualSealBehavior.findStore(level, seal, brazier, healing::equals, cfg))) failures.add("Ritual seal did not find the tablet chest");
        place(level, brazier.north(), Blocks.REDSTONE_BLOCK.defaultBlockState());
        if (!com.arsthaumaturgia.critter.RitualSealBehavior.powered(level, seal)) failures.add("Ritual seal does not see redstone power");
        level.removeBlock(brazier.north(), false);
        var fetch = Task.atBlock(sealPos, store);
        fetch.setData(com.arsthaumaturgia.critter.RitualSealBehavior.STAGE_FETCH);
        seal.behavior().completeTask(level, seal, golem, fetch);
        if (!healing.equals(com.arsthaumaturgia.critter.RitualSealBehavior.carried(golem)) || !storeInv.getStackInSlot(1).isEmpty()
                || storeInv.getStackInSlot(0).isEmpty()) {
            failures.add("Ritual seal fetched the wrong tablet: carried " + com.arsthaumaturgia.critter.RitualSealBehavior.carried(golem));
        }
        var set = Task.atBlock(sealPos, brazier);
        set.setData(com.arsthaumaturgia.critter.RitualSealBehavior.STAGE_SET);
        seal.behavior().completeTask(level, seal, golem, set);
        var tile = com.arsthaumaturgia.critter.RitualSealBehavior.brazier(level, brazier);
        if (tile == null || tile.ritual == null || !healing.equals(tile.ritual.getRegistryName())) {
            failures.add("Ritual seal did not set the ritual in the brazier");
        } else if (!tile.ritual.isRunning()) {
            failures.add("Ritual seal set " + healing + " but did not start it");
        }
        if (com.arsthaumaturgia.critter.RitualSealBehavior.carried(golem) != null) failures.add("Ritual seal golem still carries a tablet");
        level.removeBlock(brazier, false);
        level.removeBlock(store, false);

        // Reagent Core addon: a brazier holding Overgrowth gets a bone block from the chest beside it.
        if (ATCritters.REAGENT_CORE.get() == null) failures.add("Reagent Core addon is not registered");
        BlockPos rb = new BlockPos(110, 90, 10);
        BlockPos rc = rb.east(2);
        place(level, rb, BlockRegistry.RITUAL_BLOCK.get().defaultBlockState());
        place(level, rc, Blocks.CHEST.defaultBlockState());
        var rTile = com.arsthaumaturgia.critter.RitualSealBehavior.brazier(level, rb);
        var rInv = level.getCapability(net.neoforged.neoforge.capabilities.Capabilities.ItemHandler.BLOCK, rc, null);
        if (rTile == null || rInv == null) {
            failures.add("Reagent Core test: no brazier tile or chest handler");
        } else {
            rTile.setRitual(ResourceLocation.fromNamespaceAndPath("ars_nouveau", "ritual_overgrowth"));
            rInv.insertItem(0, new ItemStack(Items.DIRT, 4), false);
            rInv.insertItem(1, new ItemStack(Items.BONE_BLOCK, 3), false);
            var rcfg = com.arsthaumaturgia.data.ATGolemTables.reagent();
            int given = rTile.ritual == null ? -1 : com.arsthaumaturgia.critter.ReagentCoreAbility.pulse(level, rb.west(3), rcfg);
            if (rTile.ritual == null) failures.add("Reagent Core test: Overgrowth ritual did not set");
            else if (given != 1 || rTile.ritual.getConsumedItems().size() != 1 || rInv.getStackInSlot(1).getCount() != 2 || rInv.getStackInSlot(0).getCount() != 4) {
                failures.add("Reagent Core gave " + given + " items, consumed " + rTile.ritual.getConsumedItems().size() + ", bone blocks left " + rInv.getStackInSlot(1).getCount());
            } else if (com.arsthaumaturgia.critter.ReagentCoreAbility.pulse(level, rb.west(3), rcfg) != 0) {
                failures.add("Reagent Core fed Overgrowth a second bone block it does not take");
            }
        }
        level.removeBlock(rb, false);
        level.removeBlock(rc, false);

        // Sourcestone Bulwark: very high health; wards and taunts only while a nearby Source Jar pays its upkeep.
        // Run in a ticking spawn chunk. Forcing a distant chunk and polling tasks inside a single
        // tick can leave newly created entities invisible to the world's spatial queries.
        var spawnChunk = new net.minecraft.world.level.ChunkPos(level.getSharedSpawnPos());
        BlockPos bp = new BlockPos(spawnChunk.getBlockX(4), 200, spawnChunk.getBlockZ(8));
        if (!level.isPositionEntityTicking(bp)) {
            failures.add("Bulwark test needs an entity-ticking spawn chunk");
            return;
        }
        var bulwark = ATCritters.SOURCESTONE_BULWARK.get().create(level);
        if (bulwark == null) { failures.add("Sourcestone Bulwark entity did not create"); return; }
        bulwark.moveTo(bp.getX() + 0.5, bp.getY(), bp.getZ() + 0.5);
        level.addFreshEntity(bulwark);
        if (bulwark.getMaxHealth() < 300) failures.add("Sourcestone Bulwark health " + bulwark.getMaxHealth() + ", wanted very high");
        if (bulwark.getBbHeight() < 2.4f) failures.add("Sourcestone Bulwark is " + bulwark.getBbHeight() + " tall, wanted 2.5");
        var bcfg = com.arsthaumaturgia.data.ATGolemTables.bulwark();
        com.arsthaumaturgia.critter.ArchwoodGolemEvents.clearWards();
        if (com.arsthaumaturgia.critter.ArchwoodGolemEvents.bulwarkPulse(level, bulwark, bcfg)) failures.add("Sourcestone Bulwark warded with no Source");
        BlockPos bj = bp.east(3);
        place(level, bj, BlockRegistry.SOURCE_JAR.get().defaultBlockState());
        ISourceCap bjCap = level.getCapability(CapabilityRegistry.SOURCE_CAPABILITY, bj, null);
        if (bjCap != null) bjCap.receiveSource(1000, false);
        var zombie = EntityType.ZOMBIE.create(level);
        if (zombie != null) { zombie.moveTo(bp.getX() + 6.5, bp.getY(), bp.getZ() + 0.5); level.addFreshEntity(zombie); }
        if (!com.arsthaumaturgia.critter.ArchwoodGolemEvents.bulwarkPulse(level, bulwark, bcfg)) failures.add("Sourcestone Bulwark did not draw Source from the jar");
        if (!com.arsthaumaturgia.critter.ArchwoodGolemEvents.isWarded(level, bp.offset(bcfg.wardRadius() - 2, 0, 0))) failures.add("Sourcestone Bulwark ward does not cover its radius");
        if (com.arsthaumaturgia.critter.ArchwoodGolemEvents.isWarded(level, bp.offset(bcfg.wardRadius() + 4, 0, 0))) failures.add("Sourcestone Bulwark ward reaches too far");
        if (zombie != null && zombie.getTarget() != bulwark) failures.add("Sourcestone Bulwark did not taunt the zombie");
        if (zombie != null) zombie.discard();
        bulwark.discard();
        if (com.arsthaumaturgia.critter.ArchwoodGolemEvents.isWarded(level, bp)) failures.add("Sourcestone Bulwark ward outlived the Bulwark");
        level.removeBlock(bj, false);

        // Set down from its item through the real use path, as a player would.
        BlockPos floor = bp.east(6).below();
        place(level, floor, net.minecraft.world.level.block.Blocks.STONE.defaultBlockState());
        var placer = net.neoforged.neoforge.common.util.FakePlayerFactory.getMinecraft(level);
        placer.setItemInHand(net.minecraft.world.InteractionHand.MAIN_HAND, new net.minecraft.world.item.ItemStack(ATCritters.SOURCESTONE_BULWARK_ITEM.get()));
        var hit = new net.minecraft.world.phys.BlockHitResult(net.minecraft.world.phys.Vec3.atCenterOf(floor), net.minecraft.core.Direction.UP, floor, false);
        var res = placer.getMainHandItem().useOn(new net.minecraft.world.item.context.UseOnContext(placer, net.minecraft.world.InteractionHand.MAIN_HAND, hit));
        var placed = level.getEntitiesOfClass(com.arsthaumaturgia.critter.SourcestoneBulwark.class, new net.minecraft.world.phys.AABB(floor).inflate(3));
        ArsThaumaturgia.LOGGER.info("SELFTEST bulwark item use: result={} placed={} left={}", res, placed.size(), placer.getMainHandItem());
        if (placed.isEmpty()) failures.add("Sourcestone Bulwark item did not set one down (" + res + ")");
        placed.forEach(net.minecraft.world.entity.Entity::discard);
        placer.setItemInHand(net.minecraft.world.InteractionHand.MAIN_HAND, net.minecraft.world.item.ItemStack.EMPTY);
    }

    private static int amount(IEssentiaStorage s, Holder<IAspect> aspect) {
        for (AspectInstance i : s.contents().entries()) if (i.aspect().equals(aspect)) return i.amount();
        return 0;
    }
}
