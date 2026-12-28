package com.arsthaumaturgia.weapon.spare;

import com.arsthaumaturgia.piece.PieceData;
import com.arsthaumaturgia.weapon.spell.WeaponSpells;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.particles.BlockParticleOption;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;

import java.util.HashSet;
import java.util.Set;

/**
 * One thorn of a line. A tick after it comes up it raises the next one, a block further on and up or down with the
 * ground. A line hurts each creature once. Never saved.
 */
public class LanceThorn extends Entity {
    static final int LIFE = 30;

    private @Nullable ServerPlayer owner;
    private ItemStack lance = ItemStack.EMPTY;
    private Vec3 ahead = Vec3.ZERO;
    private int left;
    private Set<Integer> hurt = Set.of();
    /** Shared by the whole line, like the creatures it hurt. */
    private WeaponSpells.Move move = new WeaponSpells.Move();

    public LanceThorn(EntityType<? extends LanceThorn> type, Level level) {
        super(type, level);
        noPhysics = true;
    }

    /** Raises {@code count} thorns from {@code at} toward {@code ahead}; false when there is no room for the first. */
    static boolean raise(ServerLevel level, ServerPlayer owner, ItemStack lance, Vec3 at, Vec3 ahead, int count) {
        // The use that raises the line can break the lance, and its spell still has to land.
        return next(level, owner, lance.copy(), at, ahead, count, new HashSet<>(), new WeaponSpells.Move());
    }

    private static boolean next(ServerLevel level, ServerPlayer owner, ItemStack lance, Vec3 at, Vec3 ahead, int left, Set<Integer> hurt,
            WeaponSpells.Move move) {
        BlockPos feet = floor(level, at);
        if (feet == null) return false;
        LanceThorn thorn = new LanceThorn(LanceContent.LANCE_THORN.get(), level);
        thorn.owner = owner;
        thorn.lance = lance;
        thorn.ahead = ahead;
        thorn.left = left - 1;
        thorn.hurt = hurt;
        thorn.move = move;
        thorn.setPos(at.x, feet.getY(), at.z);
        level.addFreshEntity(thorn);
        level.sendParticles(new BlockParticleOption(ParticleTypes.BLOCK, level.getBlockState(feet.below())), at.x, feet.getY() + 0.1, at.z, 8, 0.2, 0.1, 0.2, 0.05);
        return true;
    }

    /** The open space over solid ground nearest to {@code at}: level with it, one up, or up to two down. */
    private static @Nullable BlockPos floor(ServerLevel level, Vec3 at) {
        BlockPos start = BlockPos.containing(at.x, at.y + 0.01, at.z);
        for (int dy : new int[]{0, 1, -1, -2}) {
            BlockPos feet = start.above(dy);
            if (level.getBlockState(feet).getCollisionShape(level, feet).isEmpty()
                    && level.getBlockState(feet.below()).isFaceSturdy(level, feet.below(), Direction.UP)) return feet;
        }
        return null;
    }

    @Override
    public void tick() {
        if (!(level() instanceof ServerLevel level)) return;
        if (owner == null || owner.isRemoved() || owner.level() != level || tickCount > LIFE) {
            discard();
            return;
        }
        if (tickCount == 1 && left > 0) next(level, owner, lance, position().add(ahead), ahead, left, hurt, move);
        float damage = (float) PieceData.number("boss_lances.thorn_damage");
        for (LivingEntity target : level.getEntitiesOfClass(LivingEntity.class, getBoundingBox(), e -> ChargedLanceItem.foe(owner, e))) {
            if (hurt.add(target.getId()) && target.hurt(damageSources().indirectMagic(this, owner), damage)) {
                WeaponSpells.struck(owner, lance, target, move);
            }
        }
    }

    @Override
    protected void defineSynchedData(SynchedEntityData.Builder builder) {}

    @Override
    protected void readAdditionalSaveData(CompoundTag tag) {}

    @Override
    protected void addAdditionalSaveData(CompoundTag tag) {}
}
