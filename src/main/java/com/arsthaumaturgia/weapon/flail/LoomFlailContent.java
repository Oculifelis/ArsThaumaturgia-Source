package com.arsthaumaturgia.weapon.flail;

import com.arsthaumaturgia.piece.PieceRegister;
import com.arsthaumaturgia.piece.Pieces;
import com.fundamentum.flail.Flails;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.Rarity;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.loading.FMLEnvironment;
import net.neoforged.neoforge.registries.DeferredItem;

public final class LoomFlailContent {
    public static final PieceRegister REGISTER = new PieceRegister(Pieces.bossWeapons());

    /** Swings through {@code #fundamentum:flails} and {@code fundamentum/flails/prism_flail.json}. */
    public static final DeferredItem<Item> PRISM_FLAIL = REGISTER.item("prism_flail", () -> new PrismFlailItem(new Item.Properties().durability(900).rarity(Rarity.RARE)));

    private LoomFlailContent() {}

    public static void init(IEventBus modBus, IEventBus gameBus) {
        REGISTER.init(modBus);
        if (!REGISTER.on()) return;
        Flails.hooks(PRISM_FLAIL.getId(), new PrismFlailHooks());
        if (FMLEnvironment.dist.isClient()) LoomFlailClient.init(modBus, gameBus);
    }
}
