package com.arsthaumaturgia.summon.scholar;

import com.arsthaumaturgia.ArsThaumaturgia;
import com.arsthaumaturgia.piece.PieceData;
import com.hollingsworth.arsnouveau.api.event.EffectResolveEvent;
import com.hollingsworth.arsnouveau.api.event.SpellDamageEvent;
import com.hollingsworth.arsnouveau.api.event.SpellResolveEvent;
import com.hollingsworth.arsnouveau.api.spell.AbstractSpellPart;
import com.hollingsworth.arsnouveau.api.spell.IDamageEffect;
import com.hollingsworth.arsnouveau.api.spell.Spell;
import com.hollingsworth.arsnouveau.api.spell.SpellContext;
import com.hollingsworth.arsnouveau.common.entity.LightningEntity;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.tags.TagKey;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.OwnableEntity;
import net.minecraft.world.item.Item;
import net.minecraft.world.phys.EntityHitResult;
import net.minecraft.world.phys.HitResult;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.event.entity.EntityJoinLevelEvent;
import net.neoforged.neoforge.event.entity.EntityStruckByLightningEvent;
import net.neoforged.neoforge.event.entity.living.LivingDamageEvent;
import net.neoforged.neoforge.event.entity.living.LivingIncomingDamageEvent;
import net.neoforged.neoforge.event.entity.living.MobEffectEvent;
import net.neoforged.neoforge.event.level.ExplosionEvent;
import net.neoforged.neoforge.event.tick.ServerTickEvent;

import java.util.Comparator;
import java.util.UUID;

/**
 * What a Page Scholar repeats, and how weak the copy is. Only the damage of a spell is repeated: its other effects,
 * and anything it does to blocks, happen once. Which glyphs count as what is in the item tags under {@code summoned_scholar}.
 */
final class ScholarCopies {
    /** A spell with one of these is not repeated at all. */
    private static final TagKey<Item> NEVER = tag("never_copies");
    /** Damage around the place a spell lands, so these are worth repeating on a block too. */
    private static final TagKey<Item> AREAS = tag("areas");
    /** These do nothing themselves and carry the rest of the spell further. */
    private static final TagKey<Item> CARRIES = tag("carries");

    /** On the context of a copy, which passes it on to every context made from it, and on what a copy adds to the world. */
    private static final String MARK = "ars_thaumaturgia_scholar_copy";
    private static final String BOLT_CASTER = "ars_thaumaturgia_scholar_caster";

    /** Copies resolving right now, one inside the other. */
    private static int depth;
    private static LivingEntity caster;
    /** The last damage already weakened by its spell event. */
    private static DamageSource weakened;
    /** A copied bolt is hitting something right now. */
    private static boolean striking;
    private static float plain;

    private ScholarCopies() {}

    private static TagKey<Item> tag(String name) {
        return TagKey.create(Registries.ITEM, ArsThaumaturgia.id("summoned_scholar/" + name));
    }

    static void init(IEventBus bus) {
        bus.addListener(EventPriority.LOWEST, ScholarCopies::onResolve);
        bus.addListener(ScholarCopies::onResolved);
        bus.addListener(ScholarCopies::onEffect);
        bus.addListener(EventPriority.LOWEST, ScholarCopies::onSpellDamage);
        bus.addListener(EventPriority.LOWEST, ScholarCopies::onDamage);
        bus.addListener(EventPriority.HIGHEST, ScholarCopies::beforeExtras);
        bus.addListener(EventPriority.LOWEST, ScholarCopies::afterExtras);
        bus.addListener(ScholarCopies::onPotion);
        bus.addListener(ScholarCopies::onJoin);
        bus.addListener(ScholarCopies::onBolt);
        bus.addListener(ScholarCopies::onExplosion);
        bus.addListener(ScholarCopies::onServerTick);
    }

    private static boolean is(AbstractSpellPart part, TagKey<Item> tag) {
        return BuiltInRegistries.ITEM.get(part.getRegistryName()).builtInRegistryHolder().is(tag);
    }

    /** True for a spell that does damage and holds nothing a Scholar refuses. */
    static boolean repeats(Spell spell) {
        boolean damages = false;
        for (AbstractSpellPart part : spell.recipe()) {
            if (is(part, NEVER)) return false;
            damages |= part instanceof IDamageEffect || is(part, AREAS);
        }
        return damages;
    }

    /** True when a copy of {@code spell} can do anything at {@code hit}. */
    static boolean lands(Spell spell, HitResult hit) {
        for (AbstractSpellPart part : spell.recipe()) if (copied(part, hit)) return true;
        return false;
    }

    private static boolean copied(AbstractSpellPart part, HitResult hit) {
        if (is(part, AREAS) || is(part, CARRIES)) return true;
        return part instanceof IDamageEffect && hit instanceof EntityHitResult struck && struck.getEntity() instanceof LivingEntity;
    }

    private static boolean isCopy(SpellContext context) {
        return context.tag.getBoolean(MARK);
    }

