package com.arsthaumaturgia;

import com.arsthaumaturgia.boss.loom.LoomFrameTile;
import com.arsthaumaturgia.boss.loom.LoomPart;
import com.arsthaumaturgia.boss.loom.WalkingLoom;
import com.arsthaumaturgia.boss.loom.WalkingLoom.Act;
import com.arsthaumaturgia.boss.loom.WalkingLoomContent;
import com.arsthaumaturgia.piece.PieceData;
import com.fundamentum.boss.Bosses;
import com.hollingsworth.arsnouveau.common.block.tile.SourceJarTile;
import com.hollingsworth.arsnouveau.setup.registry.BlockRegistry;
import com.hollingsworth.arsnouveau.setup.registry.ModPotions;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.Mth;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.projectile.ProjectileUtil;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

import java.util.Arrays;
import java.util.Comparator;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.stream.Collectors;
import java.util.stream.Stream;

/** The Walking Loom from its call to its loot. */
final class WalkingLoomSelfTest extends StageSelfTest {
    private WalkingLoomSelfTest(ServerLevel level, List<String> failures) throws ReflectiveOperationException {
        super(level, failures, "walking loom");
    }

    static void run(ServerLevel level, List<String> failures) throws ReflectiveOperationException {
        PiecesSelfTest.spawn(level, failures, "auric_loom_warden");
        new WalkingLoomSelfTest(level, failures).play();
    }

    @Override
    void scenes() {
        scene("the frame waits for what it needs, then wakes", this::call);
        scene("wood takes little, threads can be reached and cut", this::threads);
        scene("all threads cut, it weaves them back", this::weaving);
        scene("cut threads are saved", this::saving);
        scene("it stays near where it woke", this::leash);
        scene("the stamp hits close by", this::stamp);
        scene("the thread ties a player", this::tie);
        scene("the beam burns", this::beam);
        scene("from call to loot", this::fight);
    }

    // --- helpers ---

    private void frame(BlockPos pos, int... source) {
        put(pos, WalkingLoomContent.LOOM_FRAME.get().defaultBlockState());
        int i = 0;
        for (Direction side : Direction.Plane.HORIZONTAL) {
            put(pos.relative(side), BlockRegistry.SOURCE_JAR.get().defaultBlockState());
            jar(pos.relative(side)).setSource(source[i++]);
        }
    }

    private SourceJarTile jar(BlockPos pos) {
        return (SourceJarTile) level.getBlockEntity(pos);
    }

    private int stored(BlockPos frame) {
        return Direction.Plane.HORIZONTAL.stream().mapToInt(side -> jar(frame.relative(side)).getSource()).sum();
    }

    private WalkingLoom awake() {
        var found = level.getEntitiesOfClass(WalkingLoom.class, new AABB(base).inflate(24));
        return found.isEmpty() ? null : found.getFirst();
    }

    private WalkingLoom loom(boolean still) {
        WalkingLoom loom = mob(WalkingLoomContent.WALKING_LOOM.get(), base, still);
        advance(3);
        return loom;
    }

    private static LoomPart box(WalkingLoom loom, int thread) {
        // The third of four boxes is halfway out from the beam, where a swing lands first.
        return Arrays.stream(loom.getParts()).map(p -> (LoomPart) p).filter(p -> p.thread == thread).skip(thread == LoomPart.BODY ? 0 : 2).findFirst().orElseThrow();
    }

    private void cut(WalkingLoom loom, ServerPlayer player, int thread) {
        advance(1);
        loom.invulnerableTime = 0;
        check(box(loom, thread).hurt(level.damageSources().playerAttack(player), 1000), "a very hard hit did not land on thread " + thread);
        check(loom.isCut(thread), "a very hard hit did not cut thread " + thread);
    }

    private void wall(int z) {
        for (BlockPos pos : BlockPos.betweenClosed(base.offset(-6, 0, z), base.offset(6, 8, z))) put(pos, Blocks.STONE.defaultBlockState());
    }

    // --- scenes ---

