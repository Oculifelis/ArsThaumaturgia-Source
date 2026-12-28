package com.arsthaumaturgia.boss.giant;

import com.arsthaumaturgia.piece.PieceRegister;
import com.arsthaumaturgia.piece.Pieces;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.MobCategory;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.Rarity;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.loading.FMLEnvironment;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredItem;

public final class InkGiantContent {
    public static final PieceRegister REGISTER = new PieceRegister(Pieces.bosses());

    public static final DeferredHolder<EntityType<?>, EntityType<InkGiant>> INK_GIANT =
            REGISTER.boss("unwritten_hierophant", InkGiant::new, 3.0F, 7.4F, InkGiant::attributes, InkGiant::fight);
    public static final DeferredItem<Item> BLANK_PAGE = REGISTER.item("blank_page", () -> new Item(new Item.Properties().rarity(Rarity.RARE)));

    static final DeferredHolder<EntityType<?>, EntityType<InkGiantPage>> PAGE =
            REGISTER.entity("unwritten_hierophant_page", MobCategory.MISC, InkGiantPage::new, 0.6F, 0.6F);
    static final DeferredHolder<EntityType<?>, EntityType<InkPool>> POOL =
            REGISTER.entity("unwritten_hierophant_pool", MobCategory.MISC, InkPool::new, 5.0F, 0.5F);

    private InkGiantContent() {}

    public static void init(IEventBus modBus, IEventBus gameBus) {
        REGISTER.init(modBus);
        // A book still owed comes back with the bosses off too.
        gameBus.addListener(OwedBooks::onTick);
        if (!REGISTER.on()) return;
        InkGiantRules.init();
        gameBus.addListener(InkGiantCall::onUse);
        gameBus.addListener(InkGiantCall::onReset);
        gameBus.addListener(InkGiantCall::onDefeated);
        gameBus.addListener(EventPriority.LOWEST, SpellCopy::onCast);
        gameBus.addListener(SpellCopy::onDamage);
        if (FMLEnvironment.dist.isClient()) InkGiantClient.init(modBus, gameBus);
    }
}
