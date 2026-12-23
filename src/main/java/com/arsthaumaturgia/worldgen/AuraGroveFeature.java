package com.arsthaumaturgia.worldgen;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import com.leclowndu93150.thaumaturge.content.aura.node.NodeGenerator;
import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.tags.BlockTags;
import net.minecraft.util.ExtraCodecs;
import net.minecraft.util.RandomSource;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.WorldGenLevel;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.CropBlock;
import net.minecraft.world.level.block.FarmBlock;
import net.minecraft.world.level.block.LeavesBlock;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.level.levelgen.feature.Feature;
import net.minecraft.world.level.levelgen.feature.FeaturePlaceContext;
import net.minecraft.world.level.levelgen.feature.configurations.FeatureConfiguration;
import net.minecraft.world.level.levelgen.feature.stateproviders.BlockStateProvider;

import java.util.Optional;

/**
 * Archwood Aura Grove: a ring of old Archwood trunks around a strong Aura Node, Source Berry bushes and Magebloom on
 * the floor, and a ruined pedestal of ancient stone holding a curiosity. Every block and number comes from the
 * configured feature JSON, so packs can restyle or retune groves.
 */
public class AuraGroveFeature extends Feature<AuraGroveFeature.Config> {

    public record Config(BlockStateProvider trunk, BlockStateProvider crown, BlockStateProvider flora,
                         BlockStateProvider ruin, BlockState pedestal, Optional<ItemStack> pedestalItem,
                         int ringRadius, int trunks, int minTrunkHeight, int maxTrunkHeight, int floraTries,
                         int nodeAura, int nodeHeight) implements FeatureConfiguration {
        public static final Codec<Config> CODEC = RecordCodecBuilder.create(i -> i.group(
                BlockStateProvider.CODEC.fieldOf("trunk").forGetter(Config::trunk),
                BlockStateProvider.CODEC.fieldOf("crown").forGetter(Config::crown),
                BlockStateProvider.CODEC.fieldOf("flora").forGetter(Config::flora),
                BlockStateProvider.CODEC.fieldOf("ruin").forGetter(Config::ruin),
                BlockState.CODEC.fieldOf("pedestal").forGetter(Config::pedestal),
                ItemStack.CODEC.optionalFieldOf("pedestal_item").forGetter(Config::pedestalItem),
                ExtraCodecs.intRange(3, 12).optionalFieldOf("ring_radius", 6).forGetter(Config::ringRadius),
                ExtraCodecs.intRange(3, 16).optionalFieldOf("trunks", 7).forGetter(Config::trunks),
                ExtraCodecs.intRange(1, 16).optionalFieldOf("min_trunk_height", 3).forGetter(Config::minTrunkHeight),
                ExtraCodecs.intRange(1, 16).optionalFieldOf("max_trunk_height", 6).forGetter(Config::maxTrunkHeight),
                ExtraCodecs.intRange(0, 64).optionalFieldOf("flora_tries", 18).forGetter(Config::floraTries),
                ExtraCodecs.intRange(10, 1000).optionalFieldOf("node_aura", 220).forGetter(Config::nodeAura),
                ExtraCodecs.intRange(1, 8).optionalFieldOf("node_height", 3).forGetter(Config::nodeHeight)
        ).apply(i, Config::new));
    }

    public AuraGroveFeature() {
        super(Config.CODEC);
    }

