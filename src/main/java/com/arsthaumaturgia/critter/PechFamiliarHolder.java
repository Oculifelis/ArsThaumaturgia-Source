package com.arsthaumaturgia.critter;

import com.arsthaumaturgia.ArsThaumaturgia;
import com.arsthaumaturgia.registry.ATCritters;
import com.hollingsworth.arsnouveau.api.familiar.AbstractFamiliarHolder;
import com.hollingsworth.arsnouveau.api.familiar.IFamiliar;
import com.leclowndu93150.thaumaturge.content.entity.EntityPech;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.level.Level;

/** Bound from a living Pech with the Ars Ritual of Binding. */
public class PechFamiliarHolder extends AbstractFamiliarHolder {
    public PechFamiliarHolder() {
        super(ArsThaumaturgia.id("familiar_pech"), e -> e instanceof EntityPech);
    }

    @Override
    public IFamiliar getSummonEntity(Level level, CompoundTag tag) {
        FamiliarPech pech = new FamiliarPech(ATCritters.FAMILIAR_PECH.get(), level);
        pech.setTagData(tag);
        return pech;
    }
}
