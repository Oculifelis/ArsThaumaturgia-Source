package com.arsthaumaturgia.ritual;

import com.arsthaumaturgia.ArsThaumaturgia;
import com.hollingsworth.arsnouveau.api.ritual.AbstractRitual;
import com.hollingsworth.arsnouveau.api.scrying.TagScryer;
import com.hollingsworth.arsnouveau.client.particle.ParticleColor;
import com.hollingsworth.arsnouveau.common.ritual.RitualScrying;
import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.particles.DustParticleOptions;
import net.minecraft.core.registries.Registries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.tags.TagKey;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.chunk.LevelChunk;
import net.minecraft.world.level.chunk.LevelChunkSection;
import net.minecraft.world.phys.AABB;
import org.joml.Vector3f;

import java.util.ArrayList;
import java.util.List;

/**
 * Marks Aura Nodes, Eldritch Obelisks, Cinnabar and Amber ore around the brazier for three minutes.
 * Players nearby see them through walls (Ars scrying), and each kind glows in its aspect colour.
 * The block lists are the tags under ars_thaumaturgia:scrying/.
 */
public class RitualEldritchScrying extends AbstractRitual {
    public static final ResourceLocation ID = ArsThaumaturgia.id("ritual_eldritch_scrying");
    public static final int SOURCE_COST = 1000;
    public static final int DURATION = 3600;
    public static final int CHUNK_RADIUS = 3;
    public static final int MAX_MARKS = 400;
    public static final double PLAYER_RADIUS = 8.0;

    public static final TagKey<Block> ALL = tag("eldritch_scrying");
    /** Tag, then colour (aspect colours: Praecantatio, Alienis, Ignis-red Cinnabar, Amber gold). */
    static final List<Kind> KINDS = List.of(
            new Kind(tag("scrying/aura"), new Vector3f(0.78F, 0.45F, 1.0F)),
            new Kind(tag("scrying/eldritch"), new Vector3f(0.45F, 0.25F, 0.65F)),
            new Kind(tag("scrying/cinnabar"), new Vector3f(0.9F, 0.15F, 0.15F)),
            new Kind(tag("scrying/amber"), new Vector3f(1.0F, 0.68F, 0.15F)));

    record Kind(TagKey<Block> tag, Vector3f colour) {}

    private record Mark(BlockPos pos, int kind) {}

    private final List<Mark> marks = new ArrayList<>();
    private boolean scanned;
    private int elapsed;

    static TagKey<Block> tag(String path) {
        return TagKey.create(Registries.BLOCK, ArsThaumaturgia.id(path));
    }

    @Override
    public void onStart(Player player) {
        super.onStart(player);
        setNeedsSource(true);
    }

    @Override
    protected void tick() {
        if (!(getWorld() instanceof ServerLevel level) || needsSourceNow()) return;
        if (!scanned) {
            scanned = true;
            scan(level, getPos(), marks);
            for (ServerPlayer p : nearbyPlayers(level)) {
                RitualScrying.grantScrying(p, DURATION, new TagScryer(ALL));
            }
        }
        elapsed++;
        if (elapsed % 20 == 0) glow(level);
        if (elapsed >= DURATION) setFinished();
    }

    private List<ServerPlayer> nearbyPlayers(ServerLevel level) {
        return level.getEntitiesOfClass(ServerPlayer.class, new AABB(getPos()).inflate(PLAYER_RADIUS));
    }

    private void glow(ServerLevel level) {
        if (marks.isEmpty()) return;
        List<ServerPlayer> viewers = level.getEntitiesOfClass(ServerPlayer.class, new AABB(getPos()).inflate(16 * (CHUNK_RADIUS + 2)));
        for (Mark m : marks) {
            DustParticleOptions dust = new DustParticleOptions(KINDS.get(m.kind()).colour(), 1.6F);
            for (ServerPlayer p : viewers) {
                level.sendParticles(p, dust, true, m.pos().getX() + 0.5, m.pos().getY() + 0.5, m.pos().getZ() + 0.5, 3, 0.35, 0.35, 0.35, 0.0);
            }
        }
    }

    /** Walks the loaded chunk sections around the centre and records every block in one of the scrying tags. */
    static void scan(ServerLevel level, BlockPos centre, List<Mark> out) {
        ChunkPos c = new ChunkPos(centre);
        for (int dx = -CHUNK_RADIUS; dx <= CHUNK_RADIUS; dx++) {
            for (int dz = -CHUNK_RADIUS; dz <= CHUNK_RADIUS; dz++) {
                if (!level.hasChunk(c.x + dx, c.z + dz)) continue;
                LevelChunk chunk = level.getChunk(c.x + dx, c.z + dz);
                LevelChunkSection[] sections = chunk.getSections();
                for (int s = 0; s < sections.length; s++) {
                    LevelChunkSection section = sections[s];
                    if (section.hasOnlyAir() || !section.maybeHas(st -> st.is(ALL))) continue;
                    int baseY = level.getSectionYFromSectionIndex(s) << 4;
                    for (int y = 0; y < 16; y++) {
                        for (int z = 0; z < 16; z++) {
                            for (int x = 0; x < 16; x++) {
                                BlockState st = section.getBlockState(x, y, z);
                                if (!st.is(ALL)) continue;
                                int kind = kindOf(st);
                                if (kind < 0) continue;
                                out.add(new Mark(new BlockPos(chunk.getPos().getMinBlockX() + x, baseY + y, chunk.getPos().getMinBlockZ() + z), kind));
                                if (out.size() >= MAX_MARKS) return;
                            }
                        }
                    }
                }
            }
        }
    }

    static int kindOf(BlockState state) {
        for (int i = 0; i < KINDS.size(); i++) {
            if (state.is(KINDS.get(i).tag())) return i;
        }
        return -1;
    }

    /** Count of marked blocks, for the self test. */
    public static int countAround(ServerLevel level, BlockPos centre) {
        List<Mark> found = new ArrayList<>();
        scan(level, centre, found);
        return found.size();
    }

    @Override
    public int getSourceCost() {
        return SOURCE_COST;
    }

    @Override
    public ResourceLocation getRegistryName() {
        return ID;
    }

    @Override
    public ParticleColor getCenterColor() {
        return new ParticleColor(150, 132, 220);
    }

    @Override
    public ParticleColor getOuterColor() {
        return new ParticleColor(44, 36, 84);
    }

    @Override
    public String getLangName() {
        return "Eldritch Scrying";
    }

    @Override
    public String getLangDescription() {
        return "Marks Aura Nodes, Eldritch Obelisks, Cinnabar and Amber ore within three chunks for three minutes. Players beside the brazier see them through walls, each in its aspect colour.";
    }

    @Override
    public void write(HolderLookup.Provider provider, CompoundTag tag) {
        super.write(provider, tag);
        tag.putInt("elapsed", elapsed);
    }

    @Override
    public void read(HolderLookup.Provider provider, CompoundTag tag) {
        super.read(provider, tag);
        elapsed = tag.getInt("elapsed");
    }
}
