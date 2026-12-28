package com.arsthaumaturgia.weapon.giant;

import com.arsthaumaturgia.piece.PieceData;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.level.Level;

/** Ink splashed on the ground. The blade's owner can sink into one pool and come out of another. */
public class InkwellBladePool extends InkEntity {
    public InkwellBladePool(EntityType<? extends InkwellBladePool> type, Level level) {
        super(type, level);
    }

    boolean under(Entity entity) {
        double x = entity.getX() - getX(), z = entity.getZ() - getZ(), radius = PieceData.number("inkwell_blade.pool_radius");
        return x * x + z * z <= radius * radius && Math.abs(entity.getY() - getY()) <= 1.25;
    }

    @Override
    protected void act(ServerPlayer owner) {}

    @Override
    protected void show() {
        double radius = PieceData.number("inkwell_blade.pool_radius");
        for (int i = 0; i < 4; i++) {
            double turn = random.nextDouble() * Math.PI * 2, out = Math.sqrt(random.nextDouble()) * radius;
            level().addParticle(INK, getX() + Math.cos(turn) * out, getY() + 0.05, getZ() + Math.sin(turn) * out, 0, 0, 0);
        }
    }
}
