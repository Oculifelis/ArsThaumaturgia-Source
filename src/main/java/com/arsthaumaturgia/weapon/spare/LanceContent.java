package com.arsthaumaturgia.weapon.spare;

import com.arsthaumaturgia.ArsThaumaturgia;
import com.arsthaumaturgia.config.ATFeatures;
import com.arsthaumaturgia.piece.PieceRegister;
import com.arsthaumaturgia.piece.Pieces;
import com.fundamentum.thrown.ThrownStats;
import com.fundamentum.thrown.ThrownWeapons;
import net.minecraft.core.UUIDUtil;
import net.minecraft.core.component.DataComponentType;
import net.minecraft.core.registries.Registries;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.MobCategory;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.Rarity;
import net.minecraft.world.item.TridentItem;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.loading.FMLEnvironment;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredItem;

import java.util.UUID;

/**
 * Three spears and a chakram. How the thrown ones fly is Fundamentum's: a pack changes it in {@code fundamentum/thrown}.
 * The rest of their numbers are under {@code boss_lances} in the server config.
 */
public final class LanceContent {
    public static final PieceRegister REGISTER = new PieceRegister(Pieces.bossWeapons());
    /** The Homing Spear and the Trail Chakram need no boss drop, so they only follow the weapons switch. */
    public static final PieceRegister THROWN = new PieceRegister(ATFeatures.WEAPONS.on());

    public static final DeferredHolder<EntityType<?>, EntityType<LanceThorn>> LANCE_THORN = effect(REGISTER, "lance_thorn", LanceThorn::new, 0.7F, 1.2F);
    public static final DeferredHolder<EntityType<?>, EntityType<ChakramTrail>> CHAKRAM_TRAIL = effect(THROWN, "chakram_trail", ChakramTrail::new, 1.4F, 1.6F);
    public static final DeferredHolder<EntityType<?>, EntityType<SpellThrown>> OLD_SPEAR_THROWN = thrown("oathbound_spear", SpellThrown::new);
    public static final DeferredHolder<EntityType<?>, EntityType<TrailChakram>> CHAKRAM_A_THROWN = thrown("chakram_a", TrailChakram::new);

    /** Lance C, dropped by the Runebound Golem. */
    public static final DeferredItem<Item> GOLEM_LANCE = REGISTER.item("golem_lance", () -> new GolemLanceItem(spear()));
    public static final DeferredItem<Item> LANCE_B = REGISTER.item("lance_b", () -> new ThornLanceItem(spear()));
    public static final DeferredItem<Item> OLD_SPEAR = THROWN.item("oathbound_spear", () -> new ReturningSpearItem(spear()));
    public static final DeferredItem<Item> CHAKRAM_A = THROWN.item("chakram_a", () -> new SpellThrownItem(chakram(),
            level -> new TrailChakram(CHAKRAM_A_THROWN.get(), level), "tooltip.ars_thaumaturgia.chakram_a"));

    /** The ring a chakram's stack has in the air. Never saved, so a stack that comes out of a save is whole again. */
    public static final DeferredHolder<DataComponentType<?>, DataComponentType<UUID>> IN_FLIGHT = THROWN.register(Registries.DATA_COMPONENT_TYPE,
            "chakram_in_flight", () -> DataComponentType.<UUID>builder().networkSynchronized(UUIDUtil.STREAM_CODEC).build());

    private LanceContent() {}

    private static Item.Properties spear() {
        return new Item.Properties().durability(1200).rarity(Rarity.RARE).attributes(TridentItem.createAttributes());
    }

    private static Item.Properties chakram() {
        return new Item.Properties().durability(600).rarity(Rarity.RARE);
    }

    private static <E extends Entity> DeferredHolder<EntityType<?>, EntityType<E>> effect(
            PieceRegister register, String name, EntityType.EntityFactory<E> factory, float width, float height) {
        return register.register(Registries.ENTITY_TYPE, name, () -> EntityType.Builder.of(factory, MobCategory.MISC).sized(width, height)
                .clientTrackingRange(6).noSave().noSummon().fireImmune().build(ArsThaumaturgia.MODID + ":" + name));
    }

    private static <E extends SpellThrown> DeferredHolder<EntityType<?>, EntityType<E>> thrown(String name, EntityType.EntityFactory<E> factory) {
        return THROWN.register(Registries.ENTITY_TYPE, name, () -> EntityType.Builder.of(factory, MobCategory.MISC).sized(0.5F, 0.5F)
                .clientTrackingRange(6).updateInterval(1).noSummon().build(ArsThaumaturgia.MODID + ":" + name));
    }

    public static void init(IEventBus modBus, IEventBus gameBus) {
        REGISTER.init(modBus);
        THROWN.init(modBus);
        // Boss weapons need the weapons switch as well, so with this one off there is nothing here at all.
        if (!THROWN.on()) return;
        ThrownWeapons.register(OLD_SPEAR.getId(), flight(2.0, 0, 9.0, new ThrownStats.Returns(20, 1.8, 0.1, false, 0, 1, 0, 0, true)));
        ThrownWeapons.register(CHAKRAM_A.getId(), flight(1.6, 1, 6.0, new ThrownStats.Returns(16, 1.6, 0.08, true, 0)));
        if (FMLEnvironment.dist.isClient()) LanceClient.init(modBus);
    }

    private static ThrownStats flight(double speed, int pierce, double damage, ThrownStats.Returns returns) {
        ThrownStats b = ThrownStats.BOOMERANG;
        return new ThrownStats(speed, b.gravity(), pierce, damage, b.damageMultiplier(), false, false, false, b.maxTicks(), returns);
    }
}
