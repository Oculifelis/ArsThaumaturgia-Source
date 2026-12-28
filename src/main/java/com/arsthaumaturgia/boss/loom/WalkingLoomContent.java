package com.arsthaumaturgia.boss.loom;

import com.arsthaumaturgia.piece.PieceRegister;
import com.arsthaumaturgia.piece.Pieces;
import com.fundamentum.boss.BossEvents;
import net.minecraft.advancements.AdvancementHolder;
import net.minecraft.core.registries.Registries;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.Rarity;
import net.minecraft.world.level.block.SoundType;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.material.MapColor;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.loading.FMLEnvironment;
import net.neoforged.neoforge.registries.DeferredBlock;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredItem;

import java.util.UUID;

public final class WalkingLoomContent {
    public static final PieceRegister REGISTER = new PieceRegister(Pieces.bosses());

    public static final DeferredHolder<EntityType<?>, EntityType<WalkingLoom>> WALKING_LOOM =
            REGISTER.boss("auric_loom_warden", WalkingLoom::new, 3.2F, 7.4F, WalkingLoom::attributes, WalkingLoom::fight);
    public static final DeferredItem<Item> WOVEN_EYE = REGISTER.item("loom_eye", () -> new Item(new Item.Properties().rarity(Rarity.RARE)));
    public static final DeferredBlock<LoomFrameBlock> LOOM_FRAME = REGISTER.blockWithItem("loom_frame",
            () -> new LoomFrameBlock(BlockBehaviour.Properties.of().mapColor(MapColor.WOOD).strength(2.5F).sound(SoundType.WOOD).noOcclusion()));
    public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<LoomFrameTile>> LOOM_FRAME_TILE = REGISTER.register(
            Registries.BLOCK_ENTITY_TYPE, "loom_frame", () -> BlockEntityType.Builder.of(LoomFrameTile::new, LOOM_FRAME.get()).build(null));

    private WalkingLoomContent() {}

    public static void init(IEventBus modBus, IEventBus gameBus) {
        REGISTER.init(modBus);
        if (!REGISTER.on()) return;
        gameBus.addListener(WalkingLoomContent::defeated);
        if (FMLEnvironment.dist.isClient()) WalkingLoomClient.init(modBus, gameBus);
    }

    /** Everyone who fought gets the milestone, not only the player who landed the last hit. */
    private static void defeated(BossEvents.Defeated event) {
        MinecraftServer server = event.entity().getServer();
        if (server == null || !(event.entity() instanceof WalkingLoom)) return;
        AdvancementHolder milestone = server.getAdvancements().get(LoomFrameTile.CHAPTER);
        if (milestone == null) return;
        for (UUID id : event.fighters()) {
            ServerPlayer player = server.getPlayerList().getPlayer(id);
            if (player != null) player.getAdvancements().award(milestone, "killed");
        }
    }
}
