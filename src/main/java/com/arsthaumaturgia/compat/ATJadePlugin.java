package com.arsthaumaturgia.compat;

import com.arsthaumaturgia.ArsThaumaturgia;
import com.arsthaumaturgia.block.*;
import com.arsthaumaturgia.critter.SourcestoneBulwark;
import com.arsthaumaturgia.critter.WixieCrucibleCapBlock;
import com.arsthaumaturgia.critter.WixieCrucibleCapBlockEntity;
import com.hollingsworth.arsnouveau.api.client.ITooltipProvider;
import com.hollingsworth.arsnouveau.api.source.AbstractSourceMachine;
import com.hollingsworth.arsnouveau.common.block.tile.BasicSpellTurretTile;
import com.hollingsworth.arsnouveau.common.block.tile.RelayTile;
import com.leclowndu93150.thaumaturge.api.aura.AuraHelper;
import com.leclowndu93150.thaumaturge.api.aspect.IAspect;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.ComponentUtils;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import snownee.jade.api.*;
import snownee.jade.api.config.IPluginConfig;

import java.util.ArrayList;

@WailaPlugin
public class ATJadePlugin implements IWailaPlugin {
    public static final ResourceLocation UID = ArsThaumaturgia.id("block_info");

    @Override
    public void register(IWailaCommonRegistration registration) {
        if (!com.arsthaumaturgia.config.ATFeatures.COMPAT_JADE.on()) return;
        if (OptionalCompat.active(OptionalCompat.BASES)) com.arsthaumaturgia.compat.bases.BasesJade.register(registration, ServerProvider.INSTANCE);
        if (OptionalCompat.active(OptionalCompat.TAINTED)) com.arsthaumaturgia.compat.tainted.TaintedJade.register(registration, ServerProvider.INSTANCE);
        if (!com.arsthaumaturgia.config.ATFeatures.MACHINES.on()) return;
        registration.registerBlockDataProvider(ServerProvider.INSTANCE, AurelianSourcelinkBlockEntity.class);
        registration.registerBlockDataProvider(ServerProvider.INSTANCE, EssentiaSourcelinkBlockEntity.class);
        registration.registerBlockDataProvider(ServerProvider.INSTANCE, PrismaticVisCondenserBlockEntity.class);
        registration.registerBlockDataProvider(ServerProvider.INSTANCE, SourceStabilizerPylonBlockEntity.class);
        registration.registerBlockDataProvider(ServerProvider.INSTANCE, SourceScribingPrismBlockEntity.class);
        registration.registerBlockDataProvider(ServerProvider.INSTANCE, ThaumicSpellPrismBlockEntity.class);
    }

    @Override
    public void registerClient(IWailaClientRegistration registration) {
        if (!com.arsthaumaturgia.config.ATFeatures.COMPAT_JADE.on()) return;
        if (com.arsthaumaturgia.config.ATFeatures.CRITTERS.on()) registration.registerBlockComponent(ClientProvider.INSTANCE, WixieCrucibleCapBlock.class);
        if (com.arsthaumaturgia.config.ATFeatures.BULWARK.on()) registration.registerEntityComponent(BulwarkProvider.INSTANCE, SourcestoneBulwark.class);
        if (OptionalCompat.active(OptionalCompat.BASES)) com.arsthaumaturgia.compat.bases.BasesJade.registerClient(registration, ClientProvider.INSTANCE);
        if (OptionalCompat.active(OptionalCompat.TAINTED)) com.arsthaumaturgia.compat.tainted.TaintedJade.registerClient(registration, ClientProvider.INSTANCE);
        if (!com.arsthaumaturgia.config.ATFeatures.MACHINES.on()) return;
        registration.registerBlockComponent(ClientProvider.INSTANCE, AurelianSourcelinkBlock.class);
        registration.registerBlockComponent(ClientProvider.INSTANCE, EssentiaSourcelinkBlock.class);
        registration.registerBlockComponent(ClientProvider.INSTANCE, PrismaticVisCondenserBlock.class);
        registration.registerBlockComponent(ClientProvider.INSTANCE, SourceStabilizerPylonBlock.class);
        registration.registerBlockComponent(ClientProvider.INSTANCE, SourceScribingPrismBlock.class);
        registration.registerBlockComponent(ClientProvider.INSTANCE, ThaumicSpellPrismBlock.class);
    }

