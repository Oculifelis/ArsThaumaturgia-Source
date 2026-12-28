package com.arsthaumaturgia;

import com.arsthaumaturgia.registry.ATRegistry;
import com.arsthaumaturgia.weapon.spare.ChakramTrail;
import com.arsthaumaturgia.weapon.spare.LanceContent;
import com.arsthaumaturgia.weapon.spare.LanceThorn;
import com.arsthaumaturgia.weapon.spare.SpellThrownItem;
import com.arsthaumaturgia.weapon.spare.TrailChakram;
import com.arsthaumaturgia.weapon.thrown.LoomThrownContent;
import com.fundamentum.spear.ThrownSpear;
import com.fundamentum.thrown.ThrownWeapon;
import io.netty.buffer.Unpooled;
import net.minecraft.core.BlockPos;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.entity.EntityJoinLevelEvent;

import java.util.List;
import java.util.UUID;
import java.util.function.Consumer;

/** The three boss spears and a chakram, drawn, stabbed and thrown by a real player. */
final class BossLanceSelfTest extends StageSelfTest {
    private BossLanceSelfTest(ServerLevel level, List<String> failures) throws ReflectiveOperationException {
        super(level, failures, "boss lances");
    }

    static void run(ServerLevel level, List<String> failures) {
        for (String id : List.of("golem_lance", "lance_b", "oathbound_spear", "chakram_a")) PiecesSelfTest.held(failures, id);
        try {
            new BossLanceSelfTest(level, failures).play();
        } catch (ReflectiveOperationException e) {
            failures.add("boss lances could not start: " + e);
        }
    }

    @Override
    void scenes() {
        scene("golem lance beam", this::beam);
        scene("golem lance thrown", this::golemLanceThrown);
        scene("line of thorns", this::thorns);
        scene("thorns on uneven ground", this::thornsUneven);
        scene("spell of a lance that breaks", this::lastThorns);
        scene("throw that is refused", this::refused);
        scene("old spear flies back", this::spearBack);
        scene("chakram trail", this::trail);
        scene("chakram leaves the hand", this::ringAway);
        scene("spells written on the spear, the chakram and the lance", this::ownSpells);
    }