    private static void onResolve(SpellResolveEvent.Pre event) {
        if (!(event.world instanceof ServerLevel level)) return;
        if (isCopy(event.context)) {
            depth++;
            caster = event.shooter;
            return;
        }
        // Later parts of a spell already seen: what comes after a Delay, or what a Burst or a Linger does.
        if (event.context.getCurrentIndex() != 0 || event.context.getPreviousContext() != null || event.resolver.previousResolver != null) return;
        if (event.shooter == null || event.rayTraceResult == null || !repeats(event.spell) || !lands(event.spell, event.rayTraceResult)) return;
        double range = PieceData.number("scholar.range");
        level.getEntitiesOfClass(PageScholar.class, event.shooter.getBoundingBox().inflate(range),
                        s -> s.isAlive() && event.shooter.getUUID().equals(s.getOwnerUUID()))
                .stream().min(Comparator.comparingDouble(s -> s.distanceToSqr(event.shooter))).ifPresent(scholar -> {
                    SpellContext copy = event.context.clone();
                    copy.tag.putBoolean(MARK, true);
                    scholar.remember(copy, event.rayTraceResult);
                });
    }

    private static void onResolved(SpellResolveEvent.Post event) {
        if (depth > 0 && isCopy(event.context) && --depth == 0) clear();
    }

    private static void onServerTick(ServerTickEvent.Pre event) {
        clear();
    }

    private static void clear() {
        depth = 0;
        caster = null;
        weakened = null;
        striking = false;
    }

    private static void onEffect(EffectResolveEvent.Pre event) {
        if (isCopy(event.context) && !copied(event.resolveEffect, event.rayTraceResult)) event.setCanceled(true);
    }

    private static void onSpellDamage(SpellDamageEvent.Pre event) {
        if (!isCopy(event.context)) return;
        if (isOwn(event.caster, event.target)) {
            event.setCanceled(true);
            return;
        }
        event.damage *= (float) PieceData.number("scholar.strength");
        weakened = event.damageSource;
    }

    /** The damage of a copy that has no spell event of its own, as of an explosion or of fangs. */
    private static void onDamage(LivingIncomingDamageEvent event) {
        DamageSource source = event.getSource();
        if (source == weakened) return;
        if (striking) {
            event.setAmount(event.getAmount() * (float) PieceData.number("scholar.strength"));
            return;
        }
        Entity direct = source.getDirectEntity();
        boolean placed = direct != null && direct.getPersistentData().getBoolean(MARK);
        if (!placed && (depth == 0 || source.getEntity() == null || source.getEntity() != caster)) return;
        if (isOwn(source.getEntity(), event.getEntity())) event.setCanceled(true);
        else event.setAmount(event.getAmount() * (float) PieceData.number("scholar.strength"));
    }

    private static void beforeExtras(LivingDamageEvent.Pre event) {
        if (striking) plain = event.getNewDamage();
    }

    /** Ars Nouveau adds a flat amount to a bolt on a Shocked target, which the first bolt has just made it. */
    private static void afterExtras(LivingDamageEvent.Pre event) {
        float extra = event.getNewDamage() - plain;
        if (striking && extra > 0) event.setNewDamage(plain + extra * (float) PieceData.number("scholar.strength"));
    }

    private static boolean isOwn(Entity owner, Entity target) {
        return owner != null && isOwn(owner.getUUID(), target);
    }

    private static boolean isOwn(UUID owner, Entity target) {
        return owner.equals(target.getUUID()) || target instanceof OwnableEntity pet && owner.equals(pet.getOwnerUUID());
    }

    private static void onPotion(MobEffectEvent.Applicable event) {
        // A copy brings no harm but its damage. What answers that damage, as a Totem of Undying does, still works.
        if (depth > 0 && !event.getEffectInstance().getEffect().value().isBeneficial()) event.setResult(MobEffectEvent.Applicable.Result.DO_NOT_APPLY);
    }

    private static void onJoin(EntityJoinLevelEvent event) {
        if (depth == 0 || event.getLevel().isClientSide()) return;
        event.getEntity().getPersistentData().putBoolean(MARK, true);
        // The damage of a bolt names no one, so the bolt has to remember.
        if (event.getEntity() instanceof LightningEntity && caster != null) event.getEntity().getPersistentData().putUUID(BOLT_CASTER, caster.getUUID());
    }

    /** A copied bolt only deals its weakened damage: no fire, no Shocked and nothing for its caster. */
    private static void onBolt(EntityStruckByLightningEvent event) {
        if (!(event.getLightning() instanceof LightningEntity bolt) || !bolt.getPersistentData().getBoolean(MARK)) return;
        event.setCanceled(true);
        if (!(event.getEntity() instanceof LivingEntity struck) || bolt.getPersistentData().hasUUID(BOLT_CASTER)
                && isOwn(bolt.getPersistentData().getUUID(BOLT_CASTER), struck)) return;
        striking = true;
        struck.hurt(struck.damageSources().lightningBolt(), bolt.getDamage(struck));
        striking = false;
    }

    private static void onExplosion(ExplosionEvent.Detonate event) {
        if (depth > 0) event.getAffectedBlocks().clear();
    }
}
