package com.arsthaumaturgia.weapon.giant;

import com.arsthaumaturgia.piece.PieceRegister;
import com.arsthaumaturgia.piece.Pieces;
import net.minecraft.core.particles.ParticleType;
import net.minecraft.core.particles.SimpleParticleType;
import net.minecraft.core.registries.Registries;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.MobCategory;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.Rarity;
import net.minecraft.world.item.SwordItem;
import net.minecraft.world.item.Tiers;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.loading.FMLEnvironment;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredItem;

public final class GiantWeaponContent {
    public static final PieceRegister REGISTER = new PieceRegister(Pieces.bossWeapons());

    public static final DeferredItem<Item> FEATHER_PEN = REGISTER.item("hierophants_quill", () -> new FeatherPenItem(new Item.Properties().durability(1000)
            .rarity(Rarity.RARE).attributes(SwordItem.createAttributes(Tiers.DIAMOND, 3, -2.0F))));
    public static final DeferredItem<Item> PAGE_FAN = REGISTER.item("manuscript_fan", () -> new PageFanItem(new Item.Properties().durability(1000)
            .rarity(Rarity.RARE).attributes(SwordItem.createAttributes(Tiers.DIAMOND, 3, -1.8F))));
    public static final DeferredItem<Item> INKWELL_BLADE = REGISTER.item("inkwell_blade", () -> new InkwellBladeItem(new Item.Properties().durability(1200)
            .rarity(Rarity.RARE).attributes(SwordItem.createAttributes(Tiers.DIAMOND, 5, -2.4F))));

    static final DeferredHolder<EntityType<?>, EntityType<FeatherPenLine>> LINE =
            REGISTER.entity("hierophants_quill_line", MobCategory.MISC, FeatherPenLine::new, 0.25F, 0.25F);
    static final DeferredHolder<EntityType<?>, EntityType<PageFanPage>> PAGE =
            REGISTER.entity("manuscript_fan_page", MobCategory.MISC, PageFanPage::new, 0.4F, 0.4F);
    static final DeferredHolder<EntityType<?>, EntityType<InkwellBladePool>> POOL =
            REGISTER.entity("inkwell_blade_pool", MobCategory.MISC, InkwellBladePool::new, 1.0F, 0.1F);

    static final DeferredHolder<ParticleType<?>, SimpleParticleType> INK_STROKE = particle("ink_stroke");
    static final DeferredHolder<ParticleType<?>, SimpleParticleType> INK_DRIP = particle("ink_drip");
    static final DeferredHolder<ParticleType<?>, SimpleParticleType> INK_SPLAT = particle("ink_splat");

    private GiantWeaponContent() {}

    private static DeferredHolder<ParticleType<?>, SimpleParticleType> particle(String name) {
        return REGISTER.register(Registries.PARTICLE_TYPE, name, () -> new SimpleParticleType(false));
    }

    public static void init(IEventBus modBus, IEventBus gameBus) {
        REGISTER.init(modBus);
        if (REGISTER.on() && FMLEnvironment.dist.isClient()) GiantWeaponClient.init(modBus);
    }
}
