package com.arsthaumaturgia.weapon.spare;

import com.fundamentum.thrown.ThrownWeaponItem;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResultHolder;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.level.Level;

import java.util.List;
import java.util.UUID;
import java.util.function.Function;

/**
 * A chakram thrown with use as its own kind of {@link SpellThrown}. The stack stays in its slot while the ring flies and
 * only leaves the hand to look at: {@link LanceContent#IN_FLIGHT} on it names the ring, and is gone as soon as that ring is.
 */
public class SpellThrownItem extends ThrownWeaponItem {
    private final Function<Level, SpellThrown> thrown;
    private final String tooltip;

    public SpellThrownItem(Properties properties, Function<Level, SpellThrown> thrown, String tooltip) {
        super(properties);
        this.thrown = thrown;
        this.tooltip = tooltip;
    }

    @Override
    public InteractionResultHolder<ItemStack> use(Level level, Player player, InteractionHand hand) {
        ItemStack held = player.getItemInHand(hand);
        if (held.has(LanceContent.IN_FLIGHT)) return InteractionResultHolder.pass(held);
        var ring = CheckedThrow.from(level, player, hand, (world, stack) -> thrown.apply(world));
        // A pack can make it fly one way only. Then it really leaves, to be picked up where it lands.
        if (ring != null && ring.stats().returning() && !ring.stats().consumable()) {
            ring.pickup = false;
            held.set(LanceContent.IN_FLIGHT, ring.getUUID());
            if (player.getItemInHand(hand) != held) player.setItemInHand(hand, held);
        }
        return InteractionResultHolder.success(player.getItemInHand(hand));
    }

    @Override
    public void inventoryTick(ItemStack stack, Level level, Entity holder, int slot, boolean selected) {
        if (!(level instanceof ServerLevel server)) return;
        UUID ring = stack.get(LanceContent.IN_FLIGHT);
        if (ring != null && !(server.getEntity(ring) instanceof SpellThrown)) stack.remove(LanceContent.IN_FLIGHT);
    }

    /** Whether the ring of this stack is in the air, so the player's hand has to look empty. */
    public static boolean away(LivingEntity holder, ItemStack stack) {
        // Only a player's inventory clears the mark, so nobody else may hide the stack for it.
        return holder instanceof Player && stack.getItem() instanceof SpellThrownItem && stack.has(LanceContent.IN_FLIGHT);
    }

    @Override
    public void appendHoverText(ItemStack stack, TooltipContext context, List<Component> lines, TooltipFlag flag) {
        lines.add(Component.translatable(tooltip).withStyle(ChatFormatting.GRAY));
    }
}
