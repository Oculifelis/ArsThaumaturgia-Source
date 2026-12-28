package com.arsthaumaturgia.weapon.golem;

import com.arsthaumaturgia.config.ATFeatures;
import com.arsthaumaturgia.piece.PieceRegister;
import com.fundamentum.damage.Elements;
import com.arsthaumaturgia.piece.Pieces;
import net.minecraft.core.component.DataComponentType;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.util.ExtraCodecs;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.Rarity;
import net.minecraft.world.item.SwordItem;
import net.minecraft.world.item.Tiers;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.attachment.AttachmentType;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredItem;
import net.neoforged.neoforge.registries.NeoForgeRegistries;

public final class GolemWeaponContent {
    public static final PieceRegister REGISTER = new PieceRegister(Pieces.bossWeapons());
    /** The Circle Blade needs no boss drop, so it only follows the weapons switch. The boss weapons share its swing clock. */
    public static final PieceRegister BLADE = new PieceRegister(ATFeatures.WEAPONS.on());

    public static final DeferredItem<Item> JAR_MAUL = REGISTER.item("source_maul", () -> new JarMaulItem(new Item.Properties().durability(1200).rarity(Rarity.RARE)
            .attributes(SwordItem.createAttributes(Tiers.DIAMOND, 8, -3.3F))));
    public static final DeferredItem<Item> CIRCLE_GLAIVE = REGISTER.item("fourfold_glaive", () -> new CircleGlaiveItem(new Item.Properties().durability(1200)
            .rarity(Rarity.RARE).attributes(SwordItem.createAttributes(Tiers.DIAMOND, 5, -2.8F))));

    public static final DeferredItem<Item> CIRCLE_BLADE = BLADE.item("spellguard_blade", () -> new CircleBladeItem(new Item.Properties().durability(1200)
            .rarity(Rarity.RARE).attributes(SwordItem.createAttributes(Tiers.DIAMOND, 4, -2.4F))));

    /** Source in a Jar Maul's jar. The finished model can show it. */
    public static final DeferredHolder<DataComponentType<?>, DataComponentType<Integer>> JAR_SOURCE = REGISTER.register(Registries.DATA_COMPONENT_TYPE,
            "source_maul_source", () -> DataComponentType.<Integer>builder().persistent(ExtraCodecs.NON_NEGATIVE_INT).networkSynchronized(ByteBufCodecs.VAR_INT).build());
    public static final DeferredHolder<DataComponentType<?>, DataComponentType<CircleGlaiveItem.Circle>> CIRCLE = REGISTER.register(Registries.DATA_COMPONENT_TYPE,
            "fourfold_glaive_circle", () -> DataComponentType.<CircleGlaiveItem.Circle>builder().persistent(CircleGlaiveItem.Circle.CODEC)
                    .networkSynchronized(CircleGlaiveItem.Circle.STREAM_CODEC).build());
    /** The game time a Circle Blade's circle closed, while its spell still waits for a swing. */
    public static final DeferredHolder<DataComponentType<?>, DataComponentType<Long>> READY = BLADE.register(Registries.DATA_COMPONENT_TYPE,
            "spellguard_blade_ready", () -> DataComponentType.<Long>builder().persistent(com.mojang.serialization.Codec.LONG).networkSynchronized(ByteBufCodecs.VAR_LONG).build());
    static final DeferredHolder<AttachmentType<?>, AttachmentType<SwingClock>> SWING_CLOCK = BLADE.register(NeoForgeRegistries.Keys.ATTACHMENT_TYPES,
            "golem_weapon_swing", () -> AttachmentType.builder(SwingClock::new).build());

    private GolemWeaponContent() {}

    public static void init(IEventBus modBus, IEventBus gameBus) {
        REGISTER.init(modBus);
        BLADE.init(modBus);
        if (REGISTER.on()) Elements.registerClassifier(CircleGlaiveItem::strikesWith);
        if (BLADE.on()) gameBus.addListener(CircleBladeItem::onImpact);
    }
}
