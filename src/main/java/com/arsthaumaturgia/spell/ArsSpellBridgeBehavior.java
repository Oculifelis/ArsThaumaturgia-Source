package com.arsthaumaturgia.spell;

import com.arsthaumaturgia.ArsThaumaturgia;
import com.arsthaumaturgia.fx.ATFx;
import com.arsthaumaturgia.glyph.CastTap;
import com.arsthaumaturgia.item.SpellboundGear;
import com.arsthaumaturgia.registry.ATRegistry;
import com.hollingsworth.arsnouveau.api.ArsNouveauAPI;
import com.hollingsworth.arsnouveau.api.spell.Spell;
import com.hollingsworth.arsnouveau.api.spell.SpellContext;
import com.hollingsworth.arsnouveau.api.spell.SpellResolver;
import com.hollingsworth.arsnouveau.api.util.SpellUtil;
import com.hollingsworth.arsnouveau.common.spell.augment.AugmentSensitive;
import com.hollingsworth.arsnouveau.common.spell.method.MethodTouch;
import com.hollingsworth.arsnouveau.common.util.PortUtil;
import com.leclowndu93150.thaumaturge.api.spell.behavior.SpellBehavior;
import com.leclowndu93150.thaumaturge.api.spell.behavior.SpellBehaviorType;
import com.leclowndu93150.thaumaturge.api.spell.cast.CastContext;
import com.leclowndu93150.thaumaturge.api.spell.cast.SpellTarget;
import com.leclowndu93150.thaumaturge.api.spell.part.SpellPart;
import com.mojang.serialization.MapCodec;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.EntityHitResult;
import net.minecraft.world.phys.HitResult;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.UUID;

/**
 * Thaumaturge SpellBehavior that executes an Ars Nouveau Spell bound onto a Source Focus.
 * Works both standalone (invoking Ars Nouveau's full Cast Method) and wrapped under a Thaumaturge
 * delivery node (resolving the bound Ars effects directly onto every delivered SpellTarget).
 */
public final class ArsSpellBridgeBehavior implements SpellBehavior {
    public static final ArsSpellBridgeBehavior INSTANCE = new ArsSpellBridgeBehavior();
    public static final MapCodec<ArsSpellBridgeBehavior> CODEC = MapCodec.unit(INSTANCE);
    public static final ResourceKey<SpellPart> PART_KEY = ResourceKey.create(SpellPart.REGISTRY_KEY, ArsThaumaturgia.id("ars_cast"));

    private ArsSpellBridgeBehavior() {}

    @Override
    public SpellBehaviorType<?> type() {
        return ATRegistry.BEHAVIOR_ARS_SPELL_BRIDGE.get();
    }

    @Override
    public boolean standalone() {
        return true;
    }

    @Override
    public void execute(CastContext ctx, List<SpellTarget> incoming) {
        LivingEntity caster = ctx.caster();
        if (caster == null) {
            // A delayed or echoed part can come due after its caster logged out or changed dimension.
            ctx.proceed(incoming);
            return;
        }
        ItemStack focus = SourceFocusCasts.focusOf(ctx.level(), ctx.castId());
        if (focus.isEmpty()) {
            ctx.proceed(incoming);
            return;
        }

        Spell arsSpell = focus.get(ATRegistry.BOUND_ARS_SPELL.get());
        if (arsSpell == null || arsSpell.isEmpty()) {
            ctx.proceed(incoming);
            return;
        }

        // If Thaumaturge delivered specific hit targets (e.g., Spellbat, Chain, Cloud, Mine),
        // resolve the Ars spell's effects directly onto each target; otherwise cast normally.
        boolean hasDeliveredHit = SourceFocusCasts.delivered(ctx.level(), ctx.castId());
        for (SpellTarget target : incoming) {
            HitResult hit = target.hit();
            if (hit != null && hit.getType() != HitResult.Type.MISS) {
                if (!(hit instanceof EntityHitResult ehr && ehr.getEntity() == caster)) {
                    hasDeliveredHit = true;
                    break;
                }
            }
        }

        // Each landing takes one of those the cast paid for, creatures before blocks.
        List<SpellTarget> landed = new ArrayList<>();
        List<SpellTarget> ordered = new ArrayList<>(incoming);
        ordered.sort(Comparator.comparing(target -> !(target.hit() instanceof EntityHitResult)));
        for (SpellTarget target : ordered) {
            if (hasDeliveredHit && (target.hit() == null || target.hit().getType() == HitResult.Type.MISS)) continue;
            if (!SourceFocusCasts.takeHit(ctx.level(), ctx.castId(), target.hit() instanceof BlockHitResult)) break;
            landed.add(target);
            if (!hasDeliveredHit) break;
        }
        if (landed.isEmpty()) {
            ctx.proceed(incoming);
            return;
        }

        resolve(ctx.level(), caster, focus, arsSpell, ctx.castId(), landed, hasDeliveredHit, false);
        if (SourceFocusCasts.echoes(ctx.level(), ctx.castId())) {
            final boolean delivered = hasDeliveredHit;
            final List<SpellTarget> targets = List.copyOf(landed);
            GlyphEchoBehavior.schedule(ctx.level(), caster, early -> {
                if (!caster.isAlive() || caster.level() != ctx.level()) return;
                // Played early, it meets the hurt cooldown that the first hit left.
                List<SpellboundGear.HurtWindow> windows = new ArrayList<>();
                if (early) for (SpellTarget target : targets) {
                    if (target.entity().orElse(null) instanceof LivingEntity struck) windows.add(SpellboundGear.HurtWindow.lift(struck));
                }
                try {
                    resolve(ctx.level(), caster, focus, arsSpell, ctx.castId(), targets, delivered, true);
                } finally {
                    windows.forEach(SpellboundGear.HurtWindow::restore);
                }
                ATFx.spawnBurst(ctx.level(), caster.blockPosition().above(), arsSpell.color(), ATFx.BRASS_GOLD, 4);
            });
        }

        ATFx.spawnBurst(ctx.level(), caster.blockPosition().above(), arsSpell.color(), ATFx.BRASS_GOLD, 6);
        ctx.proceed(incoming);
    }

