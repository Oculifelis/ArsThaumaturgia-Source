package com.arsthaumaturgia.client;

import com.arsthaumaturgia.ArsThaumaturgia;
import com.arsthaumaturgia.item.BrassMageRobeItem;
import net.minecraft.client.model.HumanoidModel;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.ItemStack;
import software.bernie.geckolib.animatable.client.GeoRenderProvider;
import software.bernie.geckolib.model.GeoModel;
import software.bernie.geckolib.renderer.GeoArmorRenderer;

import java.util.function.Consumer;

/** Client side of the Brass Mage Robes: one shared geo model and texture for all four pieces. */
public final class BrassMageRobeRenderer {
    private static final ResourceLocation MODEL = ArsThaumaturgia.id("geo/brass_mage_robes.geo.json");
    private static final ResourceLocation TEXTURE = ArsThaumaturgia.id("textures/armor/brass_mage_robes.png");
    private static final ResourceLocation ANIM = ArsThaumaturgia.id("animations/brass_mage_robes.animation.json");

    public static class Model extends GeoModel<BrassMageRobeItem> {
        @Override
        public ResourceLocation getModelResource(BrassMageRobeItem animatable) {
            return MODEL;
        }

        @Override
        public ResourceLocation getTextureResource(BrassMageRobeItem animatable) {
            return TEXTURE;
        }

        @Override
        public ResourceLocation getAnimationResource(BrassMageRobeItem animatable) {
            return ANIM;
        }
    }

    public static void provide(Consumer<GeoRenderProvider> consumer) {
        consumer.accept(new GeoRenderProvider() {
            private GeoArmorRenderer<BrassMageRobeItem> renderer;

            @Override
            public <T extends LivingEntity> HumanoidModel<?> getGeoArmorRenderer(T entity, ItemStack stack, EquipmentSlot slot, HumanoidModel<T> original) {
                if (renderer == null) {
                    renderer = new GeoArmorRenderer<>(new Model());
                }
                return renderer;
            }
        });
    }

    private BrassMageRobeRenderer() {}
}
