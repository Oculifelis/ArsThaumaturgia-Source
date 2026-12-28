package com.arsthaumaturgia.weapon.giant;

import com.arsthaumaturgia.piece.PieceData;
import com.arsthaumaturgia.weapon.golem.WeaponBurst;
import com.arsthaumaturgia.weapon.spell.WeaponSpells;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import org.joml.Vector3f;

import java.util.HashSet;
import java.util.List;
import java.util.Set;

/** A line of ink in the air. It hurts each creature that touches it once, and casts the pen's spell on each once. */
public class FeatherPenLine extends InkEntity {
    private static final EntityDataAccessor<Vector3f> REACH = SynchedEntityData.defineId(FeatherPenLine.class, EntityDataSerializers.VECTOR3);
    private static final double THICKNESS = 0.15;

    private final Set<Integer> hurt = new HashSet<>();
    private final Set<Integer> cast = new HashSet<>();
    /** The whole line is one move, so creatures that cross it together each get the spell. */
    private final WeaponSpells.Move move = new WeaponSpells.Move();
    /** On the client: the resource load its stroke was drawn in. */
    int drawn = -1;

    public FeatherPenLine(EntityType<? extends FeatherPenLine> type, Level level) {
        super(type, level);
    }

    /** The way from its start, where the entity is, to its end. */
    void reach(Vec3 reach) {
        entityData.set(REACH, reach.toVector3f());
    }

    Vec3 reach() {
        return new Vec3(entityData.get(REACH));
    }

    @Override
    protected void defineSynchedData(SynchedEntityData.Builder builder) {
        super.defineSynchedData(builder);
        builder.define(REACH, new Vector3f());
    }

    @Override
    protected void act(ServerPlayer owner) {
        Vec3 from = position(), to = from.add(reach());
        for (LivingEntity target : WeaponBurst.foes(owner, new AABB(from, to).inflate(THICKNESS))) {
            AABB body = target.getBoundingBox().inflate(THICKNESS);
            if (!body.contains(from) && body.clip(from, to).isEmpty()) continue;
            if (hurt.add(target.getId())) {
                WeaponBurst.hurt(target, damageSources().indirectMagic(this, owner), (float) PieceData.number("hierophants_quill.touch_damage"));
            }
            // A spell that is still cooling down gets another try for as long as the creature stays in the ink.
            if (!cast.contains(target.getId()) && WeaponBurst.cast(owner, weapon(), List.of(target), move) > 0) cast.add(target.getId());
        }
    }

    @Override
    protected void show() {
        FeatherPenInk.show(this);
    }
}
