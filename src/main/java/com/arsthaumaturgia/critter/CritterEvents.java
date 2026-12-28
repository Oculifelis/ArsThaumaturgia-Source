package com.arsthaumaturgia.critter;

import com.arsthaumaturgia.ArsThaumaturgia;
import com.arsthaumaturgia.compat.ATAspectNames;
import com.arsthaumaturgia.compat.ATResearchGate;
import com.arsthaumaturgia.config.ATFeatures;
import com.arsthaumaturgia.data.ATCritterTables;
import com.arsthaumaturgia.data.ATCritterTables.SourceFedConfig;
import com.arsthaumaturgia.data.ATCritterTables.WispFamiliarConfig;
import com.arsthaumaturgia.registry.ATCritters;
import com.hollingsworth.arsnouveau.api.event.ManaRegenCalcEvent;
import com.hollingsworth.arsnouveau.api.util.SourceUtil;
import com.hollingsworth.arsnouveau.api.mana.IManaCap;
import com.hollingsworth.arsnouveau.common.entity.Starbuncle;
import com.hollingsworth.arsnouveau.common.entity.goal.carbuncle.StarbyTransportBehavior;
import com.hollingsworth.arsnouveau.setup.registry.CapabilityRegistry;
import com.leclowndu93150.thaumaturge.api.aura.AuraHelper;
import com.leclowndu93150.thaumaturge.api.golems.IGolemAPI;
import com.leclowndu93150.thaumaturge.registry.TTItems;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.event.entity.player.PlayerInteractEvent;
import net.neoforged.neoforge.event.tick.EntityTickEvent;

/**
 * Game-bus listeners for the 0.3 creature features.
 */
import java.util.Map;
import java.util.WeakHashMap;

public final class CritterEvents {
    private static final Map<Player, Float> VIS_PAID = new WeakHashMap<>();

    private CritterEvents() {}

    public static void register(IEventBus bus) {
        if (ATFeatures.CRITTERS.on()) bus.addListener(EventPriority.HIGH, CritterEvents::onEntityInteract);
        if (ATFeatures.GOLEMS.on()) bus.addListener(CritterEvents::onEntityTick);
        if (ATFeatures.CRITTERS.on()) bus.addListener(JarResearch::onSpawnEgg);
        // Stays on with the seals off, so a golem lost while carrying something still hands it back, and Source that waits for a jar still gets one.
        bus.addListener(GolemCargo::onLeaveLevel);
        bus.addListener(SpilledSource::onLevelTick);
        if (!ATFeatures.FAMILIARS.on()) return;
        bus.addListener(EventPriority.LOWEST, FamiliarPech::onLivingDrops);
        bus.addListener(EventPriority.LOW, CritterEvents::onThaumSpellCastPre);
        bus.addListener(CritterEvents::onThaumSpellCastPost);
        bus.addListener(EventPriority.LOW, CritterEvents::onManaRegen);
    }

    /** A golem in a Containment Jar is not in the level, so picking it up there fires no leave event. */
    public static void onGolemPickedUp(IGolemAPI golem) {
        if (golem.asEntity().level() instanceof ServerLevel level) GolemCargo.giveBack(level, golem);
    }

    /** A Phial on a tamed Starbuncle toggles the Essentia Courier behavior. */
    public static void onEntityInteract(PlayerInteractEvent.EntityInteract event) {
        if (event.getEntity().isSpectator() || !(event.getTarget() instanceof Starbuncle starby)) return;
        ItemStack held = event.getItemStack();
        if (!held.is(TTItems.PHIAL.get()) || !starby.isTamed()) return;
        event.setCanceled(true);
        event.setCancellationResult(InteractionResult.SUCCESS);
        if (event.getLevel().isClientSide) return;
        toggleCourier(starby, event.getEntity());
    }

    public static boolean toggleCourier(Starbuncle starby, Player player) {
        if (starby.dynamicBehavior instanceof EssentiaCourierBehavior courier) {
            if (starby.level() instanceof ServerLevel level && !courier.unload(level)) {
                if (player != null) player.displayClientMessage(Component.translatable("tooltip.ars_thaumaturgia.courier.carrying",
                        courier.carried, ATAspectNames.localName(level, courier.carriedAspect)), true);
                return true;
            }
            starby.setBehavior(new StarbyTransportBehavior(starby, new CompoundTag()));
            if (player != null) player.displayClientMessage(Component.translatable("message.ars_thaumaturgia.courier.off"), true);
            return false;
        }
        ResourceLocation chapter = ArsThaumaturgia.id("critter_helpers");
        if (!ATResearchGate.hasCompletedResearch(player, chapter)) {
            ATResearchGate.showRequired(player, chapter);
            return false;
        }
        starby.setBehavior(new EssentiaCourierBehavior(starby, new CompoundTag()));
        if (player != null) player.displayClientMessage(Component.translatable("message.ars_thaumaturgia.courier.on"), true);
        return true;
    }

