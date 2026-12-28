package com.arsthaumaturgia.ritual;

import com.arsthaumaturgia.ArsThaumaturgia;
import com.arsthaumaturgia.critter.CritterJarBehaviors;
import com.arsthaumaturgia.fx.ATFx;
import com.hollingsworth.arsnouveau.api.ritual.AbstractRitual;
import com.hollingsworth.arsnouveau.client.particle.ParticleColor;
import com.leclowndu93150.thaumaturge.api.aspect.IAspect;
import com.leclowndu93150.thaumaturge.api.aspect.IAspectContainer;
import com.leclowndu93150.thaumaturge.api.aspect.TTAspects;
import com.leclowndu93150.thaumaturge.api.aura.AuraHelper;
import com.leclowndu93150.thaumaturge.api.essentia.EssentiaCapabilities;
import com.leclowndu93150.thaumaturge.api.essentia.IEssentiaTransport;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.Holder;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.ChunkPos;

/**
 * Pulls Flux out of the 3x3 chunks around the brazier over a minute, paid in Source each cycle.
 * Whole points of Flux go into an Essentia Jar beside the brazier as Vitium.
 */
public class RitualFluxCleansing extends AbstractRitual {
    public static final ResourceLocation ID = ArsThaumaturgia.id("ritual_flux_cleansing");
    public static final int CYCLES = 12;
    public static final int CYCLE_TICKS = 100;
    public static final int SOURCE_PER_CYCLE = 200;
    public static final float FLUX_PER_CHUNK = 2.0F;

    private float stored;
    private int timer;

    @Override
    protected void tick() {
        if (!(getWorld() instanceof ServerLevel level) || needsSourceNow()) return;
        if (++timer < CYCLE_TICKS) return;
        timer = 0;
        if (getProgress() >= CYCLES) {
            setFinished();
            return;
        }
        cleanse(level);
        incrementProgress();
        if (getProgress() < CYCLES) setNeedsSource(true);
        else setFinished();
    }

    @Override
    public void onStart(net.minecraft.world.entity.player.Player player) {
        super.onStart(player);
        setNeedsSource(true);
    }

    private void cleanse(ServerLevel level) {
        BlockPos pos = getPos();
        ChunkPos centre = new ChunkPos(pos);
        float drained = 0;
        for (int dx = -1; dx <= 1; dx++) {
            for (int dz = -1; dz <= 1; dz++) {
                BlockPos at = new ChunkPos(centre.x + dx, centre.z + dz).getMiddleBlockPosition(pos.getY());
                if (!level.hasChunkAt(at)) continue;
                float got = AuraHelper.drainFlux(level, at, FLUX_PER_CHUNK, false);
                if (got > 0) {
                    drained += got;
                    ATFx.spawnArcBeam(level, at, pos, ATFx.FLUX_MAGENTA, 8);
                }
            }
        }
        stored += drained;
        int vitium = (int) (stored / CritterJarBehaviors.FLUX_PER_VITIUM);
        if (vitium > 0) {
            stored -= vitium * CritterJarBehaviors.FLUX_PER_VITIUM;
            fillJar(level, pos, vitium);
        }
        ATFx.spawnAuraRing(level, pos, ATFx.FLUX_MAGENTA, 12, 1.0, 1.0);
    }

    /** Sends Vitium to the first jar beside the brazier that takes it; the rest is lost as harmless vapour. */
    public static int fillJar(ServerLevel level, BlockPos brazier, int amount) {
        Holder<IAspect> vitium = level.registryAccess().registryOrThrow(IAspect.REGISTRY_KEY).getHolderOrThrow(TTAspects.VITIUM);
        int left = amount;
        for (Direction dir : Direction.values()) {
            if (dir == Direction.UP || left <= 0) continue;
            BlockPos at = brazier.relative(dir);
            IEssentiaTransport pipe = level.getCapability(EssentiaCapabilities.TRANSPORT, at, dir.getOpposite());
            if (pipe != null) left -= Math.max(0, pipe.addEssentia(vitium, left, dir.getOpposite()));
            // Jars only take essentia through their lid, so a jar beside the brazier is filled as a container.
            if (left > 0 && level.getBlockEntity(at) instanceof IAspectContainer jar && jar.accepts(vitium)) {
                int before = jar.amountOf(vitium);
                jar.fill(vitium, left);
                left -= Math.max(0, jar.amountOf(vitium) - before);
                level.getBlockEntity(at).setChanged();
            }
        }
        return amount - left;
    }

    @Override
    public int getSourceCost() {
        return SOURCE_PER_CYCLE;
    }

    @Override
    public ResourceLocation getRegistryName() {
        return ID;
    }

    @Override
    public ParticleColor getCenterColor() {
        return new ParticleColor(190, 110, 186);
    }

    @Override
    public ParticleColor getOuterColor() {
        return ATFx.FLUX_MAGENTA;
    }

    @Override
    public String getLangName() {
        return "Flux Cleansing";
    }

    @Override
    public String getLangDescription() {
        return "Pulls Flux out of the surrounding 3x3 chunks over one minute, costing Source every five seconds. A Warded Jar placed beside the brazier collects the Flux as Vitium, one for every 4 Flux.";
    }

    @Override
    public void write(HolderLookup.Provider provider, CompoundTag tag) {
        super.write(provider, tag);
        tag.putFloat("stored", stored);
        tag.putInt("timer", timer);
    }

    @Override
    public void read(HolderLookup.Provider provider, CompoundTag tag) {
        super.read(provider, tag);
        stored = tag.getFloat("stored");
        timer = tag.getInt("timer");
    }
}
