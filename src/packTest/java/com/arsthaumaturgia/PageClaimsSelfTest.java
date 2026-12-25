package com.arsthaumaturgia;

import com.arsthaumaturgia.critter.CritterJarBehaviors;
import com.arsthaumaturgia.critter.KilnKeeperWork;
import com.arsthaumaturgia.critter.SourceFerrySealBehavior;
import com.arsthaumaturgia.data.ATGolemTables;
import com.arsthaumaturgia.registry.ATCritters;
import com.arsthaumaturgia.registry.ATRegistry;
import com.arsthaumaturgia.worldgen.ATWorldgen;
import com.hollingsworth.arsnouveau.api.spell.Spell;
import com.hollingsworth.arsnouveau.common.block.tile.AgronomicSourcelinkTile;
import com.hollingsworth.arsnouveau.common.block.tile.ArcanePedestalTile;
import com.hollingsworth.arsnouveau.common.block.tile.EnchantingApparatusTile;
import com.hollingsworth.arsnouveau.common.block.tile.ImbuementTile;
import com.hollingsworth.arsnouveau.common.block.tile.MobJarTile;
import com.hollingsworth.arsnouveau.common.block.tile.SourceJarTile;
import com.hollingsworth.arsnouveau.common.entity.Alakarkinos;
import com.hollingsworth.arsnouveau.common.spell.effect.EffectHarm;
import com.hollingsworth.arsnouveau.common.spell.method.MethodTouch;
import com.hollingsworth.arsnouveau.setup.registry.BlockRegistry;
import com.leclowndu93150.thaumaturge.api.essentia.EssentiaCrystalAccess;
import com.leclowndu93150.thaumaturge.api.golems.seals.SealPos;
import com.leclowndu93150.thaumaturge.content.golem.EntityThaumaturgeGolem;
import com.leclowndu93150.thaumaturge.content.golem.GolemProperties;
import com.leclowndu93150.thaumaturge.content.golem.seals.SealHandler;
import com.leclowndu93150.thaumaturge.content.infusion.BlockEntityPedestal;
import com.leclowndu93150.thaumaturge.content.wands.WandParts;
import com.leclowndu93150.thaumaturge.content.wands.WandVisHelper;
import com.leclowndu93150.thaumaturge.content.workbench.BlockEntityArcaneWorkbench;
import com.leclowndu93150.thaumaturge.registry.TTBlocks;
import com.leclowndu93150.thaumaturge.registry.TTDataComponents;
import com.leclowndu93150.thaumaturge.registry.TTEntities;
import com.leclowndu93150.thaumaturge.registry.TTItems;
import com.leclowndu93150.thaumaturge.registry.TTWandParts;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.Registries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.MinecraftServer;
import net.minecraft.tags.ItemTags;
import net.minecraft.world.Container;
import net.minecraft.world.inventory.ClickType;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.FarmBlock;
import net.minecraft.world.level.block.entity.ComparatorBlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.neoforged.fml.ModList;
import net.neoforged.neoforge.capabilities.Capabilities;
import net.neoforged.neoforge.common.CommonHooks;

import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

/** Things the mod page promises that no other test uses the way a player does. */
final class PageClaimsSelfTest extends WorkshopStage {
    /** Eight pedestals around the Enchanting Apparatus. */
    private static final int[][] PEDESTALS = {{2, 0}, {-2, 0}, {0, 2}, {0, -2}, {2, 2}, {-2, -2}, {2, -2}, {-2, 2}};

    private PageClaimsSelfTest(MinecraftServer server, List<String> failures) throws Exception {
        super(server, failures);
    }

    static void run(MinecraftServer server, List<String> failures) {
        try {
            new PageClaimsSelfTest(server, failures).all();
        } catch (Exception e) {
            failures.add("PageClaimsSelfTest: " + e);
        }
    }

