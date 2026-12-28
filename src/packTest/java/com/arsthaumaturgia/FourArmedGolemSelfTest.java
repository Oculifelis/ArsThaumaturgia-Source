package com.arsthaumaturgia;

import com.arsthaumaturgia.boss.golem.FourArmedGolem;
import com.arsthaumaturgia.boss.golem.FourArmedGolemContent;
import com.arsthaumaturgia.boss.golem.GolemFight;
import com.arsthaumaturgia.boss.golem.GolemPart;
import com.arsthaumaturgia.boss.golem.GolemPose;
import com.arsthaumaturgia.boss.golem.GolemSpell;
import com.fundamentum.boss.Bosses;
import com.hollingsworth.arsnouveau.api.registry.RitualRegistry;
import com.hollingsworth.arsnouveau.common.block.tile.RitualBrazierTile;
import com.hollingsworth.arsnouveau.common.ritual.RitualAwakening;
import com.hollingsworth.arsnouveau.setup.registry.BlockRegistry;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.tags.TagKey;
import net.minecraft.world.Difficulty;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.storage.loot.LootParams;
import net.minecraft.world.level.storage.loot.parameters.LootContextParamSets;
import net.minecraft.world.level.storage.loot.parameters.LootContextParams;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.function.Predicate;

/** The Runebound Golem from the ritual that wakes it to what it leaves behind. */
final class FourArmedGolemSelfTest extends StageSelfTest {
    private static final TagKey<Item> WEAPONS = TagKey.create(Registries.ITEM, ArsThaumaturgia.id("boss_drops/runebound_golem"));

    private final GolemFight fight = GolemFight.get();

    private FourArmedGolemSelfTest(ServerLevel level, List<String> failures) throws ReflectiveOperationException {
        super(level, failures, "Runebound Golem");
    }

    static void run(ServerLevel level, List<String> failures) throws ReflectiveOperationException {
        PiecesSelfTest.spawn(level, failures, "runebound_golem");
        var server = level.getServer();
        Difficulty before = level.getDifficulty();
        // Nothing hurts a player on Peaceful.
        server.setDifficulty(Difficulty.NORMAL, true);
        try {
            new FourArmedGolemSelfTest(level, failures).play();
        } finally {
            server.setDifficulty(before, true);
        }
    }

    @Override
    void scenes() {
        scene("from the call to the loot", this::callToLoot);
        scene("a body without room waits", this::noRoom);
        scene("Writable Books leave the body alone", this::bookwyrms);
        for (GolemSpell spell : GolemSpell.values()) scene("the " + spell + " spell", () -> spell(spell));
        for (GolemSpell spell : List.of(GolemSpell.WATER, GolemSpell.AIR)) scene("the reach of " + spell, () -> reach(spell));
        scene("breaking a circle", this::breaking);
        scene("two circles", this::twoCircles);
        scene("punches", this::punches);
        scene("the drop table", this::dropTable);
    }

    // --- the call ---

    private void callToLoot() {
        ServerPlayer player = fighter("GolemCaller");
        BlockPos body = base.offset(0, 0, -5);
        light(player, body, body.south(), null);
        check(until(400, () -> golem() != null), "the ritual did not wake the golem");
        FourArmedGolem golem = golem();
        if (golem == null) return;
        check(level.getBlockState(body).isAir(), "the body is still there");
        check(level.noCollision(golem), "the golem woke inside a block");
        advance(5);
        check(Bosses.get(golem) != null, "the golem has no boss bar");
        RitualBrazierTile brazier = (RitualBrazierTile) level.getBlockEntity(body.south());
        check(brazier != null && brazier.ritual == null, "the ritual did not end");
        check(until(100, () -> golem.getTarget() == player), "it does not go after the player");
        check(until(fight.restTicks() + 240, golem::isDrawing), "it never drew a circle");
        check(golem.spells().size() == 1, "it drew " + golem.spells() + " with full health");

        golem.invulnerableTime = 0;
        golem.setHealth(1);
        player.setItemInHand(net.minecraft.world.InteractionHand.MAIN_HAND, new ItemStack(Items.DIAMOND_SWORD));
        player.attack(golem);
        check(golem.isDeadOrDying(), "the last hit did not kill it");
        advance(GolemPose.DEATH_TICKS + 10);
        check(golem.isRemoved(), "its body never went away");
        check(dropped(player, s -> s.is(FourArmedGolemContent.GOLEM_HAND.get())) == 1, "it did not leave one Golem Fist");
        check(dropped(player, s -> s.is(WEAPONS)) == 1, "it did not leave one weapon");
        var advancement = level.getServer().getAdvancements().get(ArsThaumaturgia.id("runebound_golem"));
        if (advancement == null) saw("no advancement in the data yet");
        else check(player.getAdvancements().getOrStartProgress(advancement).isDone(), "the fighter did not get the advancement");
    }

