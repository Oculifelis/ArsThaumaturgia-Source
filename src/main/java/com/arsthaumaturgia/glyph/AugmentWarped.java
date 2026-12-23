package com.arsthaumaturgia.glyph;

import com.arsthaumaturgia.ArsThaumaturgia;
import com.arsthaumaturgia.fx.ATFx;
import com.hollingsworth.arsnouveau.api.spell.*;
import com.leclowndu93150.thaumaturge.api.warp.WarpHelper;
import com.leclowndu93150.thaumaturge.api.warp.WarpType;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.OwnableEntity;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.HitResult;
import net.neoforged.neoforge.common.util.FakePlayer;
import org.jetbrains.annotations.Nullable;

import javax.annotation.Nonnull;
import java.util.Set;
import java.util.UUID;

/**
 * Tier 3 Augment: grants heavy spell power (+1.25 amp, +3.0 damage modifier) at the cost of
 * inflicting Temporary Warp on the caster, once for each cast.
 */
public class AugmentWarped extends AbstractAugment {
    public static final AugmentWarped INSTANCE = new AugmentWarped();

    private AugmentWarped() {
        super(ArsThaumaturgia.id("glyph_warped"), "Warped");
    }

    @Override
    public int getDefaultManaCost() {
        return 35;
    }

    @Override
    public SpellTier defaultTier() {
        return SpellTier.THREE;
    }

    @Override
    public SpellStats.Builder applyModifiers(SpellStats.Builder builder, AbstractSpellPart spellPart, HitResult rayTraceResult, Level world, LivingEntity shooter, SpellContext spellContext) {
        ServerPlayer payer = payer(shooter);
        if (payer == null) return builder;
        builder.addAmplification(1.25);
        builder.addDamageModifier(3.0);
        if (CastTap.of(spellContext).takeWarp()) {
            WarpHelper.addWarp(payer, 2 * Math.max(1, spellContext.getSpell().getInstanceCount(this)), WarpType.TEMPORARY);
            ATFx.spawnBurst(payer.serverLevel(), payer.blockPosition().above(), ATFx.FLUX_MAGENTA, ATFx.SOURCE_VIOLET, 8);
        }
        return builder;
    }

    /** True when the effect carries Warped and somebody takes the Warp for it. */
    static boolean empowers(SpellStats stats, LivingEntity shooter) {
        return stats.getBuffCount(INSTANCE) > 0 && payer(shooter) != null;
    }

    /** Who takes the Warp: the caster, or the online owner of a turret, rune or summon. Without one there is no bonus. */
    private static @Nullable ServerPlayer payer(LivingEntity shooter) {
        if (shooter == null || shooter.getServer() == null) return null;
        if (shooter instanceof ServerPlayer player && !(player instanceof FakePlayer)) return player;
        UUID owner = shooter instanceof OwnableEntity owned ? owned.getOwnerUUID() : shooter.getUUID();
        return owner == null ? null : shooter.getServer().getPlayerList().getPlayer(owner);
    }

    @Nonnull
    @Override
    protected Set<SpellSchool> getSchools() {
        return setOf(SpellSchools.NECROMANCY);
    }

    @Override
    public String getBookDescription() {
        return "Increases Flux Lance damage or extracts one more crystal with Essentia Siphon. Each Warped augment adds 2 Temporary Warp per cast.";
    }
}
