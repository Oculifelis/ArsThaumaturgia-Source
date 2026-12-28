package com.arsthaumaturgia;

import com.arsthaumaturgia.piece.PieceData;
import com.arsthaumaturgia.registry.ATRegistry;
import com.arsthaumaturgia.weapon.golem.CircleBladeItem;
import com.arsthaumaturgia.weapon.golem.CircleGlaiveItem;
import com.arsthaumaturgia.weapon.golem.JarMaulItem;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.projectile.Arrow;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.Vec3;

import java.util.List;

/** The Jar Maul's jar and slam, and the Circle Glaive's four quarters. */
final class GolemWeaponSelfTest extends StageSelfTest {
    private GolemWeaponSelfTest(ServerLevel level, List<String> failures) throws ReflectiveOperationException {
        super(level, failures, "Golem weapons");
    }

    static void run(ServerLevel level, List<String> failures) throws ReflectiveOperationException {
        PiecesSelfTest.held(failures, "source_maul");
        PiecesSelfTest.held(failures, "fourfold_glaive");
        PiecesSelfTest.held(failures, "spellguard_blade");
        new GolemWeaponSelfTest(level, failures).play();
    }

    @Override
    void scenes() {
        scene("Source Maul", this::jarMaul);
        scene("Fourfold Glaive", this::circleGlaive);
        scene("Spellguard Blade", this::circleBlade);
    }

    private void jarMaul() throws Exception {
        ServerPlayer player = login("at_maul");
        ItemStack maul = new ItemStack(item("ars_thaumaturgia:source_maul"));
        Mob near = mob(EntityType.IRON_GOLEM, base.north(2), true);
        Mob side = mob(EntityType.IRON_GOLEM, base.east(3), true);
        Mob far = mob(EntityType.IRON_GOLEM, base.north(9), true);
        player.setItemInHand(InteractionHand.MAIN_HAND, maul);
        advance(60);

        use(player, maul);
        check(lost(near) == 0, "an empty jar slammed");
        int full = PieceData.whole("source_maul.capacity"), each = PieceData.whole("source_maul.per_hit");
        player.attack(near);
        check(JarMaulItem.source(maul) == each, "one hit left " + JarMaulItem.source(maul) + " Source in the jar, wanted " + each);
        near.invulnerableTime = 0;
        player.attack(near);
        check(JarMaulItem.source(maul) == each, "a second hit in the same tick filled the jar too");
        fill(player, near, full / each + 1);
        check(JarMaulItem.source(maul) == full, "the jar holds " + JarMaulItem.source(maul) + " after enough hits, wanted " + full);

        float bare = slam(player, maul, near, side, 0);
        check(near(bare, PieceData.number("source_maul.slam_damage"), 0.1), "a slam without a spell did " + bare + " damage");
        check(JarMaulItem.source(maul) == 0, "the slam left " + JarMaulItem.source(maul) + " Source in the jar");
        check(lost(far) == 0, "the slam reached 9 blocks");

        // An empty aura keeps the filling hits from casting anything.
        maul.set(ATRegistry.BOUND_ARS_SPELL.get(), WeaponSelfTest.harm());
        fill(player, near, full / each + 1);
        stillAura(level, player.blockPosition(), () -> {
            float cast = slam(player, maul, near, side, 100);
            float paid = 100 - vis(player.blockPosition());
            saw("bare slam {}, with Harm {}, Vis for two creatures {}", bare, cast, paid);
            check(cast >= bare + 3, "Harm added " + (cast - bare) + " damage to the slam");
            check(near(paid, 2 * WeaponSelfTest.price(), 0.3), "two creatures took " + paid + " Vis, the price is " + WeaponSelfTest.price() + " each");
        });
    }

    private void fill(ServerPlayer player, LivingEntity target, int hits) {
        for (int i = 0; i < hits; i++) {
            advance(60);
            target.setHealth(target.getMaxHealth());
            aura(player.blockPosition(), 0);
            player.attack(target);
        }
    }

    /** Slams between two healed creatures and returns the least damage either took. */
    private float slam(ServerPlayer player, ItemStack maul, LivingEntity a, LivingEntity b, float vis) {
        advance(60);
        a.setHealth(a.getMaxHealth());
        b.setHealth(b.getMaxHealth());
        stand(player, base);
        aura(player.blockPosition(), vis);
        use(player, maul);
        return Math.min(lost(a), lost(b));
    }