    private void noRoom() {
        ServerPlayer player = fighter("GolemRoof");
        BlockPos body = base.offset(0, 0, -5);
        for (BlockPos pos : BlockPos.betweenClosed(body.offset(-7, 2, -7), body.offset(7, 2, 7))) put(pos, Blocks.STONE.defaultBlockState());
        light(player, body, body.south(), null);
        advance(300);
        check(golem() == null, "the golem woke where it does not fit");
        check(level.getBlockState(body).is(FourArmedGolemContent.EMPTY_GOLEM_BODY), "the body was used up without a golem");
        for (BlockPos pos : BlockPos.betweenClosed(body.offset(-7, 2, -7), body.offset(7, 2, 7))) put(pos, Blocks.AIR.defaultBlockState());
        check(until(60, () -> golem() != null), "the golem did not wake after it got room");
    }

    private void bookwyrms() {
        ServerPlayer player = fighter("GolemBooks");
        BlockPos body = base.offset(0, 0, -5);
        light(player, body, body.south(), new ItemStack(Items.WRITABLE_BOOK));
        advance(300);
        check(golem() == null && level.getBlockState(body).is(FourArmedGolemContent.EMPTY_GOLEM_BODY), "the Bookwyrm ritual used the body");
    }

    /** Sets the body and a brazier with the tablet, and starts it with an empty hand. */
    private void light(ServerPlayer player, BlockPos body, BlockPos brazier, ItemStack extra) {
        put(body, FourArmedGolemContent.EMPTY_GOLEM_BODY.get().defaultBlockState());
        put(brazier, BlockRegistry.RITUAL_BLOCK.get().defaultBlockState());
        ResourceLocation id = new RitualAwakening().getRegistryName();
        useOn(player, brazier, new ItemStack(RitualRegistry.getRitualItemMap().get(id)));
        if (extra != null) useOn(player, brazier, extra);
        useOn(player, brazier, ItemStack.EMPTY);
        RitualBrazierTile tile = (RitualBrazierTile) level.getBlockEntity(brazier);
        check(tile != null && tile.ritual instanceof RitualAwakening ritual && ritual.isRunning(), "the ritual did not start");
    }

    // --- the fight ---

    /** The ring that the circle draws is as far as it hurts. */
    private void reach(GolemSpell spell) {
        ServerPlayer player = fighter("GolemFar");
        FourArmedGolem golem = golem(player);
        BlockPos far = base.offset(0, 0, -4 + (int) (fight.spellRange() * 0.75));
        stand(player, far);
        float before = player.getHealth();
        golem.begin(spell, null);
        for (int i = 0; i < fight.drawTicks() + 5 && golem.isDrawing(); i++) {
            stand(player, far);
            tick();
        }
        check(!golem.isDrawing(), "the circle never closed");
        check(golem.distanceTo(player) > fight.spellRange() / 2 && golem.distanceTo(player) <= fight.spellRange(), "the player stood " + golem.distanceTo(player) + " blocks away");
        check(player.getHealth() >= before, "it hurt a player outside its ring");
    }

    private void spell(GolemSpell spell) {
        ServerPlayer player = fighter("GolemTarget");
        FourArmedGolem golem = golem(player);
        stand(player, base.offset(0, 0, 2));
        float before = player.getHealth();
        golem.begin(spell, null);
        check(golem.spells().equals(List.of(spell)), "the crystal of " + spell + " is not lit");
        Vec3 most = Vec3.ZERO;
        boolean burnt = false;
        for (int i = 0; i < fight.drawTicks() + 5; i++) {
            tick();
            burnt |= player.isOnFire();
            if (golem.isDrawing()) {
                check(player.getHealth() == before, "it hurt before the circle closed");
                player.setOnGround(true);
                player.setDeltaMovement(Vec3.ZERO);
            } else if (player.getDeltaMovement().lengthSqr() > most.lengthSqr()) {
                most = player.getDeltaMovement();
            }
        }
        check(!golem.isDrawing(), "the circle never closed");
        check(player.getHealth() < before, "it did no damage");
        saw("{} did {} damage and moved the player {}", spell, before - player.getHealth(), most);
        switch (spell) {
            case FIRE -> check(burnt, "the player did not burn");
            case WATER -> check(most.z > 0.5, "the player was not pushed away: " + most);
            case AIR -> check(most.y > 0.5, "the player was not thrown up: " + most);
            case EARTH -> {}
        }
        if (spell != GolemSpell.EARTH && spell != GolemSpell.FIRE) return;
        // Whoever leaves the marked place in the last moments is safe.
        player.clearFire();
        advance(20);
        stand(player, base.offset(0, 0, 2));
        golem.begin(spell, null);
        advance(fight.drawTicks() - 5);
        stand(player, base.offset(5, 0, 2));
        player.clearFire();
        before = player.getHealth();
        until(20, () -> !golem.isDrawing());
        check(player.getHealth() >= before, "it hit a player who had stepped aside");
    }

