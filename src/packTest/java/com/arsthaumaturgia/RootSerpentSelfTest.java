package com.arsthaumaturgia;

import com.arsthaumaturgia.boss.serpent.RootSerpent;
import com.arsthaumaturgia.boss.serpent.RootSerpentContent;
import com.arsthaumaturgia.boss.serpent.SerpentCall;
import com.arsthaumaturgia.boss.serpent.SerpentFight.Element;
import com.fundamentum.boss.Bosses;
import com.hollingsworth.arsnouveau.api.registry.RitualRegistry;
import com.hollingsworth.arsnouveau.common.block.tile.RitualBrazierTile;
import com.hollingsworth.arsnouveau.setup.registry.BlockRegistry;
import com.leclowndu93150.thaumaturge.api.aspect.IAspect;
import com.leclowndu93150.thaumaturge.api.aspect.TTAspects;
import com.leclowndu93150.thaumaturge.api.essentia.EssentiaCrystalAccess;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.Difficulty;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

import java.util.List;

/** The Root Serpent from the call at a Ritual Brazier to what it leaves behind. */
final class RootSerpentSelfTest extends StageSelfTest {
    private static final List<ResourceKey<IAspect>> OFFERING = List.of(TTAspects.IGNIS, TTAspects.AQUA, TTAspects.TERRA, TTAspects.AER);
    private static final int REGROW = 300;

    private RootSerpentSelfTest(ServerLevel level, List<String> failures) throws ReflectiveOperationException {
        super(level, failures, "root serpent");
    }

    static void run(ServerLevel level, List<String> failures) throws ReflectiveOperationException {
        PiecesSelfTest.spawn(level, failures, "archwood_serpent");
        Difficulty before = level.getDifficulty();
        // Peaceful takes all damage off the attacks and holds the call back.
        level.getServer().setDifficulty(Difficulty.NORMAL, true);
        try {
            new RootSerpentSelfTest(level, failures).play();
        } finally {
            level.getServer().setDifficulty(before, true);
        }
    }

    @Override
    void scenes() {
        scene("the offering", this::offering);
        scene("from the call to the loot", this::callToLoot);
        scene("a new serpent rises from the start", this::newlyRisen);
        scene("three crystals", this::threeCrystals);
        scene("a Wilden part first", this::wildenPart);
        for (Element element : Element.values()) {
            scene(element.getSerializedName() + " attack lands", () -> lands(element));
            scene(element.getSerializedName() + " attack stopped", () -> stopped(element));
        }
        scene("a bite is dodged", this::dodged);
        scene("jaws shut and open", this::jaws);
        scene("crystals grow back", this::growBack);
        scene("low roof", this::lowRoof);
        scene("out of range", this::outOfRange);
        scene("not pushed", this::notPushed);
        scene("crawls to a new spot", () -> crawls(false));
        scene("crawls over a step", () -> crawls(true));
        scene("comes closer to a player out of reach", this::comesCloser);
        scene("stays where it is walled in", this::walledIn);
        scene("jaws open on the way", this::openOnTheWay);
        scene("save and load on the way", this::reloadOnTheWay);
        scene("dies on the way", this::diesOnTheWay);
        scene("save and load", this::reload);
    }

    // --- the call ---

    private ItemStack crystal(ResourceKey<IAspect> aspect) {
        return EssentiaCrystalAccess.create(level.registryAccess().lookupOrThrow(IAspect.REGISTRY_KEY).getOrThrow(aspect), 1);
    }

    private static ItemStack horn() {
        return new ItemStack(item("ars_nouveau:wilden_horn"));
    }

    private void offering() {
        List<ItemStack> all = OFFERING.stream().map(this::crystal).toList();
        for (int i = 0; i < 4; i++) {
            check(SerpentCall.takes(all.subList(0, i), all.get(i)), "crystal " + i + " was not taken");
            check(!SerpentCall.takes(all.subList(0, i + 1), all.get(i)), "crystal " + i + " was taken twice");
            check(!SerpentCall.complete(all.subList(0, i)), i + " crystals counted as the whole offering");
        }
        check(SerpentCall.complete(all), "four crystals did not count as the whole offering");
        check(!SerpentCall.takes(List.of(), crystal(TTAspects.ORDO)), "an Ordo crystal was taken");
        check(!SerpentCall.takes(List.of(), ItemStack.EMPTY) && !SerpentCall.takes(List.of(), horn()), "something that is no crystal was taken");
        check(!SerpentCall.takes(List.of(horn()), all.get(0)), "a crystal was taken on top of a Wilden part");
        check(!SerpentCall.begun(List.of(horn())) && SerpentCall.begun(List.of(all.get(0))), "the brazier mixes up the two offerings");
    }

