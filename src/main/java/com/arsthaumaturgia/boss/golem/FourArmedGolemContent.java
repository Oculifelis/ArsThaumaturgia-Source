package com.arsthaumaturgia.boss.golem;

import com.arsthaumaturgia.ArsThaumaturgia;
import com.arsthaumaturgia.piece.PieceRegister;
import com.arsthaumaturgia.piece.Pieces;
import com.fundamentum.boss.BossEvents;
import net.minecraft.advancements.AdvancementHolder;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.Rarity;
import net.minecraft.world.level.block.SoundType;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.material.MapColor;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.loading.FMLEnvironment;
import net.neoforged.neoforge.registries.DeferredBlock;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredItem;

import java.util.UUID;

public final class FourArmedGolemContent {
    public static final PieceRegister REGISTER = new PieceRegister(Pieces.bosses());

    public static final DeferredHolder<EntityType<?>, EntityType<FourArmedGolem>> FOUR_ARMED_GOLEM =
            REGISTER.boss("runebound_golem", FourArmedGolem::new, 2.2F, 6.2F, FourArmedGolem::attributes, FourArmedGolem::fight);
    public static final DeferredItem<Item> GOLEM_HAND = REGISTER.item("golem_fist", () -> new Item(new Item.Properties().rarity(Rarity.RARE)));
    public static final DeferredBlock<EmptyGolemBodyBlock> EMPTY_GOLEM_BODY = REGISTER.blockWithItem("empty_golem_body",
            () -> new EmptyGolemBodyBlock(BlockBehaviour.Properties.of().mapColor(MapColor.STONE).strength(5.0F).sound(SoundType.STONE).noOcclusion().requiresCorrectToolForDrops()));

    private FourArmedGolemContent() {}

    public static void init(IEventBus modBus, IEventBus gameBus) {
        REGISTER.init(modBus);
        if (!REGISTER.on()) return;
        GolemFight.init();
        gameBus.addListener(FourArmedGolemContent::defeated);
        if (FMLEnvironment.dist.isClient()) FourArmedGolemClient.init(modBus, gameBus);
    }

    /** Everyone who fought it gets the advancement, not only the player with the last hit. */
    private static void defeated(BossEvents.Defeated event) {
        if (!(event.boss().entity() instanceof FourArmedGolem golem) || golem.getServer() == null) return;
        AdvancementHolder advancement = golem.getServer().getAdvancements().get(ArsThaumaturgia.id("runebound_golem"));
        if (advancement == null) return;
        for (UUID id : event.fighters()) {
            ServerPlayer player = golem.getServer().getPlayerList().getPlayer(id);
            if (player != null) player.getAdvancements().award(advancement, "killed");
        }
    }
}
