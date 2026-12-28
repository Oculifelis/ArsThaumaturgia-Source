package com.arsthaumaturgia.summon.moth;

import com.arsthaumaturgia.ArsThaumaturgia;
import com.hollingsworth.arsnouveau.api.familiar.AbstractFamiliarHolder;
import com.hollingsworth.arsnouveau.api.familiar.IFamiliar;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.level.Level;

/** No creature turns into this one, so the Ritual of Binding never makes its script. Infusion does. */
public class PageMothHolder extends AbstractFamiliarHolder {
    public PageMothHolder() {
        super(ArsThaumaturgia.id("familiar_manuscript_moth"), entity -> false);
    }

    @Override
    public IFamiliar getSummonEntity(Level level, CompoundTag tag) {
        PageMoth familiar = new PageMoth(PageMothContent.FAMILIAR_MOTH.get(), level);
        familiar.setTagData(tag);
        return familiar;
    }
}
