package com.arsthaumaturgia.compat;

import com.arsthaumaturgia.ArsThaumaturgia;
import com.arsthaumaturgia.block.AurelianSourcelinkBlockEntity;
import com.arsthaumaturgia.block.ThaumicSpellPrismBlockEntity;
import com.arsthaumaturgia.critter.FamiliarWisp;
import com.arsthaumaturgia.data.ATDataTables;
import com.arsthaumaturgia.fx.ATFx;
import com.arsthaumaturgia.glyph.AugmentVisTapped;
import com.arsthaumaturgia.item.SourceFocusItem;
import com.arsthaumaturgia.perk.ATPerks;
import com.arsthaumaturgia.registry.ATRegistry;
import com.hollingsworth.arsnouveau.api.event.ManaRegenCalcEvent;
import com.hollingsworth.arsnouveau.api.event.SpellCostCalcEvent;
import com.hollingsworth.arsnouveau.api.event.SpellProjectileHitEvent;
import com.hollingsworth.arsnouveau.api.mana.IManaCap;
import com.hollingsworth.arsnouveau.api.spell.Spell;
import com.hollingsworth.arsnouveau.api.spell.SpellContext;
import com.hollingsworth.arsnouveau.api.util.CuriosUtil;
import com.hollingsworth.arsnouveau.setup.registry.BlockRegistry;
import com.hollingsworth.arsnouveau.setup.registry.CapabilityRegistry;
import com.leclowndu93150.thaumaturge.api.aura.AuraHelper;
import com.leclowndu93150.thaumaturge.api.crucible.CrucibleEvent;
import com.leclowndu93150.thaumaturge.api.damagesource.TTDamageSources;
import com.leclowndu93150.thaumaturge.api.infusion.InfusionCraftedEvent;
import com.leclowndu93150.thaumaturge.api.spell.SpellNode;
import net.minecraft.core.BlockPos;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.EntityHitResult;
import net.minecraft.world.phys.Vec3;

import java.util.Map;
import java.util.WeakHashMap;

/**
 * Runtime crossover event handlers bridging Thaumaturge and Ars Nouveau.
 */
public final class ATEvents {
    private static final int SOURCELINK_RANGE = 6;
    private static final String RESONANCE_NEXT_ARS_UNTIL = "ars_thaumaturgia_res_ars";
    private static final String RESONANCE_NEXT_THAUM_UNTIL = "ars_thaumaturgia_res_thaum";
    private static final long RESONANCE_WINDOW_TICKS = 100L; // 5 seconds
    private static final Map<LivingEntity, CastPayment> THAUM_PAYMENTS = new WeakHashMap<>();

    private record CastPayment(ItemStack focus, com.leclowndu93150.thaumaturge.api.spell.Spell spell,
                               long tick, double mana, boolean resonance) {}

    private ATEvents() {}

    public static void onInfusionCrafted(InfusionCraftedEvent event) {
        ServerLevel level = event.getLevel();
        BlockPos matrixPos = event.getMatrixPos();

        for (BlockPos pos : BlockPos.betweenClosed(matrixPos.offset(-SOURCELINK_RANGE, -4, -SOURCELINK_RANGE), matrixPos.offset(SOURCELINK_RANGE, 4, SOURCELINK_RANGE))) {
            if (!level.isLoaded(pos)) continue;
            if (level.getBlockEntity(pos) instanceof AurelianSourcelinkBlockEntity link) {
                link.receiveCatalyticBurst(level, matrixPos, 350);
            }
        }
    }

    public static void onCrucibleCrafted(CrucibleEvent.Crafted event) {
        if (!(event.getLevel() instanceof ServerLevel level)) return;
        BlockPos cruciblePos = event.getPos();

        for (BlockPos pos : BlockPos.betweenClosed(cruciblePos.offset(-SOURCELINK_RANGE, -3, -SOURCELINK_RANGE), cruciblePos.offset(SOURCELINK_RANGE, 3, SOURCELINK_RANGE))) {
            if (!level.isLoaded(pos)) continue;
            if (level.getBlockEntity(pos) instanceof AurelianSourcelinkBlockEntity link) {
                link.receiveCatalyticBurst(level, cruciblePos, 120);
            }
        }
    }

    // --- Thaumaturge Focus Cast Pricing, Mana-Channel, Thread Discounts & Resonance Weaving ---

