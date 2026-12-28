package com.arsthaumaturgia.item;

import com.arsthaumaturgia.ArsThaumaturgia;
import com.arsthaumaturgia.compat.ATResearchGate;
import com.arsthaumaturgia.data.ATDataTables;
import com.arsthaumaturgia.data.ATProgression;
import com.arsthaumaturgia.fx.ATFx;
import com.arsthaumaturgia.registry.ATRegistry;
import com.arsthaumaturgia.spell.SourceFocusAffinity;
import com.hollingsworth.arsnouveau.api.item.IScribeable;
import com.hollingsworth.arsnouveau.api.registry.SpellCasterRegistry;
import com.hollingsworth.arsnouveau.api.spell.AbstractCaster;
import com.hollingsworth.arsnouveau.api.spell.AbstractSpellPart;
import com.hollingsworth.arsnouveau.api.spell.Spell;
import com.hollingsworth.arsnouveau.common.block.tile.ScribesTile;
import com.leclowndu93150.thaumaturge.api.spell.CastStyle;
import com.leclowndu93150.thaumaturge.api.spell.SpellNode;
import com.leclowndu93150.thaumaturge.api.spell.Spells;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResultHolder;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.level.Level;

import java.util.List;
import java.util.Optional;

/**
 * Thaumaturge Wand Focus capable of binding and casting a custom Ars Nouveau Spell using Vis.
 * Registered in data/thaumaturge/data_maps/item/spell_focus.json across three tiers (Novice, Adept, Archmage).
 */
public class SourceFocusItem extends Item implements IScribeable {
    private final int focusTier;

    public SourceFocusItem(int focusTier, Properties properties) {
        super(properties.stacksTo(1));
        this.focusTier = focusTier;
    }

    public int focusTier() {
        return focusTier;
    }

    public int maxGlyphs() {
        return ATDataTables.focusPricing().maxGlyphsForTier(focusTier);
    }

    /** The chapter of this focus tier, when the player has not finished it. */
    public static Optional<ResourceLocation> missingChapter(Player player, ItemStack focus) {
        return ATResearchGate.missingChapter(player, ATProgression.FOCI, BuiltInRegistries.ITEM.getKey(focus.getItem()));
    }

    /**
     * Binds an Ars Nouveau Spell onto this focus, stamping both the Ars Spell component
     * and the matching Thaumaturge SpellNode so any Thaumaturge Wand/Staff/Gauntlet can cast it.
     */
    public boolean bindSpell(ItemStack focusStack, Spell arsSpell, Player player) {
        if (arsSpell == null || arsSpell.isEmpty() || !arsSpell.isValid()) {
            return false;
        }
        var chapter = missingChapter(player, focusStack);
        if (chapter.isPresent()) {
            ATResearchGate.showRequired(player, chapter.get());
            return false;
        }
        int maxGlyphs = maxGlyphs();
        if (arsSpell.size() > maxGlyphs) {
            if (player != null) {
                player.displayClientMessage(Component.translatable("message.ars_thaumaturgia.focus_too_many_glyphs", maxGlyphs).withStyle(ChatFormatting.RED), true);
            }
            return false;
        }
        for (AbstractSpellPart part : arsSpell.recipe()) {
            if (part.getConfigTier().value > focusTier) {
                if (player != null) {
                    player.displayClientMessage(Component.translatable("message.ars_thaumaturgia.focus_tier_too_low", part.getConfigTier().value).withStyle(ChatFormatting.RED), true);
                }
                return false;
            }
        }

        focusStack.set(ATRegistry.BOUND_ARS_SPELL.get(), arsSpell);

        // Stamp Thaumaturge Spell with root -> ars_cast behavior so wands & focus pouches recognize it immediately.
        SpellNode origin = SpellNode.of(com.leclowndu93150.thaumaturge.api.spell.Spell.ORIGIN)
                .then(SourceFocusAffinity.bridgeNode(arsSpell));
        Spells.setSpell(focusStack, new com.leclowndu93150.thaumaturge.api.spell.Spell(CastStyle.INSTANT, origin));

        if (player != null && player.level() instanceof ServerLevel sl) {
            ATFx.spawnBurst(sl, player.blockPosition().above(), arsSpell.color(), ATFx.BRASS_GOLD, 12);
            player.displayClientMessage(Component.translatable("message.ars_thaumaturgia.focus_bound",
                    arsSpell.name().isEmpty() ? arsSpell.getDisplayString() : arsSpell.name()).withStyle(ChatFormatting.LIGHT_PURPLE), true);
        }
        return true;
    }

