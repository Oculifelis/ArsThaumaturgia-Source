package com.arsthaumaturgia.registry;

import com.arsthaumaturgia.ArsThaumaturgia;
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
    public static final DeferredRegister<SealType> SEALS = DeferredRegister.create(SealType.REGISTRY_KEY, ArsThaumaturgia.MODID);

    private static final List<DeferredItem<? extends Item>> TAB_ITEMS = new ArrayList<>();

    // Budding Vis crystals
    public static final DeferredBlock<PraecantatioClusterBlock> PRAECANTATIO_CLUSTER = BLOCKS.register("praecantatio_crystal_cluster",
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
        DeferredBlock<BuddingVisCrystalBlock> block = BLOCKS.register(name, () -> new BuddingVisCrystalBlock(
                BlockBehaviour.Properties.ofFullCopy(Blocks.BUDDING_AMETHYST).randomTicks(), cluster));
        BUDDING.put(aspect, block);
        TAB_ITEMS.add(ITEMS.register(name, () -> new ATTooltipBlockItem(block.get(), new Item.Properties(), "tooltip.ars_thaumaturgia.budding_crystal")));
    }

    public static final DeferredItem<BlockItem> PRAECANTATIO_CLUSTER_ITEM = tab(ITEMS.registerSimpleBlockItem(PRAECANTATIO_CLUSTER));

    // Alakarkinos sifting blocks
    public static final DeferredBlock<ColoredFallingBlock> AMBER_BEARING_SAND = BLOCKS.register("amber_bearing_sand",
            () -> new ColoredFallingBlock(new ColorRGBA(0xD9A441), BlockBehaviour.Properties.ofFullCopy(Blocks.SAND)));
    public static final DeferredBlock<ColoredFallingBlock> ELDRITCH_GRAVEL = BLOCKS.register("eldritch_gravel",
            () -> new ColoredFallingBlock(new ColorRGBA(0x3B2F4A), BlockBehaviour.Properties.ofFullCopy(Blocks.GRAVEL)));
    public static final DeferredBlock<ColoredFallingBlock> ANCIENT_DUST = BLOCKS.register("ancient_dust",
            () -> new ColoredFallingBlock(new ColorRGBA(0xBFB49A), BlockBehaviour.Properties.ofFullCopy(Blocks.SAND)));
    public static final DeferredItem<Item> AMBER_BEARING_SAND_ITEM = tab(ITEMS.register("amber_bearing_sand",
            () -> new ATTooltipBlockItem(AMBER_BEARING_SAND.get(), new Item.Properties(), "tooltip.ars_thaumaturgia.sifting_block")));
    public static final DeferredItem<Item> ELDRITCH_GRAVEL_ITEM = tab(ITEMS.register("eldritch_gravel",
            () -> new ATTooltipBlockItem(ELDRITCH_GRAVEL.get(), new Item.Properties(), "tooltip.ars_thaumaturgia.sifting_block")));
    public static final DeferredItem<Item> ANCIENT_DUST_ITEM = tab(ITEMS.register("ancient_dust",
            () -> new ATTooltipBlockItem(ANCIENT_DUST.get(), new Item.Properties(), "tooltip.ars_thaumaturgia.sifting_block")));

    // Wixie Crucible Cap
    public static final DeferredBlock<WixieCrucibleCapBlock> WIXIE_CRUCIBLE_CAP = BLOCKS.register("wixie_crucible_cap",
            () -> new WixieCrucibleCapBlock(BlockBehaviour.Properties.of().mapColor(MapColor.WOOD).strength(1.5f).sound(SoundType.WOOD).noOcclusion()));
    public static final DeferredItem<Item> WIXIE_CRUCIBLE_CAP_ITEM = tab(ITEMS.register("wixie_crucible_cap",
            () -> new ATTooltipBlockItem(WIXIE_CRUCIBLE_CAP.get(), new Item.Properties(), "tooltip.ars_thaumaturgia.wixie_crucible_cap")));
    public static final Supplier<BlockEntityType<WixieCrucibleCapBlockEntity>> WIXIE_CRUCIBLE_CAP_BE = BLOCK_ENTITIES.register("wixie_crucible_cap",
            () -> BlockEntityType.Builder.of(WixieCrucibleCapBlockEntity::new, WIXIE_CRUCIBLE_CAP.get()).build(null));

    // Golems
    public static final DeferredHolder<GolemTrait, GolemTrait> SOURCE_FED = GOLEM_TRAITS.register("source_fed",
            () -> new GolemTrait(ArsThaumaturgia.id("textures/misc/golem/tag_source_fed.png"), null));
    public static final ResourceLocation SOURCEWOOD_RESEARCH = ArsThaumaturgia.id("sourcewood_golems");
    public static final DeferredHolder<GolemMaterial, GolemMaterial> SOURCEWOOD = GOLEM_MATERIALS.register("sourcewood",
            () -> new GolemMaterial(List.of(SOURCEWOOD_RESEARCH),
                    ResourceLocation.fromNamespaceAndPath("ars_nouveau", "textures/block/archwood_planks.png"),
                    0x8A5FC2, 8, 1, 2,
                    () -> new ItemStack(BlockRegistry.ARCHWOOD_PLANK.get()),
                    () -> new ItemStack(TTItems.MECHANISM_SIMPLE.get()),
                    List.of(SOURCE_FED)));

    public static final DeferredItem<ItemSealPlacer> SEAL_SOURCE_FERRY = tab(ITEMS.register("seal_source_ferry",
            () -> new ItemSealPlacer(ArsThaumaturgia.id("source_ferry"), new Item.Properties())));
    public static final DeferredHolder<SealType, SealType> SOURCE_FERRY = SEALS.register("source_ferry",
            () -> SealType.builder(SourceFerrySealBehavior::new).area().placer(SEAL_SOURCE_FERRY).build());

    public static final ResourceLocation MAGE_HAT_ID = ArsThaumaturgia.id("mage_hat");
    public static final ResourceLocation DRYGMY_MASK_ID = ArsThaumaturgia.id("drygmy_mask");
    public static final GolemAccessory MAGE_HAT = new GolemAccessory(MAGE_HAT_ID, GolemAccessory.Group.HAT, 0, 1.25f, 1.0f, 1.5f, 0, false);
    public static final GolemAccessory DRYGMY_MASK = new GolemAccessory(DRYGMY_MASK_ID, GolemAccessory.Group.EYES, 0, 1.0f, 1.0f, 1.0f, 2, true);
    public static final DeferredItem<Item> GOLEM_MAGE_HAT = tab(ITEMS.register("golem_mage_hat", () -> new Item(new Item.Properties().stacksTo(16))));
    public static final DeferredItem<Item> GOLEM_DRYGMY_MASK = tab(ITEMS.register("golem_drygmy_mask", () -> new Item(new Item.Properties().stacksTo(16))));

    // Wisp familiar
    public static final DeferredHolder<EntityType<?>, EntityType<FamiliarWisp>> FAMILIAR_WISP = ENTITIES.register("familiar_wisp",
            () -> EntityType.Builder.<FamiliarWisp>of(FamiliarWisp::new, MobCategory.CREATURE).sized(0.5f, 0.6f).clientTrackingRange(10)
                    .build(ArsThaumaturgia.id("familiar_wisp").toString()));
    public static final DeferredHolder<EntityType<?>, EntityType<com.arsthaumaturgia.critter.FamiliarPech>> FAMILIAR_PECH = ENTITIES.register("familiar_pech",
            () -> EntityType.Builder.<com.arsthaumaturgia.critter.FamiliarPech>of(com.arsthaumaturgia.critter.FamiliarPech::new, MobCategory.CREATURE).sized(0.5f, 0.7f).clientTrackingRange(10)
                    .build(ArsThaumaturgia.id("familiar_pech").toString()));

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
        SEALS.register(modBus);
        modBus.addListener(ATCritters::fillTab);
    }

    /** Golem accessories have their own registry map in Thaumaturge. Called from common setup. */
    public static void registerAccessories() {
        GolemAccessories.register(MAGE_HAT);
        GolemAccessories.register(DRYGMY_MASK);
    }

    private static void fillTab(BuildCreativeModeTabContentsEvent event) {
        if (event.getTabKey() == ATRegistry.CREATIVE_TAB.getKey()) {
            for (DeferredItem<? extends Item> item : TAB_ITEMS) event.accept(item.get());
        }
    }
}
