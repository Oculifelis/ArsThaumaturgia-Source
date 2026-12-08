package com.arsthaumaturgia.registry;

import com.arsthaumaturgia.ArsThaumaturgia;
import com.arsthaumaturgia.block.*;
import com.arsthaumaturgia.item.*;
import com.arsthaumaturgia.spell.*;
import com.arsthaumaturgia.wand.ArchwoodWandUpdate;
import com.hollingsworth.arsnouveau.api.spell.Spell;
import com.leclowndu93150.thaumaturge.api.aspect.TTAspects;
import com.leclowndu93150.thaumaturge.api.spell.behavior.SpellBehaviorType;
import com.leclowndu93150.thaumaturge.api.spell.part.SpellPartKind;
import com.leclowndu93150.thaumaturge.api.wands.WandCap;
import com.leclowndu93150.thaumaturge.api.wands.WandRod;
import com.leclowndu93150.thaumaturge.content.wands.ItemWandCap;
import com.leclowndu93150.thaumaturge.content.wands.ItemWandRod;
import net.minecraft.core.component.DataComponentType;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.CreativeModeTab;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Rarity;
import net.minecraft.world.level.block.SoundType;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.material.MapColor;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.registries.DeferredBlock;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredItem;
import net.neoforged.neoforge.registries.DeferredRegister;

import java.util.Map;
import java.util.function.Supplier;

public final class ATRegistry {
    public static final DeferredRegister.Blocks BLOCKS = DeferredRegister.createBlocks(ArsThaumaturgia.MODID);
    public static final DeferredRegister.Items ITEMS = DeferredRegister.createItems(ArsThaumaturgia.MODID);
    public static final DeferredRegister<BlockEntityType<?>> BLOCK_ENTITIES = DeferredRegister.create(Registries.BLOCK_ENTITY_TYPE, ArsThaumaturgia.MODID);
    public static final DeferredRegister<CreativeModeTab> TABS = DeferredRegister.create(Registries.CREATIVE_MODE_TAB, ArsThaumaturgia.MODID);
    public static final DeferredRegister.DataComponents DATA_COMPONENTS = DeferredRegister.createDataComponents(Registries.DATA_COMPONENT_TYPE, ArsThaumaturgia.MODID);

    public static final DeferredRegister<SpellBehaviorType<?>> SPELL_BEHAVIORS =
            DeferredRegister.create(SpellBehaviorType.REGISTRY_KEY, ArsThaumaturgia.MODID);
    public static final DeferredRegister<WandRod> WAND_RODS =
            DeferredRegister.create(WandRod.REGISTRY_KEY, ArsThaumaturgia.MODID);
    public static final DeferredRegister<WandCap> WAND_CAPS =
            DeferredRegister.create(WandCap.REGISTRY_KEY, ArsThaumaturgia.MODID);

    // --- Data Components ---

    public static final DeferredHolder<DataComponentType<?>, DataComponentType<Spell>> BOUND_ARS_SPELL =
            DATA_COMPONENTS.registerComponentType("bound_ars_spell", b -> b
                    .persistent(Spell.CODEC.codec())
                    .networkSynchronized(Spell.STREAM));

    // --- Thaumaturge Spell Behavior Types ---

    public static final DeferredHolder<SpellBehaviorType<?>, SpellBehaviorType<ArsSpellBridgeBehavior>> BEHAVIOR_ARS_SPELL_BRIDGE =
            SPELL_BEHAVIORS.register("ars_spell_bridge", () -> new SpellBehaviorType<>(SpellPartKind.EFFECT, ArsSpellBridgeBehavior.CODEC));

    public static final DeferredHolder<SpellBehaviorType<?>, SpellBehaviorType<PrismRayBehavior>> BEHAVIOR_PRISM_RAY =
            SPELL_BEHAVIORS.register("prism_ray", () -> new SpellBehaviorType<>(SpellPartKind.DELIVERY, PrismRayBehavior.CODEC));

    public static final DeferredHolder<SpellBehaviorType<?>, SpellBehaviorType<SourceBloomBehavior>> BEHAVIOR_SOURCE_BLOOM =
            SPELL_BEHAVIORS.register("source_bloom", () -> new SpellBehaviorType<>(SpellPartKind.EFFECT, SourceBloomBehavior.CODEC));

    public static final DeferredHolder<SpellBehaviorType<?>, SpellBehaviorType<FeySnareBehavior>> BEHAVIOR_FEY_SNARE =
            SPELL_BEHAVIORS.register("fey_snare", () -> new SpellBehaviorType<>(SpellPartKind.EFFECT, FeySnareBehavior.CODEC));

