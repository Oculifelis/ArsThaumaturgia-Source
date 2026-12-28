package com.arsthaumaturgia.boss.giant;

import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;

/** This is a torn page that circles the giant's arena, moving out and back in, and cuts the first player it touches. */
public class InkGiantPage extends Entity {
    private static final double OUTER = 12;
    private InkGiant giant;
    private Vec3 center = Vec3.ZERO;
    private double angle;
    private int life;
    private float damage;

    public InkGiantPage(EntityType<? extends InkGiantPage> type, Level level) {
        super(type, level);
        noPhysics = true;
    }

    void start(InkGiant giant, double angle, InkGiantRules.Pages rules) {
        this.giant = giant;
        this.center = giant.position();
        this.angle = angle;
        this.life = rules.life();
        this.damage = rules.damage();
        setPos(place(0));
    }

    private Vec3 place(int age) {
        double out = 2 + (OUTER - 2) * Math.sin(Math.PI * age / Math.max(1, life));
        double turn = angle + age * 0.08;
        return center.add(Math.cos(turn) * out, 1 + 0.4 * Math.sin(age * 0.2), Math.sin(turn) * out);
    }

    @Override
    public void tick() {
        super.tick();
        if (level().isClientSide) return;
        if (giant == null || !giant.isAlive() || tickCount > life) {
            discard();
            return;
        }
        setPos(place(tickCount));
        for (Player player : level().getEntitiesOfClass(Player.class, getBoundingBox().inflate(0.2))) {
            if (player.hurt(damageSources().mobProjectile(this, giant), damage)) {
                discard();
                return;
            }
        }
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
