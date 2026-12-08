package com.arsthaumaturgia.spell;

import com.arsthaumaturgia.ArsThaumaturgia;
import com.arsthaumaturgia.fx.ATFx;
import com.arsthaumaturgia.registry.ATRegistry;
import com.hollingsworth.arsnouveau.api.spell.Spell;
import com.hollingsworth.arsnouveau.api.spell.SpellContext;
import com.hollingsworth.arsnouveau.api.spell.SpellResolver;
import com.leclowndu93150.thaumaturge.api.spell.behavior.SpellBehavior;
import com.leclowndu93150.thaumaturge.api.spell.behavior.SpellBehaviorType;
import com.leclowndu93150.thaumaturge.api.spell.cast.CastContext;
import com.leclowndu93150.thaumaturge.api.spell.cast.SpellTarget;
import com.leclowndu93150.thaumaturge.api.spell.part.SpellPart;
import com.mojang.serialization.MapCodec;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.EntityHitResult;
import net.minecraft.world.phys.HitResult;

import java.util.List;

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
        boolean hasDeliveredHit = false;
        for (SpellTarget target : incoming) {
            HitResult hit = target.hit();
            if (hit != null && hit.getType() != HitResult.Type.MISS) {
                if (!(hit instanceof EntityHitResult ehr && ehr.getEntity() == caster)) {
                    hasDeliveredHit = true;
                    break;
                }
            }
        }

        resolve(ctx.level(), caster, focus, arsSpell, incoming, hasDeliveredHit, false);
        if (GlyphEchoBehavior.echoes(ctx.castId())) {
            final boolean delivered = hasDeliveredHit;
            final List<SpellTarget> targets = List.copyOf(incoming);
            GlyphEchoBehavior.schedule(ctx.level(), () -> {
                if (!caster.isAlive() || caster.level() != ctx.level()) return;
                resolve(ctx.level(), caster, focus, arsSpell, targets, delivered, true);
                ATFx.spawnBurst(ctx.level(), caster.blockPosition().above(), arsSpell.color(), ATFx.BRASS_GOLD, 4);
            });
        }

        ATFx.spawnBurst(ctx.level(), caster.blockPosition().above(), arsSpell.color(), ATFx.BRASS_GOLD, 6);
        ctx.proceed(incoming);
    }

    private static void resolve(ServerLevel level, LivingEntity caster, ItemStack focus, Spell arsSpell,
            List<SpellTarget> incoming, boolean delivered, boolean echo) {
        if (delivered) {
            for (SpellTarget target : incoming) {
                SpellContext spellCtx = SpellContext.fromEntity(arsSpell, caster, focus);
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
            if (echo) GlyphEchoBehavior.mark(spellCtx);
            new VisBackedSpellResolver(spellCtx).onCast(focus, level);
        }
    }

}
