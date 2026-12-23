package com.arsthaumaturgia.weapon;

import com.arsthaumaturgia.ArsThaumaturgia;
import com.arsthaumaturgia.fx.ATFx;
import com.arsthaumaturgia.item.SourceFocusItem;
import com.arsthaumaturgia.item.SpellboundGear;
import com.arsthaumaturgia.registry.ATRegistry;
import com.arsthaumaturgia.spell.VisBackedSpellResolver;
import com.fundamentum.thrown.ThrownStats;
import com.fundamentum.thrown.ThrownWeapon;
import com.fundamentum.thrown.ThrownWeapons;
import com.fundamentum.whip.WhipDefinition;
import com.fundamentum.whip.WhipHit;
import com.fundamentum.whip.WhipHooks;
import com.fundamentum.whip.Whips;
import com.hollingsworth.arsnouveau.api.mana.IManaCap;
import com.hollingsworth.arsnouveau.api.spell.Spell;
import com.hollingsworth.arsnouveau.api.spell.SpellContext;
import com.hollingsworth.arsnouveau.api.spell.SpellResolver;
import com.hollingsworth.arsnouveau.setup.registry.CapabilityRegistry;
import com.leclowndu93150.thaumaturge.api.aura.AuraHelper;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.EntityHitResult;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.event.entity.living.LivingDamageEvent;

/**
 * The three 0.4.0 weapons on Fundamentum's weapon types. The Archwood Spell Whip is a cord whip whose cracking tip casts
 * the Ars spell bound to a Source Focus in the off hand (paid in Vis from the aura). The Void Chakram is a returning
 * thrown ring whose hits draw Source into the thrower. The Sourcewood Lance is a spear item ({@link SourcewoodLanceItem}).
 */
public final class ATWeapons {
    /** Ticks between two spell casts from the whip. */
    public static final int WHIP_CAST_COOLDOWN = 20;
    /** Mana per point of Vis when the whip pays a bound spell from the aura. */
    public static final float MANA_PER_VIS = 25.0F;
    /** Source (Ars mana) a Void Chakram hit draws back to its thrower. */
    public static final double CHAKRAM_SOURCE = 20.0;

    public static void init(IEventBus gameBus) {
        Whips.register(ArsThaumaturgia.id("spell_whip"), spellWhip());
        ThrownStats b = ThrownStats.BOOMERANG;
        ThrownWeapons.register(ArsThaumaturgia.id("void_chakram"), new ThrownStats(1.6, b.gravity(), 1, 7.0,
                b.damageMultiplier(), false, false, false, b.maxTicks(), b.returns()));
        gameBus.addListener(ATWeapons::onDamage);
    }

    static WhipDefinition spellWhip() {
        return WhipDefinition.builder(ArsThaumaturgia.id("spell_whip"))
                .tuning(t -> t.length(5.0).damage(6.0))
                .coiled().homing(20).shockwave(0xC0B07CE8)
                .texture(ArsThaumaturgia.id("textures/entity/whip/spell_whip.png")).width(0.12F, 0.04F)
                .summonTag(new WhipDefinition.SummonTag(240, 2, 1.0, 0.05))
                .sounds(SoundEvents.PLAYER_ATTACK_SWEEP, SoundEvents.AMETHYST_BLOCK_CHIME)
                .crackParticle(ParticleTypes.WITCH)
                .hooks(new WhipHooks() {
                    @Override
                    public void landed(WhipHit hit, boolean hurt) {
                        LivingEntity target = hit.living();
                        if (hurt && hit.crit && target != null) {
                            castBound(hit.player, target);
                        }
                    }
                })
                .build();
    }

    /** The Ars spell on a Source Focus in the off hand, or null. */
    public static Spell boundSpell(Player player) {
        ItemStack off = player.getOffhandItem();
        if (!(off.getItem() instanceof SourceFocusItem)) return null;
        Spell spell = off.get(ATRegistry.BOUND_ARS_SPELL.get());
        return spell == null || spell.isEmpty() ? null : spell;
    }

    /**
     * Resolves the off-hand Source Focus spell's effects on {@code target}, paying Vis from the aura at the player.
     * Returns false when there is no bound spell, the focus is cooling down, or the aura is too thin.
     */
    public static boolean castBound(ServerPlayer player, LivingEntity target) {
        Spell spell = boundSpell(player);
        ItemStack focus = player.getOffhandItem();
        // The whip's own cooldown runs from every swing until after its last hit, so the focus carries the spell's.
        if (spell == null || player.getCooldowns().isOnCooldown(focus.getItem())) return false;
        ServerLevel level = player.serverLevel();
        float vis = Math.max(1.0F, spell.getCost() / MANA_PER_VIS);
        if (!player.getAbilities().instabuild) {
            if (AuraHelper.drainVis(level, player.blockPosition(), vis, true) < vis) return false;
            AuraHelper.drainVis(level, player.blockPosition(), vis, false);
        }
        player.getCooldowns().addCooldown(focus.getItem(), WHIP_CAST_COOLDOWN);
        SpellContext ctx = SpellContext.fromEntity(spell, player, focus);
        if (spell.getCastMethod() != null) ctx.setCurrentIndex(1);
        SpellResolver resolver = new VisBackedSpellResolver(ctx);
        SpellboundGear.resolveOnStruck(target, () -> resolver.onResolveEffect(level, new EntityHitResult(target)));
        ATFx.spawnArcBeam(level, player.blockPosition().above(), target.blockPosition().above(), spell.color(), 8);
        return true;
    }

    static void onDamage(LivingDamageEvent.Post event) {
        if (!(event.getSource().getDirectEntity() instanceof ThrownWeapon thrown)) return;
        if (!thrown.getWeaponItem().is(ATRegistry.VOID_CHAKRAM.get())) return;
        if (!(thrown.getOwner() instanceof Player owner) || !(owner.level() instanceof ServerLevel level)) return;
        drawSource(level, owner, event.getEntity());
    }

    /** A Void Chakram hit: the thrower gains Source, and a target with its own Source loses the same amount. */
    public static double drawSource(ServerLevel level, Player owner, LivingEntity target) {
        IManaCap mana = CapabilityRegistry.getMana(owner);
        if (mana == null) return 0;
        double drawn = CHAKRAM_SOURCE;
        IManaCap theirs = target == owner ? null : CapabilityRegistry.getMana(target);
        if (theirs != null) theirs.removeMana(Math.min(drawn, theirs.getCurrentMana()));
        mana.addMana(drawn);
        ATFx.spawnArcBeam(level, target.blockPosition().above(), owner.blockPosition().above(), ATFx.SOURCE_VIOLET, 8);
        return drawn;
    }

    static ResourceLocation id(String path) {
        return ArsThaumaturgia.id(path);
    }

    private ATWeapons() {}
}
