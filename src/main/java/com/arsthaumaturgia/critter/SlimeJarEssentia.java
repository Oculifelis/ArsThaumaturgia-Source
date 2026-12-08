package com.arsthaumaturgia.critter;

import com.hollingsworth.arsnouveau.common.block.tile.MobJarTile;
import com.leclowndu93150.thaumaturge.api.aspect.IAspect;
import com.leclowndu93150.thaumaturge.api.essentia.IEssentiaTransport;
import com.leclowndu93150.thaumaturge.content.entity.ThaumicSlime;
import net.minecraft.core.Direction;
import net.minecraft.core.Holder;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.resources.ResourceLocation;
import org.jetbrains.annotations.Nullable;

/**
 * Exposes the Vitium a jarred Thaumic Slime has scrubbed from the aura as output-only essentia.
 */
public final class SlimeJarEssentia implements IEssentiaTransport {
    public static final ResourceLocation VITIUM = ResourceLocation.fromNamespaceAndPath("thaumaturge", "vitium");
    private final MobJarTile tile;

    private SlimeJarEssentia(MobJarTile tile) {
        this.tile = tile;
    }

    @Nullable
    public static SlimeJarEssentia of(MobJarTile tile) {
        return tile.getEntity() instanceof ThaumicSlime ? new SlimeJarEssentia(tile) : null;
    }

    private int stored() {
        return (int) CritterJarBehaviors.Base.extra(tile).getFloat(CritterJarBehaviors.VITIUM_KEY);
    }

    @Nullable
    private Holder<IAspect> vitium() {
        return tile.getLevel() == null ? null : CritterJarBehaviors.aspect(tile.getLevel(), VITIUM);
    }

    @Override
    public int addEssentia(Holder<IAspect> type, int count, Direction side) {
        return 0;
    }

    @Override
    public int takeEssentia(Holder<IAspect> type, int count, Direction side) {
        Holder<IAspect> v = vitium();
        if (v == null || count <= 0 || !type.is(v.unwrapKey().orElseThrow())) return 0;
        CompoundTag tag = CritterJarBehaviors.Base.extra(tile);
        float have = tag.getFloat(CritterJarBehaviors.VITIUM_KEY);
        int taken = Math.min(count, (int) have);
        if (taken <= 0) return 0;
        tag.putFloat(CritterJarBehaviors.VITIUM_KEY, have - taken);
        tile.setExtraDataTag(tag);
        tile.setChanged();
        return taken;
    }

    @Override
    public @Nullable Holder<IAspect> getEssentiaType(@Nullable Direction side) {
        return stored() > 0 ? vitium() : null;
    }

    @Override
    public int getEssentiaAmount(@Nullable Direction side) {
        return stored();
    }

    @Override
    public void setSuction(@Nullable Holder<IAspect> type, int count) {}

    @Override
    public @Nullable Holder<IAspect> getSuctionType(@Nullable Direction side) {
        return null;
    }

    @Override
    public int getSuctionAmount(@Nullable Direction side) {
        return 0;
    }

    @Override
    public int getMinimumSuction() {
        return 0;
    }

    @Override
    public boolean canOutputTo(Direction side) {
        return true;
    }

    @Override
    public boolean isConnectable(Direction side) {
        return true;
    }

    @Override
    public boolean canInputFrom(Direction side) {
        return false;
    }
}
