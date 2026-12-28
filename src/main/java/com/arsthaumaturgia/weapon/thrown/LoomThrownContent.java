package com.arsthaumaturgia.weapon.thrown;

import com.arsthaumaturgia.ArsThaumaturgia;
import com.arsthaumaturgia.piece.PieceRegister;
import com.arsthaumaturgia.piece.Pieces;
import com.fundamentum.thrown.ThrownStats;
import com.fundamentum.thrown.ThrownWeapons;
import net.minecraft.core.registries.Registries;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.MobCategory;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.Rarity;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.loading.FMLEnvironment;
import net.neoforged.neoforge.network.event.RegisterPayloadHandlersEvent;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredItem;

/** The Weaver's Shuttle, a thrown blade that sticks where it lands and flies home along its thread when called. */
public final class LoomThrownContent {
    public static final PieceRegister REGISTER = new PieceRegister(Pieces.bossWeapons());

    public static final DeferredItem<Item> WEAVERS_SHUTTLE = REGISTER.item("weavers_shuttle",
            () -> new WeaversShuttleItem(new Item.Properties().durability(600).rarity(Rarity.RARE)));

    /** Its own type, so that a saved throw loads as a shuttle again. */
    public static final DeferredHolder<EntityType<?>, EntityType<WeaversShuttle>> SHUTTLE_ENTITY = REGISTER.register(Registries.ENTITY_TYPE,
            "weavers_shuttle", () -> EntityType.Builder.<WeaversShuttle>of(WeaversShuttle::new, MobCategory.MISC).sized(0.5F, 0.5F)
                    .clientTrackingRange(6).updateInterval(1).noSummon().build(ArsThaumaturgia.id("weavers_shuttle").toString()));

    private LoomThrownContent() {}

    public static void init(IEventBus modBus, IEventBus gameBus) {
        REGISTER.init(modBus);
        if (!REGISTER.on()) return;
        modBus.addListener((RegisterPayloadHandlersEvent event) -> event.registrar("1").optional()
                .playToServer(ShuttleCallPayload.TYPE, ShuttleCallPayload.CODEC, (payload, context) -> {
                    if (context.player() instanceof ServerPlayer player) WeaversShuttle.call(player);
                }));
        ThrownStats d = ThrownStats.DEFAULT;
        ThrownWeapons.register(WEAVERS_SHUTTLE.getId(), new ThrownStats(1.8, d.gravity(), 0, 8.0, d.damageMultiplier(), true, false, false,
                d.maxTicks(), null));
        if (FMLEnvironment.dist.isClient()) LoomThrownClient.init(modBus, gameBus);
    }
}
