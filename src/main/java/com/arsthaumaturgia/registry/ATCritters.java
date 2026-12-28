package com.arsthaumaturgia.registry;

import com.arsthaumaturgia.ArsThaumaturgia;
import com.arsthaumaturgia.config.ATFeatures;
import com.arsthaumaturgia.critter.BuddingVisCrystalBlock;
import com.arsthaumaturgia.critter.FamiliarWisp;
import com.arsthaumaturgia.critter.PraecantatioClusterBlock;
import com.arsthaumaturgia.critter.SourceFerrySealBehavior;
import com.arsthaumaturgia.critter.WixieCrucibleCapBlock;
import com.arsthaumaturgia.critter.WixieCrucibleCapBlockEntity;
import com.arsthaumaturgia.item.ATTooltipBlockItem;
import com.hollingsworth.arsnouveau.setup.registry.BlockRegistry;
import com.leclowndu93150.thaumaturge.api.golems.GolemTrait;
import com.leclowndu93150.thaumaturge.api.golems.accessory.GolemAccessories;
import com.leclowndu93150.thaumaturge.api.golems.accessory.GolemAccessory;
import com.leclowndu93150.thaumaturge.api.golems.parts.GolemMaterial;
import com.leclowndu93150.thaumaturge.api.golems.seals.SealType;
import com.leclowndu93150.thaumaturge.content.golem.ItemSealPlacer;
import com.leclowndu93150.thaumaturge.registry.TTBlocks;
import com.leclowndu93150.thaumaturge.registry.TTItems;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.ColorRGBA;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.MobCategory;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.ColoredFallingBlock;
import net.minecraft.world.level.block.SoundType;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.material.MapColor;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.event.BuildCreativeModeTabContentsEvent;
import net.neoforged.neoforge.registries.DeferredBlock;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredItem;
import net.neoforged.neoforge.registries.DeferredRegister;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.function.Supplier;

/**
 * Registrations for the 0.3 Critters x Golems content.
 */
public final class ATCritters {
    public static final DeferredRegister.Blocks BLOCKS = DeferredRegister.createBlocks(ArsThaumaturgia.MODID);
    public static final DeferredRegister.Items ITEMS = DeferredRegister.createItems(ArsThaumaturgia.MODID);
    public static final DeferredRegister<BlockEntityType<?>> BLOCK_ENTITIES = DeferredRegister.create(Registries.BLOCK_ENTITY_TYPE, ArsThaumaturgia.MODID);
    public static final DeferredRegister<EntityType<?>> ENTITIES = DeferredRegister.create(Registries.ENTITY_TYPE, ArsThaumaturgia.MODID);
    public static final DeferredRegister<GolemTrait> GOLEM_TRAITS = DeferredRegister.create(GolemTrait.REGISTRY_KEY, ArsThaumaturgia.MODID);
    public static final DeferredRegister<GolemMaterial> GOLEM_MATERIALS = DeferredRegister.create(GolemMaterial.REGISTRY_KEY, ArsThaumaturgia.MODID);
    public static final DeferredRegister<com.leclowndu93150.thaumaturge.api.golems.parts.GolemAddon> GOLEM_ADDONS =
            DeferredRegister.create(com.leclowndu93150.thaumaturge.api.golems.parts.GolemAddon.REGISTRY_KEY, ArsThaumaturgia.MODID);
    public static final DeferredRegister<SealType> SEALS = DeferredRegister.create(SealType.REGISTRY_KEY, ArsThaumaturgia.MODID);

    private static final List<DeferredItem<? extends Item>> TAB_ITEMS = new ArrayList<>();

    // Every group here leaves unbound holders when switched off.

    private static <R, T extends R> DeferredHolder<R, T> gated(ATFeatures feature, DeferredRegister<R> register, String name, Supplier<T> factory) {
        return feature.on() ? register.register(name, factory) : DeferredHolder.create(register.getRegistryKey(), ArsThaumaturgia.id(name));
    }

