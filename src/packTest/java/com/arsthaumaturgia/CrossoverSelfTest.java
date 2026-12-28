package com.arsthaumaturgia;

import com.arsthaumaturgia.block.ArsBlockHooks;
import com.arsthaumaturgia.compat.OptionalCompat;
import com.arsthaumaturgia.item.SpellboundGear;
import com.hollingsworth.arsnouveau.api.registry.PerkRegistry;
import com.hollingsworth.arsnouveau.setup.registry.CapabilityRegistry;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;

import java.util.List;

/** Checks the design-r1 crossover content, with each optional mod checked only when it is installed. */
final class CrossoverSelfTest {
    private CrossoverSelfTest() {}

    static void run(ServerLevel level, List<String> failures) {
        BlockPos base = level.getSharedSpawnPos().offset(-60, 0, 60).atY(210);
        clear(level, base);

        ItemStack traveller = new ItemStack(BuiltInRegistries.ITEM.get(ResourceLocation.parse("thaumaturge:traveller_boots")));
        if (!traveller.is(SpellboundGear.TAG)) failures.add("traveller_boots missing from spellbound_gear tag");
        if (!"land".equals(SpellboundGear.trigger(traveller))) failures.add("traveller_boots trigger not 'land'");

        // Candles around a brazier: 4 candles at 5% each take 20% off and add 4 to the range.
        for (int i = 0; i < 4; i++) level.setBlock(base.offset(i - 2, 0, 2), Blocks.CANDLE.defaultBlockState(), Block.UPDATE_CLIENTS);
        if (ArsBlockHooks.count(level, base, ArsBlockHooks.RITUAL_CANDLES, 3, 0) != 0)
            failures.add("Zero candle limit still counted a candle");
        if (com.arsthaumaturgia.infusion.InfusionSource.chunk(Integer.MAX_VALUE, 2000) != 1000)
            failures.add("Large infusion cost overflowed");
        if (ArsBlockHooks.ritualCost(level, base, 1000) != 800) failures.add("ritual candle cost " + ArsBlockHooks.ritualCost(level, base, 1000));
        if (ArsBlockHooks.ritualRange(level, base, 6) != 10) failures.add("ritual candle range " + ArsBlockHooks.ritualRange(level, base, 6));

        if (OptionalCompat.loaded(OptionalCompat.BASES)) Bases.run(level, base.offset(20, 0, 0), failures);
        if (OptionalCompat.loaded(OptionalCompat.TAINTED)) Tainted.run(level, base.offset(0, 0, 20), failures);
        if (OptionalCompat.loaded(OptionalCompat.EXPLORATION)) Exploration.run(level, base.offset(-20, 0, 0), failures);
        if (OptionalCompat.loaded(OptionalCompat.TINKERER)) Tinkerer.run(level, base.offset(0, 0, -20), failures);
        clear(level, base);
    }

    static void clear(ServerLevel level, BlockPos base) {
        for (BlockPos p : BlockPos.betweenClosed(base.offset(-26, -1, -26), base.offset(26, 3, 26))) {
            if (!level.getBlockState(p).isAir()) level.setBlock(p, Blocks.AIR.defaultBlockState(), Block.UPDATE_CLIENTS);
        }
    }

    static boolean recipe(ServerLevel level, String path) {
        return level.getRecipeManager().byKey(ArsThaumaturgia.id(path)).isPresent();
    }

    static final class Bases {
        static void run(ServerLevel level, BlockPos pos, List<String> failures) {
            level.setBlock(pos, com.arsthaumaturgia.compat.bases.BasesCompat.THAUMINITE_JAR.get().defaultBlockState(), Block.UPDATE_ALL);
            if (!(level.getBlockEntity(pos) instanceof com.arsthaumaturgia.compat.bases.ThauminiteSourceJarTile jar)) {
                failures.add("thauminite jar has no block entity");
            } else if (jar.getMaxSource() != 40000) {
                failures.add("thauminite jar capacity " + jar.getMaxSource());
            }
            if (level.getCapability(CapabilityRegistry.SOURCE_CAPABILITY, pos, null) == null) failures.add("thauminite jar has no Source capability");
            for (String r : List.of("arcane_workbench/thauminite_source_jar", "arcane_workbench/thauminite_relay",
                    "arcane_workbench/thauminite_spell_turret", "arcane_workbench/source_gem_casting_bracelet",
                    "infusion/node_focus_sourcebloom", "infusion/revolver_frame_sigil", "infusion/revolver_frame_glyph",
                    "infusion/revolver_frame_overcharge")) {
                if (!recipe(level, r)) failures.add("missing recipe " + r);
            }
        }
    }

