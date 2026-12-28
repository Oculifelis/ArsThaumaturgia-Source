package com.arsthaumaturgia.compat.bases;

import com.arsthaumaturgia.ArsThaumaturgia;
import com.arsthaumaturgia.registry.ATRegistry;
import com.arsthaumaturgia.wand.ArchwoodWandUpdate;
import com.hollingsworth.arsnouveau.setup.registry.CapabilityRegistry;
import com.leclowndu93150.thaumaturge.api.aspect.TTAspects;
import com.leclowndu93150.thaumaturge.api.wands.WandCap;
import com.leclowndu93150.thaumaturge.api.wands.WandRod;
import com.thaumaturgicbases.TBComponents;
import com.thaumaturgicbases.item.CastingBraceletItem;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.SoundType;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.loading.FMLEnvironment;
import net.neoforged.neoforge.capabilities.RegisterCapabilitiesEvent;
import net.neoforged.neoforge.event.BuildCreativeModeTabContentsEvent;
import net.neoforged.neoforge.registries.DeferredBlock;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredItem;
import net.neoforged.neoforge.registries.DeferredRegister;

/** Content that needs Thaumic Bases. Only class-loaded when Thaumic Bases is installed. */
public final class BasesCompat {
    private static final String ID = ArsThaumaturgia.MODID;
    public static final DeferredRegister.Blocks BLOCKS = DeferredRegister.createBlocks(ID);
    public static final DeferredRegister.Items ITEMS = DeferredRegister.createItems(ID);
    public static final DeferredRegister<BlockEntityType<?>> BES = DeferredRegister.create(Registries.BLOCK_ENTITY_TYPE, ID);
    public static final DeferredRegister<WandRod> RODS = DeferredRegister.create(WandRod.REGISTRY_KEY, ID);
    public static final DeferredRegister<WandCap> CAPS = DeferredRegister.create(WandCap.REGISTRY_KEY, ID);

    public static final DeferredBlock<ThauminiteJarBlock> THAUMINITE_JAR = BLOCKS.register("thauminite_source_jar",
            () -> new ThauminiteJarBlock(BlockBehaviour.Properties.of().strength(2.0f, 6.0f).sound(SoundType.GLASS).noOcclusion()));
    public static final DeferredBlock<ThauminiteRelayBlock> THAUMINITE_RELAY = BLOCKS.register("thauminite_relay",
            () -> new ThauminiteRelayBlock(BlockBehaviour.Properties.of().strength(2.0f, 6.0f).sound(SoundType.METAL).noOcclusion()));
    public static final DeferredBlock<ThauminiteTurretBlock> THAUMINITE_TURRET = BLOCKS.register("thauminite_spell_turret",
            () -> new ThauminiteTurretBlock(BlockBehaviour.Properties.of().strength(2.0f, 6.0f).sound(SoundType.STONE).noOcclusion()));

    @SuppressWarnings("DataFlowIssue")
    public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<ThauminiteSourceJarTile>> THAUMINITE_JAR_BE = BES.register(
            "thauminite_source_jar", () -> BlockEntityType.Builder.of(ThauminiteSourceJarTile::new, THAUMINITE_JAR.get()).build(null));
    @SuppressWarnings("DataFlowIssue")
    public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<ThauminiteRelayTile>> THAUMINITE_RELAY_BE = BES.register(
            "thauminite_relay", () -> BlockEntityType.Builder.of(ThauminiteRelayTile::new, THAUMINITE_RELAY.get()).build(null));
    @SuppressWarnings("DataFlowIssue")
    public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<ThauminiteTurretTile>> THAUMINITE_TURRET_BE = BES.register(
            "thauminite_spell_turret", () -> BlockEntityType.Builder.of(ThauminiteTurretTile::new, THAUMINITE_TURRET.get()).build(null));