    public static final DeferredHolder<SpellBehaviorType<?>, SpellBehaviorType<ManaChannelBehavior>> BEHAVIOR_MANA_CHANNEL =
            SPELL_BEHAVIORS.register("mana_channel", () -> new SpellBehaviorType<>(SpellPartKind.MODIFIER, ManaChannelBehavior.CODEC));

    public static final DeferredHolder<SpellBehaviorType<?>, SpellBehaviorType<com.arsthaumaturgia.spell.GlyphEchoBehavior>> BEHAVIOR_GLYPH_ECHO =
            SPELL_BEHAVIORS.register("glyph_echo", () -> new SpellBehaviorType<>(SpellPartKind.MODIFIER, com.arsthaumaturgia.spell.GlyphEchoBehavior.CODEC));

    // --- Wand Rods & Caps ---

    public static final DeferredHolder<WandRod, WandRod> ROD_BLAZING_ARCHWOOD = WAND_RODS.register("blazing_archwood", () ->
            new WandRod(75, 6, ArsThaumaturgia.id("textures/models/wand_rod_blazing_archwood.png"),
                    ArchwoodWandUpdate.singlePrimal(TTAspects.IGNIS, 75), false, false, false, ArsThaumaturgia.id("archwood_wands")));

    public static final DeferredHolder<WandRod, WandRod> ROD_CASCADING_ARCHWOOD = WAND_RODS.register("cascading_archwood", () ->
            new WandRod(75, 6, ArsThaumaturgia.id("textures/models/wand_rod_cascading_archwood.png"),
                    ArchwoodWandUpdate.singlePrimal(TTAspects.AQUA, 75), false, false, false, ArsThaumaturgia.id("archwood_wands")));

    public static final DeferredHolder<WandRod, WandRod> ROD_FLOURISHING_ARCHWOOD = WAND_RODS.register("flourishing_archwood", () ->
            new WandRod(75, 6, ArsThaumaturgia.id("textures/models/wand_rod_flourishing_archwood.png"),
                    ArchwoodWandUpdate.singlePrimal(TTAspects.TERRA, 75), false, false, false, ArsThaumaturgia.id("archwood_wands")));

    public static final DeferredHolder<WandRod, WandRod> ROD_VEXING_ARCHWOOD = WAND_RODS.register("vexing_archwood", () ->
            new WandRod(75, 6, ArsThaumaturgia.id("textures/models/wand_rod_vexing_archwood.png"),
                    ArchwoodWandUpdate.singlePrimal(TTAspects.AER, 75), false, false, false, ArsThaumaturgia.id("archwood_wands")));

    public static final DeferredHolder<WandRod, WandRod> ROD_SOURCEWOOD = WAND_RODS.register("sourcewood", () ->
            new WandRod(125, 10, ArsThaumaturgia.id("textures/models/wand_rod_sourcewood.png"),
                    ArchwoodWandUpdate.allPrimals(125, 40), true, false, true, ArsThaumaturgia.id("archwood_wands")));

    public static final DeferredHolder<WandRod, WandRod> STAFF_SOURCEWOOD = WAND_RODS.register("sourcewood_staff", () ->
            new WandRod(250, 18, ArsThaumaturgia.id("textures/models/staff_rod_sourcewood.png"),
                    ArchwoodWandUpdate.allPrimals(250, 25), true, true, true, ArsThaumaturgia.id("archwood_wands")));

    public static final DeferredHolder<WandCap, WandCap> CAP_SOURCE_GEM = WAND_CAPS.register("source_gem", () ->
            new WandCap(0.88f, Map.of(
                    TTAspects.AER, 0.80f,
                    TTAspects.IGNIS, 0.80f,
                    TTAspects.AQUA, 0.80f,
                    TTAspects.TERRA, 0.80f,
                    TTAspects.ORDO, 1.20f,
                    TTAspects.PERDITIO, 1.20f),
                    8, ArsThaumaturgia.id("textures/models/wand_cap_source_gem.png")));

    private static BlockBehaviour.Properties arcaneBrassProps() {
        return BlockBehaviour.Properties.of()
                .mapColor(MapColor.COLOR_PURPLE)
                .strength(2.5f, 6.0f)
                .sound(SoundType.METAL)
                .requiresCorrectToolForDrops()
                .noOcclusion()
                .lightLevel(s -> 6);
    }

    // --- Blocks ---

    public static final DeferredBlock<AurelianSourcelinkBlock> AURELIAN_SOURCELINK =
            BLOCKS.register("aurelian_sourcelink", () -> new AurelianSourcelinkBlock(arcaneBrassProps()));