    @Override
    protected void scenes() {
        scene("Amber-Bearing Sand made and sifted", () -> sifting("amber_bearing_sand", Items.SAND, List.of(id("thaumaturge:amber").stack()),
                List.of("terra"), Set.of("thaumaturge:amber", "minecraft:sand", "thaumaturge:nugget_quicksilver", "thaumaturge:curio_preserved",
                        "minecraft:gold_nugget")));
        scene("Eldritch Gravel made and sifted", () -> sifting("eldritch_gravel", Items.GRAVEL, List.of(new ItemStack(Items.ENDER_PEARL)),
                List.of("terra", "perditio"), Set.of("minecraft:flint", "minecraft:ender_pearl", "thaumaturge:nugget_void",
                        "thaumaturge:curio_eldritch", "thaumaturge:curio_twisted", "minecraft:gravel")));
        scene("Ancient Dust made and sifted", () -> sifting("ancient_dust", Items.SAND,
                List.of(id("thaumaturge:salis_mundus").stack(), new ItemStack(Items.BONE_MEAL)), List.of("terra", "ordo"),
                Set.of("minecraft:bone_meal", "thaumaturge:curio_ancient", "thaumaturge:curio_knowledge", "thaumaturge:salis_mundus",
                        "minecraft:gold_nugget", "minecraft:sand")));
        scene("four Essences from Vis Crystals", this::essences);
        scene("Source Gem Wand Cap from gems to cap", this::wandCap);
        scene("the Adept Source Focus keeps its spell", this::adeptFocus);
        scene("Blazing golem fuels a smoker and a blast furnace", this::kiln);
        scene("Source Ferry carries 5,000 at a time", this::ferry);
        scene("comparator on a Thaumic Slime jar", this::slimeComparator);
        scene("what grows in an Aura Grove", this::grove);
        tinkerer("Infused Grain and the Agronomic Sourcelink", () -> TinkererScenes.grain(this));
        tinkerer("Infused Grain growing by itself", () -> TinkererScenes.grainGrowth(this));
        tinkerer("Osmotic Enchanter under lamps and sconces", () -> TinkererScenes.enchanter(this));
    }

    private void tinkerer(String name, Scene play) {
        if (ModList.get().isLoaded("thaumaturgictinkerer")) scene(name, play);
        else log("scene '{}' skipped, thaumaturgictinkerer is not loaded", name);
    }

    // --- Arcane Workbench ---

    private ItemStack crystal(String aspect) {
        return EssentiaCrystalAccess.create(aspect(aspect), 1);
    }

    /** Lays one craft out at a real workbench, shift-clicks the result and returns how many came out. */
    private int craft(Item result, List<ItemStack> grid, List<String> crystals) {
        put(at, TTBlocks.ARCANE_WORKBENCH.get());
        BlockEntityArcaneWorkbench bench = be(at);
        for (int i = 0; i < grid.size(); i++) bench.getInventory().setItem(i, grid.get(i).copy());
        for (int i = 0; i < crystals.size(); i++) bench.getInventory().setItem(9 + i, crystal(crystals.get(i)));
        stand(player, at.south(2));
        use(at, ItemStack.EMPTY);
        check(player.containerMenu != player.inventoryMenu, "the Arcane Workbench did not open");
        setAura(400, 0);
        tick(12);
        int before = player.getInventory().countItem(result);
        player.containerMenu.clicked(0, 0, ClickType.QUICK_MOVE, player);
        int made = player.getInventory().countItem(result) - before;
        for (int i = 0; i < 9 + crystals.size(); i++) {
            check(bench.getInventory().getItem(i).isEmpty(), "the craft left " + bench.getInventory().getItem(i) + " in slot " + i);
        }
        player.closeContainer();
        put(at, Blocks.AIR);
        return made;
    }