    private RitualBrazierTile brazier(ServerPlayer player) {
        put(base, BlockRegistry.RITUAL_BLOCK.get().defaultBlockState());
        useOn(player, base, new ItemStack(RitualRegistry.getRitualItemMap().get(ResourceLocation.parse("ars_nouveau:ritual_wilden_summon"))));
        RitualBrazierTile tile = (RitualBrazierTile) level.getBlockEntity(base);
        check(tile.ritual != null, "the tablet did not go on the brazier");
        return tile;
    }

    private boolean burn(ServerPlayer player, ItemStack stack) {
        useOn(player, base, stack);
        return player.getMainHandItem().isEmpty();
    }

    private List<RootSerpent> serpents() {
        return level.getEntitiesOfClass(RootSerpent.class, new AABB(base).inflate(24));
    }

    private void callToLoot() {
        ServerPlayer player = login("caller");
        stand(player, base.offset(0, 0, 2));
        player.setInvulnerable(true);
        RitualBrazierTile tile = brazier(player);
        for (var aspect : OFFERING) check(burn(player, crystal(aspect)), "the brazier did not burn the crystal of " + aspect.location());
        check(!burn(player, crystal(TTAspects.IGNIS)), "the brazier burnt a second Ignis crystal");
        check(!burn(player, horn()), "the brazier burnt a Wilden Horn on top of the crystals");
        player.setItemInHand(InteractionHand.MAIN_HAND, ItemStack.EMPTY);
        advance(200);
        check(serpents().isEmpty(), "the serpent came before the brazier was lit");
        useOn(player, base, ItemStack.EMPTY);
        check(tile.ritual != null && tile.ritual.isRunning(), "an empty hand did not light the brazier");
        if (!check(until(400, () -> !serpents().isEmpty()), "no serpent came")) return;
        advance(100);
        check(serpents().size() == 1, serpents().size() + " serpents came, wanted 1");
        check(tile.ritual == null || !tile.ritual.isRunning(), "the ritual went on after the serpent came");
        check(level.getEntitiesOfClass(Mob.class, new AABB(base).inflate(24)).size() == 1, "something else came with the serpent");
        RootSerpent serpent = serpents().get(0);
        double away = Math.sqrt(serpent.distanceToSqr(base.getX() + 0.5, serpent.getY(), base.getZ() + 0.5));
        check(away > 3 && serpent.getY() == base.getY(), "the serpent stands " + away + " blocks from the brazier at height " + (serpent.getY() - base.getY()));
        check(Bosses.get(serpent) != null, "the serpent has no boss bar");

        // One crystal by the player's own swings, found by id the way the server finds what a client hit.
        player.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(Items.NETHERITE_SWORD));
        var first = serpent.crystal(Element.IGNIS);
        check(level.getEntityOrPart(first.getId()) == first, "the server can't find a crystal by its id");
        int swings = 0;
        while (!serpent.broken(Element.IGNIS) && swings < 12) {
            advance(15);
            player.attack(first);
            swings++;
        }
        saw("{} swings of a Netherite Sword at one crystal", swings);
        check(serpent.broken(Element.IGNIS), "twelve swings did not break a crystal");
        // The last crystal left only counts from as close as its attack reaches.
        stand(player, serpent.blockPosition().offset(0, 0, 4));
        for (Element element : Element.values()) shatter(serpent, player, element);
        check(serpent.open(), "the jaws stayed shut with all four crystals broken");
        advance(20);
        serpent.hurt(level.damageSources().playerAttack(player), 10000);
        check(!serpent.isAlive(), "the serpent outlived a deadly hit on its open jaws");
        advance(70);
        check(serpent.isRemoved(), "the dead serpent stayed");
        var heart = RootSerpentContent.SERPENT_HEART.get();
        int hearts = lying(s -> s.is(heart)) + held(player, s -> s.is(heart));
        check(hearts == 1, "it left " + hearts + " Serpent Hearts, wanted 1");
    }

    private void threeCrystals() {
        ServerPlayer player = login("short");
        player.setInvulnerable(true);
        stand(player, base.offset(0, 0, 2));
        brazier(player);
        for (var aspect : OFFERING.subList(0, 3)) check(burn(player, crystal(aspect)), "the brazier did not burn the crystal of " + aspect.location());
        useOn(player, base, ItemStack.EMPTY);
        advance(400);
        check(serpents().isEmpty(), "three crystals called the serpent");
    }

    private void wildenPart() {
        ServerPlayer player = login("mixed");
        stand(player, base.offset(0, 0, 2));
        brazier(player);
        check(burn(player, horn()), "the brazier no longer burns a Wilden Horn");
        check(!burn(player, crystal(TTAspects.IGNIS)), "the brazier burnt a crystal on top of a Wilden Horn");
    }

    // --- the fight ---

    private RootSerpent serpent() {
        return mob(RootSerpentContent.ROOT_SERPENT.get(), base, false);
    }

    /** Players around a new serpent hear of it before its first tick, when it has no start time yet. */
    private void newlyRisen() {
        check(com.arsthaumaturgia.boss.ModelBoss.into(-1, 500000) == 0, "a new serpent skipped its rise");
        check(com.arsthaumaturgia.boss.ModelBoss.into(499990, 500000) == 10, "a player who came late saw the wrong part of the move");
    }

    private void shatter(RootSerpent serpent, ServerPlayer player, Element element) {
        if (!serpent.broken(element)) serpent.crystal(element).hurt(level.damageSources().playerAttack(player), 1000);
    }

    /** Breaks all but one crystal and waits for that one to light up. */
    private boolean only(RootSerpent serpent, ServerPlayer player, Element element) {
        for (Element other : Element.values()) if (other != element) shatter(serpent, player, other);
        return check(until(200, () -> serpent.lit() == element), "its crystal never lit up");
    }

    private void lands(Element element) {
        ServerPlayer player = login("target");
        stand(player, base.offset(0, 0, 4));
        RootSerpent serpent = serpent();
        if (!only(serpent, player, element)) return;
        player.setHealth(player.getMaxHealth());
        check(until(80, () -> player.getHealth() < player.getMaxHealth()), "the attack did not hurt a player who stood still");
        saw("{} of {} health lost", lost(player), player.getMaxHealth());
        advance(1);
        check(serpent.lit() == null, "the crystal stayed lit after the attack");
    }

    private void stopped(Element element) {
        ServerPlayer player = login("breaker");
        player.setInvulnerable(true);
        stand(player, base.offset(0, 0, 4));
        RootSerpent serpent = serpent();
        // One other crystal stays whole, so the jaws stay shut and only the broken crystal can be why nothing lands.
        Element other = element == Element.IGNIS ? Element.AQUA : Element.IGNIS;
        for (Element e : Element.values()) if (e != element && e != other) shatter(serpent, player, e);
        if (!check(until(2000, () -> serpent.lit() == element), "its crystal never lit up")) return;
        player.setInvulnerable(false);
        player.clearFire();
        player.setHealth(player.getMaxHealth());
        advance(5);
        shatter(serpent, player, element);
        check(serpent.lit() == null, "the crystal stayed lit after it broke");
        check(!serpent.open(), "the jaws opened with one crystal left");
        advance(38);
        check(player.getHealth() == player.getMaxHealth(), "the attack landed after its crystal broke");
        for (int i = 0; i < 300; i++) {
            tick();
            if (!check(serpent.lit() != element, "a broken crystal lit up")) return;
        }
    }

    private void dodged() {
        ServerPlayer player = login("dodger");
        stand(player, base.offset(0, 0, 6));
        RootSerpent serpent = serpent();
        if (!only(serpent, player, Element.IGNIS)) return;
        player.setHealth(player.getMaxHealth());
        advance(33);
        check(serpent.lit() == Element.IGNIS, "the bite landed too early to be dodged");
        stand(player, base.offset(6, 0, 0));
        check(until(40, () -> serpent.lit() == null), "the bite never came");
        check(player.getHealth() == player.getMaxHealth(), "the bite followed a player who stepped aside");
    }

    private void jaws() {
        ServerPlayer player = login("hitter");
        player.setInvulnerable(true);
        stand(player, base.offset(0, 0, 3));
        RootSerpent serpent = serpent();
        advance(2);
        var hit = level.damageSources().playerAttack(player);
        serpent.hurt(hit, 40);
        float shut = lost(serpent);
        check(near(shut, 10, 0.1), "40 damage on shut jaws took " + shut + ", wanted 10");
        for (Element element : Element.values()) {
            check(!serpent.open(), "the jaws opened before " + element.getSerializedName() + " broke");
            shatter(serpent, player, element);
        }
        check(serpent.open(), "the jaws stayed shut");
        advance(25);
        serpent.hurt(hit, 40);
        float open = lost(serpent) - shut;
        check(near(open, 40, 0.1), "40 damage on open jaws took " + open + ", wanted 40");
        check(!serpent.crystal(Element.AER).hurt(hit, 5), "a broken crystal could be hit");
    }

    private void growBack() {
        ServerPlayer player = login("waiter");
        player.setInvulnerable(true);
        stand(player, base.offset(0, 0, 3));
        RootSerpent serpent = serpent();
        advance(2);
        for (Element element : Element.values()) shatter(serpent, player, element);
        int ticks = 0;
        while (serpent.open() && ticks < REGROW * 2) {
            if (!check(serpent.lit() == null, "it attacked with open jaws")) return;
            tick();
            ticks++;
        }
        check(near(ticks, REGROW, 1), "the crystals took " + ticks + " ticks, wanted " + REGROW);
        for (Element element : Element.values()) check(!serpent.broken(element), element.getSerializedName() + " did not grow back");
        check(until(200, () -> serpent.lit() != null), "it did not attack again");
    }

    private void lowRoof() {
        var at = net.minecraft.world.phys.Vec3.atBottomCenterOf(base);
        check(RootSerpent.fits(level, at, 0), "it has no room in the open");
        for (BlockPos pos : BlockPos.betweenClosed(base.offset(-4, 5, -4), base.offset(4, 5, 4))) put(pos, net.minecraft.world.level.block.Blocks.STONE.defaultBlockState());
        check(!RootSerpent.fits(level, at, 0), "it has room with its head in a roof");
    }

    private void outOfRange() {
        ServerPlayer player = login("archer");
        RootSerpent serpent = serpent();
        player.moveTo(base.getX() + 0.5, base.getY(), base.getZ() + 40.5);
        var hit = level.damageSources().playerAttack(player);
        check(!serpent.hurt(hit, 40) && lost(serpent) == 0, "it was hurt from 40 blocks away");
        check(!serpent.crystal(Element.IGNIS).hurt(hit, 1000) && !serpent.broken(Element.IGNIS), "a crystal broke from 40 blocks away");
        var stray = level.damageSources().arrow(new net.minecraft.world.entity.projectile.Arrow(level, base.getX(), base.getY() + 1, base.getZ() + 3,
                new net.minecraft.world.item.ItemStack(net.minecraft.world.item.Items.ARROW), null), null);
        // The game names an arrow without an owner as its own shooter.
        var own = level.damageSources().arrow((net.minecraft.world.entity.projectile.AbstractArrow) stray.getDirectEntity(), stray.getDirectEntity());
        check(!serpent.hurt(own, 40) && lost(serpent) == 0, "an arrow that names itself hurt it with nobody in reach");
        check(!serpent.hurt(stray, 40) && lost(serpent) == 0, "a dispenser's arrow hurt it with nobody in reach");
        // It crawls up to 16 blocks from here, and can still reach 32 blocks from there.
        check(com.fundamentum.boss.Bosses.get(serpent).inArena(net.minecraft.world.phys.Vec3.atBottomCenterOf(base.offset(0, 0, 47))), "a fight 47 blocks from where it came up counts as empty");
        player.moveTo(base.getX() + 0.5, base.getY(), base.getZ() + 20.5);
        check(serpent.hurt(stray, 4) && lost(serpent) > 0, "a dispenser's arrow did nothing with a player in reach");
        serpent.setHealth(serpent.getMaxHealth());
        serpent.invulnerableTime = 0;
        shatter(serpent, player, Element.TERRA);
        check(serpent.broken(Element.TERRA), "no crystal broke from 20 blocks away while the roots still reach there");
        check(!serpent.hurt(hit, 40) && lost(serpent) == 0, "it was hurt from 20 blocks away, where nothing it has left reaches");
    }

    private void notPushed() {
        ServerPlayer player = login("pusher");
        player.setInvulnerable(true);
        stand(player, base.offset(0, 0, 3));
        RootSerpent serpent = serpent();
        advance(5);
        var at = serpent.position();
        serpent.knockback(5, 1, 0);
        serpent.push(2, 1, 2);
        serpent.setDeltaMovement(1, 0, 1);
        advance(200);
        double moved = serpent.position().distanceTo(at);
        check(moved < 0.01, "it moved " + moved + " blocks");
        for (Element element : Element.values()) {
            double away = serpent.crystal(element).distanceTo(serpent);
            check(away > 1 && away < 3.2, element.getSerializedName() + " hangs " + away + " blocks from the serpent");
        }
    }

    // --- crawling ---

    private static final int CRYSTALS = 4, HEAD = CRYSTALS + 3;

    private static Vec3 middle(Entity part) {
        return part.getBoundingBox().getCenter();
    }

    /** How high the ground of the stage is under something. */
    private double floor(Vec3 at) {
        for (int y = 2; y >= 0; y--) if (!level.getBlockState(BlockPos.containing(at.x, base.getY() + y - 0.5, at.z)).isAir()) return base.getY() + y;
        return base.getY();
    }

    private boolean setsOff(RootSerpent serpent) {
        return check(until(1200, serpent::crawling), "it never set off");
    }

    /** Goes on until the serpent lies coiled again and looks at every tick of the way. */
    private boolean arrives(RootSerpent serpent) {
        Entity[] parts = serpent.getParts();
        Vec3[] was = new Vec3[parts.length];
        double fastest = 0, lowest = 9, loosest = 0, longest = 0;
        int ticks = 0;
        while (serpent.crawling() && ticks < 600) {
            for (int i = 0; i < parts.length; i++) was[i] = middle(parts[i]);
            tick();
            ticks++;
            if (!check(serpent.lit() == null, "a crystal lit up on the way")) return false;
            for (int i = 0; i < parts.length; i++) {
                Vec3 at = middle(parts[i]);
                fastest = Math.max(fastest, at.distanceTo(was[i]));
                if (i >= CRYSTALS) lowest = Math.min(lowest, at.y - floor(at));
            }
            if (serpent.stretched() < 1) continue;
            longest = Math.max(longest, middle(parts[HEAD]).distanceTo(middle(parts[HEAD + 2])));
            for (int i = 0; i < CRYSTALS; i++) {
                Vec3 at = middle(parts[i]);
                double near = 99;
                for (int k = CRYSTALS; k < parts.length; k++) near = Math.min(near, Math.sqrt(parts[k].getBoundingBox().distanceToSqr(at)));
                loosest = Math.max(loosest, near);
            }
        }
        saw("{} ticks on the way, stretched to {} blocks, no part faster than {} a tick, lowest {} over the ground, crystals {} from the body", ticks, longest, fastest, lowest, loosest);
        boolean fine = check(!serpent.crawling(), "it never arrived");
        fine &= check(fastest < 1.3, "a part jumped " + fastest + " blocks in a tick");
        fine &= check(lowest > 0.25, "a part sank to " + lowest + " over the ground");
        fine &= check(loosest < 1, "a crystal hung " + loosest + " blocks from the body");
        fine &= check(longest > 5, "it only stretched to " + longest + " blocks");
        advance(16);
        for (int i = 0; i < CRYSTALS; i++) {
            Vec3 at = parts[i].position();
            double away = at.distanceTo(serpent.position());
            fine &= check(away > 1 && away < 3.2 && at.y > serpent.getY() + 0.8, "crystal " + i + " hangs " + away + " blocks from the coil");
        }
        return fine & check(serpent.stretched() == 0, "it did not coil up again");
    }

    private void crawls(boolean step) {
        ServerPlayer player = login("follower");
        player.setInvulnerable(true);
        stand(player, base.offset(0, 0, 4));
        if (step) for (BlockPos pos : BlockPos.betweenClosed(base.offset(-HALF, 0, -HALF), base.offset(HALF, 0, HALF))) if (Math.abs(pos.getX() - base.getX()) > 4) put(pos, Blocks.STONE.defaultBlockState());
        RootSerpent serpent = serpent();
        advance(2);
        for (int round = 0; round < (step ? 3 : 2); round++) {
            Vec3 from = serpent.position();
            if (!setsOff(serpent)) return;
            check(serpent.isPickable(), "it could not be hit while it still lay coiled");
            if (!arrives(serpent)) return;
            Vec3 to = serpent.position();
            double away = to.multiply(1, 0, 1).distanceTo(from.multiply(1, 0, 1));
            check(away > 7 && away < 13, "it went " + away + " blocks");
            check(to.distanceTo(Vec3.atBottomCenterOf(base)) < 17, "it went past its leash");
            check(to.y == floor(to), "it lies at height " + (to.y - base.getY()));
            saw("moved {} blocks, height {}", away, to.y - base.getY());
        }
        check(serpent.isPickable(), "it can't be hit after it coiled up");
        // The fight goes on at the new spot.
        stand(player, BlockPos.containing(serpent.position()).offset(serpent.getX() > base.getX() ? -4 : 4, 0, 0));
        player.setInvulnerable(false);
        player.setHealth(player.getMaxHealth());
        if (step) return;
        check(until(300, () -> player.getHealth() < player.getMaxHealth()), "no attack landed at the new spot");
        for (Element element : Element.values()) shatter(serpent, player, element);
        check(serpent.open(), "the jaws stayed shut at the new spot");
    }

    private void comesCloser() {
        ServerPlayer player = login("far");
        player.setInvulnerable(true);
        stand(player, base.offset(0, 0, 4));
        RootSerpent serpent = serpent();
        advance(2);
        for (Element element : Element.values()) if (element != Element.AER) shatter(serpent, player, element);
        stand(player, base.offset(0, 0, 11));
        check(until(200, serpent::crawling), "it did not come after a player its last attack can't reach");
        if (!arrives(serpent)) return;
        double away = player.distanceTo(serpent);
        check(away < 9, "it coiled up " + away + " blocks from the player");
        check(until(700, () -> serpent.lit() == Element.AER), "it never got close enough to attack");
    }

    private void walledIn() {
        ServerPlayer player = login("walled");
        player.setInvulnerable(true);
        stand(player, base.offset(0, 0, 3));
        for (int i = -5; i <= 5; i++) {
            for (int y = 0; y < 3; y++) {
                for (int side : new int[]{-5, 5}) {
                    put(base.offset(i, y, side), Blocks.STONE.defaultBlockState());
                    put(base.offset(side, y, i), Blocks.STONE.defaultBlockState());
                }
            }
        }
        RootSerpent serpent = serpent();
        int attacks = 0;
        for (int i = 0; i < 700; i++) {
            boolean lit = serpent.lit() != null;
            tick();
            if (lit && serpent.lit() == null) attacks++;
            if (!check(!serpent.crawling(), "it crawled through a wall")) return;
        }
        check(attacks > 4, "it only attacked " + attacks + " times behind walls");
    }

    private void openOnTheWay() {
        ServerPlayer player = login("runner");
        player.setInvulnerable(true);
        stand(player, base.offset(0, 0, 4));
        RootSerpent serpent = serpent();
        if (!setsOff(serpent)) return;
        advance(60);
        check(!serpent.isPickable(), "its own box can still be hit while it is stretched out");
        stand(player, serpent.blockPosition());
        var hit = level.damageSources().playerAttack(player);
        serpent.getParts()[HEAD].hurt(hit, 40);
        check(near(lost(serpent), 10, 0.1), "40 damage on the head on the way took " + lost(serpent) + ", wanted 10");
        for (Element element : Element.values()) shatter(serpent, player, element);
        check(serpent.open() && serpent.crawling(), "breaking the crystals on the way did not open it, or stopped it");
        if (!arrives(serpent)) return;
        int ticks = 16;
        while (serpent.open() && ticks < REGROW * 2) {
            tick();
            ticks++;
        }
        check(near(ticks, REGROW, 2), "the jaws were open for " + ticks + " ticks after it coiled up, wanted " + REGROW);
    }

    private void reloadOnTheWay() {
        ServerPlayer player = login("sleeper");
        player.setInvulnerable(true);
        stand(player, base.offset(0, 0, 4));
        RootSerpent serpent = serpent();
        if (!setsOff(serpent)) return;
        advance(50);
        RootSerpent copy = copy(serpent);
        serpent.discard();
        level.addFreshEntity(copy);
        check(copy.crawling(), "it forgot its way");
        CompoundTag tag = new CompoundTag();
        copy.saveWithoutId(tag);
        CompoundTag way = tag.getCompound("Way");
        tick();
        for (int i = 0; i < serpent.getParts().length; i++) {
            double off = middle(copy.getParts()[i]).distanceTo(middle(serpent.getParts()[i]));
            check(off < 1, "part " + i + " came back " + off + " blocks away");
        }
        if (!arrives(copy)) return;
        check(copy.position().distanceTo(new Vec3(way.getDouble("ToX"), way.getDouble("ToY"), way.getDouble("ToZ"))) < 0.01, "it ended up somewhere else after a reload");
        RootSerpent coiled = copy(copy);
        for (int i = 0; i < CRYSTALS; i++) check(middle(coiled.getParts()[i]).distanceTo(middle(copy.getParts()[i])) < 0.1, "crystal " + i + " moved when the coil was loaded");
    }

    private void diesOnTheWay() {
        ServerPlayer player = login("slayer");
        player.setInvulnerable(true);
        stand(player, base.offset(0, 0, 4));
        RootSerpent serpent = serpent();
        if (!setsOff(serpent)) return;
        advance(60);
        Vec3 at = serpent.position();
        serpent.hurt(level.damageSources().genericKill(), 100000);
        check(!serpent.isAlive(), "it outlived a deadly hit on the way");
        advance(20);
        check(serpent.position().distanceTo(at) < 1, "it crawled on after it died");
        check(serpent.stretched() == 1, "it coiled up to die");
        advance(60);
        check(serpent.isRemoved(), "the dead serpent stayed");
        var heart = RootSerpentContent.SERPENT_HEART.get();
        check(lying(s -> s.is(heart)) + held(player, s -> s.is(heart)) == 1, "it did not leave one Archwood Heart");
    }

    private void reload() {
        ServerPlayer player = login("saver");
        player.setInvulnerable(true);
        stand(player, base.offset(0, 0, 3));
        RootSerpent serpent = serpent();
        advance(2);
        shatter(serpent, player, Element.AQUA);
        RootSerpent one = copy(serpent);
        check(one.broken(Element.AQUA) && !one.broken(Element.IGNIS), "a broken crystal was not saved");
        for (Element element : Element.values()) shatter(serpent, player, element);
        advance(100);
        RootSerpent copy = copy(serpent);
        check(copy.open(), "open jaws were not saved");
        serpent.discard();
        level.addFreshEntity(copy);
        int ticks = 0;
        while (copy.open() && ticks < REGROW * 2) {
            tick();
            ticks++;
        }
        check(near(ticks, REGROW - 100, 2), "after a reload the crystals took " + ticks + " ticks, wanted " + (REGROW - 100));
    }

    private RootSerpent copy(RootSerpent serpent) {
        CompoundTag tag = new CompoundTag();
        serpent.saveWithoutId(tag);
        tag.remove("UUID");
        RootSerpent copy = RootSerpentContent.ROOT_SERPENT.get().create(level);
        copy.load(tag);
        return copy;
    }
}
