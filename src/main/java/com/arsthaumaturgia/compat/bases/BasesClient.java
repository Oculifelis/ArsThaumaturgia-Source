package com.arsthaumaturgia.compat.bases;

import com.arsthaumaturgia.ArsThaumaturgia;
import com.hollingsworth.arsnouveau.ArsNouveau;
import com.hollingsworth.arsnouveau.client.renderer.item.GenericItemBlockRenderer;
import com.hollingsworth.arsnouveau.client.renderer.tile.GenericModel;
import com.hollingsworth.arsnouveau.client.renderer.tile.GenericTileRenderer;
import com.hollingsworth.arsnouveau.client.renderer.tile.ReducerTurretRenderer;
import net.minecraft.client.renderer.BlockEntityWithoutLevelRenderer;
import net.minecraft.client.renderer.item.ItemProperties;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.event.lifecycle.FMLClientSetupEvent;
import net.neoforged.neoforge.client.event.EntityRenderersEvent;

import java.util.function.Supplier;

/** Client side of the Thaumic Bases content. */
public final class BasesClient {
    private BasesClient() {}

    @SuppressWarnings({"rawtypes", "unchecked"})
    static GenericModel relayModel() {
        GenericModel m = new GenericModel("source_relay");
        m.textLoc = ArsThaumaturgia.id("textures/block/thauminite_relay.png");
        return m;
    }

    @SuppressWarnings({"rawtypes", "unchecked"})
    static GenericModel turretModel() {
        GenericModel m = new GenericModel("spell_turret");
        m.textLoc = ArsThaumaturgia.id("textures/block/thauminite_spell_turret.png");
        return m;
    }

    @SuppressWarnings({"rawtypes", "unchecked"})
    static Supplier<BlockEntityWithoutLevelRenderer> itemRenderer(String kind) {
        return () -> new GenericItemBlockRenderer("turret".equals(kind) ? turretModel() : relayModel());
    }

    public static void init(IEventBus modBus) {
        modBus.addListener(BasesClient::renderers);
        modBus.addListener(BasesClient::setup);
        BasesModels.init(modBus);
    }

    @SuppressWarnings({"rawtypes", "unchecked"})
    private static void renderers(EntityRenderersEvent.RegisterRenderers event) {
        event.registerBlockEntityRenderer(BasesCompat.THAUMINITE_RELAY_BE.get(), ctx -> new GenericTileRenderer(ctx, relayModel()));
        event.registerBlockEntityRenderer(BasesCompat.THAUMINITE_TURRET_BE.get(), ctx -> new ReducerTurretRenderer(ctx, turretModel()));
    }

    private static void setup(FMLClientSetupEvent event) {
        event.enqueueWork(() -> ItemProperties.register(BasesCompat.THAUMINITE_JAR_ITEM.get(), ArsNouveau.prefix("source"), (stack, level, entity, seed) -> {
            int amount = com.hollingsworth.arsnouveau.common.items.data.BlockFillContents.get(stack);
            return amount / (float) ThauminiteSourceJarTile.capacity();
        }));
    }
}
