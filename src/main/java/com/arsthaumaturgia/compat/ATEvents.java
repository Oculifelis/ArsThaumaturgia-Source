package com.arsthaumaturgia.compat;

import com.hollingsworth.arsnouveau.common.entity.EntityProjectileSpell;
import com.arsthaumaturgia.ArsThaumaturgia;
import com.arsthaumaturgia.hooks.FeatureHooks;
import com.arsthaumaturgia.block.AurelianSourcelinkBlockEntity;
import com.arsthaumaturgia.block.ThaumicSpellPrismBlockEntity;
import com.arsthaumaturgia.config.ATFeatures;
import com.arsthaumaturgia.critter.FamiliarWisp;
import com.arsthaumaturgia.data.ATDataTables;
import com.arsthaumaturgia.fx.ATFx;
import com.arsthaumaturgia.glyph.AugmentVisTapped;
import com.arsthaumaturgia.infusion.InfusionPoints;
import com.arsthaumaturgia.glyph.CastTap;
import com.arsthaumaturgia.glyph.EffectEssentiaSiphon;
import com.arsthaumaturgia.item.SourceFocusItem;
import com.arsthaumaturgia.perk.ATPerks;
import com.arsthaumaturgia.registry.ATRegistry;
import com.arsthaumaturgia.spell.ArsBridgeDesign;
import com.arsthaumaturgia.spell.ArsSpellBridgeBehavior;
import com.hollingsworth.arsnouveau.api.block.IPrismaticBlock;
import com.hollingsworth.arsnouveau.api.event.ManaRegenCalcEvent;
import com.hollingsworth.arsnouveau.api.event.SpellCostCalcEvent;
import com.hollingsworth.arsnouveau.api.event.SpellProjectileHitEvent;
import com.hollingsworth.arsnouveau.api.mana.IManaCap;
import com.hollingsworth.arsnouveau.api.spell.AbstractSpellPart;
import com.hollingsworth.arsnouveau.api.spell.Spell;
import com.hollingsworth.arsnouveau.api.spell.SpellContext;
import com.hollingsworth.arsnouveau.api.util.BlockUtil;
import com.hollingsworth.arsnouveau.api.util.CuriosUtil;
import com.hollingsworth.arsnouveau.setup.registry.BlockRegistry;
import com.hollingsworth.arsnouveau.setup.registry.CapabilityRegistry;
import com.leclowndu93150.thaumaturge.api.aura.AuraHelper;
import com.leclowndu93150.thaumaturge.api.aspect.IAspect;
import com.leclowndu93150.thaumaturge.api.crucible.CrucibleEvent;
import com.leclowndu93150.thaumaturge.api.damagesource.TTDamageSources;
import com.leclowndu93150.thaumaturge.api.infusion.InfusionCraftedEvent;
import com.leclowndu93150.thaumaturge.api.spell.SpellNode;
import com.leclowndu93150.thaumaturge.content.recipe.crucible.CrucibleRecipe;
import com.leclowndu93150.thaumaturge.content.wands.WandEconomy;
import com.leclowndu93150.thaumaturge.content.wands.WandVisHelper;
import com.leclowndu93150.thaumaturge.registry.TTRecipeTypes;
import com.leclowndu93150.thaumaturge.api.spell.Spells;
import net.minecraft.core.BlockPos;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.damagesource.DamageTypes;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.crafting.RecipeHolder;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.EntityHitResult;
import net.minecraft.world.phys.Vec3;

import java.util.HashMap;
import java.util.Map;
import java.util.WeakHashMap;

/**
 * Runtime crossover event handlers bridging Thaumaturge and Ars Nouveau.
 */
public final class ATEvents {
    private static final int SOURCELINK_RANGE = 6;
    /** Below what the cheapest essentia pays in an Essentia Sourcelink, so crafting to waste aspects never pays. */
    private static final int SOURCE_PER_POINT = 4;
    private static final String RESONANCE_NEXT_ARS_UNTIL = "ars_thaumaturgia_res_ars";
    private static final String RESONANCE_NEXT_THAUM_UNTIL = "ars_thaumaturgia_res_thaum";
    private static final long RESONANCE_WINDOW_TICKS = 100L; // 5 seconds
    private static final Map<LivingEntity, CastPayment> THAUM_PAYMENTS = new WeakHashMap<>();
    private static final Map<LivingEntity, Integer> CENTIVIS_PAID = new WeakHashMap<>();

    private record CastPayment(ItemStack focus, com.leclowndu93150.thaumaturge.api.spell.Spell spell,
                               long tick, double mana, boolean resonance) {}

    private ATEvents() {}