    public static void onThaumSpellCastPre(com.leclowndu93150.thaumaturge.api.spell.event.SpellCastEvent.Pre event) {
        LivingEntity caster = event.caster();
        if (!(caster.level() instanceof ServerLevel level)) return;
        THAUM_PAYMENTS.remove(caster);
        ItemStack focus = event.focus();
        float visCost = event.visCost();

        // A focus can be traded after inscription, so enforce research when it is cast as well.
        if (!focus.isEmpty() && focus.has(ATRegistry.BOUND_ARS_SPELL.get())) {
            if (caster instanceof Player player && !ATResearchGate.hasCompletedResearch(player, SourceFocusItem.RESEARCH_SOURCE_FOCI)) {
                ATResearchGate.showRequired(player, SourceFocusItem.RESEARCH_SOURCE_FOCI);
                event.setCanceled(true);
                return;
            }
            Spell arsSpell = focus.get(ATRegistry.BOUND_ARS_SPELL.get());
            if (arsSpell != null && !arsSpell.isEmpty()) {
                visCost = SourceFocusItem.computeVisCost(arsSpell);
                // If wrapped under additional Thaumaturge delivery/modifier nodes (Tier 3), apply wrapper multiplier
                if (event.spell().nodes().size() > 2) {
                    visCost *= ATDataTables.focusPricing().wrappedCostMultiplier();
                }
            }
        }

        // 1b. Glyph Echo: the second resolve costs half again
        if (com.arsthaumaturgia.spell.GlyphEchoBehavior.has(event.spell())) {
            visCost *= com.arsthaumaturgia.spell.GlyphEchoBehavior.VIS_MULTIPLIER;
        }

        // 2. Mana-Channel modifier: cut Vis cost by 40% using Ars personal Mana
        double manaPayment = 0.0;
        if (hasManaChannel(event.spell()) && visCost > 0.0f
                && !(caster instanceof Player player && player.getAbilities().instabuild)) {
            IManaCap mana = CapabilityRegistry.getMana(caster);
            double manaCost = visCost * 15.0;
            if (mana != null && mana.getCurrentMana() >= manaCost) {
                manaPayment = manaCost;
                visCost *= 0.60f;
            }
        }

        // 3. Thread of Revealing Vis discount
        int threadDiscount = ATPerks.revealingVisDiscount(caster);
        if (threadDiscount > 0) {
            visCost *= (1.0f - threadDiscount / 100.0f);
        }

        // 4. Resonance Weaving bonus from Ring of Dual Resonance
        boolean resonance = hasResonance(caster, RESONANCE_NEXT_THAUM_UNTIL);
        if (resonance) visCost *= 0.80f;

        event.setVisCost(Math.max(0.1f, visCost));
        if (manaPayment > 0 || resonance) {
            THAUM_PAYMENTS.put(caster, new CastPayment(focus, event.spell(), level.getGameTime(), manaPayment, resonance));
        }
    }

    private static boolean hasManaChannel(com.leclowndu93150.thaumaturge.api.spell.Spell spell) {
        for (SpellNode node : spell.nodes()) {
            if (node.part().location().equals(ArsThaumaturgia.id("mana_channel"))) return true;
        }
        return false;
    }

    public static boolean usesAdjustedVisPricing(Player player, ItemStack focus,
            com.leclowndu93150.thaumaturge.api.spell.Spell spell) {
        return focus.has(ATRegistry.BOUND_ARS_SPELL.get()) || hasManaChannel(spell)
                || ATPerks.revealingVisDiscount(player) > 0 || hasResonanceRing(player)
                || FamiliarWisp.hasWisp(player)
                || com.arsthaumaturgia.critter.FamiliarPech.hasPech(player);
    }

    public static void commitThaumCast(LivingEntity caster, ItemStack focus, com.leclowndu93150.thaumaturge.api.spell.Spell spell) {
        CastPayment payment = THAUM_PAYMENTS.remove(caster);
        if (payment == null || !(caster.level() instanceof ServerLevel level)
                || payment.tick() != level.getGameTime() || !payment.spell().equals(spell)
                || !ItemStack.isSameItemSameComponents(payment.focus(), focus)) return;

        IManaCap mana = CapabilityRegistry.getMana(caster);
        if (mana != null && payment.mana() > 0) mana.removeMana(payment.mana());
        if (payment.resonance()) {
            caster.getPersistentData().remove(RESONANCE_NEXT_THAUM_UNTIL);
            ATFx.spawnAuraRing(level, caster.blockPosition(), ATFx.BRASS_GOLD, 6, 0.7, 1.0);
        }
    }

    public static void onThaumSpellCastPost(com.leclowndu93150.thaumaturge.api.spell.event.SpellCastEvent.Post event) {
        LivingEntity caster = event.caster();
        if (hasResonanceRing(caster)) {
            caster.getPersistentData().putLong(RESONANCE_NEXT_ARS_UNTIL, caster.level().getGameTime() + RESONANCE_WINDOW_TICKS);
        }
    }

    // --- Ars Nouveau Spell Cost, Cast & Mana Regen Bridges ---

    public static void onArsSpellCost(SpellCostCalcEvent.Pre event) {
        event.currentCost = applyArsDiscounts(event.context, event.currentCost);
    }

    public static void onArsSpellPayment(SpellCostCalcEvent.Post event) {
        event.currentCost = applyArsDiscounts(event.context, event.currentCost);
    }

    private static int applyArsDiscounts(SpellContext context, int cost) {
        if (context == null || cost <= 0) return cost;
        if (context.getSpell().getInstanceCount(AugmentVisTapped.INSTANCE) > 0) {
            cost = Math.max(1, Math.round(cost * 0.5f));
        }
        if (hasResonance(context.getUnwrappedCaster(), RESONANCE_NEXT_ARS_UNTIL)) {
            cost = Math.max(1, Math.round(cost * 0.8f));
        }
        return cost;
    }

