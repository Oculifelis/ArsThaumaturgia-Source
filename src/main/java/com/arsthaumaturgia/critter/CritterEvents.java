package com.arsthaumaturgia.critter;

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
public final class CritterEvents {
    private CritterEvents() {}

    public static void register(IEventBus bus) {
        bus.addListener(EventPriority.HIGH, CritterEvents::onEntityInteract);
        bus.addListener(CritterEvents::onEntityTick);
        bus.addListener(EventPriority.LOW, CritterEvents::onThaumSpellCastPre);
        bus.addListener(CritterEvents::onThaumSpellCastPost);
        bus.addListener(EventPriority.LOW, CritterEvents::onManaRegen);
    }

    /** A Phial on a tamed Starbuncle toggles the Essentia Courier behavior. */
    public static void onEntityInteract(PlayerInteractEvent.EntityInteract event) {
        if (!(event.getTarget() instanceof Starbuncle starby)) return;
        ItemStack held = event.getItemStack();
        if (!held.is(TTItems.PHIAL.get()) || !starby.isTamed()) return;
        event.setCanceled(true);
        event.setCancellationResult(InteractionResult.SUCCESS);
        if (event.getLevel().isClientSide) return;
        toggleCourier(starby, event.getEntity());
    }

    public static boolean toggleCourier(Starbuncle starby, Player player) {
        if (starby.dynamicBehavior instanceof EssentiaCourierBehavior) {
            starby.setBehavior(new StarbyTransportBehavior(starby, new CompoundTag()));
            if (player != null) player.displayClientMessage(Component.translatable("message.ars_thaumaturgia.courier.off"), true);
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
        if (body.getHealth() >= body.getMaxHealth()) return false;
        if (golem.properties() == null || !golem.properties().hasTrait(ATCritters.SOURCE_FED.get())) return false;
        if (SourceUtil.takeSourceWithParticles(body.blockPosition(), level, cfg.range(), cfg.sourcePerPulse()) == null) return false;
        body.heal(cfg.heal());
        return true;
    }

    public static void onThaumSpellCastPre(com.leclowndu93150.thaumaturge.api.spell.event.SpellCastEvent.Pre event) {
        if (!(event.caster() instanceof Player player)) return;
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
        int refund = ATCritterTables.wispFamiliar().manaRefund();
        IManaCap mana = CapabilityRegistry.getMana(player);
        if (mana != null && refund > 0) mana.addMana(refund);
    }

    public static void onArsManaPaid(LivingEntity caster) {
        if (!(caster instanceof Player player) || !FamiliarWisp.hasWisp(player)) return;
        float refund = (float) ATCritterTables.wispFamiliar().visRefund();
        if (refund > 0.0f) AuraHelper.addVis(player.level(), player.blockPosition(), refund);
    }

    public static void onManaRegen(ManaRegenCalcEvent event) {
        if (!(event.getEntity() instanceof Player player) || !FamiliarWisp.hasWisp(player)) return;
        event.setRegen(event.getRegen() * (1.0 + ATCritterTables.wispFamiliar().manaRegenBonus()));
    }
}