    public static final DeferredBlock<EssentiaSourcelinkBlock> ESSENTIA_SOURCELINK =
            BLOCKS.register("essentia_sourcelink", () -> new EssentiaSourcelinkBlock(arcaneBrassProps()));

    public static final DeferredBlock<PrismaticVisCondenserBlock> PRISMATIC_VIS_CONDENSER =
            BLOCKS.register("prismatic_vis_condenser", () -> new PrismaticVisCondenserBlock(false, arcaneBrassProps()));

    public static final DeferredBlock<PrismaticVisCondenserBlock> HEX_PRISMATIC_VIS_CONDENSER =
            BLOCKS.register("hex_prismatic_vis_condenser", () -> new PrismaticVisCondenserBlock(true, arcaneBrassProps().lightLevel(s -> 9)));

    public static final DeferredBlock<SourceStabilizerPylonBlock> SOURCE_STABILIZER_PYLON =
            BLOCKS.register("source_stabilizer_pylon", () -> new SourceStabilizerPylonBlock(arcaneBrassProps()));

    public static final DeferredBlock<SourceScribingPrismBlock> SOURCE_SCRIBING_PRISM =
            BLOCKS.register("source_scribing_prism", () -> new SourceScribingPrismBlock(arcaneBrassProps().noOcclusion().strength(1.5f, 4.0f)));

    public static final DeferredBlock<ThaumicSpellPrismBlock> THAUMIC_SPELL_PRISM =
            BLOCKS.register("thaumic_spell_prism", () -> new ThaumicSpellPrismBlock(arcaneBrassProps().lightLevel(s -> 8)));

    // --- Block Items ---

    public static final DeferredItem<Item> AURELIAN_SOURCELINK_ITEM =
            ITEMS.register("aurelian_sourcelink", () -> new ATTooltipBlockItem(AURELIAN_SOURCELINK.get(), new Item.Properties(), "tooltip.ars_thaumaturgia.aurelian_sourcelink"));

    public static final DeferredItem<Item> ESSENTIA_SOURCELINK_ITEM =
            ITEMS.register("essentia_sourcelink", () -> new ATTooltipBlockItem(ESSENTIA_SOURCELINK.get(), new Item.Properties(), "tooltip.ars_thaumaturgia.essentia_sourcelink"));

    public static final DeferredItem<Item> PRISMATIC_VIS_CONDENSER_ITEM =
            ITEMS.register("prismatic_vis_condenser", () -> new ATTooltipBlockItem(PRISMATIC_VIS_CONDENSER.get(), new Item.Properties(), "tooltip.ars_thaumaturgia.prismatic_vis_condenser"));

    public static final DeferredItem<Item> HEX_PRISMATIC_VIS_CONDENSER_ITEM =
            ITEMS.register("hex_prismatic_vis_condenser", () -> new ATTooltipBlockItem(HEX_PRISMATIC_VIS_CONDENSER.get(), new Item.Properties().rarity(Rarity.UNCOMMON), "tooltip.ars_thaumaturgia.hex_prismatic_vis_condenser"));

    public static final DeferredItem<Item> SOURCE_STABILIZER_PYLON_ITEM =
            ITEMS.register("source_stabilizer_pylon", () -> new ATTooltipBlockItem(SOURCE_STABILIZER_PYLON.get(), new Item.Properties(), "tooltip.ars_thaumaturgia.source_stabilizer_pylon"));

    public static final DeferredItem<Item> SOURCE_SCRIBING_PRISM_ITEM =
            ITEMS.register("source_scribing_prism", () -> new ATTooltipBlockItem(SOURCE_SCRIBING_PRISM.get(), new Item.Properties(), "tooltip.ars_thaumaturgia.source_scribing_prism"));

    public static final DeferredItem<Item> THAUMIC_SPELL_PRISM_ITEM =
            ITEMS.register("thaumic_spell_prism", () -> new ATTooltipBlockItem(THAUMIC_SPELL_PRISM.get(), new Item.Properties().rarity(Rarity.UNCOMMON), "tooltip.ars_thaumaturgia.thaumic_spell_prism"));

    // --- 0.1 & 0.2 Items ---

    public static final DeferredItem<HexPrismUpgradeItem> HEX_PRISM_UPGRADE =
            ITEMS.register("hex_prism_upgrade", () -> new HexPrismUpgradeItem(new Item.Properties().rarity(Rarity.UNCOMMON)));

