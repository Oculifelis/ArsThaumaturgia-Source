package com.arsthaumaturgia.weapon.giant;

import com.arsthaumaturgia.piece.PieceData;
import com.arsthaumaturgia.weapon.golem.BossWeaponItem;
import com.arsthaumaturgia.weapon.golem.SwingClock;
import com.arsthaumaturgia.weapon.golem.WeaponBurst;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResultHolder;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import org.jetbrains.annotations.Nullable;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * The Page Fan. Each hit throws a {@link PageFanPage} that sticks to the target. Using the fan closes it: every page flies
 * back, tears at what it was stuck to, and the held spell goes off on each of those creatures.
 */
public class PageFanItem extends BossWeaponItem {
    private static final int CLOSE_COOLDOWN = 20;

    public PageFanItem(Properties properties) {
        super(properties);
    }

    @Override
    protected void swung(ServerPlayer player, ItemStack stack, @Nullable LivingEntity struck) {
        int most = PieceData.whole("manuscript_fan.pages");
        // Pages on the way back are not in the fan yet either.
        if (struck == null || !struck.isAlive() || InkEntity.of(player, PageFanPage.class).size() >= most) return;
        var page = GiantWeaponContent.PAGE.get().create(player.serverLevel());
        if (page == null) return;
        page.aimAt(struck);
        page.place(player, stack, player.getEyePosition().subtract(0, 0.4, 0), PieceData.whole("manuscript_fan.page_ticks"), most);
    }

    @Override
    public InteractionResultHolder<ItemStack> use(Level level, Player player, InteractionHand hand) {
        ItemStack stack = player.getItemInHand(hand);
        if (hand != InteractionHand.MAIN_HAND) return InteractionResultHolder.pass(stack);
        List<PageFanPage> out = InkEntity.of(player, PageFanPage.class).stream().filter(page -> page.near(player)).toList();
        if (out.isEmpty()) return InteractionResultHolder.pass(stack);
        if (player instanceof ServerPlayer server) close(server, stack, out);
        return InteractionResultHolder.consume(stack);
    }

    private static void close(ServerPlayer player, ItemStack stack, List<PageFanPage> out) {
        Map<LivingEntity, Integer> stuck = new LinkedHashMap<>();
        for (PageFanPage page : out) {
            LivingEntity target = page.stuckTo();
            if (target != null && WeaponBurst.foe(player, target)) stuck.merge(target, 1, Integer::sum);
            page.comeBack();
        }
        SwingClock.mark(player);
        player.swing(InteractionHand.MAIN_HAND, true);
        player.level().playSound(null, player.blockPosition(), SoundEvents.BOOK_PUT, SoundSource.PLAYERS, 1.0F, 1.3F);
        float each = (float) PieceData.number("manuscript_fan.pull_damage");
        stuck.forEach((target, pages) -> WeaponBurst.hurt(target, player.damageSources().playerAttack(player), each * pages));
        WeaponBurst.cast(player, stack, List.copyOf(stuck.keySet()));
        player.getCooldowns().addCooldown(stack.getItem(), CLOSE_COOLDOWN);
        stack.hurtAndBreak(1, player, EquipmentSlot.MAINHAND);
    }
}
