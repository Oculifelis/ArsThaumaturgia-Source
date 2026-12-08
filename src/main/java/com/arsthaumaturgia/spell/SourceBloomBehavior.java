package com.arsthaumaturgia.spell;

import com.arsthaumaturgia.fx.ATFx;
import com.arsthaumaturgia.registry.ATRegistry;
import com.hollingsworth.arsnouveau.api.source.ISourceCap;
import com.hollingsworth.arsnouveau.setup.registry.BlockRegistry;
import com.hollingsworth.arsnouveau.setup.registry.CapabilityRegistry;
import com.leclowndu93150.thaumaturge.api.spell.behavior.AbstractEffectBehavior;
import com.leclowndu93150.thaumaturge.api.spell.behavior.SpellBehaviorType;
import com.leclowndu93150.thaumaturge.api.spell.cast.CastContext;
import com.leclowndu93150.thaumaturge.api.spell.cast.SpellTarget;
import com.mojang.serialization.MapCodec;
import net.minecraft.core.BlockPos;
import net.minecraft.world.phys.BlockHitResult;

/**
 * Thaumaturge Focus Effect: converts Wand Vis into emergency Source when hitting an Ars Source container,
 * or conjures Ars Nouveau Magelight on solid blocks.
 */
public final class SourceBloomBehavior extends AbstractEffectBehavior {
    public static final SourceBloomBehavior INSTANCE = new SourceBloomBehavior();
    public static final MapCodec<SourceBloomBehavior> CODEC = MapCodec.unit(INSTANCE);

    private SourceBloomBehavior() {}

    @Override
    public SpellBehaviorType<?> type() {
        return ATRegistry.BEHAVIOR_SOURCE_BLOOM.get();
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
                int amount = Math.max(50, Math.round(120 * power));
                int accepted = sourceCap.receiveSource(amount, false);
                if (accepted > 0) {
                    ATFx.spawnBurst(ctx.level(), hitPos, ATFx.SOURCE_VIOLET, ATFx.BRASS_GOLD, 10);
                }
                return;
            }

            BlockPos placePos = hitPos.relative(bhr.getDirection());
            if (ctx.level().isEmptyBlock(placePos)) {
                ctx.level().setBlock(placePos, BlockRegistry.LIGHT_BLOCK.defaultBlockState(), 3);
                ATFx.spawnAuraRing(ctx.level(), placePos, ATFx.BRASS_GOLD, 6, 0.45, 0.5);
            }
        }
    }
}
