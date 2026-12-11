package com.arsthaumaturgia.compat.bases;

import com.arsthaumaturgia.ArsThaumaturgia;
import com.thaumaturgicbases.TBComponents;
import com.thaumaturgicbases.node.TBNodes;
import com.thaumaturgicbases.revolver.TBRevolver;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.renderer.block.model.ItemOverrides;
import net.minecraft.client.resources.model.BakedModel;
import net.minecraft.client.resources.model.ModelResourceLocation;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.client.event.ModelEvent;
import net.neoforged.neoforge.client.model.BakedModelWrapper;
import org.jetbrains.annotations.Nullable;

import java.util.List;
import java.util.Map;
import java.util.function.Function;

/**
 * Thaumic Bases picks its node focus and revolver models only for its own ids. These wrappers show ours: the
 * Sourcebloom focus, and a revolver fitted with one of our frames.
 */
final class BasesModels {
    private static final List<String> FRAMES = List.of("sigil", "glyph", "overcharge");

    private BasesModels() {}

    static void init(IEventBus modBus) {
        modBus.addListener(BasesModels::additional);
        modBus.addListener(BasesModels::bake);
    }

    private static ModelResourceLocation extra(String path) {
        return ModelResourceLocation.standalone(ArsThaumaturgia.id(path));
    }

    private static void additional(ModelEvent.RegisterAdditional event) {
        event.register(extra("item/node_focus_sourcebloom"));
        for (String f : FRAMES) event.register(extra("item/revolver/" + f));
    }

    private static void bake(ModelEvent.ModifyBakingResult event) {
        Map<ModelResourceLocation, BakedModel> models = event.getModels();
        wrap(models, TBNodes.NODE_FOCUS.get(), stack -> {
            ResourceLocation id = stack.get(TBComponents.NODE_FOCUS.get());
            return id != null && id.equals(ArsThaumaturgia.id("sourcebloom")) ? models.get(extra("item/node_focus_sourcebloom")) : null;
        });
        wrap(models, TBRevolver.REVOLVER.get(), stack -> {
            TBRevolver.Level frame = stack.get(TBRevolver.SLOT_COMPONENTS.get(TBRevolver.FRAME_SLOT).get());
            if (frame == null || !frame.upgrade().getNamespace().equals(ArsThaumaturgia.MODID)) return null;
            if (!FRAMES.contains(frame.upgrade().getPath())) return null;
            return models.get(extra("item/revolver/" + frame.upgrade().getPath()));
        });
    }

    private static void wrap(Map<ModelResourceLocation, BakedModel> models, Item item, Function<ItemStack, @Nullable BakedModel> pick) {
        ModelResourceLocation key = ModelResourceLocation.inventory(BuiltInRegistries.ITEM.getKey(item));
        BakedModel original = models.get(key);
        if (original == null) return;
        ItemOverrides inner = original.getOverrides();
        ItemOverrides outer = new ItemOverrides() {
            @Override
            public @Nullable BakedModel resolve(BakedModel model, ItemStack stack, @Nullable ClientLevel level, @Nullable LivingEntity entity, int seed) {
                BakedModel ours = pick.apply(stack);
                if (ours != null) return ours.getOverrides().resolve(ours, stack, level, entity, seed);
                return inner.resolve(model, stack, level, entity, seed);
            }
        };
        models.put(key, new BakedModelWrapper<>(original) {
            @Override
            public ItemOverrides getOverrides() {
                return outer;
            }
        });
    }
}
