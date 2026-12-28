package com.arsthaumaturgia;

import net.minecraft.core.registries.BuiltInRegistries;
import com.arsthaumaturgia.item.BrassMageRobeItem;
import com.arsthaumaturgia.block.WorkbenchVisBridge;
import com.arsthaumaturgia.compat.ATDocumentation;
import com.arsthaumaturgia.compat.ATEvents;
import com.arsthaumaturgia.config.ATConfig;
import com.arsthaumaturgia.config.ATFeatures;
import com.arsthaumaturgia.config.FeatureCondition;
import com.mojang.serialization.MapCodec;
import net.neoforged.neoforge.common.conditions.ICondition;
import net.neoforged.neoforge.registries.DeferredRegister;
import net.neoforged.neoforge.registries.NeoForgeRegistries;
import com.arsthaumaturgia.critter.CritterEvents;
import com.arsthaumaturgia.critter.CritterJarBehaviors;
import com.arsthaumaturgia.critter.EssentiaCourierBehavior;
import com.arsthaumaturgia.critter.SlimeJarEssentia;
import com.arsthaumaturgia.critter.WispFamiliarHolder;
import com.arsthaumaturgia.data.ATCritterTables;
import com.arsthaumaturgia.hooks.FeatureHooks;
import com.arsthaumaturgia.registry.ATCritters;
import com.hollingsworth.arsnouveau.api.registry.BehaviorRegistry;
import com.hollingsworth.arsnouveau.api.registry.FamiliarRegistry;
import com.hollingsworth.arsnouveau.common.entity.familiar.FamiliarEntity;
import com.hollingsworth.arsnouveau.setup.registry.BlockRegistry;
import net.neoforged.fml.event.lifecycle.FMLCommonSetupEvent;
import net.neoforged.fml.loading.FMLEnvironment;
import net.neoforged.neoforge.event.entity.EntityAttributeCreationEvent;
import com.arsthaumaturgia.data.ATDataTables;
import com.arsthaumaturgia.glyph.ATGlyphs;
import com.arsthaumaturgia.perk.ATPerks;
import com.arsthaumaturgia.registry.ATRegistry;
import com.hollingsworth.arsnouveau.setup.registry.CapabilityRegistry;
import com.leclowndu93150.thaumaturge.api.aura.VisRelayCapabilities;
import com.leclowndu93150.thaumaturge.api.essentia.EssentiaCapabilities;
import com.leclowndu93150.thaumaturge.api.recipe.RegisterWorkbenchVisSourcesEvent;
import net.minecraft.resources.ResourceLocation;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.ModContainer;
import net.neoforged.fml.common.Mod;
import net.neoforged.fml.config.ModConfig;
import net.neoforged.neoforge.capabilities.RegisterCapabilitiesEvent;
import net.neoforged.neoforge.common.NeoForge;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

@Mod(ArsThaumaturgia.MODID)
public class ArsThaumaturgia {
    public static final String MODID = "ars_thaumaturgia";
    public static final Logger LOGGER = LoggerFactory.getLogger("ArsThaumaturgia");
    private static final DeferredRegister<MapCodec<? extends ICondition>> CONDITIONS =
            DeferredRegister.create(NeoForgeRegistries.Keys.CONDITION_CODECS, MODID);

