package com.arsthaumaturgia.item;

import com.arsthaumaturgia.ArsThaumaturgia;
import com.arsthaumaturgia.data.ATDataTables;
import com.hollingsworth.arsnouveau.api.mana.IManaDiscountEquipment;
import com.hollingsworth.arsnouveau.api.perk.PerkAttributes;
import net.minecraft.ChatFormatting;
import net.minecraft.core.Holder;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.EquipmentSlotGroup;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.item.ArmorItem;
import net.minecraft.world.item.ArmorMaterial;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.component.ItemAttributeModifiers;
import software.bernie.geckolib.animatable.GeoItem;
import software.bernie.geckolib.animatable.client.GeoRenderProvider;
import software.bernie.geckolib.animatable.instance.AnimatableInstanceCache;
import software.bernie.geckolib.animation.AnimatableManager;
import software.bernie.geckolib.util.GeckoLibUtil;

import java.util.List;
import java.util.function.Consumer;

/**
 * One piece of the Brass Mage Robes: a GeckoLib armour piece like Ars Nouveau's mage armour.
 * Armour, toughness, max mana, mana regen and the spell cost discount come from the mage_robes data table.
 */
public class BrassMageRobeItem extends ArmorItem implements GeoItem, IManaDiscountEquipment {
    private final AnimatableInstanceCache cache = GeckoLibUtil.createInstanceCache(this);

    public BrassMageRobeItem(Holder<ArmorMaterial> material, Type type, Properties props) {
        super(material, type, props);
    }

    private ATDataTables.MageRobeStats stats() {
        return ATDataTables.mageRobe(BuiltInRegistries.ITEM.getKey(this));
    }

    @Override
    public ItemAttributeModifiers getDefaultAttributeModifiers(ItemStack stack) {
        ATDataTables.MageRobeStats s = stats();
        if (s == null) {
            return super.getDefaultAttributeModifiers(stack);
        }
        EquipmentSlotGroup group = EquipmentSlotGroup.bySlot(getType().getSlot());
        String part = getType().getName();
        ItemAttributeModifiers.Builder b = ItemAttributeModifiers.builder();
        if (s.armor() > 0) {
            b.add(Attributes.ARMOR, new AttributeModifier(ArsThaumaturgia.id("mage_robe_armor_" + part), s.armor(), AttributeModifier.Operation.ADD_VALUE), group);
        }
        if (s.toughness() > 0) {
            b.add(Attributes.ARMOR_TOUGHNESS, new AttributeModifier(ArsThaumaturgia.id("mage_robe_toughness_" + part), s.toughness(), AttributeModifier.Operation.ADD_VALUE), group);
        }
        if (s.maxMana() > 0) {
            b.add(PerkAttributes.MAX_MANA, new AttributeModifier(ArsThaumaturgia.id("mage_robe_max_mana_" + part), s.maxMana(), AttributeModifier.Operation.ADD_VALUE), group);
        }
        if (s.manaRegen() > 0) {
            b.add(PerkAttributes.MANA_REGEN_BONUS, new AttributeModifier(ArsThaumaturgia.id("mage_robe_mana_regen_" + part), s.manaRegen(), AttributeModifier.Operation.ADD_VALUE), group);
        }
        return b.build();
    }

    @Override
    public int getManaDiscount(ItemStack stack) {
        ATDataTables.MageRobeStats s = stats();
        return s != null ? s.discount() : 0;
    }

    @Override
    public void appendHoverText(ItemStack stack, TooltipContext ctx, List<Component> tooltip, TooltipFlag flag) {
        super.appendHoverText(stack, ctx, tooltip, flag);
        int discount = getManaDiscount(stack);
        if (discount > 0) {
            tooltip.add(Component.translatable("tooltip.ars_thaumaturgia.mage_robe_discount", discount).withStyle(ChatFormatting.BLUE));
        }
    }

    @Override
    public net.minecraft.resources.ResourceLocation getArmorTexture(ItemStack stack, net.minecraft.world.entity.Entity entity,
            net.minecraft.world.entity.EquipmentSlot slot, ArmorMaterial.Layer layer, boolean innerModel) {
        return ArsThaumaturgia.id("textures/armor/brass_mage_robes.png");
    }

    @Override
    public void registerControllers(AnimatableManager.ControllerRegistrar controllers) {
    }

    @Override
    public AnimatableInstanceCache getAnimatableInstanceCache() {
        return cache;
    }

    @Override
    public void createGeoRenderer(Consumer<GeoRenderProvider> consumer) {
        com.arsthaumaturgia.client.BrassMageRobeRenderer.provide(consumer);
    }
}