    static final class Tainted {
        static void run(ServerLevel level, BlockPos pos, List<String> failures) {
            level.setBlock(pos, com.arsthaumaturgia.compat.tainted.TaintedCompat.UMBRAL_SOURCELINK.get().defaultBlockState(), Block.UPDATE_ALL);
            if (!(level.getBlockEntity(pos) instanceof com.arsthaumaturgia.compat.tainted.UmbralSourcelinkTile link)) {
                failures.add("umbral sourcelink has no block entity");
                return;
            }
            ItemEntity shard = new ItemEntity(level, pos.getX() + 0.5, pos.getY() + 1.2, pos.getZ() + 0.5,
                    new ItemStack(BuiltInRegistries.ITEM.get(ResourceLocation.parse("taintedmagic:fluxed_shard")), 2));
            level.addFreshEntity(shard);
            link.eatItems(level, 4);
            if (link.getSource() != 8) failures.add("umbral sourcelink ate shards for " + link.getSource());
            if (shard.isAlive()) failures.add("umbral sourcelink left the shards");
            link.setSource(link.getMaxSource() - 4);
            ItemEntity expensive = new ItemEntity(level, pos.getX() + 0.5, pos.getY() + 1.2, pos.getZ() + 0.5,
                    new ItemStack(BuiltInRegistries.ITEM.get(ResourceLocation.parse("taintedmagic:warped_shard"))));
            ItemEntity cheap = new ItemEntity(level, pos.getX() + 0.5, pos.getY() + 1.2, pos.getZ() + 0.5,
                    new ItemStack(BuiltInRegistries.ITEM.get(ResourceLocation.parse("taintedmagic:fluxed_shard")), 2));
            level.addFreshEntity(expensive);
            level.addFreshEntity(cheap);
            link.eatItems(level, 4);
            if (!expensive.isAlive() || !cheap.isAlive() || cheap.getItem().getCount() != 1 || link.getSource() != link.getMaxSource())
                failures.add("Umbral Sourcelink did not consume exactly one fitting shard");
            expensive.discard();
            cheap.discard();
            if (!recipe(level, "arcane_workbench/umbral_sourcelink")) failures.add("missing umbral sourcelink recipe");
            if (!recipe(level, "apparatus/shadowmetal_spell_katana")) failures.add("missing spell katana recipe");
            if (!new ItemStack(com.arsthaumaturgia.compat.tainted.TaintedCompat.SPELL_KATANA.get()).is(SpellboundGear.TAG)) {
                failures.add("spell katana missing from spellbound_gear tag");
            }
        }
    }

    static final class Exploration {
        static void run(ServerLevel level, BlockPos pos, List<String> failures) {
            for (String id : List.of("thaumaturgicexploration:meteor_boots", "thaumaturgicexploration:comet_boots")) {
                ItemStack boots = new ItemStack(BuiltInRegistries.ITEM.get(ResourceLocation.parse(id)));
                if (!boots.is(SpellboundGear.TAG)) failures.add(id + " missing from spellbound_gear tag");
                if (PerkRegistry.getPerkProvider(boots.getItem()) == null) failures.add(id + " has no thread slots");
            }
            level.setBlock(pos.east(), BuiltInRegistries.BLOCK.get(ResourceLocation.parse("thaumaturgicexploration:everburn_urn")).defaultBlockState(), Block.UPDATE_ALL);
            if (ArsBlockHooks.count(level, pos, ArsBlockHooks.VOLCANIC_FEEDERS, 2, 4) != 1) failures.add("everburn urn not a volcanic feeder");
            level.setBlock(pos.west(), BuiltInRegistries.BLOCK.get(ResourceLocation.parse("thaumaturgicexploration:floating_candle_white")).defaultBlockState(), Block.UPDATE_ALL);
            if (ArsBlockHooks.count(level, pos, ArsBlockHooks.RITUAL_CANDLES, 2, 8) != 1) failures.add("floating candle not a ritual candle");
        }
    }