    private static void putName(CompoundTag data, String key, Component name, BlockAccessor accessor) {
        data.putString(key, Component.Serializer.toJson(name, accessor.getLevel().registryAccess()));
    }

    private static Component readName(CompoundTag data, String key, BlockAccessor accessor) {
        return Component.Serializer.fromJson(data.getString(key), accessor.getLevel().registryAccess());
    }

    private enum ServerProvider implements IServerDataProvider<BlockAccessor> {
        INSTANCE;

        @Override
        public void appendServerData(CompoundTag data, BlockAccessor accessor) {
            var be = accessor.getBlockEntity();
            if (be instanceof AurelianSourcelinkBlockEntity a) {
                data.putInt("Source", a.getSource());
                data.putInt("MaxSource", a.getMaxSource());
                data.putFloat("Vis", AuraHelper.getVis(accessor.getLevel(), accessor.getPosition()));
                data.putFloat("Flux", AuraHelper.getFlux(accessor.getLevel(), accessor.getPosition()));
                data.putBoolean("Overdrive", a.isOverdriven());
            } else if (be instanceof EssentiaSourcelinkBlockEntity e) {
                data.putInt("Source", e.getSource());
                data.putInt("MaxSource", e.getMaxSource());
                if (!e.getLastAspectName().isEmpty()) {
                    var registry = accessor.getLevel().registryAccess().registryOrThrow(IAspect.REGISTRY_KEY);
                    var name = e.getLastAspectId() == null ? ATAspectNames.unknown() : registry.getHolder(e.getLastAspectId())
                            .map(aspect -> ATAspectNames.forPlayer(accessor.getPlayer(), aspect)).orElseGet(ATAspectNames::unknown);
                    putName(data, "LastAspectName", name, accessor);
                    data.putInt("LastYield", e.getLastAspectYield());
                }
            } else if (be instanceof PrismaticVisCondenserBlockEntity c) {
                data.putInt("Source", c.getSource());
                data.putInt("MaxSource", c.getMaxSource());
                var registry = accessor.getLevel().registryAccess().registryOrThrow(IAspect.REGISTRY_KEY);
                var names = new ArrayList<Component>();
                for (var key : c.installedLensKeys()) {
                    names.add(registry.getHolder(key).map(aspect -> ATAspectNames.forPlayer(accessor.getPlayer(), aspect)).orElseGet(ATAspectNames::unknown));
                }
                data.putInt("LensCount", names.size());
                if (!names.isEmpty()) putName(data, "LensNames", ComponentUtils.formatList(names, Component.literal(", ")), accessor);
            } else if (be instanceof SourceStabilizerPylonBlockEntity p) {
                data.putInt("Source", p.getSource());
                data.putInt("MaxSource", p.getMaxSource());
                data.putBoolean("Ready", p.isStabilizingReady());
            } else if (be instanceof SourceScribingPrismBlockEntity s) {
                data.putInt("Source", s.getSource());
                data.putInt("MaxSource", s.getMaxSource());
                data.putBoolean("Ready", s.isReady());
            } else if (be instanceof ThaumicSpellPrismBlockEntity tp) {
                data.putInt("PrismAmount", tp.getStoredAmount());
                if (tp.getStoredAspect() != null) {
                    putName(data, "PrismAspectName", ATAspectNames.forPlayer(accessor.getPlayer(), tp.getStoredAspect()), accessor);
                }
            } else if (be instanceof AbstractSourceMachine machine) {
                data.putInt("Source", machine.getSource());
                data.putInt("MaxSource", machine.getMaxSource());
            }
        }

        @Override
        public ResourceLocation getUid() {
            return UID;
        }
    }

    private enum ClientProvider implements IBlockComponentProvider {
        INSTANCE;