    /** An infusion pays the nearest Aurelian Sourcelink for the aspects it used up beyond what the result holds. */
    public static void onInfusionCrafted(InfusionCraftedEvent event) {
        // A better Source Focus keeps the spell inscribed on the one it was made from.
        if (event.getCatalyst().getItem() instanceof SourceFocusItem && event.getResult().getItem() instanceof SourceFocusItem) {
            event.getResult().applyComponents(event.getCatalyst().getComponentsPatch());
        }
        if (!ATFeatures.MACHINES.on()) return;
        ServerLevel level = event.getLevel();
        BlockPos matrixPos = event.getMatrixPos();
        if (!(level.getBlockEntity(matrixPos) instanceof InfusionPoints matrix)) return;
        int used = matrix.arsThaumaturgia$pointsUsed() + InfusionPoints.of(event.getCatalyst());
        burst(level, matrixPos, 4, used - InfusionPoints.of(event.getResult()), 350);
    }

    public static void onCrucibleCrafted(CrucibleEvent.Crafted event) {
        if (!ATFeatures.MACHINES.on() || !(event.getLevel() instanceof ServerLevel level)) return;
        int used = event.getConsumed().totalAmount();
        for (RecipeHolder<CrucibleRecipe> holder : level.getRecipeManager().getAllRecipesFor(TTRecipeTypes.CRUCIBLE.get())) {
            if (holder.value().aspects() != event.getConsumed()) continue;
            // The event does not say which catalyst was thrown in, so count the one worth least.
            int catalyst = Integer.MAX_VALUE;
            for (ItemStack stack : holder.value().catalyst().getItems()) {
                catalyst = Math.min(catalyst, InfusionPoints.of(stack.copyWithCount(1)));
            }
            if (catalyst != Integer.MAX_VALUE) used += catalyst;
            break;
        }
        burst(level, event.getPos(), 3, used - InfusionPoints.of(event.getResult()), 120);
    }

    /** Pays {@link #SOURCE_PER_POINT} for each aspect point a craft lost, up to {@code cap}, to the nearest link with room. */
    private static void burst(ServerLevel level, BlockPos from, int height, int lost, int cap) {
        if (lost <= 0) return;
        AurelianSourcelinkBlockEntity nearest = null;
        for (BlockPos pos : BlockPos.betweenClosed(from.offset(-SOURCELINK_RANGE, -height, -SOURCELINK_RANGE), from.offset(SOURCELINK_RANGE, height, SOURCELINK_RANGE))) {
            if (!level.isLoaded(pos)) continue;
            if (level.getBlockEntity(pos) instanceof AurelianSourcelinkBlockEntity link && link.getSource() < link.getMaxSource()
                    && (nearest == null || pos.distSqr(from) < nearest.getBlockPos().distSqr(from))) {
                nearest = link;
            }
        }
        if (nearest != null) nearest.receiveCatalyticBurst(level, from, Math.min(cap, lost * SOURCE_PER_POINT));
    }

    // --- Thaumaturge Focus Cast Pricing, Mana-Channel, Thread Discounts & Resonance Weaving ---