    public ArsThaumaturgia(IEventBus modBus, ModContainer container) {
        container.registerConfig(ModConfig.Type.STARTUP, ATConfig.FEATURES_SPEC, ATConfig.FEATURES_FILE);
        container.registerConfig(ModConfig.Type.SERVER, ATConfig.SERVER_SPEC);
        CONDITIONS.register("feature", () -> FeatureCondition.CODEC);
        CONDITIONS.register(modBus);

        ATDataTables.bootstrap();
        ATRegistry.register(modBus);
        com.arsthaumaturgia.worldgen.ATWorldgen.register(modBus);
        if (ATFeatures.GLYPHS.on()) {
            ATGlyphs.registerAll();
            com.arsthaumaturgia.glyph.EffectSummonWisp.init(NeoForge.EVENT_BUS);
        }
        if (ATFeatures.THREADS.on()) ATPerks.registerAll();
        if (ATFeatures.RITUALS.on()) com.arsthaumaturgia.ritual.ATRituals.registerAll();
        if (ATFeatures.WEAPONS.on()) com.arsthaumaturgia.weapon.ATWeapons.init();
        if (ATFeatures.FOCI.on()) com.arsthaumaturgia.spell.GlyphEchoBehavior.init(NeoForge.EVENT_BUS);
        ATCritterTables.bootstrap();
        com.arsthaumaturgia.data.ATGolemTables.bootstrap();
        com.arsthaumaturgia.data.ATCrossoverTables.bootstrap();
        com.arsthaumaturgia.data.ATProgression.bootstrap();
        ATCritters.register(modBus);
        if (ATFeatures.FAMILIARS.on()) {
            FamiliarRegistry.registerFamiliar(new WispFamiliarHolder());
            FamiliarRegistry.registerFamiliar(new com.arsthaumaturgia.critter.PechFamiliarHolder());
        }

        com.arsthaumaturgia.piece.Pieces.init(modBus, NeoForge.EVENT_BUS);
        modBus.addListener(this::commonSetup);
        modBus.addListener(this::registerAttributes);
        if (FMLEnvironment.dist.isClient()) {
            modBus.addListener(com.arsthaumaturgia.client.ATCritterClient::registerRenderers);
            if (ATFeatures.GOLEMS.on()) modBus.addListener(com.arsthaumaturgia.client.GolemAccessoryRenderers::register);
            if (ATFeatures.WEAPONS.on()) com.arsthaumaturgia.client.ATWeaponClient.init(modBus, NeoForge.EVENT_BUS);
        }
        CritterEvents.register(NeoForge.EVENT_BUS);
        com.arsthaumaturgia.critter.ArchwoodGolemEvents.register(NeoForge.EVENT_BUS);
        com.arsthaumaturgia.compat.OptionalCompat.init(modBus, NeoForge.EVENT_BUS);

        modBus.addListener(this::registerCapabilities);
        modBus.addListener(this::registerWorkbenchVisSources);

        NeoForge.EVENT_BUS.addListener(com.arsthaumaturgia.compat.ATMilestones::onAdvancement);
        NeoForge.EVENT_BUS.addListener(com.arsthaumaturgia.compat.ATMilestones::onLogin);
        NeoForge.EVENT_BUS.addListener(com.arsthaumaturgia.compat.ATMilestones::onDatapackSync);
        NeoForge.EVENT_BUS.addListener(ATEvents::onInfusionCrafted);
        NeoForge.EVENT_BUS.addListener(ATEvents::onCrucibleCrafted);
        NeoForge.EVENT_BUS.addListener(ATEvents::onThaumSpellCastPre);
        NeoForge.EVENT_BUS.addListener(ATEvents::onThaumSpellCastPost);
        NeoForge.EVENT_BUS.addListener(com.arsthaumaturgia.glyph.CastTap::onResolve);
        NeoForge.EVENT_BUS.addListener(com.arsthaumaturgia.glyph.CastTap::onArrow);
        NeoForge.EVENT_BUS.addListener(com.arsthaumaturgia.glyph.CastTap::onServerStopped);
        NeoForge.EVENT_BUS.addListener(ATEvents::onArsSpellCost);
        NeoForge.EVENT_BUS.addListener(ATEvents::onArsSpellPayment);
        NeoForge.EVENT_BUS.addListener(ATEvents::onManaRegenCalc);
        NeoForge.EVENT_BUS.addListener(ATEvents::onSpellProjectileHit);
        // Last, so a click or a block that a claim refuses does not count.
        NeoForge.EVENT_BUS.addListener(EventPriority.LOWEST, com.arsthaumaturgia.compat.ImbuementResearch::onUse);
        NeoForge.EVENT_BUS.addListener(EventPriority.LOWEST, com.arsthaumaturgia.ritual.BrazierResearch::onPlace);
        NeoForge.EVENT_BUS.addListener(EventPriority.LOWEST, com.arsthaumaturgia.ritual.BrazierResearch::onUse);
        NeoForge.EVENT_BUS.addListener(ATDocumentation::onAddDocumentation);
        NeoForge.EVENT_BUS.addListener(ATDocumentation::onDocumentationDone);
        if (ATFeatures.CRITTERS.on()) NeoForge.EVENT_BUS.addListener(com.arsthaumaturgia.critter.WixieCrucibleCapBlock::onRightClickBlock);
    }