    private void call() {
        ServerPlayer player = login("LoomCaller");
        stand(player, base.offset(0, 0, 6));
        int full = 10000;
        frame(base, full, full, full, full - 1);
        advance(100);
        check(awake() == null, "it woke with a jar that is not full");
        check(stored(base) == 4 * full - 1, "a frame that did not wake took Source");

        jar(base.relative(Direction.NORTH)).setSource(full);
        for (Direction side : Direction.Plane.HORIZONTAL) jar(base.relative(side)).setSource(full);
        var knows = LoomFrameTile.knows;
        try {
            LoomFrameTile.knows = (who, chapter) -> false;
            advance(100);
        } finally {
            LoomFrameTile.knows = knows;
        }
        check(awake() == null, "it woke for a player without the chapter");
        check(stored(base) == 4 * full, "Source was taken from a player without the chapter");

        BlockPos roof = base.above(5);
        put(roof, Blocks.STONE.defaultBlockState());
        advance(100);
        check(awake() == null, "it woke under a low roof");
        check(stored(base) == 4 * full, "Source was taken under a low roof");
        put(roof, Blocks.AIR.defaultBlockState());

        if (!check(until(LoomFrameTile.WAKE + 30, () -> awake() != null), "it did not wake with four full jars")) return;
        WalkingLoom loom = awake();
        check(stored(base) == 0, "the jars still hold " + stored(base) + " Source");
        check(level.isEmptyBlock(base), "the frame is still there");
        check(loom.position().distanceTo(Vec3.atBottomCenterOf(base)) < 3, "it woke away from its frame, at " + loom.position());
        advance(20);
        var boss = Bosses.get(loom);
        if (check(boss != null, "it has no boss fight on it")) check(boss.fighters().contains(player.getUUID()), "the player who woke it is not in the fight");
    }

    private void threads() {
        ServerPlayer player = login("LoomCutter");
        WalkingLoom loom = loom(true);
        float max = loom.getMaxHealth();
        LoomPart wood = box(loom, LoomPart.BODY);
        check(wood.hurt(level.damageSources().playerAttack(player), 20), "a hit on the wood did not land");
        check(near(lost(loom), 20 * PieceData.number("loom.body_damage"), 0.05), "a hit of 20 on the wood took " + lost(loom));

        ItemStack sword = new ItemStack(Items.IRON_SWORD);
        for (int t = 0; t < WalkingLoom.THREADS; t++) {
            LoomPart box = box(loom, t);
            check(level.getEntityOrPart(box.getId()) == box, "thread " + t + " can't be found by its id " + box.getId());
            Vec3 at = box.getBoundingBox().getCenter();
            Vec3 out = at.subtract(loom.position()).multiply(1, 0, 1).normalize().scale(2);
            stand(player, BlockPos.containing(at.x + out.x, base.getY(), at.z + out.z));
            look(player, at);
            Vec3 eye = player.getEyePosition(), end = eye.add(player.getLookAngle().scale(player.entityInteractionRange()));
            var hit = ProjectileUtil.getEntityHitResult(player, eye, end, new AABB(eye, end).inflate(1), e -> !e.isSpectator() && e.isPickable(), 100);
            check(hit != null && hit.getEntity() instanceof LoomPart seen && seen.thread == t, "a player beside thread " + t + " aims at "
                    + (hit == null ? "nothing" : hit.getEntity() instanceof LoomPart seen ? "part " + seen.thread : hit.getEntity()));
            player.setItemInHand(InteractionHand.MAIN_HAND, sword);
            float before = loom.getHealth();
            int swings = 0;
            while (!loom.isCut(t) && swings < 6) {
                advance(20);
                loom.invulnerableTime = 0;
                before = loom.getHealth();
                player.attack(box);
                swings++;
            }
            saw("thread {} cut in {} swings of an iron sword, {} health", t, swings, before - loom.getHealth());
            if (!check(loom.isCut(t), "six swings of an iron sword did not cut thread " + t)) continue;
            check(near(before - loom.getHealth(), max * PieceData.number("loom.cut_share"), 0.6), "cutting thread " + t + " took " + (before - loom.getHealth()));
            check(!box.isPickable(), "thread " + t + " can still be aimed at after it was cut");
        }

        WalkingLoom other = loom(true);
        var source = level.damageSources().playerAttack(player);
        float some = (float) PieceData.number("loom.thread_health") * 0.6F;
        check(box(other, 0).hurt(source, some), "a hit on a thread did not land");
        for (var part : other.getParts()) if (((LoomPart) part).thread == 0) part.hurt(source, some);
        check(!other.isCut(0), "one blast over the whole thread counted more than once");
        advance(11);
        box(other, 0).hurt(source, some);
        check(other.isCut(0), "two hits of more than half its strength did not cut the thread");
    }