        @Override
        public void appendTooltip(ITooltip tooltip, BlockAccessor accessor, IPluginConfig config) {
            CompoundTag data = accessor.getServerData();
            if (data.contains("Source") && data.contains("MaxSource")) {
                tooltip.add(Component.translatable("jade.ars_thaumaturgia.source", data.getInt("Source"), data.getInt("MaxSource"))
                        .withStyle(ChatFormatting.LIGHT_PURPLE));
            }
            // a relay's links, a turret's spell and a cap's recipe read the same as in Ars Nouveau's own overlay
            if (accessor.getBlockEntity() instanceof RelayTile || accessor.getBlockEntity() instanceof WixieCrucibleCapBlockEntity || accessor.getBlockEntity() instanceof BasicSpellTurretTile) {
                var lines = new ArrayList<Component>();
                ((ITooltipProvider) accessor.getBlockEntity()).getTooltip(lines);
                // an empty turret answers with a bare "Casting:" and a blank line, so both are left out
                if (!(accessor.getBlockEntity() instanceof BasicSpellTurretTile turret) || !turret.getCapability(turret, null).getSpell().isEmpty()) {
                    lines.stream().filter(line -> !line.getString().isBlank()).forEach(tooltip::add);
                }
            }
            if (accessor.showDetails() && data.contains("Vis")) {
                tooltip.add(Component.translatable("jade.ars_thaumaturgia.aura",
                        String.format("%.1f", data.getFloat("Vis")),
                        String.format("%.1f", data.getFloat("Flux")))
                        .withStyle(ChatFormatting.AQUA));
            }
            if (data.getBoolean("Overdrive")) {
                tooltip.add(Component.translatable("jade.ars_thaumaturgia.overdrive").withStyle(ChatFormatting.GOLD));
            }
            if (accessor.showDetails() && data.contains("LastAspectName")) {
                tooltip.add(Component.translatable("jade.ars_thaumaturgia.essentia_aspect",
                        readName(data, "LastAspectName", accessor),
                        data.getInt("LastYield"))
                        .withStyle(ChatFormatting.YELLOW));
            }
            if (accessor.showDetails() && data.contains("LensCount")) {
                if (data.getInt("LensCount") == 0) {
                    tooltip.add(Component.translatable("jade.ars_thaumaturgia.lenses_empty").withStyle(ChatFormatting.GRAY));
                } else {
                    tooltip.add(Component.translatable("jade.ars_thaumaturgia.lenses", readName(data, "LensNames", accessor)).withStyle(ChatFormatting.GOLD));
                }
            }
            if (accessor.getBlock() instanceof SourceStabilizerPylonBlock && data.contains("Ready")) {
                tooltip.add(Component.translatable(data.getBoolean("Ready")
                        ? "jade.ars_thaumaturgia.stabilizer_active"
                        : "jade.ars_thaumaturgia.stabilizer_dry")
                        .withStyle(data.getBoolean("Ready") ? ChatFormatting.GREEN : ChatFormatting.RED));
            }
            if (accessor.getBlock() instanceof SourceScribingPrismBlock && data.contains("Ready")) {
                tooltip.add(Component.translatable(data.getBoolean("Ready")
                        ? "jade.ars_thaumaturgia.scribing_active"
                        : "jade.ars_thaumaturgia.scribing_dry")
                        .withStyle(data.getBoolean("Ready") ? ChatFormatting.GREEN : ChatFormatting.RED));
            }
            if (accessor.getBlock() instanceof ThaumicSpellPrismBlock && data.contains("PrismAmount")) {
                int amt = data.getInt("PrismAmount");
                if (amt > 0 && data.contains("PrismAspectName")) {
                    tooltip.add(Component.translatable("jade.ars_thaumaturgia.prism_aspect",
                            readName(data, "PrismAspectName", accessor), amt, ThaumicSpellPrismBlockEntity.MAX_ESSENTIA)
                            .withStyle(ChatFormatting.LIGHT_PURPLE));
                } else {
                    tooltip.add(Component.translatable("jade.ars_thaumaturgia.prism_empty").withStyle(ChatFormatting.GRAY));
                }
            }
        }

        @Override
        public ResourceLocation getUid() {
            return UID;
        }
    }

    /** Whether Source Jars are feeding a Sourcestone Bulwark. The client already knows, so nothing is asked of the server. */
    private enum BulwarkProvider implements IEntityComponentProvider {
        INSTANCE;

        @Override
        public void appendTooltip(ITooltip tooltip, EntityAccessor accessor, IPluginConfig config) {
            if (!(accessor.getEntity() instanceof SourcestoneBulwark bulwark)) return;
            tooltip.add(Component.translatable(bulwark.isFed() ? "jade.ars_thaumaturgia.bulwark_fed" : "jade.ars_thaumaturgia.bulwark_dry")
                    .withStyle(bulwark.isFed() ? ChatFormatting.GREEN : ChatFormatting.RED));
        }

        @Override
        public ResourceLocation getUid() {
            return ArsThaumaturgia.id("bulwark");
        }
    }
}
