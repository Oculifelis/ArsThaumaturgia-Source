package com.arsthaumaturgia.summon;

import com.arsthaumaturgia.ArsThaumaturgia;
import com.hollingsworth.arsnouveau.api.spell.AbstractAugment;
import com.hollingsworth.arsnouveau.api.spell.AbstractEffect;
import com.hollingsworth.arsnouveau.api.spell.SpellContext;
import com.hollingsworth.arsnouveau.api.spell.SpellResolver;
import com.hollingsworth.arsnouveau.api.spell.SpellSchool;
import com.hollingsworth.arsnouveau.api.spell.SpellSchools;
import com.hollingsworth.arsnouveau.api.spell.SpellStats;
import com.hollingsworth.arsnouveau.common.spell.augment.AugmentDurationDown;
import com.hollingsworth.arsnouveau.common.spell.augment.AugmentExtendTime;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;

import javax.annotation.Nonnull;
import java.util.Map;
import java.util.Set;

/** A glyph that calls an {@link ATSummon}. Extend Time and Duration Down change how long it stays. */
public abstract class SummonGlyph extends AbstractEffect {
    private final int baseTicks;
    private final int ticksPerExtend;

    protected SummonGlyph(String id, String name, int baseTicks, int ticksPerExtend) {
        super(ArsThaumaturgia.id(id), name);
        this.baseTicks = baseTicks;
        this.ticksPerExtend = ticksPerExtend;
    }

    protected abstract ATSummon create(Level level, SpellStats stats);

    @Override
    public void onResolve(HitResult hit, Level level, @Nonnull LivingEntity shooter, SpellStats stats, SpellContext context, SpellResolver resolver) {
        if (level.isClientSide || !canSummon(shooter)) return;
        ATSummon summon = create(level, stats);
        Vec3 at = SummonPlace.clear(shooter, summon, safelyGetHitPos(hit));
        int ticks = Math.max(100, (int) (baseTicks + ticksPerExtend * stats.getDurationMultiplier()));
        summon.moveTo(at.x, at.y, at.z, shooter.getYRot(), 0);
        summon.setTicksLeft(ticks);
        summonLivingEntity(hit, level, shooter, stats, context, resolver, summon);
        applySummoningSickness(shooter, ticks);
    }

    @Nonnull
    @Override
    protected Set<AbstractAugment> getCompatibleAugments() {
        return augmentSetOf(AugmentExtendTime.INSTANCE, AugmentDurationDown.INSTANCE);
    }

    @Override
    public void addAugmentDescriptions(Map<AbstractAugment, String> map) {
        super.addAugmentDescriptions(map);
        map.put(AugmentExtendTime.INSTANCE, "It stays longer.");
        map.put(AugmentDurationDown.INSTANCE, "It leaves sooner.");
    }

    @Nonnull
    @Override
    protected Set<SpellSchool> getSchools() {
        return setOf(SpellSchools.CONJURATION);
    }
}
