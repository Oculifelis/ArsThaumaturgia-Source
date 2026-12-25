package com.arsthaumaturgia.glyph;

import com.arsthaumaturgia.ArsThaumaturgia;
import com.arsthaumaturgia.fx.ATFx;
import com.hollingsworth.arsnouveau.api.spell.*;
import com.hollingsworth.arsnouveau.common.spell.augment.AugmentAOE;
import com.leclowndu93150.thaumaturge.api.golems.IGolemAPI;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.OwnableEntity;
import net.minecraft.world.entity.ai.goal.Goal;
import net.minecraft.world.entity.npc.AbstractVillager;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.EntityHitResult;

import javax.annotation.Nonnull;
import java.util.EnumSet;
import java.util.List;
import java.util.Set;

/**
 * Tier 1 Effect: directs nearby Thaumaturge Golems to rally at a hit block or engage a hit hostile mob.
 */
public class EffectSealCommand extends AbstractEffect {
    public static final EffectSealCommand INSTANCE = new EffectSealCommand();

    private EffectSealCommand() {
        super(ArsThaumaturgia.id("glyph_seal_command"), "Seal Command");
    }

    @Override
    public void onResolveEntity(EntityHitResult hit, Level world, LivingEntity shooter, SpellStats stats, SpellContext ctx, SpellResolver resolver) {
        if (!(world instanceof ServerLevel sl) || !(hit.getEntity() instanceof LivingEntity target)) return;
        if (!foe(target, shooter)) return;
        double range = 14.0 + stats.getAoeMultiplier() * 6.0;
        List<Mob> mobs = sl.getEntitiesOfClass(Mob.class, new AABB(target.blockPosition()).inflate(range), m -> obeys(m, shooter));
        for (Mob golem : mobs) {
            if (target != shooter && target != golem) {
                golem.setTarget(target);
                ATFx.spawnArcBeam(sl, golem.blockPosition(), target.blockPosition(), ATFx.BRASS_GOLD, 8);
            }
        }
    }

    @Override
    public void onResolveBlock(BlockHitResult hit, Level world, LivingEntity shooter, SpellStats stats, SpellContext ctx, SpellResolver resolver) {
        if (!(world instanceof ServerLevel sl)) return;
        BlockPos dest = hit.getBlockPos().relative(hit.getDirection());
        double range = 14.0 + stats.getAoeMultiplier() * 6.0;
        List<Mob> mobs = sl.getEntitiesOfClass(Mob.class, new AABB(dest).inflate(range), m -> obeys(m, shooter));
        for (Mob golem : mobs) {
            RallyGoal.order(golem, dest);
            ATFx.spawnArcBeam(sl, golem.blockPosition(), dest, ATFx.BRASS_GOLD, 8);
        }
    }

    /** Golems take orders from their owner, also through the owner's turrets and runes. */
    private static boolean obeys(Mob mob, LivingEntity shooter) {
        return mob instanceof IGolemAPI golem && golem.ownerIdentity().filter(shooter.getUUID()::equals).isPresent();
    }

    private static boolean foe(LivingEntity target, LivingEntity shooter) {
        if (target == shooter || target instanceof AbstractVillager || shooter.isAlliedTo(target)) return false;
        if (target instanceof OwnableEntity pet && pet.getOwnerUUID() != null) return false;
        if (target instanceof IGolemAPI golem && golem.ownerIdentity().isPresent()) return false;
        return !(target instanceof Player other) || shooter instanceof Player player && player.canHarmPlayer(other);
    }

    @Override
    public int getDefaultManaCost() {
        return 25;
    }

    @Override
    public SpellTier defaultTier() {
        return SpellTier.ONE;
    }

    @Nonnull
    @Override
    protected Set<AbstractAugment> getCompatibleAugments() {
        return augmentSetOf(AugmentAOE.INSTANCE, AugmentVisTapped.INSTANCE);
    }

    @Nonnull
    @Override
    protected Set<SpellSchool> getSchools() {
        return setOf(SpellSchools.MANIPULATION);
    }

    @Override
    public void addAugmentDescriptions(java.util.Map<AbstractAugment, String> map) {
        super.addAugmentDescriptions(map);
        map.put(AugmentAOE.INSTANCE, "Extends the radius in which nearby golems respond.");
        map.put(AugmentVisTapped.INSTANCE, "Draws local chunk Vis to lower Mana cost.");
    }

    @Override
    public String getBookDescription() {
        return "Directs the caster's Thaumaturge Golems within 14 blocks to rally at a targeted block or engage a marked foe. AOE reaches 6 blocks farther.";
    }

    /**
     * Walks a golem to the ordered block. A path alone is not enough, because an idle golem that looks for its home
     * on the way would turn back. Fights and seal work still come first.
     */
    private static final class RallyGoal extends Goal {
        /** Ahead of a golem's walk home (5), level with its seal work on blocks. */
        private static final int PRIORITY = 4;
        private static final int GIVE_UP_TICKS = 400;
        private static final double SPEED = 1.15;

        private final Mob golem;
        private BlockPos dest;
        private long giveUp;

        private RallyGoal(Mob golem) {
            this.golem = golem;
            setFlags(EnumSet.of(Flag.MOVE, Flag.JUMP));
        }

        static void order(Mob golem, BlockPos dest) {
            RallyGoal rally = null;
            for (var wrapped : golem.goalSelector.getAvailableGoals()) {
                if (wrapped.getGoal() instanceof RallyGoal known) rally = known;
            }
            if (rally == null) {
                rally = new RallyGoal(golem);
                golem.goalSelector.addGoal(PRIORITY, rally);
            }
            rally.dest = dest;
            rally.giveUp = golem.level().getGameTime() + GIVE_UP_TICKS;
            rally.walk();
        }

        private void walk() {
            golem.getNavigation().moveTo(dest.getX() + 0.5, dest.getY(), dest.getZ() + 0.5, SPEED);
        }

        @Override
        public boolean canUse() {
            return dest != null && golem.level().getGameTime() < giveUp;
        }

        @Override
        public boolean canContinueToUse() {
            return canUse() && !golem.getNavigation().isDone();
        }

        @Override
        public void start() {
            walk();
        }

        @Override
        public void stop() {
            // Arrived or no way there. An order cut short by a fight or a task is picked up again after it.
            if (golem.getNavigation().isDone()) dest = null;
        }
    }
}