    private void breaking() {
        ServerPlayer player = fighter("GolemBreaker");
        FourArmedGolem golem = golem(player);
        float standing = jarHit(golem, player);
        check(near(standing, 10, 0.1), "a hit on the jar while it stands did " + standing);

        golem.begin(GolemSpell.FIRE, null);
        tick();
        for (int i = 0; i < FourArmedGolem.HANDS; i++) {
            GolemPart hand = golem.hand(i);
            check(!golem.body().getBoundingBox().contains(hand.getBoundingBox().getCenter()), "hand " + i + " is inside the body");
            check(level.getEntity(hand.getId()) == null && level.getEntityOrPart(hand.getId()) == hand, "hand " + i + " can not be found by its id");
        }
        player.attack(golem.hand(0));
        player.attack(golem.hand(0));
        check(golem.isDrawing() && !golem.isKneeling(), "one hand broke the circle");
        player.attack(golem.hand(3));
        check(!golem.isDrawing() && golem.isKneeling(), "two hands did not break the circle");

        float before = player.getHealth();
        advance(fight.kneelTicks() / 2);
        check(golem.isKneeling(), "it stood up too soon");
        check(player.getHealth() >= before && !player.isOnFire(), "a broken spell still hurt, or it punched on its knees");
        float kneeling = jarHit(golem, player);
        check(near(kneeling, 10 * fight.jarMultiplier(), 0.1), "a hit on the jar while it kneels did " + kneeling);
        check(until(fight.kneelTicks(), () -> !golem.isKneeling()), "it never stood up");
    }

    private void twoCircles() {
        ServerPlayer player = fighter("GolemSecond");
        FourArmedGolem golem = golem(player);
        golem.setHealth(golem.getMaxHealth() * fight.secondCircle() * 0.8F);
        check(until(fight.restTicks() + 200, golem::isDrawing), "it never drew a circle");
        check(golem.spells().size() == 2 && golem.spells().get(0) != golem.spells().get(1), "it drew " + golem.spells() + " below half health");
        check(Bosses.get(golem) != null && Bosses.get(golem).phase().equals("two_circles"), "the boss bar did not change");
        player.attack(golem.hand(0));
        player.attack(golem.hand(1));
        check(golem.spells().size() == 1 && !golem.isKneeling(), "two hands did not break just one of the two circles");
        player.attack(golem.hand(2));
        player.attack(golem.hand(3));
        check(golem.isKneeling(), "all four hands did not bring it down");
    }

    private void punches() {
        ServerPlayer player = fighter("GolemPunched");
        FourArmedGolem golem = golem(player);
        stand(player, BlockPos.containing(golem.position()).offset(0, 0, 2));
        float before = player.getHealth();
        check(golem.rising(), "it did not rise from the ground");
        advance(GolemPose.RISE_TICKS - 2);
        check(player.getHealth() >= before, "it punched before it was up");
        check(until(30, () -> player.getHealth() < before), "it did not punch a player next to it");
    }

    private void dropTable() {
        FourArmedGolem golem = mob(FourArmedGolemContent.FOUR_ARMED_GOLEM.get(), base, true);
        var table = level.getServer().reloadableRegistries().getLootTable(golem.getLootTable());
        var params = new LootParams.Builder(level).withParameter(LootContextParams.THIS_ENTITY, golem)
                .withParameter(LootContextParams.ORIGIN, golem.position())
                .withParameter(LootContextParams.DAMAGE_SOURCE, level.damageSources().generic()).create(LootContextParamSets.ENTITY);
        Set<Item> weapons = new HashSet<>();
        for (int i = 0; i < 200; i++) {
            for (ItemStack stack : table.getRandomItems(params)) if (stack.is(WEAPONS)) weapons.add(stack.getItem());
        }
        for (String name : List.of("golem_lance", "source_maul", "fourfold_glaive")) {
            check(weapons.contains(item("ars_thaumaturgia:" + name)), name + " never dropped in 200 kills");
        }
    }

    // --- helpers ---

    /** A player with enough health to stand through the whole scene. */
    private ServerPlayer fighter(String name) {
        ServerPlayer player = login(name);
        player.getAttribute(Attributes.MAX_HEALTH).setBaseValue(1000);
        player.setHealth(1000);
        // A full food bar would heal the damage the scenes measure.
        player.getFoodData().setFoodLevel(10);
        return player;
    }

    /** An awake golem that is already after the player, six blocks away. */
    private FourArmedGolem golem(ServerPlayer player) {
        FourArmedGolem golem = mob(FourArmedGolemContent.FOUR_ARMED_GOLEM.get(), base.offset(0, 0, -4), false);
        stand(player, base.offset(0, 0, 2));
        golem.setTarget(player);
        return golem;
    }

    private FourArmedGolem golem() {
        return level.getEntitiesOfClass(FourArmedGolem.class, new AABB(base).inflate(20)).stream().findFirst().orElse(null);
    }

    private static float jarHit(FourArmedGolem golem, ServerPlayer player) {
        golem.invulnerableTime = 0;
        float before = golem.getHealth();
        golem.jar().hurt(golem.damageSources().playerAttack(player), 10);
        return before - golem.getHealth();
    }

    private int dropped(ServerPlayer player, Predicate<ItemStack> want) {
        return lying(want) + held(player, want);
    }
}