    @Override
    public boolean onScribe(Level world, BlockPos pos, Player player, InteractionHand handIn, ItemStack thisStack) {
        ItemStack held = player.getItemInHand(handIn);
        AbstractCaster<?> caster = SpellCasterRegistry.from(held);
        if (caster == null) return false;
        Spell spell = caster.getSpell();
        if (spell == null || spell.isEmpty()) return false;
        if (!world.isClientSide) {
            if (!bindSpell(thisStack, spell, player)) return false;
            // The focus is changed where it lies, so the table has to be told to save it.
            if (world.getBlockEntity(pos) instanceof ScribesTile tile && tile.getLogicTile() != null) tile.getLogicTile().setChanged();
            return true;
        }
        return true;
    }

    @Override
    public InteractionResultHolder<ItemStack> use(Level level, Player player, InteractionHand hand) {
        ItemStack focusStack = player.getItemInHand(hand);
        if (player.isShiftKeyDown()) {
            InteractionHand otherHand = hand == InteractionHand.MAIN_HAND ? InteractionHand.OFF_HAND : InteractionHand.MAIN_HAND;
            ItemStack otherStack = player.getItemInHand(otherHand);
            AbstractCaster<?> caster = SpellCasterRegistry.from(otherStack);
            if (caster != null) {
                Spell spell = caster.getSpell();
                if (spell != null && !spell.isEmpty()) {
                    if (!level.isClientSide && bindSpell(focusStack, spell, player)) {
                        return InteractionResultHolder.success(focusStack);
                    }
                    return InteractionResultHolder.sidedSuccess(focusStack, level.isClientSide);
                }
            }
        }
        return super.use(level, player, hand);
    }

    public static float computeVisCost(Spell arsSpell) {
        if (arsSpell == null || arsSpell.isEmpty()) return 1.0f;
        ATDataTables.ArsFocusPricing pricing = ATDataTables.focusPricing();
        return Math.max(pricing.minVisCost(), (float) (arsSpell.getCost() * pricing.visPerMana()));
    }

    @Override
    public void appendHoverText(ItemStack stack, TooltipContext context, List<Component> tooltip, TooltipFlag flag) {
        super.appendHoverText(stack, context, tooltip, flag);
        tooltip.add(Component.translatable("tooltip.ars_thaumaturgia.source_focus.tier", focusTier, maxGlyphs())
                .withStyle(ChatFormatting.GOLD));
        Spell bound = stack.get(ATRegistry.BOUND_ARS_SPELL.get());
        if (bound != null && !bound.isEmpty()) {
            String primal = SourceFocusAffinity.primal(bound);
            if (!bound.name().isEmpty()) {
                tooltip.add(Component.literal(bound.name()).withStyle(ChatFormatting.LIGHT_PURPLE));
            }
            tooltip.add(Component.literal(bound.getDisplayString()).withStyle(ChatFormatting.GRAY));
            tooltip.add(Component.translatable("tooltip.ars_thaumaturgia.source_focus.affinity",
                    Component.translatable(primal == null ? "tooltip.ars_thaumaturgia.source_focus.balanced"
                            : "aspect.thaumaturge." + primal)).withStyle(ChatFormatting.AQUA));
            tooltip.add(Component.translatable("tooltip.ars_thaumaturgia.source_focus.vis_cost",
                    String.format("%.1f", computeVisCost(bound))).withStyle(ChatFormatting.AQUA));
        } else {
            tooltip.add(Component.translatable("tooltip.ars_thaumaturgia.source_focus.empty").withStyle(ChatFormatting.DARK_GRAY));
        }
    }
}
