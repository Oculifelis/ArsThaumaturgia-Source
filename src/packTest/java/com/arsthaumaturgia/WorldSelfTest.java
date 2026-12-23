package com.arsthaumaturgia;

import com.arsthaumaturgia.block.AurelianSourcelinkBlockEntity;
import com.arsthaumaturgia.critter.BuddingVisCrystalBlock;
import com.arsthaumaturgia.registry.ATCritters;
import com.arsthaumaturgia.registry.ATRegistry;
import com.arsthaumaturgia.worldgen.ATWorldgen;
import com.leclowndu93150.thaumaturge.api.essentia.EssentiaCrystalAccess;
import com.leclowndu93150.thaumaturge.content.aura.AuraManager;
import com.leclowndu93150.thaumaturge.content.infusion.BlockEntityPedestal;
import com.leclowndu93150.thaumaturge.registry.TTBlocks;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.MinecraftServer;
import net.minecraft.tags.TagKey;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.biome.Biome;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.chunk.ChunkAccess;
import net.minecraft.world.level.chunk.LevelChunk;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

/** What the world does by itself: budding crystals on random ticks and Aura Groves in new land. */
final class WorldSelfTest extends WorkshopStage {
    private static final TagKey<Biome> GROVE_BIOMES = TagKey.create(Registries.BIOME, ArsThaumaturgia.id("has_aura_grove"));

    private WorldSelfTest(MinecraftServer server, List<String> failures) throws Exception {
        super(server, failures);
    }

    static void run(MinecraftServer server, List<String> failures) {
        try {
            new WorldSelfTest(server, failures).all();
        } catch (Exception e) {
            failures.add("WorldSelfTest: " + e);
        }
    }

    @Override
    protected void scenes() {
        scene("budding crystals on random ticks", this::budding);
        scene("an Aura Grove in new land", this::grove);
    }

    // --- budding crystals ---

    private static int size(BlockState cluster) {
        return cluster.getValue(BuddingVisCrystalBlock.sizeProperty(cluster));
    }

    /** Steps every face has grown, and any face that holds the wrong thing. */
    private int grown(BlockPos pos, BuddingVisCrystalBlock block) {
        int n = 0;
        for (Direction d : Direction.values()) {
            BlockState there = level.getBlockState(pos.relative(d));
            if (there.isAir() || there.is(Blocks.STONE)) continue;
            if (check(there.is(block.cluster()), block + " grew " + there)) n += size(there) + 1;
        }
        return n;
    }

    private void budding() {
        List<String> aspects = new ArrayList<>(ATCritters.BUDDING.keySet());
        check(aspects.size() == 7, "there are " + aspects.size() + " budding crystals");
        List<BlockPos> spots = new ArrayList<>();
        for (int i = 0; i < aspects.size(); i++) {
            BlockPos pos = at.offset(-6 + i % 4 * 4, 3, i < 4 ? -4 : 2);
            put(pos, ATCritters.BUDDING.get(aspects.get(i)).get());
            spots.add(pos);
        }
        BlockPos wall = spots.getFirst().above();
        put(wall, Blocks.STONE);
        LevelChunk chunk = level.getChunkAt(at);
        int base = aura(0, 0).getBase();
        int[] steps = {0};
        Runnable tick = () -> {
            // Between starving and rich, where Thaumaturge's own clusters stay as they are.
            aura(0, 0).setVis(base);
            aura(0, 0).setFlux(0);
            level.tickChunk(chunk, 4096);
            steps[0] = 0;
            for (int i = 0; i < spots.size(); i++) steps[0] += grown(spots.get(i), ATCritters.BUDDING.get(aspects.get(i)).get());
        };
        for (int i = 0; i < 25; i++) tick.run();
        log("budding crystals grew {} steps in 25 rounds of random ticks", steps[0]);
        check(steps[0] >= 10 && steps[0] <= 65, "seven blocks grew " + steps[0] + " steps in 25 random ticks each, wanted about 35");
        // Six faces of four sizes, one of them walled up.
        int full = 7 * 6 * 4 - 4;
        for (int i = 0; i < 1500 && steps[0] < full; i++) tick.run();
        check(steps[0] == full, "the clusters stopped at " + steps[0] + " of " + full + " steps");
        for (int i = 0; i < 20; i++) tick.run();
        check(steps[0] == full, "full clusters went on to " + steps[0] + " steps");
        check(level.getBlockState(wall).is(Blocks.STONE), "a cluster grew into stone");
        tick(5);
        for (int i = 0; i < spots.size(); i++) {
            BlockPos cluster = spots.get(i).east();
            mine(cluster, id("minecraft:iron_pickaxe").stack());
            int crystals = 0;
            for (ItemStack s : dropsNear(cluster, 1)) {
                if (check(aspect(aspects.get(i)).equals(EssentiaCrystalAccess.aspect(s)), "a budding " + aspects.get(i) + " crystal's cluster gave " + s)) crystals += s.getCount();
            }
            check(crystals > 0, "a full " + aspects.get(i) + " cluster gave no crystals");
        }
    }