    /** Eight blocks from one craft, then two of them turned over by an Alakarkinos with a chest. */
    private void sifting(String name, Item base, List<ItemStack> middle, List<String> crystals, Set<String> loot) {
        ItemStack b = new ItemStack(base), m = middle.getFirst(), side = middle.size() > 1 ? middle.get(1) : b;
        ItemStack made = id("ars_thaumaturgia:" + name).stack();
        int got = craft(made.getItem(), List.of(b, side, b, side, m, side, b, side, b), crystals);
        check(got == 8, "one craft made " + got + " " + name + ", wanted 8");

        stand(player, at.south(12));
        BlockPos chest = at.offset(-3, 0, 0);
        put(chest, Blocks.CHEST);
        sourceJar(chest.offset(-1, 0, -2), 10000);
        Alakarkinos crab = new Alakarkinos(level, chest.east(2), true);
        crab.moveTo(Vec3.atBottomCenterOf(chest.east(2)));
        level.addFreshEntity(crab);
        crab.onFinishedConnectionFirst(chest, null, player);
        Container box = be(chest);
        Block block = id("ars_thaumaturgia:" + name).block();
        for (int i = 0; i < 2; i++) {
            BlockPos pos = chest.offset(3, 0, i == 0 ? 1 : -1);
            box.clearContent();
            crab.findBlockCooldown = 0;
            put(pos, block);
            if (!check(until(1600, () -> !level.getBlockState(pos).is(block)), "the Alakarkinos never took the " + name)) return;
            check(until(1600, () -> !box.isEmpty()), "sifting " + name + " put nothing in the chest");
            tick(60);
            for (int slot = 0; slot < box.getContainerSize(); slot++) {
                ItemStack stack = box.getItem(slot);
                if (stack.isEmpty()) continue;
                String item = stack.getItemHolder().unwrapKey().orElseThrow().location().toString();
                log("sifting {}: {} {}", name, stack.getCount(), item);
                check(loot.contains(item), "sifting " + name + " gave " + item);
            }
        }
    }

    // --- Ars Nouveau altars ---

    private void pedestal(BlockPos pos, ItemStack stack) {
        put(pos, BlockRegistry.ARCANE_PEDESTAL.get());
        this.<ArcanePedestalTile>be(pos).setStack(stack);
    }

    private void essences() {
        SourceJarTile jar = sourceJar(at.offset(0, 0, -2), 10000);
        for (String[] pair : new String[][] {{"aer", "air"}, {"terra", "earth"}, {"ignis", "fire"}, {"aqua", "water"}}) {
            jar.setSource(10000);
            pedestal(at.east(), crystal(pair[0]));
            pedestal(at.west(), crystal(pair[0]));
            pedestal(at.south(), id("thaumaturge:salis_mundus").stack());
            put(at, BlockRegistry.IMBUEMENT_BLOCK.get());
            ImbuementTile chamber = be(at);
            use(at, new ItemStack(id("ars_nouveau:source_gem").stack().getItem()));
            Item wanted = id("ars_nouveau:" + pair[1] + "_essence").stack().getItem();
            check(until(600, () -> chamber.stack.is(wanted)), "two " + pair[0] + " crystals left " + chamber.stack + " in the chamber");
            tick(40);
            int took = 10000 - jar.getSource();
            log("{} crystals: {} for {} Source", pair[0], chamber.stack, took);
            check(took == 2000, "the " + pair[1] + " essence took " + took + " Source, wanted 2000");
            put(at, Blocks.AIR);
        }
    }

    /** Crafts one item on an Enchanting Apparatus and returns it. */
    private ItemStack apparatus(ItemStack centre, List<ItemStack> around, int cost) {
        BlockPos top = at.above();
        put(at, BlockRegistry.ARCANE_CORE_BLOCK.get().defaultBlockState().setValue(BlockStateProperties.FACING, Direction.UP));
        put(top, BlockRegistry.ENCHANTING_APP_BLOCK.get());
        for (int i = 0; i < around.size(); i++) pedestal(at.offset(PEDESTALS[i][0], 0, PEDESTALS[i][1]), around.get(i));
        SourceJarTile jar = sourceJar(at.offset(5, 0, 0), 10000);
        EnchantingApparatusTile tile = be(top);
        use(top, centre);
        check(tile.isCrafting, "the apparatus did not start");
        check(until(400, () -> !tile.isCrafting), "the apparatus never finished");
        int took = 10000 - jar.getSource();
        check(took == cost, "the apparatus took " + took + " Source, wanted " + cost);
        for (int i = 0; i < around.size(); i++) {
            ItemStack left = this.<ArcanePedestalTile>be(at.offset(PEDESTALS[i][0], 0, PEDESTALS[i][1])).getStack();
            check(left.isEmpty(), "the apparatus left " + left + " on a pedestal");
        }
        return tile.getStack();
    }