    private static <I extends Item> DeferredItem<I> gatedItem(ATFeatures feature, String name, Supplier<I> factory) {
        return feature.on() ? ITEMS.register(name, factory) : DeferredItem.createItem(ArsThaumaturgia.id(name));
    }

    private static <B extends Block> DeferredBlock<B> critterBlock(String name, Supplier<B> factory) {
        return ATFeatures.CRITTERS.on() ? BLOCKS.register(name, factory) : DeferredBlock.createBlock(ArsThaumaturgia.id(name));
    }

    private static <I extends Item> DeferredItem<I> critterItem(String name, Supplier<I> factory) {
        return ATFeatures.CRITTERS.on() ? ITEMS.register(name, factory) : DeferredItem.createItem(ArsThaumaturgia.id(name));
    }

    private static <T extends EntityType<?>> DeferredHolder<EntityType<?>, T> familiar(String name, Supplier<T> factory) {
        return ATFeatures.FAMILIARS.on() ? ENTITIES.register(name, factory) : DeferredHolder.create(Registries.ENTITY_TYPE, ArsThaumaturgia.id(name));
    }

    // Budding Vis crystals
    public static final DeferredBlock<PraecantatioClusterBlock> PRAECANTATIO_CLUSTER = critterBlock("praecantatio_crystal_cluster",
            () -> new PraecantatioClusterBlock(BlockBehaviour.Properties.of().mapColor(MapColor.COLOR_PURPLE).strength(0.25f)
                    .sound(SoundType.AMETHYST_CLUSTER).noOcclusion().lightLevel(s -> 4).pushReaction(net.minecraft.world.level.material.PushReaction.DESTROY)));
    public static final Map<String, DeferredBlock<BuddingVisCrystalBlock>> BUDDING = new LinkedHashMap<>();

    static {
        budding("aer", TTBlocks.CRYSTAL_AER);
        budding("ignis", TTBlocks.CRYSTAL_IGNIS);
        budding("aqua", TTBlocks.CRYSTAL_AQUA);
        budding("terra", TTBlocks.CRYSTAL_TERRA);
        budding("ordo", TTBlocks.CRYSTAL_ORDO);
        budding("perditio", TTBlocks.CRYSTAL_PERDITIO);
        budding("praecantatio", PRAECANTATIO_CLUSTER);
    }

    private static void budding(String aspect, Supplier<? extends Block> cluster) {
        String name = "budding_" + aspect + "_crystal";
        DeferredBlock<BuddingVisCrystalBlock> block = critterBlock(name, () -> new BuddingVisCrystalBlock(
                BlockBehaviour.Properties.ofFullCopy(Blocks.BUDDING_AMETHYST).randomTicks(), cluster));
        BUDDING.put(aspect, block);
        TAB_ITEMS.add(critterItem(name, () -> new ATTooltipBlockItem(block.get(), new Item.Properties(), "tooltip.ars_thaumaturgia.budding_crystal")));
    }

    public static final DeferredItem<BlockItem> PRAECANTATIO_CLUSTER_ITEM = tab(critterItem("praecantatio_crystal_cluster",
            () -> new BlockItem(PRAECANTATIO_CLUSTER.get(), new Item.Properties())));