    private void registerCapabilities(RegisterCapabilitiesEvent event) {
        if (ATFeatures.CRITTERS.on()) event.registerBlockEntity(EssentiaCapabilities.TRANSPORT, BlockRegistry.MOB_JAR_TILE.get(), (be, dir) -> SlimeJarEssentia.of(be));
        if (!ATFeatures.MACHINES.on()) return;
        event.registerBlockEntity(CapabilityRegistry.SOURCE_CAPABILITY, ATRegistry.AURELIAN_SOURCELINK_BE.get(), (be, dir) -> be.getSourceStorage());
        event.registerBlockEntity(CapabilityRegistry.SOURCE_CAPABILITY, ATRegistry.ESSENTIA_SOURCELINK_BE.get(), (be, dir) -> be.getSourceStorage());
        event.registerBlockEntity(CapabilityRegistry.SOURCE_CAPABILITY, ATRegistry.PRISMATIC_VIS_CONDENSER_BE.get(), (be, dir) -> be.getSourceStorage());
        event.registerBlockEntity(CapabilityRegistry.SOURCE_CAPABILITY, ATRegistry.SOURCE_STABILIZER_PYLON_BE.get(), (be, dir) -> be.getSourceStorage());
        event.registerBlockEntity(CapabilityRegistry.SOURCE_CAPABILITY, ATRegistry.SOURCE_SCRIBING_PRISM_BE.get(), (be, dir) -> be.getSourceStorage());

        event.registerBlockEntity(EssentiaCapabilities.TRANSPORT, ATRegistry.ESSENTIA_SOURCELINK_BE.get(), (be, dir) -> be);
        event.registerBlockEntity(EssentiaCapabilities.TRANSPORT, ATRegistry.THAUMIC_SPELL_PRISM_BE.get(), (be, dir) -> be);
        event.registerBlockEntity(VisRelayCapabilities.SOURCE, ATRegistry.PRISMATIC_VIS_CONDENSER_BE.get(), (be, ctx) -> be);
    }

    private void commonSetup(FMLCommonSetupEvent event) {
        FeatureHooks.verify();
        event.enqueueWork(() -> {
            if (ATFeatures.CRITTERS.on()) {
                CritterJarBehaviors.registerAll();
                BehaviorRegistry.register(EssentiaCourierBehavior.ID, (entity, tag) -> new EssentiaCourierBehavior(entity, tag));
            }
            if (ATFeatures.GOLEMS.on()) ATCritters.registerAccessories();
            BuiltInRegistries.ITEM.stream().filter(BrassMageRobeItem.class::isInstance).map(BrassMageRobeItem.class::cast)
                    .forEach(BrassMageRobeItem::registerThreadSlot);
        });
    }

    private void registerAttributes(EntityAttributeCreationEvent event) {
        if (ATFeatures.FAMILIARS.on()) {
            event.put(ATCritters.FAMILIAR_WISP.get(), FamiliarEntity.attributes().build());
            event.put(ATCritters.FAMILIAR_PECH.get(), FamiliarEntity.attributes().build());
        }
        if (ATFeatures.BULWARK.on()) event.put(ATCritters.SOURCESTONE_BULWARK.get(), com.arsthaumaturgia.critter.SourcestoneBulwark.attributes().build());
    }

    private void registerWorkbenchVisSources(RegisterWorkbenchVisSourcesEvent event) {
        if (ATFeatures.MACHINES.on()) event.register(new WorkbenchVisBridge());
    }

    public static ResourceLocation id(String path) {
        return ResourceLocation.fromNamespaceAndPath(MODID, path);
    }
}
