package com.arsthaumaturgia.ritual;

import com.arsthaumaturgia.ArsThaumaturgia;
import com.hollingsworth.arsnouveau.api.ritual.AbstractRitual;
import com.hollingsworth.arsnouveau.client.particle.ColorParticleTypeData;
import com.hollingsworth.arsnouveau.client.particle.ParticleColor;
import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.registries.Registries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.NbtUtils;
import net.minecraft.nbt.Tag;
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

import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.UUID;

/**
 * Marks Aura Nodes, Eldritch Obelisks, Cinnabar and Amber ore around the brazier for three minutes.
 * Players who stand beside the brazier see them through walls while they stay in the marked land, each kind in its aspect
 * colour. Ars's own scrying is not used: it shows 50 blocks at most, 20 blocks away at most, in random colours.
 * The block lists are the tags under ars_thaumaturgia:scrying/.
 */
public class RitualEldritchScrying extends AbstractRitual {
    public static final ResourceLocation ID = ArsThaumaturgia.id("ritual_eldritch_scrying");
    public static final int SOURCE_COST = 1000;
    public static final int DURATION = 3600;
    public static final int CHUNK_RADIUS = 3;
    /** Marks shown to one player each second: nodes and obelisks first, then the nearest ore. */
    public static final int MAX_MARKS = 400;
    /** Marks kept, so a pack with a very wide tag cannot fill the memory. */
    private static final int MAX_FOUND = 16384;
    /** Kinds before this one are not pushed out by nearer ore. */
    private static final int FIRST_ORE = 2;
    public static final double PLAYER_RADIUS = 8.0;

    public static final TagKey<Block> ALL = tag("eldritch_scrying");
    /** Tag, then colour (aspect colours: Praecantatio, Alienis, Ignis-red Cinnabar, Amber gold). */
    static final List<Kind> KINDS = List.of(
            new Kind(tag("scrying/aura"), new ParticleColor(199, 115, 255)),
            new Kind(tag("scrying/eldritch"), new ParticleColor(115, 64, 166)),
            new Kind(tag("scrying/cinnabar"), new ParticleColor(230, 38, 38)),
            new Kind(tag("scrying/amber"), new ParticleColor(255, 173, 38)));

    record Kind(TagKey<Block> tag, ParticleColor colour) {}

    private record Mark(BlockPos pos, int kind) {}

    private final List<Mark> marks = new ArrayList<>();
    private final Set<UUID> seers = new HashSet<>();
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
        }
        elapsed++;
        if (elapsed % 20 == 0) {
            for (ServerPlayer p : nearbyPlayers(level)) seers.add(p.getUUID());
            glow(level);
            tile.setChanged();
        }
        if (elapsed >= DURATION) setFinished();
    }

    private List<ServerPlayer> nearbyPlayers(ServerLevel level) {
        return level.getEntitiesOfClass(ServerPlayer.class, new AABB(getPos()).inflate(PLAYER_RADIUS));
    }

    private void glow(ServerLevel level) {
        marks.removeIf(m -> level.isLoaded(m.pos()) && !level.getBlockState(m.pos()).is(ALL));
        if (marks.isEmpty()) return;
        ChunkPos centre = new ChunkPos(getPos());
        for (ServerPlayer p : level.players()) {
            if (!seers.contains(p.getUUID()) || p.chunkPosition().getChessboardDistance(centre) > CHUNK_RADIUS + 2) continue;
            for (Mark m : shownTo(p.blockPosition())) {
                var glow = new ColorParticleTypeData(KINDS.get(m.kind()).colour(), true, 0.5F, 0.9F, 56);
                level.sendParticles(p, glow, true, m.pos().getX() + 0.5, m.pos().getY() + 0.5, m.pos().getZ() + 0.5, 3, 0.2, 0.2, 0.2, 0.0);
            }
        }
    }

    private List<Mark> shownTo(BlockPos from) {
        if (marks.size() <= MAX_MARKS) return marks;
        return marks.stream().sorted(Comparator.comparing((Mark m) -> m.kind() >= FIRST_ORE)
                .thenComparingDouble(m -> m.pos().distSqr(from))).limit(MAX_MARKS).toList();
    }

    /** Walks the loaded chunk sections, the centre chunk first, and records every block in one of the scrying tags. */
    static void scan(ServerLevel level, BlockPos centre, List<Mark> out) {
        ChunkPos c = new ChunkPos(centre);
        for (ChunkPos at : ChunkPos.rangeClosed(c, CHUNK_RADIUS).sorted(Comparator.comparingInt(c::distanceSquared)).toList()) {
            if (!level.hasChunk(at.x, at.z)) continue;
            LevelChunk chunk = level.getChunk(at.x, at.z);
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
                            if (out.size() >= MAX_FOUND) return;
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
        return "Marks Aura Nodes, Eldritch Obelisks, Cinnabar and Amber ore within three chunks for three minutes. Players beside the brazier see them through walls, each in its aspect color. Costs 1,000 Source.";
    }

    @Override
    public void write(HolderLookup.Provider provider, CompoundTag tag) {
        super.write(provider, tag);
        tag.putInt("elapsed", elapsed);
        ListTag list = new ListTag();
        for (UUID id : seers) list.add(NbtUtils.createUUID(id));
        tag.put("seers", list);
    }

    @Override
    public void read(HolderLookup.Provider provider, CompoundTag tag) {
        super.read(provider, tag);
        elapsed = Math.clamp(tag.getInt("elapsed"), 0, DURATION);
        marks.clear();
        scanned = false;
        seers.clear();
        for (Tag id : tag.getList("seers", Tag.TAG_INT_ARRAY)) {
            if (id instanceof net.minecraft.nbt.IntArrayTag uuid && uuid.size() == 4) seers.add(NbtUtils.loadUUID(id));
        }
    }
}
