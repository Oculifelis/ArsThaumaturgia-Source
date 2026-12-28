package com.arsthaumaturgia.boss.serpent;

import com.arsthaumaturgia.boss.serpent.SerpentFight.Element;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityDimensions;
import net.minecraft.world.entity.Pose;
import net.neoforged.neoforge.entity.PartEntity;

/** One crystal on the coil. It can be aimed at and hit apart from the serpent, which keeps its health. */
public final class SerpentCrystal extends PartEntity<RootSerpent> {
    static final float SIZE = 0.8F;
    private static final EntityDimensions BOX = EntityDimensions.fixed(SIZE, SIZE);

    final Element element;

    SerpentCrystal(RootSerpent serpent, Element element) {
        super(serpent);
        this.element = element;
        refreshDimensions();
    }

    @Override
    public boolean hurt(DamageSource source, float amount) {
        return getParent().hurtCrystal(element, source, amount);
    }

    @Override
    public boolean isPickable() {
        return !getParent().broken(element);
    }

    @Override
    public boolean is(Entity entity) {
        return this == entity || getParent() == entity;
    }

    @Override
    public EntityDimensions getDimensions(Pose pose) {
        return BOX;
    }

    @Override
    public boolean shouldBeSaved() {
        return false;
    }

    @Override
    protected void defineSynchedData(SynchedEntityData.Builder builder) {}

    @Override
    protected void readAdditionalSaveData(CompoundTag tag) {}

    @Override
    protected void addAdditionalSaveData(CompoundTag tag) {}
}