    // Alakarkinos sifting blocks
    public static final DeferredBlock<ColoredFallingBlock> AMBER_BEARING_SAND = critterBlock("amber_bearing_sand",
            () -> new ColoredFallingBlock(new ColorRGBA(0xD9A441), BlockBehaviour.Properties.ofFullCopy(Blocks.SAND)));
    public static final DeferredBlock<ColoredFallingBlock> ELDRITCH_GRAVEL = critterBlock("eldritch_gravel",
            () -> new ColoredFallingBlock(new ColorRGBA(0x3B2F4A), BlockBehaviour.Properties.ofFullCopy(Blocks.GRAVEL)));
    public static final DeferredBlock<ColoredFallingBlock> ANCIENT_DUST = critterBlock("ancient_dust",
            () -> new ColoredFallingBlock(new ColorRGBA(0xBFB49A), BlockBehaviour.Properties.ofFullCopy(Blocks.SAND)));
    public static final DeferredItem<Item> AMBER_BEARING_SAND_ITEM = tab(critterItem("amber_bearing_sand",
            () -> new ATTooltipBlockItem(AMBER_BEARING_SAND.get(), new Item.Properties(), "tooltip.ars_thaumaturgia.sifting_block")));
    public static final DeferredItem<Item> ELDRITCH_GRAVEL_ITEM = tab(critterItem("eldritch_gravel",
            () -> new ATTooltipBlockItem(ELDRITCH_GRAVEL.get(), new Item.Properties(), "tooltip.ars_thaumaturgia.sifting_block")));
    public static final DeferredItem<Item> ANCIENT_DUST_ITEM = tab(critterItem("ancient_dust",
            () -> new ATTooltipBlockItem(ANCIENT_DUST.get(), new Item.Properties(), "tooltip.ars_thaumaturgia.sifting_block")));

    // Wixie Crucible Cap
    public static final DeferredBlock<WixieCrucibleCapBlock> WIXIE_CRUCIBLE_CAP = critterBlock("wixie_crucible_cap",
            () -> new WixieCrucibleCapBlock(BlockBehaviour.Properties.of().mapColor(MapColor.WOOD).strength(1.5f).sound(SoundType.WOOD).noOcclusion()));
    public static final DeferredItem<Item> WIXIE_CRUCIBLE_CAP_ITEM = tab(critterItem("wixie_crucible_cap",
            () -> new ATTooltipBlockItem(WIXIE_CRUCIBLE_CAP.get(), new Item.Properties(), "tooltip.ars_thaumaturgia.wixie_crucible_cap")));
    public static final Supplier<BlockEntityType<WixieCrucibleCapBlockEntity>> WIXIE_CRUCIBLE_CAP_BE = ATFeatures.CRITTERS.on()
            ? BLOCK_ENTITIES.register("wixie_crucible_cap", () -> BlockEntityType.Builder.of(WixieCrucibleCapBlockEntity::new, WIXIE_CRUCIBLE_CAP.get()).build(null))
            : DeferredHolder.create(Registries.BLOCK_ENTITY_TYPE, ArsThaumaturgia.id("wixie_crucible_cap"));

    // Golems
    public static final DeferredHolder<GolemTrait, GolemTrait> SOURCE_FED = gated(ATFeatures.GOLEMS, GOLEM_TRAITS, "source_fed",
            () -> new GolemTrait(ArsThaumaturgia.id("textures/misc/golem/tag_source_fed.png"), null));
    public static final ResourceLocation SOURCEWOOD_RESEARCH = ArsThaumaturgia.id("sourcewood_golems");
    public static final DeferredHolder<GolemMaterial, GolemMaterial> SOURCEWOOD = gated(ATFeatures.GOLEMS, GOLEM_MATERIALS, "sourcewood",
            () -> new GolemMaterial(List.of(SOURCEWOOD_RESEARCH),
                    ResourceLocation.fromNamespaceAndPath("ars_nouveau", "textures/block/archwood_planks.png"),
                    0x8A5FC2, 8, 1, 2,
                    () -> new ItemStack(BlockRegistry.ARCHWOOD_PLANK.get()),
                    () -> new ItemStack(TTItems.MECHANISM_SIMPLE.get()),
                    List.of(SOURCE_FED)));