    private static void resolve(ServerLevel level, LivingEntity caster, ItemStack focus, Spell arsSpell, UUID castId,
            List<SpellTarget> incoming, boolean delivered, boolean echo) {
        if (delivered) {
            for (SpellTarget target : incoming) {
                SpellContext spellCtx = SpellContext.fromEntity(arsSpell, caster, focus);
                CastTap.share(spellCtx, castId, level.getServer());
                if (echo) GlyphEchoBehavior.mark(spellCtx);
                if (arsSpell.getCastMethod() != null) {
                    // Advance past cast method so only effects resolve at the delivered target.
                    spellCtx.setCurrentIndex(1);
                }
                SpellResolver resolver = new VisBackedSpellResolver(spellCtx);
                HitResult hit = target.hit();
                if (hit != null) {
                    resolver.onResolveEffect(level, hit);
                }
            }
        } else {
            SpellContext spellCtx = SpellContext.fromEntity(arsSpell, caster, focus);
            CastTap.share(spellCtx, castId, level.getServer());
            if (echo) GlyphEchoBehavior.mark(spellCtx);
            SpellResolver resolver = new VisBackedSpellResolver(spellCtx);
            if (!(resolver.castType instanceof MethodTouch)) {
                resolver.onCast(focus, level);
                return;
            }
            // Touch has nothing to do in the air, so it needs what the caster looks at, as from a spell book.
            HitResult touched = touched(caster, arsSpell);
            if (touched instanceof EntityHitResult entity) resolver.onCastOnEntity(focus, entity.getEntity(), InteractionHand.MAIN_HAND);
            else if (touched instanceof BlockHitResult block && block.getType() == HitResult.Type.BLOCK) resolver.onCastOnBlock(block);
        }
    }

    private static HitResult touched(LivingEntity caster, Spell spell) {
        var reach = caster.getAttribute(Attributes.BLOCK_INTERACTION_RANGE);
        return SpellUtil.rayTrace(caster, 0.5 + (reach == null ? 4.5 : reach.getValue()), 1,
                spell.getBuffsAtIndex(0, caster, AugmentSensitive.INSTANCE) > 0);
    }

    /** False when the bound spell, cast by itself, cannot do anything: it has no form, or its Touch reaches nothing. A delayed Touch can't be judged yet. */
    public static boolean canStart(ServerPlayer player, Spell spell, boolean atOnce) {
        var errors = ArsNouveauAPI.getInstance().getSpellCastingSpellValidator().validate(spell.unsafeList());
        if (!errors.isEmpty()) {
            PortUtil.sendMessageNoSpam(player, errors.getFirst().makeTextComponentExisting());
            return false;
        }
        return !atOnce || !(spell.getCastMethod() instanceof MethodTouch) || touched(player, spell).getType() != HitResult.Type.MISS;
    }

}
