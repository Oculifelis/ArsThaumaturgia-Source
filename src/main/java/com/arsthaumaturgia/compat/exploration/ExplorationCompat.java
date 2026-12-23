package com.arsthaumaturgia.compat.exploration;

import com.arsthaumaturgia.ArsThaumaturgia;
import com.arsthaumaturgia.data.ATCrossoverTables;
import com.arsthaumaturgia.item.SpellboundGear;
import com.hollingsworth.arsnouveau.api.perk.ITickablePerk;
import com.hollingsworth.arsnouveau.api.perk.PerkInstance;
import com.hollingsworth.arsnouveau.api.perk.PerkSlot;
import com.hollingsworth.arsnouveau.api.registry.PerkRegistry;
import com.hollingsworth.arsnouveau.api.util.PerkUtil;
import com.hollingsworth.arsnouveau.common.armor.AnimatedMagicArmor;
import com.hollingsworth.arsnouveau.common.items.data.ArmorPerkHolder;
import com.hollingsworth.arsnouveau.common.perk.RepairingPerk;
import com.hollingsworth.arsnouveau.setup.registry.DataComponentRegistry;
import com.thaumaturgicexploration.TXDataMaps;
import net.minecraft.core.Holder;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.tags.DamageTypeTags;
import net.minecraft.tags.TagKey;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.EquipmentSlotGroup;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.component.ItemAttributeModifiers;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.event.ItemAttributeModifierEvent;
import net.neoforged.neoforge.event.ModifyDefaultComponentsEvent;
import net.neoforged.neoforge.event.TagsUpdatedEvent;
import net.neoforged.neoforge.event.entity.living.ArmorHurtEvent;
import net.neoforged.neoforge.event.entity.player.ItemTooltipEvent;
import net.neoforged.neoforge.event.tick.PlayerTickEvent;

import java.util.AbstractList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.UUID;

/**
 * Thaumic Exploration crossover. Only loaded when that mod is installed.
 * Meteor Boots cast their inscribed spell where a dive lands, Comet Boots when the sprint reaches full speed.
 * Boots in {@code ars_thaumaturgia:threaded_boots} get Ars thread slots. Ars runs threads that tick, repair or change
 * attributes only from its own armor class, so these boots do that part here.
 */
public final class ExplorationCompat {
    public static final TagKey<Item> THREADED = TagKey.create(Registries.ITEM, ArsThaumaturgia.id("threaded_boots"));
    private static final Map<UUID, Run> RUNS = new HashMap<>();
    /** The largest burst has power 3, and an explosion reaches twice its power. */
    private static final double BURST_REACH = 6.0;

    private ExplorationCompat() {}

    public static void init(IEventBus modBus, IEventBus gameBus) {
        modBus.addListener(ExplorationCompat::onComponents);
        // After Thaumic Exploration's own tick, so a landing has already burst when the spell is cast.
        gameBus.addListener(EventPriority.LOW, ExplorationCompat::onTick);
        gameBus.addListener(ExplorationCompat::onAttributes);
        gameBus.addListener(ExplorationCompat::onArmorHurt);
        gameBus.addListener(ExplorationCompat::onTooltip);
        gameBus.addListener(ExplorationCompat::onTags);
        gameBus.addListener((net.neoforged.neoforge.event.entity.player.PlayerEvent.PlayerLoggedOutEvent e) -> RUNS.remove(e.getEntity().getUUID()));
    }

    private static final class Run {
        boolean diving;
        boolean fullSpeedCast;
        int airTicks;
        int sprintTicks;
    }

    /** The Alteration Table only takes gear with this component. Tags are not known yet here, so it goes by id. */
    static void onComponents(ModifyDefaultComponentsEvent event) {
        for (String boots : List.of("meteor_boots", "comet_boots")) {
            BuiltInRegistries.ITEM.getOptional(ResourceLocation.fromNamespaceAndPath("thaumaturgicexploration", boots))
                    .ifPresent(item -> event.modify(item, patch -> patch.set(DataComponentRegistry.ARMOR_PERKS.get(), new ArmorPerkHolder())));
        }
    }

    private static boolean threaded(ItemStack stack) {
        return !stack.isEmpty() && stack.is(THREADED) && !(stack.getItem() instanceof AnimatedMagicArmor);
    }

