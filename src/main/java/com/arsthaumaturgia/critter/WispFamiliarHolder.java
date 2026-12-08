package com.arsthaumaturgia.critter;

import com.arsthaumaturgia.ArsThaumaturgia;
import com.arsthaumaturgia.registry.ATCritters;
import com.hollingsworth.arsnouveau.api.familiar.AbstractFamiliarHolder;
import com.hollingsworth.arsnouveau.api.familiar.IFamiliar;
import com.leclowndu93150.thaumaturge.content.entity.WispEntity;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.level.Level;

public class WispFamiliarHolder extends AbstractFamiliarHolder {
    public WispFamiliarHolder() {
        super(ArsThaumaturgia.id("familiar_wisp"), e -> e instanceof WispEntity);
    }

    @Override
    public IFamiliar getSummonEntity(Level level, CompoundTag tag) {
        FamiliarWisp wisp = new FamiliarWisp(ATCritters.FAMILIAR_WISP.get(), level);
        wisp.setTagData(tag);
        return wisp;
    }
}
