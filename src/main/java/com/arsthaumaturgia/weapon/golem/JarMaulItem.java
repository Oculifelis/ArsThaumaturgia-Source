package com.arsthaumaturgia.weapon.golem;

import com.arsthaumaturgia.fx.ATFx;
import com.arsthaumaturgia.piece.PieceData;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResultHolder;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.level.Level;
import org.jetbrains.annotations.Nullable;

import java.util.List;

/**
 * The Jar Maul. Hits fill the jar in its head with Source. Using it with a full jar slams the ground, which empties the jar
 * and sends out a shockwave that carries the held spell to every creature around.
 */
public class JarMaulItem extends BossWeaponItem {
    private static final int SLAM_COOLDOWN = 20;

    public JarMaulItem(Properties properties) {
        super(properties);
    }

    public static int source(ItemStack stack) {
        return Math.min(stack.getOrDefault(GolemWeaponContent.JAR_SOURCE.get(), 0), capacity());
    }

    private static int capacity() {
        return PieceData.whole("source_maul.capacity");
    }

    @Override
    protected void swung(ServerPlayer player, ItemStack stack, @Nullable LivingEntity struck) {
        int before = source(stack);
        if (struck == null || before >= capacity()) return;
        int now = Math.min(capacity(), before + PieceData.whole("source_maul.per_hit"));
        stack.set(GolemWeaponContent.JAR_SOURCE.get(), now);
        ATFx.spawnArcBeam(player.serverLevel(), struck.blockPosition().above(), player.blockPosition().above(), ATFx.SOURCE_VIOLET, 6);
        if (now >= capacity()) {
            player.level().playSound(null, player.blockPosition(), SoundEvents.AMETHYST_BLOCK_CHIME, SoundSource.PLAYERS, 1.0F, 0.8F);
        }
    }

    @Override
    public InteractionResultHolder<ItemStack> use(Level level, Player player, InteractionHand hand) {
        ItemStack stack = player.getItemInHand(hand);
        if (hand != InteractionHand.MAIN_HAND || source(stack) < capacity() || !player.onGround()) return InteractionResultHolder.pass(stack);
        if (player instanceof ServerPlayer server) slam(server, stack);
        return InteractionResultHolder.consume(stack);
    }

    private static void slam(ServerPlayer player, ItemStack stack) {
        ServerLevel level = player.serverLevel();
        double radius = PieceData.number("source_maul.slam_radius");
        SwingClock.mark(player);
        player.swing(InteractionHand.MAIN_HAND, true);
        stack.remove(GolemWeaponContent.JAR_SOURCE.get());
        level.playSound(null, player.blockPosition(), SoundEvents.MACE_SMASH_GROUND, SoundSource.PLAYERS, 1.0F, 0.8F);
        for (int ring = 1; ring <= 3; ring++) ATFx.spawnAuraRing(level, player.blockPosition(), ATFx.SOURCE_VIOLET, 12 * ring, radius * ring / 3, 0.2);

        List<LivingEntity> caught = WeaponBurst.foes(player, player.getBoundingBox().inflate(radius, 1.5, radius)).stream()
                .filter(e -> e.distanceToSqr(player) <= radius * radius && player.hasLineOfSight(e)).toList();
        for (LivingEntity target : caught) {
            WeaponBurst.hurt(target, level.damageSources().playerAttack(player), (float) PieceData.number("source_maul.slam_damage"));
            target.knockback(0.8, player.getX() - target.getX(), player.getZ() - target.getZ());
            target.hurtMarked = true;
        }
        WeaponBurst.cast(player, stack, caught);
        player.getCooldowns().addCooldown(stack.getItem(), SLAM_COOLDOWN);
        stack.hurtAndBreak(1, player, EquipmentSlot.MAINHAND);
    }

    @Override
    public void appendHoverText(ItemStack stack, TooltipContext context, List<Component> tooltip, TooltipFlag flag) {
        super.appendHoverText(stack, context, tooltip, flag);
        tooltip.add(Component.translatable("tooltip.ars_thaumaturgia.source_maul.fill", source(stack), capacity()).withStyle(ChatFormatting.LIGHT_PURPLE));
    }
}
