package com.arsthaumaturgia.compat.exploration;

import com.arsthaumaturgia.ArsThaumaturgia;
import com.arsthaumaturgia.data.ATCrossoverTables;
import com.arsthaumaturgia.item.SpellboundGear;
import com.hollingsworth.arsnouveau.api.perk.PerkSlot;
import com.hollingsworth.arsnouveau.api.registry.PerkRegistry;
import com.thaumaturgicexploration.TXDataMaps;
import net.minecraft.core.Holder;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.tags.TagKey;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.event.TagsUpdatedEvent;
import net.neoforged.neoforge.event.tick.PlayerTickEvent;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.UUID;

/**
 * Thaumic Exploration crossover. Only loaded when that mod is installed.
 * Meteor Boots cast their inscribed spell where a dive lands, Comet Boots when the sprint reaches full speed.
 * Boots in {@code ars_thaumaturgia:threaded_boots} get Ars thread slots.
 */
public final class ExplorationCompat {
    public static final TagKey<Item> THREADED = TagKey.create(Registries.ITEM, ArsThaumaturgia.id("threaded_boots"));
    private static final Map<UUID, Run> RUNS = new java.util.HashMap<>();

    private ExplorationCompat() {}

    public static void init(IEventBus modBus, IEventBus gameBus) {
        gameBus.addListener(ExplorationCompat::onTick);
        gameBus.addListener(ExplorationCompat::onTags);
        gameBus.addListener((net.neoforged.neoforge.event.entity.player.PlayerEvent.PlayerLoggedOutEvent e) -> RUNS.remove(e.getEntity().getUUID()));
    }

    private static final class Run {
        boolean diving;
        boolean fullSpeedCast;
        int airTicks;
        int sprintTicks;
    }

    static void onTick(PlayerTickEvent.Post event) {
        Player p = event.getEntity();
        if (!(p instanceof ServerPlayer player)) return;
        ItemStack boots = player.getItemBySlot(EquipmentSlot.FEET);
        String trigger = SpellboundGear.spell(boots) == null ? "" : SpellboundGear.trigger(boots);
        if (trigger.isEmpty()) {
            RUNS.remove(player.getUUID());
            return;
        }
        Run run = RUNS.computeIfAbsent(player.getUUID(), u -> new Run());
        TXDataMaps.BootEffects fx = boots.getItem().builtInRegistryHolder().getData(TXDataMaps.BOOT_EFFECTS);
        if ("smash_land".equals(trigger)) {
            // Thaumic Exploration starts a dive when the wearer sneaks after more than 5 ticks in the air, and the dive
            // lands on the next ground contact. Same count here, so it does not hang on which tick handler runs first.
            boolean air = !player.onGround() && !player.onClimbable() && !player.isInWater() && !player.getAbilities().flying;
            if (!air) {
                if (run.diving && player.onGround()) SpellboundGear.castAtFeet(player, boots);
                run.diving = false;
                run.airTicks = 0;
            } else if (!player.isShiftKeyDown()) {
                run.airTicks++;
            } else if (run.airTicks > 5) {
                run.diving = true;
            }
        } else if ("full_sprint".equals(trigger)) {
            run.sprintTicks = player.isSprinting() ? run.sprintTicks + 1 : 0;
            if (run.sprintTicks == 0) run.fullSpeedCast = false;
            float perSecond = fx != null ? fx.rampPerSecond() : 0.5F;
            float max = fx != null ? fx.rampMax() : 1.0F;
            boolean full = perSecond > 0 && run.sprintTicks / 20.0F * perSecond >= max;
            if (full && !run.fullSpeedCast) {
                run.fullSpeedCast = SpellboundGear.castAhead(player, boots);
            }
        }
    }

    /** Thread slots for the boots tag. Tags are only known after a reload, so this runs then. */
    static void onTags(TagsUpdatedEvent event) {
        List<List<PerkSlot>> tiers = new ArrayList<>();
        int perTier = Math.max(1, ATCrossoverTables.i("exploration", "thread_tiers", 3));
        for (int t = 0; t < perTier; t++) {
            List<PerkSlot> slots = new ArrayList<>();
            slots.add(PerkSlot.ONE);
            if (t >= 1) slots.add(PerkSlot.TWO);
            if (t >= 2) slots.add(PerkSlot.THREE);
            tiers.add(slots);
        }
        for (Holder<Item> h : BuiltInRegistries.ITEM.getTagOrEmpty(THREADED)) {
            if (PerkRegistry.getPerkProvider(h.value()) == null) PerkRegistry.registerPerkProvider(h.value(), tiers);
        }
    }
}