    // Archwood and Sourcestone golems
    public static final DeferredHolder<GolemTrait, GolemTrait> TIDEBOUND = gated(ATFeatures.GOLEMS, GOLEM_TRAITS, "tidebound",
            () -> new GolemTrait(ArsThaumaturgia.id("textures/misc/golem/tag_tidebound.png"), null));
    public static final DeferredHolder<GolemTrait, GolemTrait> VERDANT = gated(ATFeatures.GOLEMS, GOLEM_TRAITS, "verdant",
            () -> new GolemTrait(ArsThaumaturgia.id("textures/misc/golem/tag_verdant.png"), null));
    public static final DeferredHolder<GolemTrait, GolemTrait> GUSTING = gated(ATFeatures.GOLEMS, GOLEM_TRAITS, "gusting",
            () -> new GolemTrait(ArsThaumaturgia.id("textures/misc/golem/tag_gusting.png"), null));
    public static final DeferredHolder<GolemTrait, GolemTrait> ELEMENTAL = gated(ATFeatures.GOLEMS, GOLEM_TRAITS, "elemental",
            () -> new GolemTrait(ArsThaumaturgia.id("textures/misc/golem/tag_elemental.png"), null));
    public static final DeferredHolder<GolemTrait, GolemTrait> BULWARK = gated(ATFeatures.GOLEMS, GOLEM_TRAITS, "bulwark",
            () -> new GolemTrait(ArsThaumaturgia.id("textures/misc/golem/tag_bulwark.png"), null));
    public static final DeferredHolder<GolemTrait, GolemTrait> KILN_KEEPER = gated(ATFeatures.GOLEMS, GOLEM_TRAITS, "kiln_keeper",
            () -> new GolemTrait(ArsThaumaturgia.id("textures/misc/golem/tag_kiln_keeper.png"), null));
    public static final ResourceLocation ARCHWOOD_GOLEMS_RESEARCH = ArsThaumaturgia.id("archwood_golems");
    public static final DeferredHolder<GolemMaterial, GolemMaterial> BLAZING_ARCHWOOD = archwood("blazing_archwood", "red_archwood_log", 0xC8432B,
            () -> new ItemStack(BlockRegistry.BLAZING_LOG.get()), List.of(com.leclowndu93150.thaumaturge.registry.TTGolemTraits.FIREPROOF, KILN_KEEPER, ELEMENTAL));
    public static final DeferredHolder<GolemMaterial, GolemMaterial> CASCADING_ARCHWOOD = archwood("cascading_archwood", "blue_archwood_log", 0x3C6FD1,
            () -> new ItemStack(BlockRegistry.CASCADING_LOG.get()), List.of(TIDEBOUND, ELEMENTAL));
    public static final DeferredHolder<GolemMaterial, GolemMaterial> FLOURISHING_ARCHWOOD = archwood("flourishing_archwood", "green_archwood_log", 0x4E9A3A,
            () -> new ItemStack(BlockRegistry.FLOURISHING_LOG.get()), List.of(VERDANT, ELEMENTAL));
    public static final DeferredHolder<GolemMaterial, GolemMaterial> VEXING_ARCHWOOD = archwood("vexing_archwood", "purple_archwood_log", 0x8C4FC4,
            () -> new ItemStack(BlockRegistry.VEXING_LOG.get()), List.of(com.leclowndu93150.thaumaturge.registry.TTGolemTraits.LIGHT, GUSTING, ELEMENTAL));
    public static final DeferredHolder<GolemMaterial, GolemMaterial> SOURCESTONE = gated(ATFeatures.GOLEMS, GOLEM_MATERIALS, "sourcestone",
            () -> new GolemMaterial(List.of(ARCHWOOD_GOLEMS_RESEARCH),
                    ResourceLocation.fromNamespaceAndPath("ars_nouveau", "textures/block/sourcestone_large_bricks.png"),
                    0xB48BD6, 28, 12, 3,
                    () -> new ItemStack(net.minecraft.core.registries.BuiltInRegistries.ITEM.get(ResourceLocation.fromNamespaceAndPath("ars_nouveau", "sourcestone"))),
                    () -> new ItemStack(TTItems.MECHANISM_COMPLEX.get()),
                    List.of(com.leclowndu93150.thaumaturge.registry.TTGolemTraits.HEAVY, com.leclowndu93150.thaumaturge.registry.TTGolemTraits.ARMORED, BULWARK)));