    public static final DeferredItem<SourceFocusItem> SOURCE_FOCUS_NOVICE =
            ITEMS.register("source_focus_novice", () -> new SourceFocusItem(1, new Item.Properties()));

    public static final DeferredItem<SourceFocusItem> SOURCE_FOCUS_ADEPT =
            ITEMS.register("source_focus_adept", () -> new SourceFocusItem(2, new Item.Properties().rarity(Rarity.UNCOMMON)));

    public static final DeferredItem<SourceFocusItem> SOURCE_FOCUS_ARCHMAGE =
            ITEMS.register("source_focus_archmage", () -> new SourceFocusItem(3, new Item.Properties().rarity(Rarity.RARE)));

    public static final DeferredItem<RingDualResonanceItem> RING_DUAL_RESONANCE =
            ITEMS.register("ring_dual_resonance", () -> new RingDualResonanceItem(new Item.Properties().rarity(Rarity.RARE)));

    // --- Wand Part Items ---

    public static final DeferredItem<ItemWandRod> WAND_ROD_BLAZING_ARCHWOOD =
            ITEMS.register("wand_rod_blazing_archwood", () -> new ItemWandRod(new Item.Properties(), ROD_BLAZING_ARCHWOOD));
    public static final DeferredItem<ItemWandRod> WAND_ROD_CASCADING_ARCHWOOD =
            ITEMS.register("wand_rod_cascading_archwood", () -> new ItemWandRod(new Item.Properties(), ROD_CASCADING_ARCHWOOD));
    public static final DeferredItem<ItemWandRod> WAND_ROD_FLOURISHING_ARCHWOOD =
            ITEMS.register("wand_rod_flourishing_archwood", () -> new ItemWandRod(new Item.Properties(), ROD_FLOURISHING_ARCHWOOD));
    public static final DeferredItem<ItemWandRod> WAND_ROD_VEXING_ARCHWOOD =
            ITEMS.register("wand_rod_vexing_archwood", () -> new ItemWandRod(new Item.Properties(), ROD_VEXING_ARCHWOOD));
    public static final DeferredItem<ItemWandRod> WAND_ROD_SOURCEWOOD =
            ITEMS.register("wand_rod_sourcewood", () -> new ItemWandRod(new Item.Properties().rarity(Rarity.UNCOMMON), ROD_SOURCEWOOD));
    public static final DeferredItem<ItemWandRod> STAFF_ROD_SOURCEWOOD =
            ITEMS.register("staff_rod_sourcewood", () -> new ItemWandRod(new Item.Properties().rarity(Rarity.RARE), STAFF_SOURCEWOOD));
    public static final DeferredItem<Item> WAND_CAP_SOURCE_GEM_INERT =
            ITEMS.register("wand_cap_source_gem_inert", () -> new Item(new Item.Properties()));
    public static final DeferredItem<ItemWandCap> WAND_CAP_SOURCE_GEM =
            ITEMS.register("wand_cap_source_gem", () -> new ItemWandCap(new Item.Properties().rarity(Rarity.UNCOMMON), CAP_SOURCE_GEM));

    // --- Weapons (Fundamentum whip, spear and thrown types) ---
    public static final DeferredItem<com.arsthaumaturgia.weapon.SpellWhipItem> SPELL_WHIP =
            ITEMS.register("spell_whip", () -> new com.arsthaumaturgia.weapon.SpellWhipItem(new Item.Properties().stacksTo(1).rarity(Rarity.UNCOMMON)));
    public static final DeferredItem<com.arsthaumaturgia.weapon.SourcewoodLanceItem> SOURCEWOOD_LANCE =
            ITEMS.register("sourcewood_lance", () -> new com.arsthaumaturgia.weapon.SourcewoodLanceItem(new Item.Properties()
                    .durability(500).rarity(Rarity.UNCOMMON).attributes(net.minecraft.world.item.TridentItem.createAttributes())));
    public static final DeferredItem<com.arsthaumaturgia.weapon.VoidChakramItem> VOID_CHAKRAM =
            ITEMS.register("void_chakram", () -> new com.arsthaumaturgia.weapon.VoidChakramItem(new Item.Properties()
                    .durability(400).rarity(Rarity.UNCOMMON)));

    // --- Block Entities ---

    public static final Supplier<BlockEntityType<AurelianSourcelinkBlockEntity>> AURELIAN_SOURCELINK_BE =
            BLOCK_ENTITIES.register("aurelian_sourcelink", () -> BlockEntityType.Builder.of(AurelianSourcelinkBlockEntity::new, AURELIAN_SOURCELINK.get()).build(null));