    private void wandCap() {
        ItemStack gem = id("ars_nouveau:source_gem").stack(), none = ItemStack.EMPTY;
        Item inert = ATRegistry.WAND_CAP_SOURCE_GEM_INERT.get();
        int made = craft(inert, List.of(gem, gem, gem, gem, none, gem, none, none, none), List.of("ordo"));
        check(made == 1, "five Source Gems made " + made + " inert caps");
        ItemStack brass = id("thaumaturge:ingot_brass").stack();
        check(brass.is(ItemTags.create(ResourceLocation.parse("c:ingots/brass"))), brass + " is not a brass ingot");
        ItemStack cap = apparatus(new ItemStack(inert), List.of(brass, brass.copy(), id("thaumaturge:salis_mundus").stack(), gem.copy()), 1500);
        check(cap.is(ATRegistry.WAND_CAP_SOURCE_GEM.get()), "the apparatus made " + cap + ", wanted a Source Gem Wand Cap");
    }

    private void adeptFocus() {
        Spell spell = new Spell(MethodTouch.INSTANCE, EffectHarm.INSTANCE);
        ItemStack novice = new ItemStack(ATRegistry.SOURCE_FOCUS_NOVICE.get());
        novice.set(ATRegistry.BOUND_ARS_SPELL.get(), spell);
        ItemStack made = apparatus(novice, List.of(id("thaumaturge:ingot_thaumium").stack(), id("thaumaturge:ingot_thaumium").stack(),
                id("ars_nouveau:source_gem").stack(), id("ars_nouveau:manipulation_essence").stack(),
                crystal("aer"), crystal("ignis"), crystal("aqua"), crystal("terra")), 2500);
        check(made.is(ATRegistry.SOURCE_FOCUS_ADEPT.get()), "the apparatus made " + made + ", wanted an Adept Source Focus");
        check(spell.equals(made.get(ATRegistry.BOUND_ARS_SPELL.get())), "the Adept Source Focus holds " + made.get(ATRegistry.BOUND_ARS_SPELL.get()));
    }

    // --- golems ---

    private void kiln() {
        EntityThaumaturgeGolem golem = TTEntities.THAUMATURGE_GOLEM.get().create(level);
        golem.setProperties(GolemProperties.createDefault().withMaterial(ATCritters.BLAZING_ARCHWOOD.get()));
        golem.moveTo(Vec3.atBottomCenterOf(at));
        BlockPos smoker = at.east(2), blast = at.north(2), chest = at.west(2);
        put(smoker, Blocks.SMOKER);
        put(blast, Blocks.BLAST_FURNACE);
        put(chest, Blocks.CHEST);
        Container box = be(chest);
        box.setItem(0, new ItemStack(Items.COAL, 32));
        for (int i = 0; i < 6; i++) KilnKeeperWork.pulse(level, golem);
        int keep = ATGolemTables.kiln().keepStocked();
        for (BlockPos pos : List.of(smoker, blast)) {
            ItemStack fuel = level.getCapability(Capabilities.ItemHandler.BLOCK, pos, Direction.NORTH).getStackInSlot(0);
            check(fuel.is(Items.COAL) && fuel.getCount() == keep, level.getBlockState(pos).getBlock() + " holds " + fuel + ", wanted " + keep + " coal");
        }
        check(box.getItem(0).getCount() == 32 - 2 * keep, "the chest holds " + box.getItem(0) + " of 32 coal");
    }

