package com.arsthaumaturgia.summon.stag;

import com.arsthaumaturgia.ArsThaumaturgia;
import com.hollingsworth.arsnouveau.api.familiar.AbstractFamiliarHolder;
import com.hollingsworth.arsnouveau.api.familiar.IFamiliar;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.level.Level;

/** No creature turns into this one, so the Ritual of Binding never makes its script. Infusion does. */
public class StagHolder extends AbstractFamiliarHolder {
    public StagHolder() {
        super(ArsThaumaturgia.id("familiar_archwood_stag"), entity -> false);
    }

    @Override
    public IFamiliar getSummonEntity(Level level, CompoundTag tag) {
        Stag familiar = new Stag(StagContent.FAMILIAR_STAG.get(), level);
        familiar.setTagData(tag);
        familiar.called();
        return familiar;
    }
}