    /** Source-Fed golems mend themselves from nearby Source jars. */
    public static void onEntityTick(EntityTickEvent.Post event) {
        if (!(event.getEntity() instanceof IGolemAPI golem)) return;
        LivingEntity body = golem.asEntity();
        if (!(body.level() instanceof ServerLevel level)) return;
        SourceFedConfig cfg = ATCritterTables.sourceFed();
        if (cfg.pulseTicks() <= 0 || body.tickCount % cfg.pulseTicks() != 0) return;
        feed(level, golem, cfg);
    }

    public static boolean feed(ServerLevel level, IGolemAPI golem, SourceFedConfig cfg) {
        LivingEntity body = golem.asEntity();
        if (cfg.heal() <= 0 || !body.isAlive() || body.getHealth() >= body.getMaxHealth()) return false;
        // Unbound while the golems are switched off.
        if (!ATCritters.SOURCE_FED.isBound() || golem.properties() == null || !golem.properties().hasTrait(ATCritters.SOURCE_FED.get())) return false;
        if (cfg.sourcePerPulse() > 0 && SourceUtil.takeSourceMultipleWithParticles(body.blockPosition(), level, cfg.range(), cfg.sourcePerPulse()) == null) return false;
        body.heal(cfg.heal());
        return true;
    }

    public static void onThaumSpellCastPre(com.leclowndu93150.thaumaturge.api.spell.event.SpellCastEvent.Pre event) {
        if (!(event.caster() instanceof Player player)) return;
        VIS_PAID.remove(player);
        if (FamiliarWisp.hasWisp(player)) {
            WispFamiliarConfig cfg = ATCritterTables.wispFamiliar();
            event.setVisCost(Math.max(0.1f, event.visCost() * (1.0f - (float) cfg.visDiscount())));
        }
        if (FamiliarPech.hasPech(player) && FamiliarPech.usesPerditio(event.spell(), player.level().registryAccess())) {
            event.setVisCost(Math.max(0.1f, event.visCost() * (1.0f - FamiliarPech.PERDITIO_DISCOUNT)));
        }
    }

    public static void onThaumSpellCastPost(com.leclowndu93150.thaumaturge.api.spell.event.SpellCastEvent.Post event) {
        if (!(event.caster() instanceof Player player) || player.level().isClientSide || !FamiliarWisp.hasWisp(player)) return;
        Float paid = VIS_PAID.remove(player);
        if (paid == null) return;
        WispFamiliarConfig cfg = ATCritterTables.wispFamiliar();
        double refund = Math.min(cfg.manaRefund(), paid * cfg.manaPerVis());
        IManaCap mana = CapabilityRegistry.getMana(player);
        if (mana != null && refund > 0) mana.addMana(refund);
    }

    /** Notes the Vis a wand really spent on the cast that is about to happen. */
    public static void onThaumVisPaid(Player player, float vis) {
        if (vis > 0.0f && !player.level().isClientSide) VIS_PAID.put(player, vis);
    }

    /** Gives back Vis for the mana a cast really used, never past what the chunk naturally holds. */
    public static void onArsManaPaid(LivingEntity caster, double paid) {
        if (paid <= 0.0 || !(caster instanceof Player player) || !FamiliarWisp.hasWisp(player)) return;
        WispFamiliarConfig cfg = ATCritterTables.wispFamiliar();
        float refund = Math.min(cfg.visRefund(), (float) paid * cfg.visPerMana());
        refund = Math.min(refund, AuraHelper.capacityRemaining(player.level(), player.blockPosition()));
        if (refund > 0.0f) AuraHelper.addVis(player.level(), player.blockPosition(), refund);
    }

    public static void onManaRegen(ManaRegenCalcEvent event) {
        if (!(event.getEntity() instanceof Player player) || !FamiliarWisp.hasWisp(player)) return;
        event.setRegen(event.getRegen() * (1.0 + ATCritterTables.wispFamiliar().manaRegenBonus()));
    }
}