    public static void onThaumSpellCastPre(com.leclowndu93150.thaumaturge.api.spell.event.SpellCastEvent.Pre event) {
        LivingEntity caster = event.caster();
        if (!(caster.level() instanceof ServerLevel level)) return;
        THAUM_PAYMENTS.remove(caster);
        ItemStack focus = event.focus();
        float visCost = event.visCost();
        boolean bridged = false;

        // Without the engine hook nobody would pay for the discounts or run the bound spell, so neither is given.
        boolean engine = FeatureHooks.ok("ThaumaturgeSpellEngineMixin") && FeatureHooks.ok("CastRunAccessor");

        // A focus can be traded after inscription, so enforce research when it is cast as well.
        if (!focus.isEmpty() && focus.has(ATRegistry.BOUND_ARS_SPELL.get())) {
            if (!engine || hasSiphon(focus) && !FeatureHooks.ok("ThaumaturgeSpellPricingMixin")) {
                event.setCanceled(true);
                return;
            }
            if (caster instanceof Player player) {
                var chapter = SourceFocusItem.missingChapter(player, focus);
                if (chapter.isPresent()) {
                    ATResearchGate.showRequired(player, chapter.get());
                    event.setCanceled(true);
                    return;
                }
            }
            Spell arsSpell = focus.get(ATRegistry.BOUND_ARS_SPELL.get());
            ArsBridgeDesign design = ArsBridgeDesign.of(event.spell(), level.registryAccess());
            if (arsSpell != null && !arsSpell.isEmpty() && design.present()) {
                bridged = true;
                if (design.usesForm() && caster instanceof ServerPlayer player
                        && !ArsSpellBridgeBehavior.canStart(player, arsSpell, design.atOnce())) {
                    event.setCanceled(true);
                    return;
                }
                float arsCost = SourceFocusItem.computeVisCost(arsSpell);
                // If wrapped under additional Thaumaturge delivery/modifier nodes (Tier 3), apply wrapper multiplier
                if (event.spell().nodes().size() > 2) {
                    arsCost *= ATDataTables.focusPricing().wrappedCostMultiplier();
                }
                // Every landing is a full Ars spell. The other parts keep Thaumaturge's own price and its share for a pulse or charge.
                float whole = Spells.analyze(event.spell(), null, level.registryAccess(), null).vis();
                float others = Spells.analyze(ArsBridgeDesign.withoutBridge(event.spell()), null, level.registryAccess(), null).vis();
                visCost = arsCost * design.hits() + (whole > 0 ? visCost * others / whole : 0);
            }
        }

        // 1b. Glyph Echo: the second resolve costs half again, and only an Ars spell resolves twice
        if (bridged && com.arsthaumaturgia.spell.GlyphEchoBehavior.has(event.spell())) {
            visCost *= com.arsthaumaturgia.spell.GlyphEchoBehavior.VIS_MULTIPLIER;
        }

        // 2. Mana-Channel modifier: cut Vis cost by 40% using Ars personal Mana
        double manaPayment = 0.0;
        if (engine && hasManaChannel(event.spell()) && visCost > 0.0f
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
        boolean resonance = engine && hasResonance(caster, RESONANCE_NEXT_THAUM_UNTIL);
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

    /** A focus that casts Essentia Siphon costs the wand at least {@code min_siphon_vis}, whatever caps and gear take off. */
    public static Map<ResourceKey<IAspect>, Integer> siphonFloor(Player player, ItemStack wand, ItemStack focus,
            com.leclowndu93150.thaumaturge.api.spell.Spell spell, Map<ResourceKey<IAspect>, Integer> costs) {
        Spell arsSpell = focus.get(ATRegistry.BOUND_ARS_SPELL.get());
        if (arsSpell == null || !hasSiphon(arsSpell) || !ArsBridgeDesign.of(spell, player.registryAccess()).present()) return costs;
        float least = ATDataTables.focusPricing().minSiphonVis() * WandEconomy.CENTIVIS_PER_VIS;
        float owed = 0;
        for (var cost : costs.entrySet()) {
            owed += cost.getValue() * WandVisHelper.getConsumptionModifier(wand, player, cost.getKey(), false);
        }
        if (owed <= 0 || owed >= least) return costs;
        Map<ResourceKey<IAspect>, Integer> raised = new HashMap<>();
        for (var cost : costs.entrySet()) {
            float modifier = WandVisHelper.getConsumptionModifier(wand, player, cost.getKey(), false);
            // The wand rounds each share down after its own discount.
            double share = Math.ceil(cost.getValue() * modifier * least / owed);
            raised.put(cost.getKey(), modifier <= 0 ? cost.getValue() : (int) Math.ceil(share / modifier + 0.001));
        }
        return raised;
    }

    /** True when the focus carries an Ars spell with Essentia Siphon. */
    public static boolean hasSiphon(ItemStack focus) {
        Spell bound = focus.get(ATRegistry.BOUND_ARS_SPELL.get());
        return bound != null && hasSiphon(bound);
    }

    private static boolean hasSiphon(Spell spell) {
        for (AbstractSpellPart part : spell.recipe()) {
            if (part == EffectEssentiaSiphon.INSTANCE) return true;
        }
        return false;
    }

    /** Notes what the wand really lost for the cast about to run, after caps and gear. */
    public static void noteVisPaid(LivingEntity caster, int centivis) {
        CENTIVIS_PAID.put(caster, centivis);
    }

    /** Centivis paid for the cast now starting: 0 when nobody paid, unlimited in Creative. */
    public static int takeVisPaid(LivingEntity caster) {
        Integer paid = CENTIVIS_PAID.remove(caster);
        if (caster instanceof Player player && player.getAbilities().instabuild) return Integer.MAX_VALUE;
        return paid == null ? 0 : paid;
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
        // Both discounts are paid for where the Mana is spent, so they stop when that hook is missing.
        if (context == null || cost <= 0 || !FeatureHooks.ok("ArsSpellPaymentMixin")) return cost;
        int saving = CastTap.saving(context);
        if (saving > 0) cost = Math.max(1, cost - saving);
        if (hasResonance(context.getUnwrappedCaster(), RESONANCE_NEXT_ARS_UNTIL)) {
            cost = Math.max(1, Math.round(cost * 0.8f));
        }
        return cost;
    }

    public static void onArsManaPaid(SpellContext context, double paid) {
        LivingEntity caster = context.getUnwrappedCaster();
        if (caster == null || caster.level().isClientSide()) return;
        CastTap.pay(context);
        if (hasResonanceRing(caster)) {
            caster.getPersistentData().remove(RESONANCE_NEXT_ARS_UNTIL);
            caster.getPersistentData().putLong(RESONANCE_NEXT_THAUM_UNTIL, caster.level().getGameTime() + RESONANCE_WINDOW_TICKS);
        }
        com.arsthaumaturgia.critter.CritterEvents.onArsManaPaid(caster, paid);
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

        int burn = 0;
        for (ResourceLocation aspectId : ThaumicSpellPrismBlockEntity.aspectsOn(proj)) {
            ATDataTables.PrismAspectEffect effect = ATDataTables.prismEffect(aspectId);
            if (effect == null) continue;
            applyPrismEffect(event, proj, sl, effect);
            if ("ignite".equals(effect.effect())) burn = Math.max(burn, effect.durationTicks());
        }
        // Fundamentum's quench reaction puts a target out when another aspect's cold hit lands on the fire one.
        if (burn > 0 && event.getHitResult() instanceof EntityHitResult ehr && ehr.getEntity() instanceof LivingEntity target
                && target != proj.getOwner() && !spares(proj, target)) {
            target.igniteForTicks(burn);
        }
    }

    private static void applyPrismEffect(SpellProjectileHitEvent event, EntityProjectileSpell proj, ServerLevel sl,
                                         ATDataTables.PrismAspectEffect effect) {

        var hit = event.getHitResult();
        LivingEntity owner = proj.getOwner() instanceof LivingEntity l ? l : null;

        if (hit instanceof EntityHitResult ehr && ehr.getEntity() instanceof LivingEntity target) {
            // The spell itself flies through its own caster.
            if (target == proj.getOwner()) return;
            boolean harmful = switch (effect.effect()) {
                case "ignite", "chill", "shred", "flux_phage" -> true;
                default -> false;
            };
            if (harmful && spares(proj, target)) return;
            switch (effect.effect()) {
                case "ignite" -> {
                    target.igniteForTicks(effect.durationTicks());
                    hurtBesideSpell(target, sl.damageSources().source(DamageTypes.ON_FIRE, proj, owner), effect.bonusDamage());
                }
                case "chill" -> {
                    target.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SLOWDOWN, effect.durationTicks(), effect.amplifier()));
                    hurtBesideSpell(target, sl.damageSources().source(DamageTypes.FREEZE, proj, owner), effect.bonusDamage());
                }
                case "shred" -> {
                    target.addEffect(new MobEffectInstance(MobEffects.WEAKNESS, effect.durationTicks(), effect.amplifier()));
                    hurtBesideSpell(target, sl.damageSources().indirectMagic(proj, owner), effect.bonusDamage());
                }
                case "heal" -> target.heal(4.0f);
                case "flux_phage" -> {
                    target.addEffect(new MobEffectInstance(MobEffects.WITHER, effect.durationTicks(), effect.amplifier()));
                    hurtBesideSpell(target, TTDamageSources.eldritchSpell(sl, owner), effect.bonusDamage());
                }
                case "glow" -> target.addEffect(new MobEffectInstance(MobEffects.GLOWING, effect.durationTicks(), 0));
                default -> {}
            }
            ATFx.spawnBurst(sl, target.blockPosition().above(), ATFx.SOURCE_VIOLET, ATFx.BRASS_GOLD, 8);
        } else if (hit instanceof BlockHitResult bhr) {
            // Another prism turns the spell on instead of ending it.
            if (sl.getBlockState(bhr.getBlockPos()).getBlock() instanceof IPrismaticBlock) return;
            BlockPos pos = bhr.getBlockPos().relative(bhr.getDirection());
            if ("glow".equals(effect.effect()) && sl.isEmptyBlock(pos)) {
                if (BlockUtil.destroyRespectsClaim(owner, sl, pos)) sl.setBlock(pos, BlockRegistry.LIGHT_BLOCK.defaultBlockState(), 3);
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

    /** Allies, and players the caster may not fight, take no harm from an aspect. */
    private static boolean spares(EntityProjectileSpell proj, LivingEntity target) {
        Entity owner = proj.getOwner();
        if (owner == null) return false;
        if (owner.isAlliedTo(target) || target.isAlliedTo(owner)) return true;
        return owner instanceof Player player && target instanceof Player other && !player.canHarmPlayer(other);
    }

    /** The bonus lands just before the spell, so it must not start the hurt cooldown that would swallow the spell. */
    private static void hurtBesideSpell(LivingEntity target, DamageSource source, float amount) {
        if (amount <= 0) return;
        int cooldown = target.invulnerableTime;
        target.hurt(source, amount);
        target.invulnerableTime = cooldown;
    }

    public static boolean hasResonanceRing(LivingEntity entity) {
        if (entity == null || !ATRegistry.RING_DUAL_RESONANCE.isBound()) return false;
        return CuriosUtil.hasItem(entity, ATRegistry.RING_DUAL_RESONANCE.get());
    }
}