    private static void give(ServerPlayer player, Item item) {
        player.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(item));
    }

    private void draw(ServerPlayer player, Vec3 aim, int ticks) {
        look(player, aim);
        player.gameMode.useItem(player, level, player.getMainHandItem(), InteractionHand.MAIN_HAND);
        advance(ticks);
        player.releaseUsingItem();
    }

    private static Vec3 middle(LivingEntity e) {
        return e.getBoundingBox().getCenter();
    }

    private static Vec3 level(ServerPlayer player) {
        return player.getEyePosition().add(0, 0, -5);
    }

    private <E extends Entity> List<E> around(Class<E> type) {
        return level.getEntitiesOfClass(type, new AABB(base).inflate(40));
    }

    private void beam() {
        var player = login("ATBeam");
        var lance = LanceContent.GOLEM_LANCE.get();
        var first = mob(EntityType.IRON_GOLEM, base.north(5), true);
        var second = mob(EntityType.IRON_GOLEM, base.north(9), true);
        var pet = mob(EntityType.WOLF, base.north(3), true);
        pet.tame(player);
        // The wolf stands on a block so the beam passes through it.
        put(base.north(3), Blocks.GLASS.defaultBlockState());
        pet.setPos(Vec3.atBottomCenterOf(base.north(3).above()));
        give(player, lance);
        draw(player, level(player), 12);
        check(lost(first) == 0 && !player.getCooldowns().isOnCooldown(lance), "a half drawn lance fired and took " + lost(first) + " health");
        draw(player, level(player), 22);
        saw("beam {} and {} damage, wear {}", lost(first), lost(second), player.getMainHandItem().getDamageValue());
        check(near(lost(first), 12, 0.01) && near(lost(second), 12, 0.01), "the beam did " + lost(first) + " and " + lost(second) + " damage, wanted 12 to both");
        check(lost(pet) == 0, "the beam hurt the player's own wolf");
        check(player.getMainHandItem().getDamageValue() == 1, "a beam wore the lance by " + player.getMainHandItem().getDamageValue());
        check(player.getCooldowns().isOnCooldown(lance), "a beam did not start the cooldown");
        advance(45);
        check(!player.getCooldowns().isOnCooldown(lance), "the lance is still on cooldown after 45 ticks");
        first.setHealth(first.getMaxHealth());
        second.setHealth(second.getMaxHealth());
        for (int y = 0; y < 4; y++) for (int x = -2; x <= 2; x++) put(base.north(7).east(x).above(y), Blocks.STONE.defaultBlockState());
        draw(player, level(player), 22);
        check(near(lost(first), 12, 0.01) && lost(second) == 0, "with a wall between them the beam did " + lost(first) + " and " + lost(second));
    }

    private void golemLanceThrown() {
        var player = login("ATGolemThrow");
        var golem = mob(EntityType.IRON_GOLEM, base.north(6), true);
        give(player, LanceContent.GOLEM_LANCE.get());
        player.setShiftKeyDown(true);
        draw(player, middle(golem), 24);
        player.setShiftKeyDown(false);
        check(player.getMainHandItem().isEmpty(), "a sneaking throw left the lance in the hand");
        check(lost(golem) == 0, "a sneaking throw also fired the beam");
        until(60, () -> lost(golem) > 0);
        check(near(lost(golem), 10, 0.01), "the thrown lance did " + lost(golem) + " damage, wanted 10");
        check(around(ThrownSpear.class).size() == 1, around(ThrownSpear.class).size() + " thrown lances in the world, wanted 1");
    }

    /** Stabs the floor two blocks ahead and returns the most thorns that stood at once. */
    private int stab(ServerPlayer player) {
        draw(player, Vec3.atBottomCenterOf(base.north(2)), 12);
        int most = 0;
        for (int i = 0; i < 25; i++) {
            most = Math.max(most, around(LanceThorn.class).size());
            tick();
        }
        return most;
    }

    private void thorns() {
        var player = login("ATThorns");
        var lance = LanceContent.LANCE_B.get();
        var near = mob(EntityType.IRON_GOLEM, base.north(5), true);
        var far = mob(EntityType.IRON_GOLEM, base.north(9), true);
        var side = mob(EntityType.IRON_GOLEM, base.north(5).east(4), true);
        give(player, lance);
        draw(player, level(player).add(0, 5, 0), 12);
        advance(3);
        check(around(LanceThorn.class).isEmpty() && !player.getCooldowns().isOnCooldown(lance), "a stab at the air raised thorns");
        int most = stab(player);
        saw("{} thorns, {} near, {} far, {} beside, wear {}", most, lost(near), lost(far), lost(side), player.getMainHandItem().getDamageValue());
        check(most == 8, most + " thorns came up, wanted 8");
        check(near(lost(near), 9, 0.01) && near(lost(far), 9, 0.01), "the thorns did " + lost(near) + " and " + lost(far) + " damage, wanted 9 once each");
        check(lost(side) == 0, "the thorns hurt a golem beside the line");
        check(player.getHealth() == player.getMaxHealth(), "the thorns hurt the player");
        check(player.getMainHandItem().getDamageValue() == 1, "a stab wore the lance by " + player.getMainHandItem().getDamageValue());
        advance(40);
        check(around(LanceThorn.class).isEmpty(), "the thorns did not go away");
    }

    private void thornsUneven() {
        var player = login("ATThornsUp");
        var behind = mob(EntityType.IRON_GOLEM, base.north(9), true);
        give(player, LanceContent.LANCE_B.get());
        for (int z = 4; z <= 12; z++) for (int x = -2; x <= 2; x++) put(base.north(z).east(x), Blocks.STONE.defaultBlockState());
        behind.setPos(Vec3.atBottomCenterOf(base.north(9).above()));
        int most = stab(player);
        check(most == 8 && near(lost(behind), 9, 0.01), "up a step " + most + " thorns did " + lost(behind) + " damage, wanted 8 and 9");
        advance(50);
        behind.setHealth(behind.getMaxHealth());
        for (int y = 1; y < 5; y++) for (int x = -2; x <= 2; x++) put(base.north(6).east(x).above(y), Blocks.STONE.defaultBlockState());
        most = stab(player);
        check(most == 4 && lost(behind) == 0, "at a wall " + most + " thorns came up and did " + lost(behind) + " behind it, wanted 4 and 0");
    }

    private void lastThorns() throws Exception {
        var player = login("ATLastThorns");
        var golem = mob(EntityType.IRON_GOLEM, base.north(5), true);
        var stack = new ItemStack(LanceContent.LANCE_B.get());
        stack.set(ATRegistry.BOUND_ARS_SPELL.get(), WeaponSelfTest.harm());
        stack.setDamageValue(stack.getMaxDamage() - 1);
        player.setItemInHand(InteractionHand.MAIN_HAND, stack);
        stillAura(level, player.blockPosition(), () -> {
            aura(player.blockPosition(), 100);
            stab(player);
        });
        check(player.getMainHandItem().isEmpty(), "the lance did not break on its last use");
        check(lost(golem) >= 12, "the last thorns of a lance with Harm did " + lost(golem) + " damage, 9 of it by themselves");
    }

    /** Something else keeps the thrown weapon out of the world. The one in the hand stays as it was. */
    private void refused() {
        var player = login("ATRefused");
        Consumer<EntityJoinLevelEvent> refuse = event -> {
            if (event.getEntity() instanceof ThrownWeapon) event.setCanceled(true);
        };
        NeoForge.EVENT_BUS.addListener(EntityJoinLevelEvent.class, refuse);
        try {
            for (Item item : List.of(LanceContent.OLD_SPEAR.get(), LanceContent.CHAKRAM_A.get(), LoomThrownContent.WEAVERS_SHUTTLE.get())) {
                var stack = new ItemStack(item);
                stack.set(ATRegistry.BOUND_ARS_SPELL.get(), WeaponSelfTest.harm());
                player.setItemInHand(InteractionHand.MAIN_HAND, stack.copy());
                look(player, level(player));
                if (item == LanceContent.OLD_SPEAR.get()) draw(player, level(player), 12);
                else player.gameMode.useItem(player, level, player.getMainHandItem(), InteractionHand.MAIN_HAND);
                check(ItemStack.matches(player.getMainHandItem(), stack), "a refused throw left " + player.getMainHandItem() + " in the hand, wanted the whole " + item);
                advance(2);
                check(around(ThrownWeapon.class).isEmpty() && lying(s -> s.is(item)) == 0, "a refused " + item + " is also in the world");
            }
        } finally {
            NeoForge.EVENT_BUS.unregister(refuse);
        }
    }

    private boolean home(ServerPlayer player, Item item) {
        return until(100, () -> player.getMainHandItem().is(item));
    }

    private void spearBack() {
        var player = login("ATSpear");
        var spear = LanceContent.OLD_SPEAR.get();
        var golem = mob(EntityType.IRON_GOLEM, base.north(6), true);
        give(player, spear);
        draw(player, middle(golem), 5);
        check(player.getMainHandItem().is(spear), "a spear drawn for 5 ticks was thrown");
        draw(player, middle(golem), 12);
        check(player.getMainHandItem().isEmpty() && around(ThrownWeapon.class).size() == 1, "the spear did not leave the hand");
        check(home(player, spear), "the spear did not come back after a hit");
        check(near(lost(golem), 9, 0.01), "the thrown spear did " + lost(golem) + " damage, wanted 9 once");
        check(player.getMainHandItem().getDamageValue() == 1, "a throw wore the spear by " + player.getMainHandItem().getDamageValue());
        golem.discard();
        draw(player, level(player), 12);
        check(player.getMainHandItem().isEmpty() && home(player, spear), "the spear did not come back after a miss");
        for (int y = 0; y < 4; y++) for (int x = -2; x <= 2; x++) put(base.north(5).east(x).above(y), Blocks.STONE.defaultBlockState());
        draw(player, level(player), 12);
        check(player.getMainHandItem().isEmpty() && home(player, spear), "the spear did not come back from a wall");
        check(around(ThrownWeapon.class).isEmpty() && around(ThrownSpear.class).isEmpty() && lying(s -> s.is(spear)) == 0, "a throw left another spear behind");
    }

    private void trail() {
        var player = login("ATTrail");
        var chakram = LanceContent.CHAKRAM_A.get();
        var golem = mob(EntityType.IRON_GOLEM, base.north(5).east(8), true);
        give(player, chakram);
        look(player, level(player));
        player.gameMode.useItem(player, level, player.getMainHandItem(), InteractionHand.MAIN_HAND);
        check(away(player, InteractionHand.MAIN_HAND), "the thrown chakram did not leave the hand");
        check(until(100, () -> !away(player, InteractionHand.MAIN_HAND)), "the chakram did not come back");
        int marks = around(ChakramTrail.class).size();
        check(marks >= 5, "the chakram left " + marks + " pieces of trail");
        // It walks in after the chakram is home, so only the trail can hurt it.
        BlockPos in = base.north(5);
        golem.setPos(Vec3.atBottomCenterOf(in));
        stand(player, base.north(3));
        advance(12);
        float hurt = lost(golem);
        saw("{} pieces, {} damage in 12 ticks", marks, hurt);
        check(near(hurt, 2, 0.01) || near(hurt, 4, 0.01), "the trail did " + hurt + " damage in 12 ticks, wanted 2 each half second");
        check(player.getHealth() == player.getMaxHealth(), "the trail hurt its own thrower");
        check(until(80, () -> around(ChakramTrail.class).isEmpty()), "the trail did not fade");
        float end = lost(golem);
        advance(25);
        check(lost(golem) == end, "the golem was still hurt after the trail faded");
    }

    private record Strike(float damage, float vis) {}

    /** Uses the weapon on the golem, waits until it is back in the hand, and returns what it did and took from the aura. */
    private Strike strike(ServerPlayer player, LivingEntity golem, Item item, boolean spell, boolean stab) throws Exception {
        var stack = new ItemStack(item);
        if (spell) stack.set(ATRegistry.BOUND_ARS_SPELL.get(), WeaponSelfTest.harm());
        player.setItemInHand(InteractionHand.MAIN_HAND, stack);
        advance(60);
        stand(player, base);
        golem.setHealth(golem.getMaxHealth());
        float[] paid = {0};
        stillAura(level, player.blockPosition(), () -> {
            aura(player.blockPosition(), 100);
            if (stab) player.attack(golem);
            else if (item == LanceContent.LANCE_B.get()) stab(player);
            else {
                draw(player, middle(golem), 12);
                check(until(20, () -> !around(ThrownWeapon.class).isEmpty()), item + " was not thrown");
                // The trail hurts too, by how long the golem stands in it. Without it only the throw is measured.
                check(until(100, () -> {
                    around(ChakramTrail.class).forEach(Entity::discard);
                    return around(ThrownWeapon.class).isEmpty();
                }) && player.getMainHandItem().is(item), item + " did not come back");
            }
            paid[0] = 100 - vis(player.blockPosition());
        });
        check(player.getMainHandItem().has(ATRegistry.BOUND_ARS_SPELL.get()) == spell, item + " came back with another spell than it left with");
        return new Strike(lost(golem), paid[0]);
    }

    private void ownSpells() throws Exception {
        var player = login("ATOwnSpell");
        var golem = mob(EntityType.IRON_GOLEM, base.north(5), true);
        var focus = WeaponSelfTest.harmFocus();
        for (Item item : List.of(LanceContent.OLD_SPEAR.get(), LanceContent.CHAKRAM_A.get(), LanceContent.LANCE_B.get())) {
            for (boolean stab : new boolean[] {false, true}) {
                // The chakram only casts when it is thrown.
                if (stab && item == LanceContent.CHAKRAM_A.get()) continue;
                Strike bare = strike(player, golem, item, false, stab);
                player.setItemInHand(InteractionHand.OFF_HAND, focus);
                Strike other = strike(player, golem, item, false, stab);
                check(!player.getCooldowns().isOnCooldown(focus.getItem()), item + " put the focus in the other hand on cooldown");
                player.setItemInHand(InteractionHand.OFF_HAND, ItemStack.EMPTY);
                Strike own = strike(player, golem, item, true, stab);
                saw("{} {}: bare {}, focus in the other hand {}, own spell {}", item, stab ? "stab" : "use", bare, other, own);
                check(bare.damage > 0 && near(other.damage, bare.damage, 0.1) && Math.abs(other.vis) < 0.3,
                        item + " did " + other.damage + " damage for " + other.vis + " Vis with a focus in the other hand, bare it did " + bare.damage);
                check(own.damage >= bare.damage + 3, item + " with Harm did " + own.damage + " damage, bare it did " + bare.damage);
                check(near(own.vis, WeaponSelfTest.price(), 0.3), item + " took " + own.vis + " Vis, the price is " + WeaponSelfTest.price());
            }
        }
    }

    private static boolean away(ServerPlayer player, InteractionHand hand) {
        return SpellThrownItem.away(player, player.getItemInHand(hand));
    }

    private void hurl(ServerPlayer player, InteractionHand hand) {
        look(player, level(player));
        player.gameMode.useItem(player, level, player.getItemInHand(hand), hand);
    }

    private int rings() {
        return around(TrailChakram.class).size();
    }

    /** The stack stays in its slot, is marked only while its ring flies, and the mark never outlives the ring. */
    private void ringAway() {
        var chakram = LanceContent.CHAKRAM_A.get();
        var main = InteractionHand.MAIN_HAND;
        var off = InteractionHand.OFF_HAND;
        var player = login("ATRing");
        for (InteractionHand hand : List.of(main, off)) {
            var other = hand == main ? off : main;
            player.setItemInHand(main, new ItemStack(chakram));
            player.setItemInHand(off, new ItemStack(chakram));
            hurl(player, hand);
            check(rings() == 1 && player.getItemInHand(hand).is(chakram), "a throw from the " + hand + " took the chakram out of its slot");
            check(away(player, hand) && !away(player, other), "a throw from the " + hand + " did not hide just that hand");
            hurl(player, hand);
            check(rings() == 1, "a chakram in the air was thrown again from the " + hand);
            advance(3);
            check(away(player, hand) && !away(player, other), "the " + hand + " showed the chakram again while it was in the air");
            check(until(100, () -> !away(player, hand)) && rings() == 0, "the " + hand + " stayed empty after the chakram came back");
            check(held(player, s -> s.is(chakram)) == 2 && lying(s -> s.is(chakram)) == 0, "a throw from the " + hand + " changed how many chakrams there are");
            check(player.getItemInHand(hand).getDamageValue() == 1, "a throw wore the chakram by " + player.getItemInHand(hand).getDamageValue());
        }

        // Other players are told, a save is not.
        player.getInventory().clearContent();
        player.setItemInHand(main, new ItemStack(chakram));
        hurl(player, main);
        var sent = new RegistryFriendlyByteBuf(Unpooled.buffer(), level.registryAccess());
        ItemStack.OPTIONAL_STREAM_CODEC.encode(sent, player.getMainHandItem());
        check(SpellThrownItem.away(player, ItemStack.OPTIONAL_STREAM_CODEC.decode(sent)), "other players are not told the chakram is in the air");
        var saved = ItemStack.parse(level.registryAccess(), player.getMainHandItem().save(level.registryAccess()));
        check(saved.isPresent() && saved.get().is(chakram) && !SpellThrownItem.away(player, saved.get()), "a chakram in the air was saved that way");

        // The mark goes with the stack to another slot, and goes when the ring does.
        player.getInventory().setItem(5, player.getMainHandItem());
        player.setItemInHand(main, ItemStack.EMPTY);
        advance(2);
        check(SpellThrownItem.away(player, player.getInventory().getItem(5)), "moving the chakram to another slot brought it back early");
        around(TrailChakram.class).forEach(Entity::discard);
        advance(2);
        check(!SpellThrownItem.away(player, player.getInventory().getItem(5)), "the chakram stayed hidden after its ring was gone");

        // A mark for a ring that is not in this world, as after a change of dimension.
        player.getInventory().clearContent();
        player.setItemInHand(off, new ItemStack(chakram));
        player.getOffhandItem().set(LanceContent.IN_FLIGHT, UUID.randomUUID());
        advance(2);
        check(player.getOffhandItem().is(chakram) && !away(player, off), "a chakram whose ring is in another world stayed hidden");

        player.getInventory().clearContent();
        player.setItemInHand(main, new ItemStack(chakram));
        hurl(player, main);
        player.kill();
        advance(3);
        check(rings() == 0 && lying(s -> s.is(chakram)) == 1, "a death with the chakram in the air left " + lying(s -> s.is(chakram)) + " chakrams and " + rings() + " rings");
        clear();

        var leaver = login("ATRingLeft");
        leaver.setItemInHand(main, new ItemStack(chakram));
        hurl(leaver, main);
        logout(leaver);
        advance(3);
        check(rings() == 0 && lying(s -> s.is(chakram)) == 0, "logging out with the chakram in the air left a ring or a second chakram");
    }
}