    private void weaving() {
        ServerPlayer player = login("LoomWeaver");
        stand(player, base.offset(0, 0, 12));
        WalkingLoom loom = loom(false);
        for (int t = 0; t < WalkingLoom.THREADS; t++) cut(loom, player, t);
        check(loom.act() == Act.WEAVE, "with every thread cut it does " + loom.act());
        check(near(lost(loom), 6 * loom.getMaxHealth() * PieceData.number("loom.cut_share"), 1), "six cuts took " + lost(loom));
        int each = PieceData.whole("loom.weave_ticks");
        check(until(each + 5, () -> loom.cutThreads() == 5), "the first thread did not come back");
        Vec3 at = loom.position();
        check(!box(loom, 0).hurt(level.damageSources().playerAttack(player), 1000), "a thread could be cut while it was still weaving");
        check(until(each * 6, () -> loom.cutThreads() == 0), loom.cutThreads() + " threads are still missing");
        check(loom.position().subtract(at).horizontalDistance() < 0.3, "it walked while weaving");
        advance(2);
        check(loom.act() != Act.WEAVE, "it never stopped weaving");
        cut(loom, player, 3);
    }

    private void saving() {
        ServerPlayer player = login("LoomSaver");
        WalkingLoom loom = loom(true);
        cut(loom, player, 1);
        cut(loom, player, 4);
        CompoundTag tag = loom.saveWithoutId(new CompoundTag());
        WalkingLoom back = WalkingLoomContent.WALKING_LOOM.get().create(level);
        back.load(tag);
        check(back.cutThreads() == 2 && back.isCut(1) && back.isCut(4), "after a save " + back.cutThreads() + " threads are cut, not threads 1 and 4");
        loom.start(Act.WEAVE);
        WalkingLoom weaving = WalkingLoomContent.WALKING_LOOM.get().create(level);
        weaving.load(loom.saveWithoutId(new CompoundTag()));
        check(weaving.act() == Act.WEAVE, "a loom saved while weaving came back to " + weaving.act());
    }

    private void leash() {
        WalkingLoom loom = loom(true);
        loom.setNoGravity(true);
        loom.setPos(loom.getX() + 30, loom.getY(), loom.getZ());
        advance(5);
        double away = loom.position().subtract(Vec3.atBottomCenterOf(base)).horizontalDistance();
        check(away <= WalkingLoom.RANGE, "it is " + away + " blocks from where it appeared");
    }

    private void stamp() {
        ServerPlayer player = login("LoomStamped");
        WalkingLoom loom = loom(false);
        loom.start(Act.STAMP);
        stand(player, base.offset(0, 0, 4));
        player.setHealth(player.getMaxHealth());
        check(until(22, () -> lost(player) > 0), "the stamp did not hurt a player four blocks away");
        saw("stamp took {}", lost(player));

        until(80, () -> loom.act() == Act.WALK);
        loom.start(Act.STAMP);
        stand(player, base.offset(0, 0, 11));
        player.setHealth(player.getMaxHealth());
        advance(22);
        check(lost(player) == 0, "the stamp hurt a player far away");
    }

    private void tie() {
        ServerPlayer player = login("LoomTied");
        BlockPos spot = base.offset(0, 0, 9);
        WalkingLoom loom = loom(false);
        stand(player, spot);
        loom.setTarget(player);
        loom.start(Act.TIE);
        check(until(30, () -> player.hasEffect(ModPotions.SNARE_EFFECT)), "the thread did not tie a player standing still");
        check(player.getAttributeValue(Attributes.MOVEMENT_SPEED) < 0.001, "a tied player can still walk");
        check(until(PieceData.whole("loom.tie_ticks") + 5, () -> !player.hasEffect(ModPotions.SNARE_EFFECT)), "the tie never ends");

        tieAgain(player, spot, false);
        advance(21);
        stand(player, spot.offset(5, 0, 0));
        advance(8);
        check(!player.hasEffect(ModPotions.SNARE_EFFECT), "the thread tied a player who stepped aside");

        tieAgain(player, spot, true);
        advance(30);
        check(!player.hasEffect(ModPotions.SNARE_EFFECT), "the thread went through a wall");
    }

    /** A new loom at the middle that starts to throw its thread at a player who is free again. */
    private void tieAgain(ServerPlayer player, BlockPos spot, boolean walled) {
        clear();
        player.removeAllEffects();
        stand(player, spot);
        if (walled) wall(6);
        WalkingLoom loom = loom(false);
        loom.setTarget(player);
        loom.start(Act.TIE);
    }

