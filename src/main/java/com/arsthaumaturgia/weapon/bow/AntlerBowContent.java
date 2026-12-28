package com.arsthaumaturgia.weapon.bow;

import com.arsthaumaturgia.piece.PieceData;
import com.arsthaumaturgia.piece.PieceRegister;
import com.arsthaumaturgia.piece.Pieces;
import com.arsthaumaturgia.weapon.spell.WeaponSpells;
import com.fundamentum.damage.Elements;
import net.minecraft.core.component.DataComponentType;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.ExtraCodecs;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.projectile.AbstractArrow;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Rarity;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.loading.FMLEnvironment;
import net.neoforged.neoforge.attachment.AttachmentType;
import net.neoforged.neoforge.event.entity.living.LivingDamageEvent;
import net.neoforged.neoforge.event.entity.living.LivingIncomingDamageEvent;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredItem;
import net.neoforged.neoforge.registries.NeoForgeRegistries;
import org.jetbrains.annotations.Nullable;

/** The Antler Bow, dropped by the Root Serpent. */
public final class AntlerBowContent {
    public static final PieceRegister REGISTER = new PieceRegister(Pieces.bossWeapons());

    public static final DeferredItem<Item> ANTLER_BOW = REGISTER.item("wildroot_bow",
            () -> new AntlerBowItem(new Item.Properties().durability(1200).rarity(Rarity.RARE)));
    /** How many arrows the bow shot in this round of the four elements, 0 to 15. */
    public static final DeferredHolder<DataComponentType<?>, DataComponentType<Integer>> SHOTS = REGISTER.register(Registries.DATA_COMPONENT_TYPE,
            "wildroot_bow_shots", () -> DataComponentType.<Integer>builder().persistent(ExtraCodecs.intRange(0, AntlerBowItem.ROUND - 1))
                    .networkSynchronized(ByteBufCodecs.VAR_INT).build());
    /** On an arrow in flight, so it keeps its element when the world is saved. */
    public static final DeferredHolder<AttachmentType<?>, AttachmentType<ArrowElement>> ELEMENT = REGISTER.register(NeoForgeRegistries.Keys.ATTACHMENT_TYPES,
            "wildroot_bow_element", () -> AttachmentType.builder(() -> ArrowElement.FIRE).serialize(ArrowElement.CODEC).build());

    private AntlerBowContent() {}

    public static void init(IEventBus modBus, IEventBus gameBus) {
        REGISTER.init(modBus);
        if (!REGISTER.on()) return;
        gameBus.addListener((LivingIncomingDamageEvent event) -> {
            if (element(event.getSource()) != null) event.setAmount(event.getAmount() + (float) PieceData.number("wildroot_bow.extra_damage"));
        });
        gameBus.addListener(AntlerBowContent::hit);
        Elements.registerClassifier(AntlerBowContent::strikesWith);
        if (FMLEnvironment.dist.isClient()) AntlerBowClient.init(modBus);
    }

    private static void hit(LivingDamageEvent.Post event) {
        ArrowElement element = element(event.getSource());
        if (element == null || event.getEntity().level().isClientSide) return;
        element.strike(event.getEntity());
        ItemStack bow = event.getSource().getWeaponItem();
        if (event.getSource().getEntity() instanceof ServerPlayer player && bow != null && bow.is(ANTLER_BOW)) {
            WeaponSpells.struck(player, bow, event.getEntity());
        }
    }

    /** The arrow's hit counts as its element, so it can start a reaction. */
    private static boolean strikesWith(Elements.Element element, DamageSource source) {
        ArrowElement carried = element(source);
        return carried != null && element == switch (carried) {
            case FIRE -> Elements.FIRE;
            case WATER -> Elements.WATER;
            case EARTH -> Elements.EARTH;
            case AIR -> Elements.AIR;
        };
    }

    private static @Nullable ArrowElement element(DamageSource source) {
        return source.getDirectEntity() instanceof AbstractArrow arrow ? arrow.getExistingDataOrNull(ELEMENT) : null;
    }
}