    private void ferry() {
        BlockPos dest = at.offset(-6, 0, 0), from = dest.offset(2, 1, 2);
        put(from.below(), Blocks.STONE);
        SourceJarTile full = sourceJar(from, 10000), empty = sourceJar(dest, 0);
        SealHandler.place(level, new SealPos(dest, Direction.UP), ArsThaumaturgia.id("source_ferry"), ATCritters.SOURCE_FERRY.get(), player);

        ItemStack placer = new ItemStack(TTItems.GOLEM_PLACER.get());
        placer.set(TTDataComponents.GOLEM_PROPERTIES.get(), GolemProperties.createDefault().withMaterial(ATCritters.BLAZING_ARCHWOOD.get()));
        BlockPos spot = at.offset(-2, 0, 1);
        use(spot.below(), placer);
        var golems = level.getEntitiesOfClass(EntityThaumaturgeGolem.class, new AABB(spot).inflate(2));
        if (!check(golems.size() == 1, golems.size() + " golems stood up")) return;
        EntityThaumaturgeGolem golem = golems.getFirst();

        if (!check(until(1200, () -> SourceFerrySealBehavior.carried(golem) > 0), "the golem never collected Source")) return;
        int load = SourceFerrySealBehavior.carried(golem);
        log("the ferry golem took {} of 10,000", load);
        check(load == 5000, "one trip carried " + load + " Source, wanted 5000");
        check(full.getSource() == 5000, "the first jar kept " + full.getSource() + ", wanted 5000");
        check(until(1200, () -> empty.getSource() > 0), "the golem never delivered");
        check(empty.getSource() == 5000, "one trip delivered " + empty.getSource() + ", wanted 5000");
    }

    // --- Containment Jar ---

    private void slimeComparator() {
        setAura(0, 0);
        put(at, BlockRegistry.MOB_JAR.get());
        MobJarTile jar = be(at);
        jar.setEntityData(TTEntities.THAUMIC_SLIME.get().create(level));
        // A comparator placed without a facing reads the block to its north.
        BlockPos reader = at.south();
        put(reader, Blocks.COMPARATOR);
        for (int[] want : new int[][] {{0, 0}, {32, 8}, {64, 15}}) {
            vitium(jar, want[0]);
            tick(6);
            int shown = this.<ComparatorBlockEntity>be(reader).getOutputSignal();
            log("slime jar with {} Vitium: {}", want[0], shown);
            check(shown == want[1], want[0] + " of 64 Vitium gave a signal of " + shown + ", wanted " + want[1]);
        }
        // 2 Vitium reads as 0. The Flux it takes in has to move the comparator without any other block change.
        vitium(jar, 2);
        tick(6);
        check(this.<ComparatorBlockEntity>be(reader).getOutputSignal() == 0, "2 of 64 Vitium already gave a signal");
        setAura(0, 60);
        check(until(1200, () -> this.<ComparatorBlockEntity>be(reader).getOutputSignal() >= 1), "the comparator missed the Flux the slime took in, "
                + CritterJarBehaviors.SlimeJar.extra(jar).getFloat(CritterJarBehaviors.VITIUM_KEY) + " Vitium stored");
        setAura(0, 0);
    }

    private static void vitium(MobJarTile jar, float amount) {
        CompoundTag tag = CritterJarBehaviors.SlimeJar.extra(jar);
        tag.putFloat(CritterJarBehaviors.VITIUM_KEY, amount);
        jar.setExtraDataTag(tag);
        jar.setChanged();
    }

    // --- Aura Grove ---