    private void beam() {
        ServerPlayer player = login("LoomBurnt");
        BlockPos spot = base.offset(0, 0, 9);
        WalkingLoom loom = loom(false);
        stand(player, spot);
        loom.setTarget(player);
        player.setHealth(player.getMaxHealth());
        loom.start(Act.BEAM);
        advance(20);
        check(lost(player) == 0, "the beam hurt before it was charged");
        check(until(20, () -> lost(player) > 0), "the beam did not hurt a player standing still");
        saw("one beam hit took {}", lost(player));

        clear();
        stand(player, spot);
        wall(6);
        WalkingLoom blocked = loom(false);
        blocked.setTarget(player);
        blocked.start(Act.BEAM);
        player.setHealth(player.getMaxHealth());
        advance(60);
        check(lost(player) == 0, "the beam went through a wall");
    }

    private void fight() {
        ServerPlayer player = login("LoomSlayer");
        stand(player, base.offset(0, 0, 6));
        frame(base, 10000, 10000, 10000, 10000);
        if (!check(until(LoomFrameTile.WAKE + 30, () -> awake() != null), "it did not wake")) return;
        WalkingLoom loom = awake();
        player.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(Items.NETHERITE_SWORD));
        Set<Act> done = new HashSet<>();
        int ticks = 0, cuts = 0;
        Vec3 middle = Vec3.atBottomCenterOf(base);
        while (loom.isAlive() && ticks++ < 4000) {
            done.add(loom.act());
            LoomPart next = Arrays.stream(loom.getParts()).map(p -> (LoomPart) p).filter(p -> p.thread != LoomPart.BODY && p.isPickable())
                    .min(Comparator.comparingDouble(p -> p.position().distanceToSqr(middle))).orElse(null);
            // It walks through all its attacks. The player steps back for the first half minute, then goes in and cuts.
            if (ticks < 600 || next == null) {
                stand(player, base.offset(0, 0, ticks / 200 % 2 == 0 ? 7 : 3));
            } else {
                Vec3 at = next.getBoundingBox().getCenter();
                Vec3 out = at.subtract(loom.position()).multiply(1, 0, 1).normalize().scale(1.5).add(at);
                stand(player, BlockPos.containing(Mth.clamp(out.x, middle.x - 12, middle.x + 12), base.getY(), Mth.clamp(out.z, middle.z - 12, middle.z + 12)));
                look(player, at);
                if (player.getAttackStrengthScale(0) >= 1 && player.canInteractWithEntity(next.getBoundingBox(), 0)) {
                    int before = loom.cutThreads();
                    player.attack(next);
                    if (loom.cutThreads() > before) cuts++;
                }
            }
            player.setHealth(player.getMaxHealth());
            tick();
        }
        saw("dead after {} ticks and {} cuts, it did {}", ticks, cuts, done);
        if (!check(!loom.isAlive(), "it was still alive with " + loom.getHealth() + " health after " + ticks + " ticks and " + cuts + " cuts")) return;
        check(done.contains(Act.WEAVE), "it never had to weave its threads back");
        check(done.contains(Act.TIE) || done.contains(Act.BEAM), "it never attacked from afar, it did " + done);
        advance(70);
        check(loom.isRemoved(), "its body is still there");

        // A player close by may have picked the drops up already.
        var eye = WalkingLoomContent.WOVEN_EYE.get();
        int eyes = lying(s -> s.is(eye)) + held(player, s -> s.is(eye));
        check(eyes == 1, "it left " + eyes + " Woven Eyes");
        Set<Item> weapons = Stream.of("prism_flail", "threadbinder", "weavers_shuttle").map(ArsThaumaturgia::id)
                .flatMap(id -> BuiltInRegistries.ITEM.getOptional(id).stream()).collect(Collectors.toSet());
        int dropped = lying(s -> weapons.contains(s.getItem())) + held(player, s -> weapons.contains(s.getItem()));
        check(dropped == (weapons.isEmpty() ? 0 : 1), "it left " + dropped + " weapons");
        var milestone = server.getAdvancements().get(LoomFrameTile.CHAPTER);
        if (milestone == null) saw("the milestone is not in this build");
        else check(player.getAdvancements().getOrStartProgress(milestone).isDone(), "the player who fought did not get the milestone");
    }
}
