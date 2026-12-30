package com.arsthaumaturgia.compat.tainted;

import com.arsthaumaturgia.ArsThaumaturgia;
import com.arsthaumaturgia.data.ATCrossoverTables;
import com.arsthaumaturgia.item.SpellboundGear;
import com.arsthaumaturgia.registry.ATRegistry;
import com.arsthaumaturgia.weapon.spell.WeaponSpells;
import com.hollingsworth.arsnouveau.api.spell.Spell;
import com.hollingsworth.arsnouveau.setup.registry.CapabilityRegistry;
import com.leclowndu93150.thaumaturge.api.aura.AuraHelper;
import com.leclowndu93150.thaumaturge.content.equipment.GearWarp;
import com.taintedmagic.TMDataComponents;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.damagesource.DamageTypes;
import net.minecraft.world.entity.EquipmentSlotGroup;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Rarity;
import net.minecraft.world.item.component.ItemAttributeModifiers;
import net.minecraft.world.level.block.SoundType;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.phys.EntityHitResult;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.capabilities.RegisterCapabilitiesEvent;
import net.neoforged.neoforge.event.BuildCreativeModeTabContentsEvent;
import net.neoforged.neoforge.event.ModifyDefaultComponentsEvent;
import net.neoforged.neoforge.event.entity.living.LivingDamageEvent;
import net.neoforged.neoforge.registries.DeferredBlock;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredItem;
import net.neoforged.neoforge.registries.DeferredRegister;

/**
 * Tainted Magic crossover, only loaded with that mod. The Umbral Sourcelink turns Vitium and Alienis Vis
 * Crystals and taint blocks into Source. The Shadowmetal Spell Katana casts its inscribed spell on hit and leaves flux in the aura.
 */
public final class TaintedCompat {
    private static final String ID = ArsThaumaturgia.MODID;
    public static final DeferredRegister.Blocks BLOCKS = DeferredRegister.createBlocks(ID);
    public static final DeferredRegister.Items ITEMS = DeferredRegister.createItems(ID);
    public static final DeferredRegister<BlockEntityType<?>> BES = DeferredRegister.create(Registries.BLOCK_ENTITY_TYPE, ID);

    public static final DeferredBlock<UmbralSourcelinkBlock> UMBRAL_SOURCELINK = BLOCKS.register("umbral_sourcelink",
            () -> new UmbralSourcelinkBlock(BlockBehaviour.Properties.of().strength(3.0f, 6.0f).sound(SoundType.STONE).noOcclusion()));
    @SuppressWarnings("DataFlowIssue")
    private static final ResourceLocation KATANA = ResourceLocation.fromNamespaceAndPath("taintedmagic", "shadowmetal_katana");

    public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<UmbralSourcelinkTile>> UMBRAL_SOURCELINK_BE = BES.register(
            "umbral_sourcelink", () -> BlockEntityType.Builder.of(UmbralSourcelinkTile::new, UMBRAL_SOURCELINK.get()).build(null));
    public static final DeferredItem<BlockItem> UMBRAL_SOURCELINK_ITEM = ITEMS.registerSimpleBlockItem(UMBRAL_SOURCELINK);

    public static final DeferredItem<ShadowmetalSpellKatanaItem> SPELL_KATANA = ITEMS.register("shadowmetal_spell_katana",
            () -> new ShadowmetalSpellKatanaItem(GearWarp.with(new Item.Properties(), 7).stacksTo(1).rarity(Rarity.EPIC)
                    .attributes(ItemAttributeModifiers.builder()
                            .add(Attributes.ATTACK_DAMAGE, new AttributeModifier(Item.BASE_ATTACK_DAMAGE_ID, 20.75,
                                    AttributeModifier.Operation.ADD_VALUE), EquipmentSlotGroup.MAINHAND)
                            .add(Attributes.ATTACK_SPEED, new AttributeModifier(Item.BASE_ATTACK_SPEED_ID, -2.2,
                                    AttributeModifier.Operation.ADD_VALUE), EquipmentSlotGroup.MAINHAND)
                            .build())));

    private static final String NEXT_CAST = "ars_thaumaturgia_katana_next";

    private TaintedCompat() {}

    public static void init(IEventBus modBus, IEventBus gameBus) {
        BLOCKS.register(modBus);
        ITEMS.register(modBus);
        BES.register(modBus);
        modBus.addListener(TaintedCompat::capabilities);
        modBus.addListener(TaintedCompat::tab);
        modBus.addListener(TaintedCompat::components);
        gameBus.addListener(TaintedCompat::onHit);
    }

    private static void capabilities(RegisterCapabilitiesEvent event) {
        event.registerBlockEntity(CapabilityRegistry.SOURCE_CAPABILITY, UMBRAL_SOURCELINK_BE.get(), (be, dir) -> be.getSourceStorage());
    }

    /** The upgrade keeps the hit effects of the katana it is made from. */
    private static void components(ModifyDefaultComponentsEvent event) {
        // Looked up by id because Tainted Thaumaturgy has moved its item fields between classes.
        var katana = BuiltInRegistries.ITEM.get(KATANA);
        var effects = katana.components().get(TMDataComponents.ON_HIT.get());
        if (effects != null) event.modify(SPELL_KATANA.get(), patch -> patch.set(TMDataComponents.ON_HIT.get(), effects));
    }

    private static void tab(BuildCreativeModeTabContentsEvent event) {
        if (event.getTab() != ATRegistry.CREATIVE_TAB.get()) return;
        event.accept(UMBRAL_SOURCELINK_ITEM.get());
        // Tainted Thaumaturgy's config can switch its blades off, which leaves the upgrade with nothing to be made from.
        if (BuiltInRegistries.ITEM.containsKey(KATANA)) event.accept(SPELL_KATANA.get());
    }

    /** A katana strike casts the inscribed spell on the first creature it hits, and the cast leaves flux in the aura there. */
    static void onHit(LivingDamageEvent.Post event) {
        // Spells and the blade's own bursts also name the player as the direct source.
        if (!event.getSource().is(DamageTypes.PLAYER_ATTACK)) return;
        if (!(event.getSource().getDirectEntity() instanceof ServerPlayer player)) return;
        ItemStack held = player.getMainHandItem();
        if (!held.is(SPELL_KATANA.get())) return;
        Spell spell = SpellboundGear.spell(held);
        if (spell == null) return;
        ServerLevel level = player.serverLevel();
        // An item cooldown would also hold back the katana's charged strike, so the time is kept on the player.
        long now = level.getGameTime();
        long before = player.getPersistentData().getLong(NEXT_CAST);
        if (before > now) return;
        // Set before the cast: the spell's own damage can come back here through a damage event.
        player.getPersistentData().putLong(NEXT_CAST, now + SpellboundGear.cooldown());
        LivingEntity target = event.getEntity(), receiver = WeaponSpells.receiver(player, spell, target);
        boolean[] cast = {false};
        WeaponSpells.onReceiver(receiver, target, () -> cast[0] = SpellboundGear.release(player, held, spell, new EntityHitResult(receiver)));
        if (!cast[0]) {
            player.getPersistentData().putLong(NEXT_CAST, before);
            return;
        }
        float flux = ATCrossoverTables.f("tainted", "katana_flux", 0.5F);
        if (flux > 0) AuraHelper.addFlux(level, event.getEntity().blockPosition(), flux);
    }
}