    @Override
    public boolean place(FeaturePlaceContext<Config> ctx) {
        WorldGenLevel level = ctx.level();
        RandomSource random = ctx.random();
        Config cfg = ctx.config();
        BlockPos centre = surface(level, ctx.origin());
        if (!isSoil(level, centre.below()) || !level.getBlockState(centre).canBeReplaced()) return false;

        // trunks: a broken ring of old Archwood, some with a tuft of leaves left on top
        int r = cfg.ringRadius();
        double offset = random.nextDouble() * Math.PI * 2;
        for (int t = 0; t < cfg.trunks(); t++) {
            double a = offset + t * Math.PI * 2 / cfg.trunks();
            BlockPos base = surface(level, centre.offset((int) Math.round(Math.cos(a) * r), 0, (int) Math.round(Math.sin(a) * r)));
            if (Math.abs(base.getY() - centre.getY()) > 4 || !isSoil(level, base.below())) continue;
            int h = cfg.minTrunkHeight() + random.nextInt(Math.max(1, cfg.maxTrunkHeight() - cfg.minTrunkHeight() + 1));
            BlockPos top = base;
            for (int y = 0; y < h; y++) {
                BlockPos p = base.above(y);
                if (!replaceable(level, p)) break;
                level.setBlock(p, cfg.trunk().getState(random, p), Block.UPDATE_CLIENTS);
                top = p;
            }
            if (random.nextInt(3) > 0) {
                for (BlockPos p : BlockPos.betweenClosed(top.offset(-1, 0, -1), top.offset(1, 1, 1))) {
                    if (level.getBlockState(p).isAir() && random.nextInt(3) > 0) {
                        BlockState leaf = cfg.crown().getState(random, p);
                        // leftover leaves have no trunk path to keep them, so they are set persistent
                        if (leaf.hasProperty(LeavesBlock.PERSISTENT)) leaf = leaf.setValue(LeavesBlock.PERSISTENT, true);
                        level.setBlock(p, leaf, Block.UPDATE_CLIENTS);
                    }
                }
            }
        }

        // ruined pedestal ring in the middle
        for (int dx = -1; dx <= 1; dx++) {
            for (int dz = -1; dz <= 1; dz++) {
                if (dx == 0 && dz == 0) continue;
                BlockPos p = centre.offset(dx, -1, dz);
                if (random.nextInt(4) > 0 && isSoil(level, p)) level.setBlock(p, cfg.ruin().getState(random, p), Block.UPDATE_CLIENTS);
            }
        }
        level.setBlock(centre.below(), cfg.ruin().getState(random, centre.below()), Block.UPDATE_CLIENTS);
        level.setBlock(centre, cfg.pedestal(), Block.UPDATE_CLIENTS);
        cfg.pedestalItem().ifPresent(stack -> putOnPedestal(level, centre, stack.copy()));

        // Source Berries and Magebloom on the grass between pedestal and trunks
        for (int i = 0; i < cfg.floraTries(); i++) {
            int dx = random.nextInt(r * 2 - 1) - (r - 1);
            int dz = random.nextInt(r * 2 - 1) - (r - 1);
            if (dx * dx + dz * dz < 4 || dx * dx + dz * dz >= r * r) continue;
            BlockPos p = surface(level, centre.offset(dx, 0, dz));
            if (!level.getBlockState(p).isAir() || !level.getBlockState(p.below()).is(BlockTags.DIRT)) continue;
            BlockState flower = cfg.flora().getState(random, p);
            // crops such as Magebloom keep a patch of old tilled soil under them
            if (flower.getBlock() instanceof CropBlock) level.setBlock(p.below(), Blocks.FARMLAND.defaultBlockState().setValue(FarmBlock.MOISTURE, FarmBlock.MAX_MOISTURE), Block.UPDATE_CLIENTS);
            if (flower.canSurvive(level, p)) level.setBlock(p, flower, Block.UPDATE_CLIENTS);
        }

        // the strong Aura Node the grove grew around
        BlockPos nodePos = centre.above(cfg.nodeHeight());
        if (level.getBlockState(nodePos).isAir()) {
            NodeGenerator.createRandomNodeAt(level, nodePos, random, false, false, false,
                    NodeGenerator.DEFAULT_SPECIAL_RARITY, cfg.nodeAura());
        }
        return true;
    }

    private static BlockPos surface(WorldGenLevel level, BlockPos pos) {
        // finished chunks keep no worldgen heightmap (placed by command or in a loaded world)
        Heightmap.Types type = level.getChunk(pos).hasPrimedHeightmap(Heightmap.Types.WORLD_SURFACE_WG)
                ? Heightmap.Types.WORLD_SURFACE_WG : Heightmap.Types.WORLD_SURFACE;
        int y = level.getHeight(type, pos.getX(), pos.getZ());
        return new BlockPos(pos.getX(), y, pos.getZ());
    }

    private static boolean isSoil(WorldGenLevel level, BlockPos pos) {
        return level.getBlockState(pos).is(BlockTags.DIRT);
    }

    private static boolean replaceable(WorldGenLevel level, BlockPos pos) {
        BlockState s = level.getBlockState(pos);
        return s.isAir() || s.canBeReplaced() || s.is(BlockTags.LEAVES) || s.is(BlockTags.FLOWERS);
    }

    /** Fills the pedestal through its saved data so no client sync runs during world generation. */
    private static void putOnPedestal(WorldGenLevel level, BlockPos pos, ItemStack stack) {
        BlockEntity be = level.getBlockEntity(pos);
        if (be == null || stack.isEmpty()) return;
        HolderLookup.Provider registries = level.registryAccess();
        CompoundTag tag = be.saveWithoutMetadata(registries);
        tag.put("Item", stack.save(registries));
        be.loadWithComponents(tag, registries);
        be.setChanged();
    }
}