    /** The part of Ars's own armor tick that runs threads. */
    private static void tickThreads(ServerPlayer player, ItemStack boots) {
        if (!threaded(boots)) return;
        // boots a data pack added to the tag
        if (!boots.has(DataComponentRegistry.ARMOR_PERKS)) boots.set(DataComponentRegistry.ARMOR_PERKS, new ArmorPerkHolder());
        if (PerkUtil.countForPerk(RepairingPerk.INSTANCE, player) > 0) RepairingPerk.attemptRepair(boots, player);
        for (PerkInstance thread : PerkUtil.getPerksFromItem(boots)) {
            if (thread.getPerk() instanceof ITickablePerk perk) perk.tick(boots, player.level(), player, thread);
        }
    }

    static void onAttributes(ItemAttributeModifierEvent event) {
        ItemStack boots = event.getItemStack();
        if (!threaded(boots)) return;
        ItemAttributeModifiers added = ItemAttributeModifiers.EMPTY;
        for (PerkInstance thread : PerkUtil.getPerksFromItem(boots)) {
            added = thread.getPerk().applyAttributeModifiers(added, boots, thread.getSlot().value(), EquipmentSlotGroup.FEET);
        }
        for (ItemAttributeModifiers.Entry e : added.modifiers()) event.addModifier(e.attribute(), e.modifier(), e.slot());
    }

    /** Repairing in a level 3 slot makes worn magical armor unbreakable. Ars marks the item, and only its own armor reads the mark. */
    static void onArmorHurt(ArmorHurtEvent event) {
        ItemStack boots = event.getEntity().getItemBySlot(EquipmentSlot.FEET);
        if (threaded(boots) && event.getArmorMap().containsKey(EquipmentSlot.FEET)
                && PerkUtil.countForPerk(RepairingPerk.INSTANCE, event.getEntity()) >= 3) {
            event.setNewDamage(EquipmentSlot.FEET, 0);
        }
    }

    static void onTooltip(ItemTooltipEvent event) {
        ArmorPerkHolder threads = threaded(event.getItemStack()) ? PerkUtil.getPerkHolder(event.getItemStack()) : null;
        if (threads != null) threads.appendPerkTooltip(event.getToolTip(), event.getItemStack());
    }

    static void onTick(PlayerTickEvent.Post event) {
        Player p = event.getEntity();
        if (!(p instanceof ServerPlayer player)) return;
        ItemStack boots = player.getItemBySlot(EquipmentSlot.FEET);
        tickThreads(player, boots);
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
                if (run.diving && player.onGround()) castOnLanding(player, boots);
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

    /** The landing's burst starts a hurt cooldown on all it hits, which would swallow the smaller of burst and spell. */
    private static void castOnLanding(ServerPlayer player, ItemStack boots) {
        Map<LivingEntity, Integer> burst = new HashMap<>();
        for (LivingEntity e : player.level().getEntitiesOfClass(LivingEntity.class, player.getBoundingBox().inflate(BURST_REACH))) {
            DamageSource last = e.getLastDamageSource();
            if (e.invulnerableTime <= 10 || last == null || last.getEntity() != player || !last.is(DamageTypeTags.IS_EXPLOSION)) continue;
            burst.put(e, e.invulnerableTime);
            e.invulnerableTime = 0;
        }
        SpellboundGear.castAtFeet(player, boots);
        burst.forEach((e, cooldown) -> e.invulnerableTime = Math.max(cooldown, e.invulnerableTime));
    }

    /**
     * The thread slots of each armor tier, read from the table on every look so a reload counts at once.
     * Ars upgrades gear twice and reads the tier it reached, so a smaller table repeats its last tier.
     */
    private static final List<List<PerkSlot>> TIERS = new AbstractList<>() {
        private static final List<PerkSlot> SLOTS = List.of(PerkSlot.ONE, PerkSlot.TWO, PerkSlot.THREE);

        @Override
        public List<PerkSlot> get(int tier) {
            Objects.checkIndex(tier, size());
            return SLOTS.subList(0, Math.min(tier + 1, ATCrossoverTables.i("exploration", "thread_tiers", 3)));
        }

        @Override
        public int size() {
            return SLOTS.size();
        }
    };

    /** Thread slots for the boots tag. Tags are only known after a reload, so this runs then. */
    static void onTags(TagsUpdatedEvent event) {
        for (Holder<Item> h : BuiltInRegistries.ITEM.getTagOrEmpty(THREADED)) {
            if (PerkRegistry.getPerkProvider(h.value()) == null) PerkRegistry.registerPerkProvider(h.value(), TIERS);
        }
    }
}