    private static DeferredHolder<GolemMaterial, GolemMaterial> archwood(String name, String log, int color, Supplier<ItemStack> base,
                                                                        List<net.minecraft.core.Holder<GolemTrait>> traits) {
        return gated(ATFeatures.GOLEMS, GOLEM_MATERIALS, name, () -> new GolemMaterial(List.of(ARCHWOOD_GOLEMS_RESEARCH),
                ResourceLocation.fromNamespaceAndPath("ars_nouveau", "textures/block/" + log + ".png"),
                color, 12, 3, 2, base, () -> new ItemStack(TTItems.MECHANISM_SIMPLE.get()), traits));
    }

    // Reagent Core golem addon: feeds augments to Ars Ritual Braziers from nearby chests
    public static final DeferredHolder<com.leclowndu93150.thaumaturge.api.golems.parts.GolemAddon, com.leclowndu93150.thaumaturge.api.golems.parts.GolemAddon> REAGENT_CORE =
            gated(ATFeatures.GOLEMS, GOLEM_ADDONS, "reagent_core", () -> new com.leclowndu93150.thaumaturge.api.golems.parts.GolemAddon(
                    List.of(SOURCEWOOD_RESEARCH), ArsThaumaturgia.id("textures/misc/golem/addon_reagent_core.png"),
                    new com.leclowndu93150.thaumaturge.api.golems.parts.GolemPartModel(ArsThaumaturgia.id("models/mesh/golem_reagent_core.ttmesh"),
                            ArsThaumaturgia.id("textures/block/brass_filigree.png"),
                            com.leclowndu93150.thaumaturge.api.golems.parts.GolemPartModel.AttachPoint.BODY),
                    List.of(com.leclowndu93150.thaumaturge.api.golems.parts.GolemComponent.of(
                                    () -> new ItemStack(net.minecraft.core.registries.BuiltInRegistries.ITEM.get(ResourceLocation.fromNamespaceAndPath("ars_nouveau", "source_gem")), 2)),
                            com.leclowndu93150.thaumaturge.api.golems.parts.GolemComponent.of(() -> new ItemStack(net.minecraft.world.item.Items.GLASS_BOTTLE)),
                            com.leclowndu93150.thaumaturge.api.golems.parts.GolemComponent.mechanism()),
                    com.arsthaumaturgia.critter.ReagentCoreAbility.INSTANCE, List.of()));

    public static final DeferredItem<ItemSealPlacer> SEAL_SOURCE_FERRY = tab(gatedItem(ATFeatures.GOLEM_SEALS, "seal_source_ferry",
            () -> new ItemSealPlacer(ArsThaumaturgia.id("source_ferry"), new Item.Properties())));
    public static final DeferredHolder<SealType, SealType> SOURCE_FERRY = gated(ATFeatures.GOLEM_SEALS, SEALS, "source_ferry",
            () -> SealType.builder(SourceFerrySealBehavior::new).area().placer(SEAL_SOURCE_FERRY).build());
    public static final DeferredItem<ItemSealPlacer> SEAL_RITUAL = tab(gatedItem(ATFeatures.GOLEM_SEALS, "seal_ritual",
            () -> new ItemSealPlacer(ArsThaumaturgia.id("ritual"), new Item.Properties())));
    public static final DeferredHolder<SealType, SealType> RITUAL = gated(ATFeatures.GOLEM_SEALS, SEALS, "ritual",
            () -> SealType.builder(com.arsthaumaturgia.critter.RitualSealBehavior::new)
                    .persistent(com.arsthaumaturgia.critter.RitualSealBehavior.CODEC, com.arsthaumaturgia.critter.RitualSealBehavior.class)
                    .filter(1, com.leclowndu93150.thaumaturge.api.golems.seals.SealFilterMode.PLAIN)
                    .area().placer(SEAL_RITUAL).build());

