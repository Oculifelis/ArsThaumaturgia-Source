package com.arsthaumaturgia.spell;

import com.arsthaumaturgia.ArsThaumaturgia;
import com.arsthaumaturgia.data.ATDataTables;
import com.arsthaumaturgia.fx.ATFx;
import com.arsthaumaturgia.registry.ATRegistry;
import com.hollingsworth.arsnouveau.api.source.ISourceCap;
import com.hollingsworth.arsnouveau.api.util.BlockUtil;
import com.hollingsworth.arsnouveau.setup.registry.BlockRegistry;
import com.hollingsworth.arsnouveau.setup.registry.CapabilityRegistry;
import com.leclowndu93150.thaumaturge.api.spell.Spell;
import com.leclowndu93150.thaumaturge.api.spell.SpellNode;
import com.leclowndu93150.thaumaturge.api.spell.behavior.AbstractEffectBehavior;
import com.leclowndu93150.thaumaturge.api.spell.behavior.SpellBehaviorType;
import com.leclowndu93150.thaumaturge.api.spell.cast.CastContext;
import com.leclowndu93150.thaumaturge.api.spell.cast.SpellTarget;
import com.mojang.serialization.MapCodec;
import net.minecraft.core.BlockPos;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.BlockHitResult;

/**
 * Thaumaturge Focus Effect: converts Wand Vis into emergency Source when hitting an Ars Source container,
 * or conjures Ars Nouveau Magelight on solid blocks. All hits of one cast share the Source its Vis paid for, always less
 * than a Prismatic Vis Condenser asks for that Vis.
 */
public final class SourceBloomBehavior extends AbstractEffectBehavior {
    public static final SourceBloomBehavior INSTANCE = new SourceBloomBehavior();
    public static final MapCodec<SourceBloomBehavior> CODEC = MapCodec.unit(INSTANCE);

    /** Share of the condenser's Source price a cast may pay out for the Vis it took from the wand. */
    private static final double MAX_RETURN = 0.8;

    private SourceBloomBehavior() {}

    public static boolean has(Spell spell) {
        for (SpellNode node : spell.nodes()) {
            if (node.part().location().equals(ArsThaumaturgia.id("source_bloom"))) return true;
        }
        return false;
    }

    /** The most Source a cast that took {@code centivis} from the wand may give back, as Source or as crystals. */
    public static int sourceFor(int centivis) {
        return (int) Math.min(Integer.MAX_VALUE, centivis / 100.0 * ATDataTables.condenserConfig().sourcePerVis() * MAX_RETURN);
    }

    @Override
    public SpellBehaviorType<?> type() {
        return ATRegistry.BEHAVIOR_SOURCE_BLOOM.get();
    }

    private static boolean mayLight(CastContext ctx, BlockPos pos) {
        if (ctx.caster() instanceof Player player && !ctx.level().mayInteract(player, pos)) return false;
        return BlockUtil.destroyRespectsClaim(ctx.caster(), ctx.level(), pos);
    }

    @Override
    protected void apply(CastContext ctx, SpellTarget target, float power, int index) {
        if (target.block().isPresent()) {
            BlockHitResult bhr = target.block().get();
            BlockPos hitPos = bhr.getBlockPos();

            ISourceCap sourceCap = ctx.level().getCapability(CapabilityRegistry.SOURCE_CAPABILITY, hitPos, bhr.getDirection());
            if (sourceCap == null) {
                sourceCap = ctx.level().getCapability(CapabilityRegistry.SOURCE_CAPABILITY, hitPos, null);
            }
            if (sourceCap != null && sourceCap.canReceive()) {
                int amount = Math.min(Math.round(120 * power), SourceFocusCasts.returnLeft(ctx.level(), ctx.castId()));
                int accepted = amount > 0 ? sourceCap.receiveSource(amount, false) : 0;
                if (accepted > 0) {
                    SourceFocusCasts.spendReturn(ctx.level(), ctx.castId(), accepted);
                    ATFx.spawnBurst(ctx.level(), hitPos, ATFx.SOURCE_VIOLET, ATFx.BRASS_GOLD, 10);
                }
                return;
            }

            BlockPos placePos = hitPos.relative(bhr.getDirection());
            if (ctx.level().isEmptyBlock(placePos) && mayLight(ctx, placePos)) {
                ctx.level().setBlock(placePos, BlockRegistry.LIGHT_BLOCK.defaultBlockState(), 3);
                ATFx.spawnAuraRing(ctx.level(), placePos, ATFx.BRASS_GOLD, 6, 0.45, 0.5);
            }
        }
    }
}