    // --- groves ---

    private void grove() {
        boolean any = false;
        for (String biome : new String[] {"ars_nouveau:archwood_forest", "thaumaturge:magical_forest"}) {
            var key = ResourceKey.create(Registries.BIOME, ResourceLocation.parse(biome));
            var found = level.findClosestBiome3d(b -> b.is(key), at, 6400, 32, 64);
            if (found == null) {
                log("no {} within 6400 blocks", biome);
                continue;
            }
            any = true;
            check(level.getBiome(found.getFirst()).is(GROVE_BIOMES), biome + " is not in the grove biome tag");
            inBiome(biome, new ChunkPos(found.getFirst()));
        }
        check(any, "neither grove biome is within 6400 blocks");
    }

    private void inBiome(String biome, ChunkPos mid) {
        BlockPos heart = null;
        int looked = 0;
        for (int r = 0; r <= 10 && heart == null; r++) {
            for (int x = -r; x <= r && heart == null; x++) for (int z = -r; z <= r && heart == null; z++) {
                if (Math.max(Math.abs(x), Math.abs(z)) != r) continue;
                ChunkAccess chunk = level.getChunk(mid.x + x, mid.z + z);
                looked++;
                for (BlockPos p : chunk.getBlockEntitiesPos()) if (chunk.getBlockState(p).is(TTBlocks.PEDESTAL_ANCIENT.get())) heart = p.immutable();
            }
        }
        log("{}: grove at {} after {} chunks", biome, heart, looked);
        if (!check(heart != null, "no Aura Grove in " + looked + " chunks around a " + biome)) return;

        BlockEntityPedestal pedestal = be(heart);
        check(pedestal.getItem().is(id("thaumaturge:curio_arcane").stack().getItem()), biome + ": the grove's pedestal holds " + pedestal.getItem());
        check(level.getBlockState(heart.above(3)).is(TTBlocks.NODE.get()), biome + ": three blocks over the pedestal is " + level.getBlockState(heart.above(3)));
        Set<Long> trunks = new HashSet<>();
        for (BlockPos p : BlockPos.betweenClosed(heart.offset(-7, -4, -7), heart.offset(7, 8, 7))) {
            if (level.getBlockState(p).is(ATWorldgen.GROVE_TRUNK)) trunks.add(ChunkPos.asLong(p.getX(), p.getZ()));
        }
        check(trunks.size() >= 4, biome + ": the grove has " + trunks.size() + " trunks");

        ChunkPos home = new ChunkPos(heart);
        BlockPos spot = heart.above();
        level.setChunkForced(home.x, home.z, true);
        try {
            stand(player, spot.east(2).above(3));
            level.getChunkSource().move(player);
            if (!check(until(400, () -> level.isPositionEntityTicking(spot) && level.shouldTickBlocksAt(spot)),
                    biome + ": the grove never entered ticking range")) return;
            // The nested test loop can reach ENTITY_TICKING with the chunk's entity data still
            // pending. A synchronous world save drains the entity deserializer as well as chunk I/O.
            if (!level.areEntitiesLoaded(home.toLong())) {
                log("{}: flushing pending entity data at {}", biome, home);
                level.save(null, true, false);
            }
            if (!check(until(400, () -> level.areEntitiesLoaded(home.toLong()) && level.shouldTickBlocksAt(spot)
                    && level.getChunkAt(spot).getFullStatus().isOrAfter(net.minecraft.server.level.FullChunkStatus.BLOCK_TICKING)),
                    biome + ": grove stalled at " + level.getChunkAt(spot).getFullStatus()
                    + ", entities loaded " + level.areEntitiesLoaded(home.toLong())
                    + ", block range " + level.shouldTickBlocksAt(spot))) return;
            // Finish pending chunk promotion and block-entity registration before starting the timer.
            tick(5);
            put(spot, ATRegistry.AURELIAN_SOURCELINK.get());
            AurelianSourcelinkBlockEntity link = be(spot);
            for (int i = 0; i < 40; i++) {
                var air = AuraManager.chunkAt(level, spot);
                air.setVis(Math.max(500, air.getBase()));
                air.setFlux(0);
                tick(1);
                if (i == 0 || i == 19 || i == 39) log("{} tick {} at {}: loaded {}, status {}, grove {}, base {}, Vis {}, Source {}",
                        biome, i + 1, spot, level.areEntitiesLoaded(home.toLong()), level.getChunkAt(spot).getFullStatus(), link.isInGrove(),
                        air.getBase(), air.getVis(), link.getSource());
            }
            check(level.getBlockEntity(spot) == link && level.shouldTickBlocksAt(spot), biome + ": link stopped ticking");
            check(link.isInGrove() && link.getSource() == 60, biome + ": two seconds in the grove made " + link.getSource() + " Source, wanted 60");
        } finally {
            level.setBlock(spot, Blocks.AIR.defaultBlockState(), Block.UPDATE_CLIENTS);
            stand(player, at.offset(0, 0, 6));
            level.getChunkSource().move(player);
            level.setChunkForced(home.x, home.z, false);
        }
    }
}
