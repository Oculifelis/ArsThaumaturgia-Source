package com.arsthaumaturgia.glyph;

import com.arsthaumaturgia.ArsThaumaturgia;
import com.arsthaumaturgia.data.ATDataTables;
import com.arsthaumaturgia.fx.ATFx;
import com.hollingsworth.arsnouveau.api.spell.*;
import com.hollingsworth.arsnouveau.common.spell.augment.AugmentAmplify;
import com.hollingsworth.arsnouveau.common.spell.augment.AugmentDurationDown;
import com.hollingsworth.arsnouveau.common.spell.augment.AugmentExtendTime;
import com.leclowndu93150.thaumaturge.api.aspect.AspectIndexAccess;
import com.leclowndu93150.thaumaturge.api.aspect.AspectInstance;
import com.leclowndu93150.thaumaturge.api.aspect.AspectList;
import com.leclowndu93150.thaumaturge.content.aspect.EntityAspects;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Holder;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.effect.MobEffect;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.OwnableEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.EntityHitResult;

import javax.annotation.Nonnull;
import java.util.Map;
import java.util.Optional;
import java.util.Set;

/**
 * Effect: reads the strongest Essentia aspect of the creature or block it touches and gives the matching short effect
 * from the {@code ars_thaumaturgia/infuse_aspect} table (Aer speed, Ignis fire, Gelum slowness and so on). A creature
 * receives its own aspect's effect. A block gives its effect to the caster when the effect is helpful, otherwise to the
 * creatures within two blocks of it. Extend lengthens it and Amplify strengthens it.
 */
public class EffectInfuseAspect extends AbstractEffect {
    public static final EffectInfuseAspect INSTANCE = new EffectInfuseAspect();

    private EffectInfuseAspect() {
        super(ArsThaumaturgia.id("glyph_infuse_aspect"), "Infuse Aspect");
    }

    @Override
    public void onResolveEntity(EntityHitResult hit, Level world, LivingEntity shooter, SpellStats stats, SpellContext ctx, SpellResolver resolver) {
        if (!(world instanceof ServerLevel sl) || !(hit.getEntity() instanceof LivingEntity target)) return;
        strongest(EntityAspects.of(target)).ifPresent(aspect -> {
            if (apply(target, aspect, stats, shooter)) {
                ATFx.spawnAuraRing(sl, target.blockPosition(), ATFx.AURA_TEAL, 10, 0.75, 1.0);
            }
        });
    }

    @Override
    public void onResolveBlock(BlockHitResult hit, Level world, LivingEntity shooter, SpellStats stats, SpellContext ctx, SpellResolver resolver) {
        if (!(world instanceof ServerLevel sl)) return;
        BlockPos pos = hit.getBlockPos();
        BlockState state = sl.getBlockState(pos);
        if (state.isAir()) return;
        Optional<ResourceLocation> aspect = strongest(AspectIndexAccess.of(new ItemStack(state.getBlock())));
        if (aspect.isEmpty()) return;
        ATDataTables.InfuseAspectEffect row = ATDataTables.infuseEffect(aspect.get());
        if (row == null) return;
        if (helpful(row)) {
            apply(shooter, aspect.get(), stats, shooter);
        } else {
            for (LivingEntity e : sl.getEntitiesOfClass(LivingEntity.class, new AABB(pos).inflate(2.0), e -> e != shooter && e.isAlive())) {
                apply(e, aspect.get(), stats, shooter);
            }
        }
        ATFx.spawnAuraRing(sl, pos, ATFx.AURA_TEAL, 10, 1.2, 0.6);
    }

    /** The aspect with the largest amount in {@code list}, if any. */
    public static Optional<ResourceLocation> strongest(AspectList list) {
        if (list == null || list.isEmpty()) return Optional.empty();
        AspectInstance best = null;
        for (AspectInstance inst : list.entries()) {
            if (best == null || inst.amount() > best.amount()) best = inst;
        }
        return best == null ? Optional.empty() : best.aspect().unwrapKey().map(k -> k.location());
    }

    static boolean helpful(ATDataTables.InfuseAspectEffect row) {
        if (row.igniteSeconds() > 0) return false;
        if (row.effect() == null) return true;
        return BuiltInRegistries.MOB_EFFECT.getHolder(row.effect()).map(h -> h.value().isBeneficial()).orElse(true);
    }

    /** Gives {@code target} the effect for {@code aspect}; returns false when the table has nothing for it. */
    public static boolean apply(LivingEntity target, ResourceLocation aspect, SpellStats stats, LivingEntity source) {
        ATDataTables.InfuseAspectEffect row = ATDataTables.infuseEffect(aspect);
        if (row == null) return false;
        if (!helpful(row) && target != source && source != null) {
            LivingEntity caster = source;
            if (source instanceof OwnableEntity owned && owned.getOwner() != null) caster = owned.getOwner();
            if (target == caster || caster.isAlliedTo(target) || target.isAlliedTo(caster)) return false;
            if (target instanceof Player other && (!(caster instanceof Player player)
                    || !player.canHarmPlayer(other) || target.level() instanceof ServerLevel level && !level.getServer().isPvpAllowed())) return false;
        }
        double durMul = stats == null ? 1.0 : Math.max(0.25, 1.0 + 0.5 * stats.getDurationMultiplier());
        int ampBonus = stats == null ? 0 : (int) Math.max(0, Math.round(stats.getAmpMultiplier()));
        if (row.igniteSeconds() > 0) {
            target.igniteForSeconds((float) (row.igniteSeconds() * durMul));
        }
        if (row.effect() != null) {
            Optional<Holder.Reference<MobEffect>> effect = BuiltInRegistries.MOB_EFFECT.getHolder(row.effect());
            if (effect.isEmpty()) return row.igniteSeconds() > 0;
            // Saturation and the like act every tick, so there a tick is an amount and not a time.
            int ticks = (int) Math.max(effect.get().value().isInstantenous() ? 1 : 20, row.durationTicks() * durMul);
            target.addEffect(new MobEffectInstance(effect.get(), ticks, Math.min(row.maxAmplifier(), row.amplifier() + ampBonus)), source);
        }
        return true;
    }

    @Override
    public int getDefaultManaCost() {
        return 30;
    }

    @Override
    public SpellTier defaultTier() {
        return SpellTier.TWO;
    }

    @Nonnull
    @Override
    protected Set<AbstractAugment> getCompatibleAugments() {
        return augmentSetOf(AugmentExtendTime.INSTANCE, AugmentDurationDown.INSTANCE, AugmentAmplify.INSTANCE, AugmentVisTapped.INSTANCE);
    }

    @Nonnull
    @Override
    protected Set<SpellSchool> getSchools() {
        return setOf(SpellSchools.MANIPULATION, SpellSchools.ABJURATION);
    }

    @Override
    public void addAugmentDescriptions(Map<AbstractAugment, String> map) {
        super.addAugmentDescriptions(map);
        map.put(AugmentExtendTime.INSTANCE, "Lengthens the effect.");
        map.put(AugmentDurationDown.INSTANCE, "Shortens the effect.");
        map.put(AugmentAmplify.INSTANCE, "Strengthens the effect.");
        map.put(AugmentVisTapped.INSTANCE, "Draws local chunk Vis to lower Mana cost and boost power.");
    }

    @Override
    public String getBookDescription() {
        return "Reads the strongest Essentia aspect of the creature or block it touches and gives a short matching effect. Aer brings speed, Ignis sets fire and Gelum slows. On a block, good effects go to the caster and bad ones to creatures nearby. Datapacks set the effect for each aspect.";
    }
}
