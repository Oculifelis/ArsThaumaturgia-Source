package com.arsthaumaturgia.boss.serpent;

import com.arsthaumaturgia.piece.PieceRegister;
import com.arsthaumaturgia.piece.Pieces;
import com.fundamentum.boss.BossEvents;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.Rarity;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.loading.FMLEnvironment;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredItem;

public final class RootSerpentContent {
    public static final PieceRegister REGISTER = new PieceRegister(Pieces.bosses());

    public static final DeferredHolder<EntityType<?>, EntityType<RootSerpent>> ROOT_SERPENT =
            REGISTER.boss("archwood_serpent", RootSerpent::new, 3.6F, 2.6F, RootSerpent::attributes, RootSerpent::fight);
    public static final DeferredItem<Item> SERPENT_HEART = REGISTER.item("archwood_heart", () -> new Item(new Item.Properties().rarity(Rarity.RARE)));

    private RootSerpentContent() {}

    public static void init(IEventBus modBus, IEventBus gameBus) {
        REGISTER.init(modBus);
        if (!REGISTER.on()) return;
        SerpentFight.init();
        gameBus.addListener(SerpentCall::defeated);
        // The boss heals to full once everyone has left, and its crystals come back with it.
        gameBus.addListener((BossEvents.Reset event) -> {
            if (event.entity() instanceof RootSerpent serpent) serpent.regrow();
        });
        if (FMLEnvironment.dist.isClient()) RootSerpentClient.init(modBus, gameBus);
    }
}
