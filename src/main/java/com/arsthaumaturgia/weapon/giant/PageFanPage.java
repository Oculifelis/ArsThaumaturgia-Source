package com.arsthaumaturgia.weapon.giant;

import com.arsthaumaturgia.piece.PieceData;
import net.minecraft.core.particles.ItemParticleOption;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;

/** A page thrown from the fan. It flies to its target, sticks to it, and flies back when the fan closes, the target dies or time is up. */
public class PageFanPage extends InkEntity {
    private static final EntityDataAccessor<Integer> TARGET = SynchedEntityData.defineId(PageFanPage.class, EntityDataSerializers.INT);
    private static final EntityDataAccessor<Boolean> STUCK = SynchedEntityData.defineId(PageFanPage.class, EntityDataSerializers.BOOLEAN);
    private static final double SPEED = 1.5;
    private static final int RETURN_TICKS = 60;

    private boolean returning;

    public PageFanPage(EntityType<? extends PageFanPage> type, Level level) {
        super(type, level);
    }

    @Override
    protected void defineSynchedData(SynchedEntityData.Builder builder) {
        super.defineSynchedData(builder);
        builder.define(TARGET, 0);
        builder.define(STUCK, false);
    }

    void aimAt(LivingEntity target) {
        entityData.set(TARGET, target.getId());
    }

    /** The living creature this page is stuck to, or null while it flies. */
    @Nullable
    LivingEntity stuckTo() {
        return entityData.get(STUCK) ? target() : null;
    }

    @Nullable
    private LivingEntity target() {
        return level().getEntity(entityData.get(TARGET)) instanceof LivingEntity living && living.isAlive() ? living : null;
    }

    boolean near(Entity player) {
        double range = PieceData.number("manuscript_fan.pull_range");
        return distanceToSqr(player) <= range * range;
    }

    void comeBack() {
        if (returning) return;
        returning = true;
        entityData.set(STUCK, false);
        lastFor(RETURN_TICKS);
    }

    @Override
    protected void act(ServerPlayer owner) {
        if (returning) {
            if (fly(owner.getBoundingBox().getCenter())) discard();
            return;
        }
        LivingEntity target = target();
        if (target == null) comeBack();
        else if (entityData.get(STUCK)) setPos(spot(target));
        else if (fly(spot(target))) entityData.set(STUCK, true);
    }

    @Override
    protected void timeUp(ServerPlayer owner) {
        if (returning) discard();
        else comeBack();
    }

    /** One tick of flight. True once it is there. */
    private boolean fly(Vec3 to) {
        Vec3 way = to.subtract(position());
        boolean there = way.length() <= SPEED;
        setPos(there ? to : position().add(way.normalize().scale(SPEED)));
        return there;
    }

    /** Which side of its target this page sticks to, as an angle from the x axis. */
    float side() {
        return getId() * 2.4F % Mth.TWO_PI;
    }

    /** Pages on the same creature sit around it, not in one spot. */
    private Vec3 spot(LivingEntity target) {
        double turn = side();
        double out = target.getBbWidth() * 0.5;
        return target.position().add(Math.cos(turn) * out, target.getBbHeight() * (0.4 + getId() % 4 * 0.12), Math.sin(turn) * out);
    }

    @Override
    protected void show() {
        LivingEntity target = stuckTo();
        if (target != null) setPos(spot(target));
        if (tickCount % (target == null ? 2 : 10) == 0) {
            level().addParticle(new ItemParticleOption(ParticleTypes.ITEM, new ItemStack(Items.PAPER)), getX(), getY(), getZ(), 0, 0, 0);
        }
    }
}