    private void grove() {
        var feature = level.registryAccess().registryOrThrow(Registries.CONFIGURED_FEATURE)
                .getHolderOrThrow(ResourceKey.create(Registries.CONFIGURED_FEATURE, ArsThaumaturgia.id("aura_grove")));
        stand(player, at.offset(0, 0, 14));
        int berries = 0, blooms = 0;
        for (int round = 0; round < 6; round++) {
            for (BlockPos p : BlockPos.betweenClosed(at.offset(-9, 0, -9), at.offset(9, 10, 9))) {
                if (!level.getBlockState(p).isAir()) level.setBlock(p, Blocks.AIR.defaultBlockState(), Block.UPDATE_CLIENTS | Block.UPDATE_KNOWN_SHAPE);
            }
            for (BlockPos p : BlockPos.betweenClosed(at.offset(-9, -1, -9), at.offset(9, -1, 9))) {
                level.setBlock(p, Blocks.GRASS_BLOCK.defaultBlockState(), Block.UPDATE_CLIENTS | Block.UPDATE_KNOWN_SHAPE);
            }
            if (!check(feature.value().place(level, level.getChunkSource().getGenerator(), level.random, at), "grove " + round + " did not grow")) return;
            Set<Long> trunks = new HashSet<>();
            for (BlockPos p : BlockPos.betweenClosed(at.offset(-8, 0, -8), at.offset(8, 8, 8))) {
                BlockState state = level.getBlockState(p);
                if (state.is(ATWorldgen.GROVE_TRUNK)) trunks.add(ChunkPos.asLong(p.getX(), p.getZ()));
                if (state.is(BlockRegistry.SOURCEBERRY_BUSH.get())) berries++;
                if (state.is(BlockRegistry.MAGE_BLOOM_CROP.get())) blooms++;
            }
            check(trunks.size() == 7, "grove " + round + " has " + trunks.size() + " trees, wanted 7");
            BlockEntityPedestal pedestal = be(at);
            check(pedestal.getItem().is(id("thaumaturge:curio_arcane").stack().getItem()), "the grove's pedestal holds " + pedestal.getItem());
        }
        log("six groves: {} Sourceberry bushes, {} Magebloom", berries, blooms);
        check(berries > 0, "six groves grew no Sourceberry bush");
        check(blooms > 0, "six groves grew no Magebloom");
    }

    /** Kept apart so its classes load only beside Thaumaturgic Tinkerer. */
    private static final class TinkererScenes {
        private static AgronomicSourcelinkTile link(PageClaimsSelfTest t) {
            t.put(t.at, BlockRegistry.AGRONOMIC_SOURCELINK.get());
            t.put(t.at.offset(3, 0, 3), Blocks.GLOWSTONE);
            AgronomicSourcelinkTile link = t.be(t.at);
            // A sourcelink only signs up for crop growth when the game time is a multiple of 120.
            t.check(t.until(130, () -> link.registered), "the Agronomic Sourcelink never signed up for crop growth");
            return link;
        }

        /** Source the sourcelink takes from one growth step at {@code pos}. The event reads the grown crop from the level. */
        private static int step(PageClaimsSelfTest t, AgronomicSourcelinkTile link, BlockPos pos, BlockState crop) {
            t.put(pos, crop);
            t.put(pos, crop.setValue(BlockStateProperties.AGE_7, 1));
            int before = link.getSource();
            CommonHooks.fireCropGrowPost(t.level, pos, crop);
            return link.getSource() - before;
        }

        private static void grain(PageClaimsSelfTest t) {
            AgronomicSourcelinkTile link = link(t);
            BlockPos soil = t.at.east(2), crop = soil.above();
            t.put(soil, Blocks.FARMLAND.defaultBlockState().setValue(FarmBlock.MOISTURE, FarmBlock.MAX_MOISTURE));
            int wheat = step(t, link, crop, Blocks.WHEAT.defaultBlockState());
            int grain = step(t, link, crop, com.thaumaturgictinkerer.TTKRegistry.INFUSED_GRAIN.get().defaultBlockState());
            log("one growth step: wheat {}, Infused Grain {}", wheat, grain);
            t.check(wheat == 20, "wheat gave the sourcelink " + wheat + " Source, wanted 20");
            t.check(grain - wheat == 30, "Infused Grain gave " + (grain - wheat) + " more than wheat, wanted 30");
        }