    private void circleBlade() throws Exception {
        ServerPlayer player = login("at_blade");
        ItemStack blade = new ItemStack(item("ars_thaumaturgia:spellguard_blade"));
        blade.set(ATRegistry.BOUND_ARS_SPELL.get(), WeaponSelfTest.harm());
        player.setItemInHand(InteractionHand.MAIN_HAND, blade);
        Mob golem = mob(EntityType.IRON_GOLEM, base.north(8), true);
        advance(40);
        look(player, golem.getBoundingBox().getCenter());

        check(shoot(player, player.getLookAngle().scale(-1)) > 0, "an arrow did nothing with the circle closed");
        player.gameMode.useItem(player, level, blade, InteractionHand.MAIN_HAND);
        advance(PieceData.whole("spellguard_blade.open_ticks") + 2);
        check(CircleBladeItem.open(player), "the circle did not open");
        int worn = blade.getDamageValue();
        check(shoot(player, player.getLookAngle().scale(-1)) == 0, "an arrow from the front came through the circle");
        check(blade.getDamageValue() == worn + 1, "stopping one arrow wore the blade by " + (blade.getDamageValue() - worn));
        check(shoot(player, player.getLookAngle()) > 0, "the circle stopped an arrow from behind");

        stillAura(level, player.blockPosition(), () -> {
            aura(player.blockPosition(), 100);
            look(player, golem.getBoundingBox().getCenter());
            player.releaseUsingItem();
            check(CircleBladeItem.ready(blade, level.getGameTime()), "closing the circle did not ready the spell");
            advance(20);
            player.swing(InteractionHand.MAIN_HAND);
            check(lost(golem) > 0, "the swing after the circle did not cast on the creature ahead");
            check(!CircleBladeItem.ready(blade, level.getGameTime()), "the spell stayed ready after it was cast");
            float before = lost(golem);
            advance(60);
            player.swing(InteractionHand.MAIN_HAND);
            check(lost(golem) == before, "a swing without the circle cast the spell");
        });
    }

    /** Shoots an arrow at the player's chest along this way and returns the damage it did. */
    private float shoot(ServerPlayer player, Vec3 way) {
        player.setHealth(player.getMaxHealth());
        player.invulnerableTime = 0;
        Vec3 chest = player.position().add(0, 1.2, 0);
        Arrow arrow = new Arrow(EntityType.ARROW, level);
        arrow.setPos(chest.subtract(way.scale(2)));
        arrow.shoot(way.x, way.y, way.z, 1.5F, 0);
        level.addFreshEntity(arrow);
        advance(6);
        arrow.discard();
        return player.getMaxHealth() - player.getHealth();
    }

    private void circleGlaive() {
        ServerPlayer player = login("at_glaive");
        ItemStack glaive = new ItemStack(item("ars_thaumaturgia:fourfold_glaive"));
        Mob golem = mob(EntityType.IRON_GOLEM, base.north(6), true);
        player.setItemInHand(InteractionHand.MAIN_HAND, glaive);
        advance(40);
        look(player, golem.getBoundingBox().getCenter());

        for (int i = 1; i <= 3; i++) {
            player.swing(InteractionHand.MAIN_HAND);
            player.swing(InteractionHand.MAIN_HAND);
            check(quarters(glaive) == i, "after swing " + i + " the circle has " + quarters(glaive) + " quarters");
            advance(30);
        }
        check(lost(golem) == 0, "three swings already did " + lost(golem) + " damage");
        player.swing(InteractionHand.MAIN_HAND);
        double wanted = 4 * PieceData.number("fourfold_glaive.element_damage");
        check(near(lost(golem), wanted, 0.1), "the closed circle did " + lost(golem) + " damage, wanted " + wanted);
        check(golem.getRemainingFireTicks() > 0 && golem.hasEffect(MobEffects.MOVEMENT_SLOWDOWN) && golem.hasEffect(MobEffects.WEAKNESS),
                "the closed circle did not leave fire, Slowness and Weakness");
        check(quarters(glaive) == 0, "the closed circle left " + quarters(glaive) + " quarters");

        advance(30);
        player.swing(InteractionHand.MAIN_HAND);
        check(quarters(glaive) == 1, "a new circle did not start");
        for (int i = 0; i < 2; i++) {
            advance(30);
            player.swing(InteractionHand.MAIN_HAND);
        }
        advance(30);
        golem.setHealth(golem.getMaxHealth());
        List<String> seen = reactions(golem, () -> player.swing(InteractionHand.MAIN_HAND));
        // The fire left by the first circle can meet the water of this one too, which is a reaction of its own.
        check(seen.stream().distinct().count() == seen.size() && seen.stream().filter(id -> id.equals("ars_thaumaturgia:verdant_purge")
                || id.equals("ars_thaumaturgia:alchemical_flash")).count() == 1, "the closed circle on Flux set off " + seen);
        advance(30);
        player.swing(InteractionHand.MAIN_HAND);
        advance(PieceData.whole("fourfold_glaive.fade_ticks") + 2);
        check(quarters(glaive) == 0, "the circle did not fade");

        golem.discard();
        for (int i = 0; i < 4; i++) {
            player.swing(InteractionHand.MAIN_HAND);
            advance(30);
        }
        check(quarters(glaive) == 3, "with nobody there the last quarter did not wait");
        Mob next = mob(EntityType.IRON_GOLEM, base.north(2), true);
        player.attack(next);
        check(lost(next) > wanted, "the waiting circle did not close on the creature it hit, " + lost(next) + " damage");
        check(quarters(glaive) == 0, "the waiting circle stayed after it closed");
    }

    private int quarters(ItemStack glaive) {
        return CircleGlaiveItem.quarters(glaive, level.getGameTime());
    }
}
