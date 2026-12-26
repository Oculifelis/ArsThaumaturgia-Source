package com.arsthaumaturgia.registry;

import net.minecraft.network.codec.ByteBufCodecs;
import com.mojang.serialization.Codec;
import com.arsthaumaturgia.ArsThaumaturgia;
import com.arsthaumaturgia.config.ATFeatures;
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
    public static final DeferredRegister<net.minecraft.world.item.ArmorMaterial> ARMOR_MATERIALS =
            DeferredRegister.create(Registries.ARMOR_MATERIAL, ArsThaumaturgia.MODID);
    public static final DeferredRegister.DataComponents DATA_COMPONENTS = DeferredRegister.createDataComponents(Registries.DATA_COMPONENT_TYPE, ArsThaumaturgia.MODID);

    public static final DeferredRegister<SpellBehaviorType<?>> SPELL_BEHAVIORS =
            DeferredRegister.create(SpellBehaviorType.REGISTRY_KEY, ArsThaumaturgia.MODID);
    public static final DeferredRegister<WandRod> WAND_RODS =
            DeferredRegister.create(WandRod.REGISTRY_KEY, ArsThaumaturgia.MODID);
    public static final DeferredRegister<WandCap> WAND_CAPS =
            DeferredRegister.create(WandCap.REGISTRY_KEY, ArsThaumaturgia.MODID);

    // --- Feature-gated registration: a switched-off group leaves an unbound holder (isBound() is false) ---

    private static <B extends net.minecraft.world.level.block.Block> DeferredBlock<B> block(ATFeatures group, String name, Supplier<B> factory) {
        return group.on() ? BLOCKS.register(name, factory) : DeferredBlock.createBlock(ArsThaumaturgia.id(name));
    }

    private static <I extends Item> DeferredItem<I> item(ATFeatures group, String name, Supplier<I> factory) {
        return group.on() ? ITEMS.register(name, factory) : DeferredItem.createItem(ArsThaumaturgia.id(name));
    }

    private static <T extends BlockEntityType<?>> DeferredHolder<BlockEntityType<?>, T> blockEntity(ATFeatures group, String name, Supplier<T> factory) {
        return group.on() ? BLOCK_ENTITIES.register(name, factory) : DeferredHolder.create(Registries.BLOCK_ENTITY_TYPE, ArsThaumaturgia.id(name));
    }

    private static <T extends SpellBehaviorType<?>> DeferredHolder<SpellBehaviorType<?>, T> behavior(String name, Supplier<? extends T> factory) {
        return ATFeatures.FOCI.on() ? SPELL_BEHAVIORS.register(name, factory) : DeferredHolder.create(SpellBehaviorType.REGISTRY_KEY, ArsThaumaturgia.id(name));
    }

    private static DeferredHolder<WandRod, WandRod> rod(String name, Supplier<WandRod> factory) {
        return ATFeatures.WAND_PARTS.on() ? WAND_RODS.register(name, factory) : DeferredHolder.create(WandRod.REGISTRY_KEY, ArsThaumaturgia.id(name));
    }

    private static void accept(CreativeModeTab.Output output, DeferredItem<? extends Item> item) {
        if (item.isBound()) output.accept(item.get());
    }

    // --- Data Components ---

    public static final DeferredHolder<DataComponentType<?>, DataComponentType<Spell>> BOUND_ARS_SPELL =
            DATA_COMPONENTS.registerComponentType("bound_ars_spell", b -> b
                    .persistent(Spell.CODEC.codec())
                    .networkSynchronized(Spell.STREAM));

    /** Health of a picked up Sourcestone Bulwark, only on one that was hurt. */
    public static final DeferredHolder<DataComponentType<?>, DataComponentType<Float>> BULWARK_HEALTH =
            DATA_COMPONENTS.registerComponentType("bulwark_health", b -> b
                    .persistent(Codec.FLOAT)
                    .networkSynchronized(ByteBufCodecs.FLOAT));

    // --- Thaumaturge Spell Behavior Types ---

    public static final DeferredHolder<SpellBehaviorType<?>, SpellBehaviorType<ArsSpellBridgeBehavior>> BEHAVIOR_ARS_SPELL_BRIDGE =
            behavior("ars_spell_bridge", () -> new SpellBehaviorType<>(SpellPartKind.EFFECT, ArsSpellBridgeBehavior.CODEC));

    public static final DeferredHolder<SpellBehaviorType<?>, SpellBehaviorType<PrismRayBehavior>> BEHAVIOR_PRISM_RAY =
            behavior("prism_ray", () -> new SpellBehaviorType<>(SpellPartKind.DELIVERY, PrismRayBehavior.CODEC));

    public static final DeferredHolder<SpellBehaviorType<?>, SpellBehaviorType<SourceBloomBehavior>> BEHAVIOR_SOURCE_BLOOM =
            behavior("source_bloom", () -> new SpellBehaviorType<>(SpellPartKind.EFFECT, SourceBloomBehavior.CODEC));

    public static final DeferredHolder<SpellBehaviorType<?>, SpellBehaviorType<FeySnareBehavior>> BEHAVIOR_FEY_SNARE =
            behavior("fey_snare", () -> new SpellBehaviorType<>(SpellPartKind.EFFECT, FeySnareBehavior.CODEC));

    public static final DeferredHolder<SpellBehaviorType<?>, SpellBehaviorType<ManaChannelBehavior>> BEHAVIOR_MANA_CHANNEL =
            behavior("mana_channel", () -> new SpellBehaviorType<>(SpellPartKind.MODIFIER, ManaChannelBehavior.CODEC));

    public static final DeferredHolder<SpellBehaviorType<?>, SpellBehaviorType<com.arsthaumaturgia.spell.GlyphEchoBehavior>> BEHAVIOR_GLYPH_ECHO =
            behavior("glyph_echo", () -> new SpellBehaviorType<>(SpellPartKind.MODIFIER, com.arsthaumaturgia.spell.GlyphEchoBehavior.CODEC));

    // --- Wand Rods & Caps ---

    public static final DeferredHolder<WandRod, WandRod> ROD_BLAZING_ARCHWOOD = rod("blazing_archwood", () ->
            new WandRod(75, 6, ArsThaumaturgia.id("textures/models/wand_rod_blazing_archwood.png"),
                    ArchwoodWandUpdate.singlePrimal(TTAspects.IGNIS), false, false, false, ArsThaumaturgia.id("archwood_wands")));

    public static final DeferredHolder<WandRod, WandRod> ROD_CASCADING_ARCHWOOD = rod("cascading_archwood", () ->
            new WandRod(75, 6, ArsThaumaturgia.id("textures/models/wand_rod_cascading_archwood.png"),
                    ArchwoodWandUpdate.singlePrimal(TTAspects.AQUA), false, false, false, ArsThaumaturgia.id("archwood_wands")));

    public static final DeferredHolder<WandRod, WandRod> ROD_FLOURISHING_ARCHWOOD = rod("flourishing_archwood", () ->
            new WandRod(75, 6, ArsThaumaturgia.id("textures/models/wand_rod_flourishing_archwood.png"),
                    ArchwoodWandUpdate.singlePrimal(TTAspects.TERRA), false, false, false, ArsThaumaturgia.id("archwood_wands")));

    public static final DeferredHolder<WandRod, WandRod> ROD_VEXING_ARCHWOOD = rod("vexing_archwood", () ->
            new WandRod(75, 6, ArsThaumaturgia.id("textures/models/wand_rod_vexing_archwood.png"),
                    ArchwoodWandUpdate.singlePrimal(TTAspects.AER), false, false, false, ArsThaumaturgia.id("archwood_wands")));

    public static final DeferredHolder<WandRod, WandRod> ROD_SOURCEWOOD = rod("sourcewood", () ->
            new WandRod(125, 10, ArsThaumaturgia.id("textures/models/wand_rod_sourcewood.png"),
                    ArchwoodWandUpdate.allPrimals(40), true, false, true, ArsThaumaturgia.id("sourcewood_wand")));

    public static final DeferredHolder<WandRod, WandRod> STAFF_SOURCEWOOD = rod("sourcewood_staff", () ->
            new WandRod(250, 18, ArsThaumaturgia.id("textures/models/staff_rod_sourcewood.png"),
                    ArchwoodWandUpdate.allPrimals(25), true, true, true, ArsThaumaturgia.id("sourcewood_staff")));

    public static final DeferredHolder<WandCap, WandCap> CAP_SOURCE_GEM = ATFeatures.WAND_PARTS.on()
            ? WAND_CAPS.register("source_gem", () -> sourceGemCap())
            : DeferredHolder.create(WandCap.REGISTRY_KEY, ArsThaumaturgia.id("source_gem"));

    /** The Source Gem cap's numbers. The casting bracelet is built on them too, even when the cap itself is off. */
    public static WandCap sourceGemCap() {
        return new WandCap(0.88f, Map.of(
                TTAspects.AER, 0.80f,
                TTAspects.IGNIS, 0.80f,
                TTAspects.AQUA, 0.80f,
                TTAspects.TERRA, 0.80f,
                TTAspects.ORDO, 1.20f,
                TTAspects.PERDITIO, 1.20f),
                8, ArsThaumaturgia.id("textures/models/wand_cap_source_gem.png"));
    }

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
            block(ATFeatures.MACHINES, "aurelian_sourcelink", () -> new AurelianSourcelinkBlock(arcaneBrassProps()));

    public static final DeferredBlock<EssentiaSourcelinkBlock> ESSENTIA_SOURCELINK =
            block(ATFeatures.MACHINES, "essentia_sourcelink", () -> new EssentiaSourcelinkBlock(arcaneBrassProps()));

    public static final DeferredBlock<PrismaticVisCondenserBlock> PRISMATIC_VIS_CONDENSER =
            block(ATFeatures.MACHINES, "prismatic_vis_condenser", () -> new PrismaticVisCondenserBlock(false, arcaneBrassProps()));

    public static final DeferredBlock<PrismaticVisCondenserBlock> HEX_PRISMATIC_VIS_CONDENSER =
            block(ATFeatures.MACHINES, "hex_prismatic_vis_condenser", () -> new PrismaticVisCondenserBlock(true, arcaneBrassProps().lightLevel(s -> 9)));

    public static final DeferredBlock<SourceStabilizerPylonBlock> SOURCE_STABILIZER_PYLON =
            block(ATFeatures.MACHINES, "source_stabilizer_pylon", () -> new SourceStabilizerPylonBlock(arcaneBrassProps()));

    public static final DeferredBlock<SourceScribingPrismBlock> SOURCE_SCRIBING_PRISM =
            block(ATFeatures.MACHINES, "source_scribing_prism", () -> new SourceScribingPrismBlock(arcaneBrassProps().noOcclusion().strength(1.5f, 4.0f)));

    public static final DeferredBlock<ThaumicSpellPrismBlock> THAUMIC_SPELL_PRISM =
            block(ATFeatures.MACHINES, "thaumic_spell_prism", () -> new ThaumicSpellPrismBlock(arcaneBrassProps().lightLevel(s -> 8)));

    // --- Block Items ---

    public static final DeferredItem<Item> AURELIAN_SOURCELINK_ITEM =
            item(ATFeatures.MACHINES, "aurelian_sourcelink", () -> new ATTooltipBlockItem(AURELIAN_SOURCELINK.get(), new Item.Properties(), "tooltip.ars_thaumaturgia.aurelian_sourcelink"));

    public static final DeferredItem<Item> ESSENTIA_SOURCELINK_ITEM =
            item(ATFeatures.MACHINES, "essentia_sourcelink", () -> new ATTooltipBlockItem(ESSENTIA_SOURCELINK.get(), new Item.Properties(), "tooltip.ars_thaumaturgia.essentia_sourcelink"));

    public static final DeferredItem<Item> PRISMATIC_VIS_CONDENSER_ITEM =
            item(ATFeatures.MACHINES, "prismatic_vis_condenser", () -> new ATTooltipBlockItem(PRISMATIC_VIS_CONDENSER.get(), new Item.Properties(), "tooltip.ars_thaumaturgia.prismatic_vis_condenser"));

    public static final DeferredItem<Item> HEX_PRISMATIC_VIS_CONDENSER_ITEM =
            item(ATFeatures.MACHINES, "hex_prismatic_vis_condenser", () -> new ATTooltipBlockItem(HEX_PRISMATIC_VIS_CONDENSER.get(), new Item.Properties().rarity(Rarity.UNCOMMON), "tooltip.ars_thaumaturgia.hex_prismatic_vis_condenser"));

    public static final DeferredItem<Item> SOURCE_STABILIZER_PYLON_ITEM =
            item(ATFeatures.MACHINES, "source_stabilizer_pylon", () -> new ATTooltipBlockItem(SOURCE_STABILIZER_PYLON.get(), new Item.Properties(), "tooltip.ars_thaumaturgia.source_stabilizer_pylon"));

    public static final DeferredItem<Item> SOURCE_SCRIBING_PRISM_ITEM =
            item(ATFeatures.MACHINES, "source_scribing_prism", () -> new ATTooltipBlockItem(SOURCE_SCRIBING_PRISM.get(), new Item.Properties(), "tooltip.ars_thaumaturgia.source_scribing_prism"));

    public static final DeferredItem<Item> THAUMIC_SPELL_PRISM_ITEM =
            item(ATFeatures.MACHINES, "thaumic_spell_prism", () -> new ATTooltipBlockItem(THAUMIC_SPELL_PRISM.get(), new Item.Properties().rarity(Rarity.UNCOMMON), "tooltip.ars_thaumaturgia.thaumic_spell_prism"));

    // --- 0.1 & 0.2 Items ---

    public static final DeferredItem<HexPrismUpgradeItem> HEX_PRISM_UPGRADE =
            item(ATFeatures.MACHINES, "hex_prism_upgrade", () -> new HexPrismUpgradeItem(new Item.Properties().rarity(Rarity.UNCOMMON)));

    public static final DeferredItem<SourceFocusItem> SOURCE_FOCUS_NOVICE =
            item(ATFeatures.FOCI, "source_focus_novice", () -> new SourceFocusItem(1, new Item.Properties()));

    public static final DeferredItem<SourceFocusItem> SOURCE_FOCUS_ADEPT =
            item(ATFeatures.FOCI, "source_focus_adept", () -> new SourceFocusItem(2, new Item.Properties().rarity(Rarity.UNCOMMON)));

    public static final DeferredItem<SourceFocusItem> SOURCE_FOCUS_ARCHMAGE =
            item(ATFeatures.FOCI, "source_focus_archmage", () -> new SourceFocusItem(3, new Item.Properties().rarity(Rarity.RARE)));

    public static final DeferredItem<RingDualResonanceItem> RING_DUAL_RESONANCE =
            item(ATFeatures.WAND_PARTS, "ring_dual_resonance", () -> new RingDualResonanceItem(new Item.Properties().rarity(Rarity.RARE)));

    // --- Wand Part Items ---

    public static final DeferredItem<ItemWandRod> WAND_ROD_BLAZING_ARCHWOOD =
            item(ATFeatures.WAND_PARTS, "wand_rod_blazing_archwood", () -> new ItemWandRod(new Item.Properties(), ROD_BLAZING_ARCHWOOD));
    public static final DeferredItem<ItemWandRod> WAND_ROD_CASCADING_ARCHWOOD =
            item(ATFeatures.WAND_PARTS, "wand_rod_cascading_archwood", () -> new ItemWandRod(new Item.Properties(), ROD_CASCADING_ARCHWOOD));
    public static final DeferredItem<ItemWandRod> WAND_ROD_FLOURISHING_ARCHWOOD =
            item(ATFeatures.WAND_PARTS, "wand_rod_flourishing_archwood", () -> new ItemWandRod(new Item.Properties(), ROD_FLOURISHING_ARCHWOOD));
    public static final DeferredItem<ItemWandRod> WAND_ROD_VEXING_ARCHWOOD =
            item(ATFeatures.WAND_PARTS, "wand_rod_vexing_archwood", () -> new ItemWandRod(new Item.Properties(), ROD_VEXING_ARCHWOOD));
    public static final DeferredItem<ItemWandRod> WAND_ROD_SOURCEWOOD =
            item(ATFeatures.WAND_PARTS, "wand_rod_sourcewood", () -> new ItemWandRod(new Item.Properties().rarity(Rarity.UNCOMMON), ROD_SOURCEWOOD));
    public static final DeferredItem<ItemWandRod> STAFF_ROD_SOURCEWOOD =
            item(ATFeatures.WAND_PARTS, "staff_rod_sourcewood", () -> new ItemWandRod(new Item.Properties().rarity(Rarity.RARE), STAFF_SOURCEWOOD));
    public static final DeferredItem<Item> WAND_CAP_SOURCE_GEM_INERT =
            item(ATFeatures.WAND_PARTS, "wand_cap_source_gem_inert", () -> new Item(new Item.Properties()));
    public static final DeferredItem<ItemWandCap> WAND_CAP_SOURCE_GEM =
            item(ATFeatures.WAND_PARTS, "wand_cap_source_gem", () -> new ItemWandCap(new Item.Properties().rarity(Rarity.UNCOMMON), CAP_SOURCE_GEM));

    // --- Weapons (Fundamentum whip, spear and thrown types) ---
    public static final DeferredItem<com.arsthaumaturgia.weapon.SpellWhipItem> SPELL_WHIP =
            item(ATFeatures.WEAPONS, "spell_whip", () -> new com.arsthaumaturgia.weapon.SpellWhipItem(new Item.Properties().stacksTo(1).rarity(Rarity.UNCOMMON)));
    public static final DeferredItem<com.arsthaumaturgia.weapon.SourcewoodLanceItem> SOURCEWOOD_LANCE =
            item(ATFeatures.WEAPONS, "sourcewood_lance", () -> new com.arsthaumaturgia.weapon.SourcewoodLanceItem(new Item.Properties()
                    .durability(500).rarity(Rarity.UNCOMMON).attributes(net.minecraft.world.item.TridentItem.createAttributes())));
    public static final DeferredItem<com.arsthaumaturgia.weapon.VoidChakramItem> VOID_CHAKRAM =
            item(ATFeatures.WEAPONS, "void_chakram", () -> new com.arsthaumaturgia.weapon.VoidChakramItem(new Item.Properties()
                    .durability(400).rarity(Rarity.UNCOMMON)));

    // --- Brass Mage Robes (light tier, same defense as Ars Nouveau's apprentice robes; stats in the mage_robes table) ---
    public static final DeferredHolder<net.minecraft.world.item.ArmorMaterial, net.minecraft.world.item.ArmorMaterial> BRASS_MAGE_MATERIAL =
            ATFeatures.ROBES.on() ? ARMOR_MATERIALS.register("brass_mage", () -> new net.minecraft.world.item.ArmorMaterial(
                    Map.of(net.minecraft.world.item.ArmorItem.Type.HELMET, 2,
                            net.minecraft.world.item.ArmorItem.Type.CHESTPLATE, 5,
                            net.minecraft.world.item.ArmorItem.Type.LEGGINGS, 4,
                            net.minecraft.world.item.ArmorItem.Type.BOOTS, 1,
                            net.minecraft.world.item.ArmorItem.Type.BODY, 4),
                    30,
                    net.minecraft.sounds.SoundEvents.ARMOR_EQUIP_LEATHER,
                    () -> net.minecraft.world.item.crafting.Ingredient.of(net.minecraft.core.registries.BuiltInRegistries.ITEM.get(
                            net.minecraft.resources.ResourceLocation.parse("ars_nouveau:magebloom_fiber"))),
                    java.util.List.of(new net.minecraft.world.item.ArmorMaterial.Layer(ArsThaumaturgia.id("brass_mage"))),
                    0.0f, 0.0f))
            : DeferredHolder.create(Registries.ARMOR_MATERIAL, ArsThaumaturgia.id("brass_mage"));

    public static final DeferredItem<BrassMageRobeItem> BRASS_MAGE_CIRCLET = item(ATFeatures.ROBES, "brass_mage_circlet", () -> new BrassMageRobeItem(
            BRASS_MAGE_MATERIAL, net.minecraft.world.item.ArmorItem.Type.HELMET,
            new Item.Properties().durability(net.minecraft.world.item.ArmorItem.Type.HELMET.getDurability(15)).rarity(Rarity.UNCOMMON)));
    public static final DeferredItem<BrassMageRobeItem> BRASS_MAGE_ROBE = item(ATFeatures.ROBES, "brass_mage_robe", () -> new BrassMageRobeItem(
            BRASS_MAGE_MATERIAL, net.minecraft.world.item.ArmorItem.Type.CHESTPLATE,
            new Item.Properties().durability(net.minecraft.world.item.ArmorItem.Type.CHESTPLATE.getDurability(15)).rarity(Rarity.UNCOMMON)));
    public static final DeferredItem<BrassMageRobeItem> BRASS_MAGE_LEGGINGS = item(ATFeatures.ROBES, "brass_mage_leggings", () -> new BrassMageRobeItem(
            BRASS_MAGE_MATERIAL, net.minecraft.world.item.ArmorItem.Type.LEGGINGS,
            new Item.Properties().durability(net.minecraft.world.item.ArmorItem.Type.LEGGINGS.getDurability(15)).rarity(Rarity.UNCOMMON)));
    public static final DeferredItem<BrassMageRobeItem> BRASS_MAGE_BOOTS = item(ATFeatures.ROBES, "brass_mage_boots", () -> new BrassMageRobeItem(
            BRASS_MAGE_MATERIAL, net.minecraft.world.item.ArmorItem.Type.BOOTS,
            new Item.Properties().durability(net.minecraft.world.item.ArmorItem.Type.BOOTS.getDurability(15)).rarity(Rarity.UNCOMMON)));

    // --- Block Entities ---

    public static final Supplier<BlockEntityType<AurelianSourcelinkBlockEntity>> AURELIAN_SOURCELINK_BE =
            blockEntity(ATFeatures.MACHINES, "aurelian_sourcelink", () -> BlockEntityType.Builder.of(AurelianSourcelinkBlockEntity::new, AURELIAN_SOURCELINK.get()).build(null));

    public static final Supplier<BlockEntityType<EssentiaSourcelinkBlockEntity>> ESSENTIA_SOURCELINK_BE =
            blockEntity(ATFeatures.MACHINES, "essentia_sourcelink", () -> BlockEntityType.Builder.of(EssentiaSourcelinkBlockEntity::new, ESSENTIA_SOURCELINK.get()).build(null));

    public static final Supplier<BlockEntityType<PrismaticVisCondenserBlockEntity>> PRISMATIC_VIS_CONDENSER_BE =
            blockEntity(ATFeatures.MACHINES, "prismatic_vis_condenser", () -> BlockEntityType.Builder.of(
                    PrismaticVisCondenserBlockEntity::new,
                    PRISMATIC_VIS_CONDENSER.get(),
                    HEX_PRISMATIC_VIS_CONDENSER.get()
            ).build(null));

    public static final Supplier<BlockEntityType<SourceStabilizerPylonBlockEntity>> SOURCE_STABILIZER_PYLON_BE =
            blockEntity(ATFeatures.MACHINES, "source_stabilizer_pylon", () -> BlockEntityType.Builder.of(SourceStabilizerPylonBlockEntity::new, SOURCE_STABILIZER_PYLON.get()).build(null));

    public static final Supplier<BlockEntityType<SourceScribingPrismBlockEntity>> SOURCE_SCRIBING_PRISM_BE =
            blockEntity(ATFeatures.MACHINES, "source_scribing_prism", () -> BlockEntityType.Builder.of(SourceScribingPrismBlockEntity::new, SOURCE_SCRIBING_PRISM.get()).build(null));

    public static final Supplier<BlockEntityType<ThaumicSpellPrismBlockEntity>> THAUMIC_SPELL_PRISM_BE =
            blockEntity(ATFeatures.MACHINES, "thaumic_spell_prism", () -> BlockEntityType.Builder.of(ThaumicSpellPrismBlockEntity::new, THAUMIC_SPELL_PRISM.get()).build(null));

    // --- Creative Tab ---

    public static final DeferredHolder<CreativeModeTab, CreativeModeTab> CREATIVE_TAB = TABS.register("main", () ->
            CreativeModeTab.builder()
                    .title(Component.translatable("itemGroup." + ArsThaumaturgia.MODID))
                    .icon(() -> new ItemStack(SOURCE_FOCUS_ARCHMAGE.isBound() ? SOURCE_FOCUS_ARCHMAGE.get() : com.hollingsworth.arsnouveau.setup.registry.BlockRegistry.SOURCE_JAR.get().asItem()))
                    .displayItems((params, output) -> {
                        accept(output, AURELIAN_SOURCELINK_ITEM);
                        accept(output, ESSENTIA_SOURCELINK_ITEM);
                        accept(output, PRISMATIC_VIS_CONDENSER_ITEM);
                        accept(output, HEX_PRISMATIC_VIS_CONDENSER_ITEM);
                        accept(output, HEX_PRISM_UPGRADE);
                        accept(output, SOURCE_STABILIZER_PYLON_ITEM);
                        accept(output, SOURCE_SCRIBING_PRISM_ITEM);
                        accept(output, THAUMIC_SPELL_PRISM_ITEM);

                        accept(output, SOURCE_FOCUS_NOVICE);
                        accept(output, SOURCE_FOCUS_ADEPT);
                        accept(output, SOURCE_FOCUS_ARCHMAGE);

                        accept(output, WAND_ROD_BLAZING_ARCHWOOD);
                        accept(output, WAND_ROD_CASCADING_ARCHWOOD);
                        accept(output, WAND_ROD_FLOURISHING_ARCHWOOD);
                        accept(output, WAND_ROD_VEXING_ARCHWOOD);
                        accept(output, WAND_ROD_SOURCEWOOD);
                        accept(output, STAFF_ROD_SOURCEWOOD);
                        accept(output, WAND_CAP_SOURCE_GEM_INERT);
                        accept(output, WAND_CAP_SOURCE_GEM);
                        accept(output, RING_DUAL_RESONANCE);
                        accept(output, SPELL_WHIP);
                        accept(output, SOURCEWOOD_LANCE);
                        accept(output, VOID_CHAKRAM);
                        accept(output, BRASS_MAGE_CIRCLET);
                        accept(output, BRASS_MAGE_ROBE);
                        accept(output, BRASS_MAGE_LEGGINGS);
                        accept(output, BRASS_MAGE_BOOTS);
                    })
                    .build()
    );

    public static void register(IEventBus modBus) {
        ARMOR_MATERIALS.register(modBus);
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