    public static final Supplier<BlockEntityType<EssentiaSourcelinkBlockEntity>> ESSENTIA_SOURCELINK_BE =
            BLOCK_ENTITIES.register("essentia_sourcelink", () -> BlockEntityType.Builder.of(EssentiaSourcelinkBlockEntity::new, ESSENTIA_SOURCELINK.get()).build(null));

    public static final Supplier<BlockEntityType<PrismaticVisCondenserBlockEntity>> PRISMATIC_VIS_CONDENSER_BE =
            BLOCK_ENTITIES.register("prismatic_vis_condenser", () -> BlockEntityType.Builder.of(
                    PrismaticVisCondenserBlockEntity::new,
                    PRISMATIC_VIS_CONDENSER.get(),
                    HEX_PRISMATIC_VIS_CONDENSER.get()
            ).build(null));

    public static final Supplier<BlockEntityType<SourceStabilizerPylonBlockEntity>> SOURCE_STABILIZER_PYLON_BE =
            BLOCK_ENTITIES.register("source_stabilizer_pylon", () -> BlockEntityType.Builder.of(SourceStabilizerPylonBlockEntity::new, SOURCE_STABILIZER_PYLON.get()).build(null));

    public static final Supplier<BlockEntityType<SourceScribingPrismBlockEntity>> SOURCE_SCRIBING_PRISM_BE =
            BLOCK_ENTITIES.register("source_scribing_prism", () -> BlockEntityType.Builder.of(SourceScribingPrismBlockEntity::new, SOURCE_SCRIBING_PRISM.get()).build(null));

    public static final Supplier<BlockEntityType<ThaumicSpellPrismBlockEntity>> THAUMIC_SPELL_PRISM_BE =
            BLOCK_ENTITIES.register("thaumic_spell_prism", () -> BlockEntityType.Builder.of(ThaumicSpellPrismBlockEntity::new, THAUMIC_SPELL_PRISM.get()).build(null));

    // --- Creative Tab ---

    public static final DeferredHolder<CreativeModeTab, CreativeModeTab> CREATIVE_TAB = TABS.register("main", () ->
            CreativeModeTab.builder()
                    .title(Component.translatable("itemGroup." + ArsThaumaturgia.MODID))
                    .icon(() -> new ItemStack(SOURCE_FOCUS_ARCHMAGE.get()))
                    .displayItems((params, output) -> {
                        output.accept(AURELIAN_SOURCELINK_ITEM.get());
                        output.accept(ESSENTIA_SOURCELINK_ITEM.get());
                        output.accept(PRISMATIC_VIS_CONDENSER_ITEM.get());
                        output.accept(HEX_PRISMATIC_VIS_CONDENSER_ITEM.get());
                        output.accept(HEX_PRISM_UPGRADE.get());
                        output.accept(SOURCE_STABILIZER_PYLON_ITEM.get());
                        output.accept(SOURCE_SCRIBING_PRISM_ITEM.get());
                        output.accept(THAUMIC_SPELL_PRISM_ITEM.get());

                        output.accept(SOURCE_FOCUS_NOVICE.get());
                        output.accept(SOURCE_FOCUS_ADEPT.get());
                        output.accept(SOURCE_FOCUS_ARCHMAGE.get());

                        output.accept(WAND_ROD_BLAZING_ARCHWOOD.get());
                        output.accept(WAND_ROD_CASCADING_ARCHWOOD.get());
                        output.accept(WAND_ROD_FLOURISHING_ARCHWOOD.get());
                        output.accept(WAND_ROD_VEXING_ARCHWOOD.get());
                        output.accept(WAND_ROD_SOURCEWOOD.get());
                        output.accept(STAFF_ROD_SOURCEWOOD.get());
                        output.accept(WAND_CAP_SOURCE_GEM_INERT.get());
                        output.accept(WAND_CAP_SOURCE_GEM.get());
                        output.accept(RING_DUAL_RESONANCE.get());
                        output.accept(SPELL_WHIP.get());
                        output.accept(SOURCEWOOD_LANCE.get());
                        output.accept(VOID_CHAKRAM.get());
                    })
                    .build()
    );

    public static void register(IEventBus modBus) {
        DATA_COMPONENTS.register(modBus);
        SPELL_BEHAVIORS.register(modBus);
        WAND_RODS.register(modBus);
        WAND_CAPS.register(modBus);
        BLOCKS.register(modBus);
        ITEMS.register(modBus);
        BLOCK_ENTITIES.register(modBus);
        TABS.register(modBus);
    }

    private ATRegistry() {}
}
