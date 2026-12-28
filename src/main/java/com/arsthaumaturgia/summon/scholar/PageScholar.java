package com.arsthaumaturgia.summon.scholar;

import com.arsthaumaturgia.fx.ATFx;
import com.arsthaumaturgia.piece.PieceData;
import com.arsthaumaturgia.summon.LivelySummon;
import com.hollingsworth.arsnouveau.api.spell.SpellContext;
import com.hollingsworth.arsnouveau.api.spell.SpellResolver;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.MoverType;
import net.minecraft.world.entity.PathfinderMob;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.ai.control.FlyingMoveControl;
import net.minecraft.world.entity.ai.goal.Goal;
import net.minecraft.world.entity.ai.navigation.FlyingPathNavigation;
import net.minecraft.world.entity.ai.navigation.PathNavigation;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.EntityHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

import java.util.ArrayDeque;
import java.util.Deque;
import java.util.EnumSet;

/** Floats after its caster and repeats their damaging spells at 40 percent strength, a moment after each one lands. */
public class PageScholar extends LivelySummon {
    /** A cast that lands in many places at once is not repeated for more of them than this. */
    private static final int MOST_WAITING = 16;

    private record Copy(SpellContext context, HitResult hit, Vec3 at, long due) {}

    /** The hand throws this long after the cast starts. */
    private static final int THROW_TICKS = 5;

    private final Deque<Copy> waiting = new ArrayDeque<>();

    private int throwing;

    public PageScholar(EntityType<? extends PageScholar> type, Level level) {
        super(type, level, "float", "cast", 26, 30);
        moveControl = new FlyingMoveControl(this, 20, true);
        setNoGravity(true);
    }

    public static AttributeSupplier.Builder attributes() {
        return PathfinderMob.createMobAttributes().add(Attributes.MAX_HEALTH, 30).add(Attributes.MOVEMENT_SPEED, 0.17)
                .add(Attributes.FLYING_SPEED, 0.17);
    }

    /** It floats on a little after it stops, and stands tall over its caster. */
    @Override
    protected float followStop() {
        return 5;
    }

    @Override
    protected void registerGoals() {
        super.registerGoals();
        goalSelector.addGoal(5, new KeepClear());
    }

    @Override
    protected PathNavigation createNavigation(Level level) {
        FlyingPathNavigation navigation = new FlyingPathNavigation(this, level);
        navigation.setCanOpenDoors(false);
        navigation.setCanFloat(true);
        return navigation;
    }

    @Override
    public void travel(Vec3 input) {
        if (!isControlledByLocalInstance()) return;
        moveRelative(getSpeed(), input);
        move(MoverType.SELF, getDeltaMovement());
        // It brakes once it has nowhere to go, or it would coast on into its caster.
        setDeltaMovement(getDeltaMovement().scale(input.lengthSqr() < 1.0E-6 ? 0.7 : 0.91));
    }

    @Override
    protected void checkFallDamage(double y, boolean onGround, BlockState state, BlockPos pos) {}

    /** Keeps a spell to repeat. {@code context} is a copy of its own that nothing else resolves. */
    void remember(SpellContext context, HitResult hit) {
        if (waiting.size() >= MOST_WAITING) return;
        waiting.add(new Copy(context, hit, hit.getLocation(), level().getGameTime() + PieceData.whole("scholar.delay")));
    }

    /** How many copies are still to come. */
    public int waiting() {
        return waiting.size();
    }

    @Override
    public void tick() {
        super.tick();
        if (!(level() instanceof ServerLevel level) || !isAlive()) return;
        if (throwing > 0) throwing--;
        if (throwing == 0 && !waiting.isEmpty() && waiting.peek().due() - level.getGameTime() <= THROW_TICKS) {
            // Copies that come close together share one throw.
            throwing = THROW_TICKS * 2;
            showSpecial();
        }
        while (!waiting.isEmpty() && waiting.peek().due() <= level.getGameTime()) repeat(level, waiting.poll());
    }

    private void repeat(ServerLevel level, Copy copy) {
        LivingEntity caster = getSummoner();
        if (caster == null || !caster.isAlive() || caster.level() != level) return;
        HitResult hit = copy.hit();
        if (hit instanceof EntityHitResult struck && (!struck.getEntity().isAlive() || struck.getEntity().level() != level)) {
            // What it was aimed at is gone, so it lands where that stood.
            hit = new BlockHitResult(copy.at(), Direction.UP, BlockPos.containing(copy.at()), false);
        }
        if (!ScholarCopies.lands(copy.context().getSpell(), hit)) return;
        trail(level, hit instanceof EntityHitResult struck ? struck.getEntity().getBoundingBox().getCenter() : hit.getLocation());
        // A player who came back from death is another entity than the one that cast.
        copy.context().setCaster(caster);
        new SpellResolver(copy.context()).onResolveEffect(level, hit);
    }

    /** Backs off when its caster comes too near, or it would stand in their view. */
    private final class KeepClear extends Goal {
        private static final double NEAR = 3, FAR = 4;
        private static final int[] TURNS = {0, 40, -40, 80, -80, 120, -120};

        private int look;

        KeepClear() {
            setFlags(EnumSet.of(Flag.MOVE, Flag.LOOK));
        }

        private boolean within(double blocks) {
            LivingEntity caster = getSummoner();
            return caster != null && caster.isAlive() && !caster.isSpectator() && caster.level() == level() && distanceToSqr(caster) < blocks * blocks;
        }

        @Override
        public boolean canUse() {
            return within(NEAR);
        }

        @Override
        public boolean canContinueToUse() {
            return within(FAR);
        }

        @Override
        public void start() {
            look = 0;
        }

        @Override
        public void stop() {
            getNavigation().stop();
        }

        @Override
        public boolean requiresUpdateEveryTick() {
            return true;
        }

        @Override
        public void tick() {
            LivingEntity caster = getSummoner();
            if (caster == null) return;
            getLookControl().setLookAt(caster);
            if (--look > 0) return;
            look = 10;
            Vec3 away = position().subtract(caster.position()).multiply(1, 0, 1);
            away = away.lengthSqr() < 0.01 ? caster.getLookAngle().multiply(1, 0, 1).yRot(0.8F) : away;
            for (int turn : TURNS) {
                Vec3 to = caster.position().add(away.normalize().yRot(turn * Mth.DEG_TO_RAD).scale(FAR + 1));
                to = new Vec3(to.x, getY(), to.z);
                if (level().noCollision(PageScholar.this, getBoundingBox().move(to.subtract(position())))
                        && getNavigation().moveTo(to.x, to.y, to.z, 1.1)) return;
            }
        }
    }

    /** The book, the quill and the loose pages stand out over the body. */
    @Override
    public AABB getBoundingBoxForCulling() {
        return getBoundingBox().inflate(2, 0, 2).expandTowards(0, 3.2, 0);
    }

    private void trail(ServerLevel level, Vec3 to) {
        Vec3 from = getEyePosition();
        int steps = (int) Math.min(24, from.distanceTo(to) * 2);
        for (int i = 1; i <= steps; i++) {
            Vec3 at = from.lerp(to, i / (double) steps);
            level.sendParticles(ParticleTypes.ENCHANT, at.x, at.y, at.z, 1, 0.05, 0.05, 0.05, 0);
        }
        ATFx.spawnBurst(level, blockPosition().above(), ATFx.SOURCE_VIOLET, ATFx.AURA_TEAL, 6);
    }
}
