package com.arsthaumaturgia.piece;

import com.arsthaumaturgia.ArsThaumaturgia;
import com.arsthaumaturgia.registry.ATRegistry;
import com.fundamentum.boss.BossSpec;
import com.fundamentum.boss.Bosses;
import net.minecraft.core.Registry;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.MobCategory;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.Item;
import net.minecraft.world.level.block.Block;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.event.lifecycle.FMLCommonSetupEvent;
import net.neoforged.neoforge.event.BuildCreativeModeTabContentsEvent;
import net.neoforged.neoforge.event.entity.EntityAttributeCreationEvent;
import net.neoforged.neoforge.registries.DeferredBlock;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredItem;
import net.neoforged.neoforge.registries.DeferredRegister;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.function.Supplier;

/**
 * The registrations of one package. When its switch is off nothing is registered and every holder stays unbound, so ask
 * {@link #on()} before using one.
 */
public final class PieceRegister {
    private final boolean on;
    private final DeferredRegister.Items items = DeferredRegister.createItems(ArsThaumaturgia.MODID);
    private final DeferredRegister.Blocks blocks = DeferredRegister.createBlocks(ArsThaumaturgia.MODID);
    private final Map<ResourceKey<?>, DeferredRegister<?>> others = new LinkedHashMap<>();
    private final List<DeferredItem<?>> tab = new ArrayList<>();
    private final Map<Supplier<? extends EntityType<? extends LivingEntity>>, Supplier<AttributeSupplier.Builder>> attributes = new LinkedHashMap<>();
    private final Map<Supplier<? extends EntityType<?>>, Supplier<BossSpec>> bosses = new LinkedHashMap<>();

    public PieceRegister(boolean on) {
        this.on = on;
    }

    public boolean on() {
        return on;
    }

    /** An item that also shows in the mod's creative tab. */
    public <I extends Item> DeferredItem<I> item(String name, Supplier<I> factory) {
        DeferredItem<I> item = on ? items.register(name, factory) : DeferredItem.createItem(ArsThaumaturgia.id(name));
        tab.add(item);
        return item;
    }

    public <B extends Block> DeferredBlock<B> block(String name, Supplier<B> factory) {
        return on ? blocks.register(name, factory) : DeferredBlock.createBlock(ArsThaumaturgia.id(name));
    }

    public <B extends Block> DeferredBlock<B> blockWithItem(String name, Supplier<B> factory) {
        DeferredBlock<B> block = block(name, factory);
        item(name, () -> new BlockItem(block.get(), new Item.Properties()));
        return block;
    }

    public <E extends Entity> DeferredHolder<EntityType<?>, EntityType<E>> entity(String name, MobCategory category, EntityType.EntityFactory<E> factory,
                                                                                 float width, float height) {
        return register(Registries.ENTITY_TYPE, name, () -> EntityType.Builder.of(factory, category).sized(width, height)
                .clientTrackingRange(10).build(ArsThaumaturgia.MODID + ":" + name));
    }

    public <E extends LivingEntity> DeferredHolder<EntityType<?>, EntityType<E>> living(String name, MobCategory category, EntityType.EntityFactory<E> factory,
                                                                                       float width, float height, Supplier<AttributeSupplier.Builder> stats) {
        DeferredHolder<EntityType<?>, EntityType<E>> type = entity(name, category, factory, width, height);
        attributes.put(type, stats);
        return type;
    }

    /** A living entity with a Fundamentum boss fight on it. */
    public <E extends LivingEntity> DeferredHolder<EntityType<?>, EntityType<E>> boss(String name, EntityType.EntityFactory<E> factory, float width, float height,
                                                                                     Supplier<AttributeSupplier.Builder> stats, Supplier<BossSpec> spec) {
        DeferredHolder<EntityType<?>, EntityType<E>> type = living(name, MobCategory.MONSTER, factory, width, height, stats);
        bosses.put(type, spec);
        return type;
    }

    /** Anything else: block entities, sounds, particles, effects, data components. */
    @SuppressWarnings("unchecked")
    public <R, T extends R> DeferredHolder<R, T> register(ResourceKey<? extends Registry<R>> registry, String name, Supplier<T> factory) {
        if (!on) return DeferredHolder.create(registry, ArsThaumaturgia.id(name));
        var register = (DeferredRegister<R>) others.computeIfAbsent(registry, key -> DeferredRegister.create(registry, ArsThaumaturgia.MODID));
        return register.register(name, factory);
    }

    /** Call once, after every field of the package's class is filled. */
    public void init(IEventBus modBus) {
        if (!on) return;
        blocks.register(modBus);
        items.register(modBus);
        others.values().forEach(r -> r.register(modBus));
        modBus.addListener((EntityAttributeCreationEvent event) -> attributes.forEach((type, stats) -> event.put(type.get(), stats.get().build())));
        modBus.addListener((FMLCommonSetupEvent event) -> event.enqueueWork(() -> bosses.forEach((type, spec) -> Bosses.register(type.get(), spec.get()))));
        modBus.addListener((BuildCreativeModeTabContentsEvent event) -> {
            if (event.getTab() == ATRegistry.CREATIVE_TAB.get()) tab.forEach(event::accept);
        });
    }
}