    public static void onArsManaPaid(SpellContext context) {
        LivingEntity caster = context.getUnwrappedCaster();
        if (caster == null || caster.level().isClientSide()) return;
        if (hasResonanceRing(caster)) {
            caster.getPersistentData().remove(RESONANCE_NEXT_ARS_UNTIL);
            caster.getPersistentData().putLong(RESONANCE_NEXT_THAUM_UNTIL, caster.level().getGameTime() + RESONANCE_WINDOW_TICKS);
        }
        com.arsthaumaturgia.critter.CritterEvents.onArsManaPaid(caster);
    }

    private static boolean hasResonance(LivingEntity caster, String key) {
        return hasResonanceRing(caster) && caster.getPersistentData().getLong(key) > caster.level().getGameTime();
    }

    public static void onManaRegenCalc(ManaRegenCalcEvent event) {
        LivingEntity entity = event.getEntity();
        if (entity == null || entity.level().isClientSide) return;
        double bonus = ATPerks.auraSiphonMultiplier(entity);
        if (bonus <= 0.0) return;

        float vis = AuraHelper.getVis(entity.level(), entity.blockPosition());
        int base = Math.max(1, AuraHelper.getAuraBase(entity.level(), entity.blockPosition()));
        if (vis / (float) base >= 0.60f) {
            event.setRegen(event.getRegen() * (1.0 + bonus));
        }
    }

    // --- Thaumic Spell Prism Projectile Aspect Injection ---

    public static void onSpellProjectileHit(SpellProjectileHitEvent event) {
        var proj = event.getProjectile();
        if (!(proj.level() instanceof ServerLevel sl)) return;
        if (!proj.getPersistentData().contains(ThaumicSpellPrismBlockEntity.PROJ_ASPECT_TAG)) return;

        ResourceLocation aspectId = ResourceLocation.tryParse(proj.getPersistentData().getString(ThaumicSpellPrismBlockEntity.PROJ_ASPECT_TAG));
        if (aspectId == null) return;
        ATDataTables.PrismAspectEffect effect = ATDataTables.prismEffect(aspectId);
        if (effect == null) return;

        var hit = event.getHitResult();
        LivingEntity owner = proj.getOwner() instanceof LivingEntity l ? l : null;

        if (hit instanceof EntityHitResult ehr && ehr.getEntity() instanceof LivingEntity target) {
            switch (effect.effect()) {
                case "ignite" -> {
                    target.igniteForTicks(effect.durationTicks());
                    if (effect.bonusDamage() > 0) target.hurt(sl.damageSources().onFire(), effect.bonusDamage());
                }
                case "chill" -> {
                    target.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SLOWDOWN, effect.durationTicks(), effect.amplifier()));
                    if (effect.bonusDamage() > 0) target.hurt(sl.damageSources().freeze(), effect.bonusDamage());
                }
                case "shred" -> {
                    target.addEffect(new MobEffectInstance(MobEffects.WEAKNESS, effect.durationTicks(), effect.amplifier()));
                    if (effect.bonusDamage() > 0) target.hurt(sl.damageSources().magic(), effect.bonusDamage());
                }
                case "heal" -> target.heal(4.0f);
                case "flux_phage" -> {
                    target.addEffect(new MobEffectInstance(MobEffects.WITHER, effect.durationTicks(), effect.amplifier()));
                    if (effect.bonusDamage() > 0) target.hurt(TTDamageSources.eldritchSpell(sl, owner), effect.bonusDamage());
                }
                case "glow" -> target.addEffect(new MobEffectInstance(MobEffects.GLOWING, effect.durationTicks(), 0));
                default -> {}
            }
            ATFx.spawnBurst(sl, target.blockPosition().above(), ATFx.SOURCE_VIOLET, ATFx.BRASS_GOLD, 8);
        } else if (hit instanceof BlockHitResult bhr) {
            BlockPos pos = bhr.getBlockPos().relative(bhr.getDirection());
            if ("glow".equals(effect.effect()) && sl.isEmptyBlock(pos)) {
                sl.setBlock(pos, BlockRegistry.LIGHT_BLOCK.defaultBlockState(), 3);
            } else if ("pull".equals(effect.effect())) {
                Vec3 center = Vec3.atCenterOf(pos);
                for (ItemEntity item : sl.getEntitiesOfClass(ItemEntity.class, new AABB(pos).inflate(5.0))) {
                    Vec3 pull = center.subtract(item.position()).normalize().scale(0.45);
                    item.setDeltaMovement(pull);
                }
            }
            ATFx.spawnBurst(sl, pos, ATFx.SOURCE_VIOLET, ATFx.BRASS_GOLD, 6);
        }
    }

    public static boolean hasResonanceRing(LivingEntity entity) {
        if (entity == null) return false;
        return CuriosUtil.hasItem(entity, ATRegistry.RING_DUAL_RESONANCE.get());
    }
}