        /** The same claim with seeds planted by hand and left alone. High Aqua makes the grain grow in seconds. */
        private static void grainGrowth(PageClaimsSelfTest t) {
            AgronomicSourcelinkTile link = link(t);
            BlockPos soil = t.at.offset(2, 0, 0), crop = soil.above();
            t.put(soil, Blocks.FARMLAND.defaultBlockState().setValue(FarmBlock.MOISTURE, FarmBlock.MAX_MOISTURE));
            ItemStack seeds = com.thaumaturgictinkerer.crops.InfusedSeedsItem.write(
                    new ItemStack(com.thaumaturgictinkerer.TTKRegistry.INFUSED_SEEDS.get()), ResourceLocation.parse("thaumaturge:aqua"), Map.of("aqua", 50));
            t.use(soil, seeds);
            Block grain = com.thaumaturgictinkerer.TTKRegistry.INFUSED_GRAIN.get();
            if (!t.check(t.level.getBlockState(crop).is(grain), "the seeds planted " + t.level.getBlockState(crop))) return;
            int before = link.getSource();
            if (!t.check(t.until(6000, () -> t.level.getBlockState(crop).getOptionalValue(BlockStateProperties.AGE_7).orElse(0) >= 3),
                    "the Infused Grain never grew")) return;
            t.tick(5);
            int gained = link.getSource() - before;
            log("three growth steps of planted Infused Grain gave {} Source", gained);
            t.check(gained >= 90, "planted Infused Grain grew three steps and gave the Agronomic Sourcelink " + gained + " Source, wanted 30 extra each");
        }

        /** A whole enchanting run on a spell book, with every Ars Nouveau light the page names on the pillars. */
        private static void enchanter(PageClaimsSelfTest t) {
            t.put(t.at, com.thaumaturgictinkerer.TTKRegistry.ENCHANTER.get());
            com.thaumaturgictinkerer.enchant.EnchanterBlockEntity enchanter = t.be(t.at);
            List<String> tops = List.of("source_lamp", "sconce", "archwood_sconce", "sourcestone_sconce", "polished_sconce", "source_lamp");
            int[][] spots = {{3, 0}, {-3, 0}, {2, 3}, {-2, 3}, {2, -3}, {-2, -3}};
            for (int[] spot : spots) for (int y = 0; y < 2; y++) t.put(t.at.offset(spot[0], y, spot[1]), id("thaumaturge:obsidian_tile").block());
            // Five pillars first, so a light the enchanter ignores cannot hide behind the others.
            for (int i = 0; i < 5; i++) t.put(t.at.offset(spots[i][0], 2, spots[i][1]), id("ars_nouveau:" + tops.get(i)).block());

            ItemStack book = id("ars_nouveau:novice_spell_book").stack();
            t.use(t.at, book);
            t.check(book.isEmpty() && enchanter.held().is(id("ars_nouveau:novice_spell_book").stack().getItem()), "the enchanter holds " + enchanter.held());

            ItemStack wand = new ItemStack(TTItems.WAND.get());
            wand.set(TTDataComponents.WAND_PARTS.get(), new WandParts(TTWandParts.CAP_VOID.get(), TTWandParts.ROD_SILVERWOOD.get(), false));
            WandVisHelper.fill(wand);
            var working = com.thaumaturgictinkerer.enchant.EnchanterBlockEntity.Phase.WORKING;
            enchanter.start(t.player, wand);
            t.check(enchanter.phase() != working, "the enchanter ran on five pillars");
            t.put(t.at.offset(spots[5][0], 2, spots[5][1]), id("ars_nouveau:" + tops.get(5)).block());
            var full = WandVisHelper.getAllVis(wand);
            enchanter.start(t.player, wand);
            if (!t.check(enchanter.phase() == working, "the enchanter did not start under " + tops)) return;
            t.check(!full.equals(WandVisHelper.getAllVis(wand)), "the enchanter took no Vis from the wand");
            t.check(t.until(100, () -> enchanter.phase() != working), "the enchanter never finished");
            log("the enchanter made {}", enchanter.held().getTagEnchantments());
            t.check(enchanter.held().getTagEnchantments().size() == 1, "the spell book came out with " + enchanter.held().getTagEnchantments());
        }
    }
}