    public static final ResourceLocation MAGE_HAT_ID = ArsThaumaturgia.id("mage_hat");
    public static final ResourceLocation DRYGMY_MASK_ID = ArsThaumaturgia.id("drygmy_mask");
    public static final GolemAccessory MAGE_HAT = new GolemAccessory(MAGE_HAT_ID, GolemAccessory.Group.HAT, 0, 1.25f, 1.0f, 1.0f, 0, false);
    public static final GolemAccessory DRYGMY_MASK = new GolemAccessory(DRYGMY_MASK_ID, GolemAccessory.Group.EYES, 0, 1.0f, 1.0f, 1.0f, 2, true);
    public static final DeferredItem<Item> GOLEM_MAGE_HAT = tab(gatedItem(ATFeatures.GOLEMS, "golem_mage_hat", () -> new Item(new Item.Properties().stacksTo(16))));
    public static final DeferredItem<Item> GOLEM_DRYGMY_MASK = tab(gatedItem(ATFeatures.GOLEMS, "golem_drygmy_mask", () -> new Item(new Item.Properties().stacksTo(16))));

    // Wisp familiar
    public static final DeferredHolder<EntityType<?>, EntityType<FamiliarWisp>> FAMILIAR_WISP = familiar("familiar_wisp",
            () -> EntityType.Builder.<FamiliarWisp>of(FamiliarWisp::new, MobCategory.CREATURE).sized(0.5f, 0.6f).clientTrackingRange(10)
                    .build(ArsThaumaturgia.id("familiar_wisp").toString()));
    public static final DeferredHolder<EntityType<?>, EntityType<com.arsthaumaturgia.critter.FamiliarPech>> FAMILIAR_PECH = familiar("familiar_pech",
            () -> EntityType.Builder.<com.arsthaumaturgia.critter.FamiliarPech>of(com.arsthaumaturgia.critter.FamiliarPech::new, MobCategory.CREATURE).sized(0.5f, 0.7f).clientTrackingRange(10)
                    .build(ArsThaumaturgia.id("familiar_pech").toString()));

    // Sourcestone Bulwark: standalone guardian set down from its item
    public static final DeferredHolder<EntityType<?>, EntityType<com.arsthaumaturgia.critter.SourcestoneBulwark>> SOURCESTONE_BULWARK = gated(ATFeatures.BULWARK, ENTITIES, "sourcestone_bulwark",
            () -> EntityType.Builder.<com.arsthaumaturgia.critter.SourcestoneBulwark>of(com.arsthaumaturgia.critter.SourcestoneBulwark::new, MobCategory.MISC)
                    .sized(1.4f, 2.55f).clientTrackingRange(10).build(ArsThaumaturgia.id("sourcestone_bulwark").toString()));
    public static final DeferredItem<com.arsthaumaturgia.critter.SourcestoneBulwarkItem> SOURCESTONE_BULWARK_ITEM = tab(gatedItem(ATFeatures.BULWARK, "sourcestone_bulwark",
            () -> new com.arsthaumaturgia.critter.SourcestoneBulwarkItem(new Item.Properties().stacksTo(1))));

    private ATCritters() {}

    private static <T extends Item> DeferredItem<T> tab(DeferredItem<T> item) {
        TAB_ITEMS.add(item);
        return item;
    }

    public static void register(IEventBus modBus) {
        BLOCKS.register(modBus);
        ITEMS.register(modBus);
        BLOCK_ENTITIES.register(modBus);
        ENTITIES.register(modBus);
        GOLEM_TRAITS.register(modBus);
        GOLEM_MATERIALS.register(modBus);
        GOLEM_ADDONS.register(modBus);
        SEALS.register(modBus);
        modBus.addListener(ATCritters::fillTab);
    }

    /** Golem accessories have their own registry map in Thaumaturge. Called from common setup. */
    public static void registerAccessories() {
        for (GolemAccessory accessory : new GolemAccessory[] {MAGE_HAT, DRYGMY_MASK}) {
            if (GolemAccessories.get(accessory.id()) == null) GolemAccessories.register(accessory);
        }
    }

    private static void fillTab(BuildCreativeModeTabContentsEvent event) {
        if (event.getTabKey() == ATRegistry.CREATIVE_TAB.getKey()) {
            for (DeferredItem<? extends Item> item : TAB_ITEMS) {
                if (item.isBound()) event.accept(item.get());
            }
        }
    }
}
