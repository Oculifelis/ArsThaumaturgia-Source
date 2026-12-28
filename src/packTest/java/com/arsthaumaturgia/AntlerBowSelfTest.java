package com.arsthaumaturgia;

import com.arsthaumaturgia.piece.PieceData;
import com.arsthaumaturgia.weapon.bow.AntlerBowContent;
import com.arsthaumaturgia.weapon.bow.AntlerBowItem;
import com.arsthaumaturgia.weapon.bow.ArrowElement;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.projectile.AbstractArrow;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.phys.AABB;

import java.util.List;

/** The order of the Antler Bow's elements and what each one does. */
final class AntlerBowSelfTest extends StageSelfTest {
    private AntlerBowSelfTest(ServerLevel level, List<String> failures) throws ReflectiveOperationException {
        super(level, failures, "Wildroot Bow");
    }

    static void run(ServerLevel level, List<String> failures) throws ReflectiveOperationException {
        PiecesSelfTest.held(failures, "wildroot_bow");
        new AntlerBowSelfTest(level, failures).play();
    }

    @Override
    void scenes() {
        scene("sixteen shots", this::shots);
        scene("what the elements do", this::elements);
        scene("an earth arrow on Flux", this::reaction);
    }

    private void shots() {
        ServerPlayer player = login("at_bow");
        ItemStack bow = PiecesSelfTest.stack("wildroot_bow");
        player.setItemInHand(InteractionHand.MAIN_HAND, bow);
        player.getInventory().add(new ItemStack(Items.ARROW, 32));
        for (int i = 0; i < 16; i++) {
            ArrowElement shown = AntlerBowItem.next(bow);
            ArrowElement carried = shoot(player, bow).getExistingDataOrNull(AntlerBowContent.ELEMENT);
            ArrowElement wanted = ArrowElement.values()[i / 4];
            check(shown == wanted, "shot " + (i + 1) + " shows " + shown);
            check(carried == (i % 4 == 3 ? wanted : null), "shot " + (i + 1) + " carries " + carried);
        }
        check(AntlerBowItem.next(bow) == ArrowElement.FIRE, "the elements do not begin again after sixteen shots");
        // Fundamentum takes the arrows from the inventory at the end of the tick.
        advance(1);
        int left = held(player, stack -> stack.is(Items.ARROW));
        check(left == 16, "sixteen shots left " + left + " of 32 arrows");
    }

    private AbstractArrow shoot(ServerPlayer player, ItemStack bow) {
        bow.getItem().releaseUsing(bow, level, player, bow.getUseDuration(player) - 25);
        List<AbstractArrow> arrows = level.getEntitiesOfClass(AbstractArrow.class, new AABB(base).inflate(8));
        if (arrows.size() != 1) throw new IllegalStateException(arrows.size() + " arrows after one shot");
        arrows.getFirst().discard();
        return arrows.getFirst();
    }

    private void reaction() {
        ServerPlayer player = login("at_bow_react");
        Mob target = mob(EntityType.IRON_GOLEM, base.north(3), true);
        for (ArrowElement element : new ArrowElement[]{null, ArrowElement.EARTH}) {
            AbstractArrow arrow = new net.minecraft.world.entity.projectile.Arrow(level, player, new ItemStack(Items.ARROW), PiecesSelfTest.stack("wildroot_bow"));
            if (element != null) arrow.setData(AntlerBowContent.ELEMENT, element);
            target.invulnerableTime = 0;
            List<String> seen = reactions(target, () -> target.hurt(level.damageSources().arrow(arrow, player), 2));
            List<String> wanted = element == null ? List.of() : List.of("ars_thaumaturgia:verdant_purge");
            check(seen.equals(wanted), "an arrow with " + element + " on Flux set off " + seen + ", wanted " + wanted);
            advance(2);
        }
    }

    private void elements() {
        ServerPlayer player = login("at_bow_hit");
        ItemStack bow = PiecesSelfTest.stack("wildroot_bow");
        for (ArrowElement element : ArrowElement.values()) {
            Mob target = mob(EntityType.COW, base.north(3).east(element.ordinal()), true);
            AbstractArrow made = new net.minecraft.world.entity.projectile.Arrow(level, player, new ItemStack(Items.ARROW), bow);
            made.setData(AntlerBowContent.ELEMENT, element);
            CompoundTag saved = new CompoundTag();
            made.saveWithoutId(saved);
            AbstractArrow arrow = EntityType.ARROW.create(level);
            arrow.load(saved);
            check(arrow.getExistingDataOrNull(AntlerBowContent.ELEMENT) == element, "a saved arrow lost " + element);
            target.hurt(level.damageSources().arrow(arrow, player), 2);
            double wanted = 2 + PieceData.number("wildroot_bow.extra_damage");
            check(near(lost(target), wanted, 0.1), element + " did " + lost(target) + " damage, wanted " + wanted);
            check(switch (element) {
                case FIRE -> target.getRemainingFireTicks() > 0;
                case WATER -> target.hasEffect(MobEffects.MOVEMENT_SLOWDOWN);
                case EARTH -> target.hasEffect(MobEffects.WEAKNESS);
                case AIR -> target.getDeltaMovement().y > 0.3;
            }, element + " left no effect");
        }
    }
}