    public static final DeferredItem<BlockItem> THAUMINITE_JAR_ITEM = ITEMS.registerSimpleBlockItem(THAUMINITE_JAR);
    public static final DeferredItem<Item> THAUMINITE_RELAY_ITEM = ITEMS.register("thauminite_relay",
            () -> BasesItems.geoBlockItem(THAUMINITE_RELAY.get(), "relay"));
    public static final DeferredItem<Item> THAUMINITE_TURRET_ITEM = ITEMS.register("thauminite_spell_turret",
            () -> BasesItems.geoBlockItem(THAUMINITE_TURRET.get(), "turret"));

    /** Bracelet parts: the Source Gem cap at the bracelet discount and a small rod that refills from Mana. */
    public static final DeferredHolder<WandCap, WandCap> BRACELET_CAP = CAPS.register("bracelet_source_gem", () -> {
        WandCap base = ATRegistry.sourceGemCap();
        java.util.Map<net.minecraft.resources.ResourceKey<com.leclowndu93150.thaumaturge.api.aspect.IAspect>, Float> costs = new java.util.LinkedHashMap<>();
        for (var a : java.util.List.of(TTAspects.AER, TTAspects.IGNIS, TTAspects.AQUA, TTAspects.TERRA, TTAspects.ORDO, TTAspects.PERDITIO)) {
            costs.put(a, base.costModifier(a) / 1.5f);
        }
        return new WandCap(base.baseCostModifier() / 1.5f, costs, base.craftCost(), base.texture());
    });
    public static final DeferredHolder<WandRod, WandRod> BRACELET_ROD = RODS.register("bracelet_source_gem",
            () -> new WandRod(25, 0, ArsThaumaturgia.id("textures/models/wand_rod_sourcewood.png"),
                    ArchwoodWandUpdate.allPrimals(40), false, false, false));
    public static final DeferredItem<SourceGemBraceletItem> SOURCE_GEM_BRACELET = ITEMS.register("source_gem_casting_bracelet",
            () -> new SourceGemBraceletItem(new Item.Properties().stacksTo(1)));

    private BasesCompat() {}

    public static void init(IEventBus modBus) {
        BLOCKS.register(modBus);
        ITEMS.register(modBus);
        BES.register(modBus);
        CAPS.register(modBus);
        RODS.register(modBus);
        BasesGuns.init(modBus);
        modBus.addListener(BasesCompat::capabilities);
        modBus.addListener(BasesCompat::tab);
        if (FMLEnvironment.dist.isClient()) BasesClient.init(modBus);
    }

    private static void capabilities(RegisterCapabilitiesEvent event) {
        event.registerBlockEntity(CapabilityRegistry.SOURCE_CAPABILITY, THAUMINITE_JAR_BE.get(), (be, dir) -> be.getSourceStorage());
        event.registerBlockEntity(CapabilityRegistry.SOURCE_CAPABILITY, THAUMINITE_RELAY_BE.get(), (be, dir) -> be.getSourceStorage());
    }

    private static void tab(BuildCreativeModeTabContentsEvent event) {
        if (event.getTab() != ATRegistry.CREATIVE_TAB.get()) return;
        event.accept(THAUMINITE_JAR_ITEM.get());
        event.accept(THAUMINITE_RELAY_ITEM.get());
        event.accept(THAUMINITE_TURRET_ITEM.get());
        if (com.arsthaumaturgia.config.ATFeatures.WAND_PARTS.on()) event.accept(braceletStack());
        event.accept(sourcebloomFocus());
        BasesGuns.tab(event);
    }

    public static ItemStack braceletStack() {
        return CastingBraceletItem.of(SOURCE_GEM_BRACELET.get(), BRACELET_CAP.get(), BRACELET_ROD.get());
    }

    public static ItemStack sourcebloomFocus() {
        ItemStack stack = new ItemStack(com.thaumaturgicbases.node.TBNodes.NODE_FOCUS.get());
        stack.set(TBComponents.NODE_FOCUS.get(), ArsThaumaturgia.id("sourcebloom"));
        return stack;
    }

    public static ResourceLocation focusId(ItemStack stack) {
        return stack.get(TBComponents.NODE_FOCUS.get());
    }

}