    static final class Tinkerer {
        static void run(ServerLevel level, BlockPos pos, List<String> failures) {
            // Saplings beside Infused Farmland grow faster, Flourishing Archwood included
            BlockPos soil = pos.offset(0, 4, 6);
            level.setBlock(soil, net.minecraft.world.level.block.Blocks.DIRT.defaultBlockState(), Block.UPDATE_ALL);
            level.setBlock(soil.above(), BuiltInRegistries.BLOCK.get(ResourceLocation.parse("ars_nouveau:green_archwood_sapling")).defaultBlockState(), Block.UPDATE_ALL);
            if (!level.getBlockState(soil.above()).is(com.arsthaumaturgia.block.SaplingBoost.SAPLINGS)) failures.add("Flourishing Archwood sapling missing from boosted_saplings");
            if (com.arsthaumaturgia.block.SaplingBoost.nearSoil(level, soil.above())) failures.add("sapling boost fires with no Infused Farmland");
            level.setBlock(soil.east(), BuiltInRegistries.BLOCK.get(ResourceLocation.parse("thaumaturgictinkerer:infused_farmland")).defaultBlockState(), Block.UPDATE_ALL);
            if (!com.arsthaumaturgia.block.SaplingBoost.nearSoil(level, soil.above())) failures.add("sapling boost misses the Infused Farmland beside it");
            if (com.arsthaumaturgia.data.ATCrossoverTables.f("tinkerer", "sapling_growth_multiplier", 0f) < 2f) failures.add("sapling_growth_multiplier not read from the tinkerer table");
            for (BlockPos b : List.of(soil.above(), soil, soil.east())) level.removeBlock(b, false);
            if (!BuiltInRegistries.BLOCK.get(ResourceLocation.parse("thaumaturgictinkerer:infused_grain")).defaultBlockState()
                    .is(com.arsthaumaturgia.compat.tinkerer.TinkererCompat.INFUSED_CROPS)) {
                failures.add("infused grain missing from infused_crops tag");
            }
            if (!BuiltInRegistries.BLOCK.get(ResourceLocation.parse("ars_nouveau:source_lamp")).defaultBlockState()
                    .is(com.thaumaturgictinkerer.enchant.EnchanterBlockEntity.PILLAR_TOP)) {
                failures.add("source lamp is not an enchanter pillar top");
            }
            level.setBlock(pos, com.thaumaturgictinkerer.TTKRegistry.INTERFACE.get().defaultBlockState(), Block.UPDATE_ALL);
            level.setBlock(pos.above(2), BuiltInRegistries.BLOCK.get(ResourceLocation.parse("ars_nouveau:source_jar")).defaultBlockState(), Block.UPDATE_ALL);
            if (level.getBlockEntity(pos) instanceof com.thaumaturgictinkerer.transvector.InterfaceBlockEntity iface) {
                iface.link(pos.above(2));
                if (level.getCapability(CapabilityRegistry.SOURCE_CAPABILITY, pos, null) == null) {
                    failures.add("transvector interface does not pass Source");
                }
            } else {
                failures.add("transvector interface has no block entity");
            }
            soulSiphon(level, pos.offset(4, 0, 0), failures);
            mobilizer(level, pos.offset(8, 0, 0), failures);
            enchanter(level, pos.offset(12, 0, 0), failures);
        }

        static net.minecraft.world.level.block.state.BlockState block(String id) {
            return BuiltInRegistries.BLOCK.get(ResourceLocation.parse(id)).defaultBlockState();
        }

        static void soulSiphon(ServerLevel level, BlockPos pos, List<String> failures) {
            level.setBlock(pos.below(), Blocks.CHEST.defaultBlockState(), Block.UPDATE_ALL);
            level.setBlock(pos, block("ars_nouveau:mob_jar"), Block.UPDATE_ALL);
            level.setBlock(pos.east(2), block("ars_nouveau:source_jar"), Block.UPDATE_ALL);
            if (!(level.getBlockEntity(pos.east(2)) instanceof com.hollingsworth.arsnouveau.common.block.tile.SourceJarTile src)
                    || !(level.getBlockEntity(pos) instanceof com.hollingsworth.arsnouveau.common.block.tile.MobJarTile jar)) {
                failures.add("soul siphon setup failed");
                return;
            }
            src.setSource(1000);
            jar.setEntityData(new net.minecraft.world.entity.animal.Cow(net.minecraft.world.entity.EntityType.COW, level));
            ItemStack made = com.arsthaumaturgia.compat.tinkerer.SoulSiphon.siphon(level, jar);
            if (!(made.getItem() instanceof com.thaumaturgictinkerer.summon.MobAspectItem)) failures.add("soul siphon made " + made);
            if (src.getSource() != 800) failures.add("soul siphon took " + (1000 - src.getSource()) + " Source");
            if (level.getBlockEntity(pos.below()) instanceof net.minecraft.world.level.block.entity.ChestBlockEntity chest) {
                if (!(chest.getItem(0).getItem() instanceof com.thaumaturgictinkerer.summon.MobAspectItem)) failures.add("soul aspect not put in chest below");
            }
            src.setSource(0);
            if (!com.arsthaumaturgia.compat.tinkerer.SoulSiphon.siphon(level, jar).isEmpty()) failures.add("soul siphon worked with no Source");
        }

        static void mobilizer(ServerLevel level, BlockPos pos, List<String> failures) {
            level.setBlock(pos, block("ars_nouveau:source_jar"), Block.UPDATE_ALL);
            if (level.getBlockEntity(pos) instanceof com.hollingsworth.arsnouveau.common.block.tile.SourceJarTile src) src.setSource(777);
            level.setBlock(pos.south(), block("ars_nouveau:mob_jar"), Block.UPDATE_ALL);
            if (level.getBlockEntity(pos.south()) instanceof com.hollingsworth.arsnouveau.common.block.tile.MobJarTile jar) {
                jar.setEntityData(new net.minecraft.world.entity.animal.Cow(net.minecraft.world.entity.EntityType.COW, level));
            }
            for (BlockPos from : List.of(pos, pos.south())) {
                var cargo = com.thaumaturgictinkerer.device.BlockMover.take(level, from);
                com.thaumaturgictinkerer.device.BlockMover.clear(level, from);
                cargo.placeAt(level, from.above());
            }
            if (!(level.getBlockEntity(pos.above()) instanceof com.hollingsworth.arsnouveau.common.block.tile.SourceJarTile moved) || moved.getSource() != 777) {
                failures.add("mobilizer lost Source Jar contents");
            }
            if (!(level.getBlockEntity(pos.south().above()) instanceof com.hollingsworth.arsnouveau.common.block.tile.MobJarTile movedJar) || movedJar.getEntity() == null) {
                failures.add("mobilizer lost Containment Jar mob");
            }
        }

        static void enchanter(ServerLevel level, BlockPos pos, List<String> failures) {
            var enchantments = level.registryAccess().registryOrThrow(net.minecraft.core.registries.Registries.ENCHANTMENT);
            ItemStack book = new ItemStack(BuiltInRegistries.ITEM.get(ResourceLocation.parse("ars_nouveau:apprentice_spell_book")));
            ItemStack robe = new ItemStack(BuiltInRegistries.ITEM.get(ResourceLocation.parse("ars_nouveau:sorcerer_robes")));
            for (String id : List.of("ars_thaumaturgia:deep_reserve", "ars_thaumaturgia:wellspring", "ars_nouveau:mana_boost", "ars_nouveau:mana_regen")) {
                var holder = enchantments.getHolder(net.minecraft.resources.ResourceKey.create(net.minecraft.core.registries.Registries.ENCHANTMENT, ResourceLocation.parse(id)));
                if (holder.isEmpty()) { failures.add("missing enchantment " + id); continue; }
                if (holder.get().getData(com.thaumaturgictinkerer.TTDataMaps.ENCHANTER_COST) == null) failures.add(id + " has no enchanter cost");
                boolean bookEnchant = id.startsWith("ars_thaumaturgia");
                if (!holder.get().value().isSupportedItem(bookEnchant ? book : robe)) failures.add(id + " does not fit " + (bookEnchant ? "spell book" : "mage armor"));
            }
            level.setBlock(pos, com.thaumaturgictinkerer.TTKRegistry.ENCHANTER.get().defaultBlockState(), Block.UPDATE_ALL);
            if (level.getBlockEntity(pos) instanceof com.thaumaturgictinkerer.enchant.EnchanterBlockEntity enchanter) {
                ItemStack hand = book.copy();
                if (!com.arsthaumaturgia.compat.tinkerer.TinkererCompat.placeOnEnchanter(enchanter, hand, false) || !hand.isEmpty() || !enchanter.held().is(book.getItem())) {
                    failures.add("spell book does not sit on the Osmotic Enchanter");
                }
                enchanter.setHeld(ItemStack.EMPTY);
                hand = book.copy();
                if (!com.arsthaumaturgia.compat.tinkerer.TinkererCompat.placeOnEnchanter(enchanter, hand, true) || hand.getCount() != 1) {
                    failures.add("the Osmotic Enchanter took a spell book from a Creative player");
                }
                enchanter.setHeld(ItemStack.EMPTY);
                if (!enchanter.accepts(robe) && !com.arsthaumaturgia.compat.tinkerer.TinkererCompat.placeOnEnchanter(enchanter, robe.copy(), false)) {
                    failures.add("mage armor does not sit on the Osmotic Enchanter");
                }
                enchanter.setHeld(ItemStack.EMPTY);
            } else {
                failures.add("enchanter has no block entity");
            }
        }
    }
}
