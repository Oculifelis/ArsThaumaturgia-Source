package com.arsthaumaturgia;

import com.arsthaumaturgia.data.ATDataTables;
import com.arsthaumaturgia.glyph.*;
import com.fundamentum.element.ElementAuras;
import com.hollingsworth.arsnouveau.api.registry.GlyphRegistry;
import com.hollingsworth.arsnouveau.api.spell.AbstractSpellPart;
import com.hollingsworth.arsnouveau.api.spell.Spell;
import com.hollingsworth.arsnouveau.api.spell.SpellCaster;
import com.hollingsworth.arsnouveau.common.block.BasicSpellTurret;
import com.hollingsworth.arsnouveau.common.spell.augment.*;
import com.hollingsworth.arsnouveau.common.spell.method.MethodProjectile;
import com.hollingsworth.arsnouveau.common.spell.method.MethodSelf;
import com.hollingsworth.arsnouveau.common.spell.method.MethodTouch;
import com.hollingsworth.arsnouveau.setup.registry.BlockRegistry;
import com.hollingsworth.arsnouveau.setup.registry.CapabilityRegistry;
import com.hollingsworth.arsnouveau.setup.registry.DataComponentRegistry;
import com.leclowndu93150.thaumaturge.api.aspect.AspectIndexAccess;
import com.leclowndu93150.thaumaturge.api.aspect.IAspect;
import com.leclowndu93150.thaumaturge.api.aura.AuraHelper;
import com.leclowndu93150.thaumaturge.api.aura.BiomeAspects;
import com.leclowndu93150.thaumaturge.api.capability.PlayerResearchAccess;
import com.leclowndu93150.thaumaturge.api.essentia.EssentiaCrystalAccess;
import com.leclowndu93150.thaumaturge.api.warp.WarpHelper;
import com.leclowndu93150.thaumaturge.api.warp.WarpType;
import com.leclowndu93150.thaumaturge.content.entity.WispEntity;
import com.leclowndu93150.thaumaturge.content.entity.champion.ChampionHelper;
import com.leclowndu93150.thaumaturge.content.golem.EntityThaumaturgeGolem;
import com.leclowndu93150.thaumaturge.content.golem.ai.ReturnHomeGoal;
import com.leclowndu93150.thaumaturge.content.golem.GolemProperties;
import com.leclowndu93150.thaumaturge.registry.TTDataComponents;
import com.leclowndu93150.thaumaturge.registry.TTDataMaps;
import com.leclowndu93150.thaumaturge.registry.TTGolemParts;
import com.leclowndu93150.thaumaturge.registry.TTItems;
import net.minecraft.commands.arguments.EntityAnchorArgument;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.Holder;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.effect.MobEffect;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.animal.Wolf;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.DoubleBlockHalf;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;

import java.util.*;

/** Every glyph and augment of this mod, cast by a logged-in player from a spell book, a turret or a rune. */
final class GlyphSelfTest {
    private final RealPathSelfTest t;
    private final ServerLevel level;
    private final BlockPos spot;
    private final BlockPos eye;

    private GlyphSelfTest(RealPathSelfTest t) {
        this.t = t;
        this.level = t.level;
        this.spot = t.base.north(2);
        this.eye = spot.above();
    }

    static void run(ServerLevel level, List<String> failures) {
        var t = new RealPathSelfTest(level, failures);
        t.load();
        var g = new GlyphSelfTest(t);
        t.scene("glyph list and mana", g::costs);
        t.scene("Aspectize", g::aspectize);
        t.scene("Seal Command", g::sealCommand);
        t.scene("Essentia Siphon glyph", g::siphon);
        t.scene("Purify Aura", g::purify);
        t.scene("Flux Lance", g::fluxLance);
        t.scene("Runic Ward", g::ward);
        t.scene("Vis-Tapped", g::visTapped);
        t.scene("Warped", g::warped);
        t.scene("Infuse Aspect, every aspect", g::infuseTable);
        t.scene("Infuse Aspect", g::infuse);
        t.scene("Summon Wisp", g::wisp);
        t.scene("Summon Wisp, time", g::wispTime);
        t.scene("Summon Wisp, Peaceful", g::wispPeaceful);
    }

    // --- tools ---

    private static void say(String text, Object... args) {
        ArsThaumaturgia.LOGGER.info("SELFTEST glyph " + text, args);
    }

    private void near(double got, double want, double slack, String what) {
        say("{}: {} (wanted {})", what, got, want);
        t.check(Math.abs(got - want) <= slack, what + " was " + got + ", not " + want);
    }

    /** Casts from the book and returns the mana it took. */
    private double cast(ServerPlayer player, Vec3 aim, AbstractSpellPart... parts) {
        RealPathSelfTest.book(player, aim, parts);
        return 1000 - CapabilityRegistry.getMana(player).getCurrentMana();
    }

    private double cast(ServerPlayer player, Entity aim, AbstractSpellPart... parts) {
        return cast(player, aim.getBoundingBox().getCenter(), parts);
    }

    private static AbstractSpellPart[] touch(AbstractSpellPart... parts) {
        var all = new AbstractSpellPart[parts.length + 1];
        all[0] = MethodTouch.INSTANCE;
        System.arraycopy(parts, 0, all, 1, parts.length);
        return all;
    }

    /** Leaves the player's chunk with exactly this much. */
    private void aura(float vis, float flux) {
        AuraHelper.drainVis(level, t.base, 100000, false);
        AuraHelper.drainFlux(level, t.base, 100000, false);
        AuraHelper.addVis(level, t.base, vis);
        AuraHelper.addFlux(level, t.base, flux);
    }

    private float vis() {
        return AuraHelper.getVis(level, t.base);
    }

    private float flux() {
        return AuraHelper.getFlux(level, t.base);
    }

    private <E extends Mob> E mob(EntityType<E> type, BlockPos pos) {
        E mob = type.create(level);
        mob.setNoAi(true);
        mob.setPersistenceRequired();
        mob.setPos(Vec3.atBottomCenterOf(pos));
        // Thaumaturge turns about one hostile mob in a hundred into a champion as it joins, and an armoured one takes
        // only 0.76 of every hit. A mob the tests measure on is always a plain one.
        ChampionHelper.markRolled(mob);
        level.addFreshEntity(mob);
        return mob;
    }

    /** What a rested golem loses to one touch. */
    private float hit(ServerPlayer player, LivingEntity golem, AbstractSpellPart... parts) {
        golem.setHealth(golem.getMaxHealth());
        golem.invulnerableTime = 0;
        ElementAuras.clear(golem);
        cast(player, golem, touch(parts));
        return golem.getMaxHealth() - golem.getHealth();
    }

    private static int warp(ServerPlayer player) {
        return WarpHelper.getWarp(player).get(WarpType.TEMPORARY);
    }

    private void team(Runnable play, Entity... members) {
        var team = level.getScoreboard().addPlayerTeam("at_glyph");
        for (Entity member : members) level.getScoreboard().addPlayerToTeam(member.getScoreboardName(), team);
        play.run();
        level.getScoreboard().removePlayerTeam(team);
    }

    private void noPvp(Runnable play) {
        boolean pvp = t.server.isPvpAllowed();
        t.server.setPvpAllowed(false);
        play.run();
        t.server.setPvpAllowed(pvp);
    }

    private Map<String, Integer> crystals() {
        Map<String, Integer> found = new TreeMap<>();
        for (ItemEntity item : level.getEntitiesOfClass(ItemEntity.class, new AABB(t.base).inflate(60, 300, 60), Entity::isAlive)) {
            Holder<IAspect> aspect = EssentiaCrystalAccess.aspect(item.getItem());
            if (aspect != null) found.merge(aspect.unwrapKey().orElseThrow().location().getPath(), item.getItem().getCount(), Integer::sum);
            item.discard();
        }
        return found;
    }

    /** Counts and removes the crystals this player picked up, then the ones on the ground. */
    private Map<String, Integer> crystals(ServerPlayer player) {
        Map<String, Integer> found = crystals();
        for (int i = 0; i < player.getInventory().getContainerSize(); i++) {
            ItemStack stack = player.getInventory().getItem(i);
            Holder<IAspect> aspect = EssentiaCrystalAccess.aspect(stack);
            if (aspect == null) continue;
            found.merge(aspect.unwrapKey().orElseThrow().location().getPath(), stack.getCount(), Integer::sum);
            player.getInventory().setItem(i, ItemStack.EMPTY);
        }
        return found;
    }

    private void click(ServerPlayer player, BlockPos pos, Direction face, ItemStack stack) {
        player.setItemInHand(InteractionHand.MAIN_HAND, stack);
        player.gameMode.useItemOn(player, level, stack, InteractionHand.MAIN_HAND,
                new BlockHitResult(Vec3.atCenterOf(pos).relative(face, 0.5), face, pos, false));
    }

    private static ItemStack holder(String item, AbstractSpellPart... parts) {
        var stack = new ItemStack(BuiltInRegistries.ITEM.get(ResourceLocation.fromNamespaceAndPath("ars_nouveau", item)));
        stack.set(DataComponentRegistry.SPELL_CASTER.get(), new SpellCaster().setSpell(new Spell(parts)));
        return stack;
    }

    /** Sets up a turret facing east at {@code pos} with its owner's book. */
    private void turret(ServerPlayer owner, BlockPos pos, AbstractSpellPart... parts) {
        level.setBlockAndUpdate(pos, BlockRegistry.BASIC_SPELL_TURRET.get().defaultBlockState().setValue(BasicSpellTurret.FACING, Direction.EAST));
        level.setBlockAndUpdate(pos.west(), BlockRegistry.SOURCE_JAR.get().defaultBlockState());
        level.getCapability(CapabilityRegistry.SOURCE_CAPABILITY, pos.west(), null).receiveSource(10000, false);
        click(owner, pos, Direction.UP, holder("archmage_spell_book", parts));
    }

    private void pulse(BlockPos turret) {
        level.setBlockAndUpdate(turret.above(), Blocks.REDSTONE_BLOCK.defaultBlockState());
        t.advance(6);
        level.removeBlock(turret.above(), false);
        t.advance(2);
    }

    /** Sets how many looks a golem's walk home skips before the next one. An idle golem looks every other tick. */
    private static void nextHomeCheck(EntityThaumaturgeGolem golem, int looks) {
        for (var wrapped : golem.goalSelector.getAvailableGoals()) {
            if (!(wrapped.getGoal() instanceof ReturnHomeGoal walk)) continue;
            try {
                var wait = ReturnHomeGoal.class.getDeclaredField("wait");
                wait.setAccessible(true);
                wait.setInt(walk, looks);
                return;
            } catch (ReflectiveOperationException e) {
                throw new IllegalStateException(e);
            }
        }
        throw new IllegalStateException("the golem has no walk home");
    }

    private EntityThaumaturgeGolem golem(ServerPlayer owner, BlockPos pos) {
        var placer = new ItemStack(TTItems.GOLEM_PLACER.get());
        placer.set(TTDataComponents.GOLEM_PROPERTIES.get(), GolemProperties.createDefault().withAddon(TTGolemParts.ADDON_FIGHTER.get()));
        click(owner, pos.below(), Direction.UP, placer);
        var found = level.getEntitiesOfClass(EntityThaumaturgeGolem.class, new AABB(pos).inflate(0.4), Entity::isAlive);
        if (found.isEmpty()) throw new IllegalStateException("no golem was placed at " + pos);
        return found.getFirst();
    }

    // --- mana ---

    /** The plain mana price of each effect, and half of it with Vis-Tapped. */
    private void costs() {
        Map<AbstractSpellPart, Integer> price = new LinkedHashMap<>();
        price.put(EffectAspectize.INSTANCE, 20);
        price.put(EffectSealCommand.INSTANCE, 25);
        price.put(EffectEssentiaSiphon.INSTANCE, 70);
        price.put(EffectPurifyAura.INSTANCE, 85);
        price.put(EffectFluxLance.INSTANCE, 55);
        price.put(EffectRunicWard.INSTANCE, 75);
        price.put(EffectInfuseAspect.INSTANCE, 30);
        price.put(EffectSummonWisp.INSTANCE, 150);
        Set<ResourceLocation> mine = new TreeSet<>();
        for (var id : GlyphRegistry.getSpellpartMap().keySet()) if (id.getNamespace().equals(ArsThaumaturgia.MODID)) mine.add(id);
        Set<ResourceLocation> covered = new TreeSet<>(List.of(AugmentVisTapped.INSTANCE.getRegistryName(), AugmentWarped.INSTANCE.getRegistryName()));
        price.keySet().forEach(p -> covered.add(p.getRegistryName()));
        covered.addAll(PiecesSelfTest.GLYPHS); // each has its own test
        t.check(mine.equals(covered), "glyphs without a test here: " + mine + " against " + covered);

        var player = t.login("ATCost");
        price.forEach((effect, mana) -> {
            var pig = mob(EntityType.PIG, spot);
            aura(100, 0);
            near(cast(player, pig, touch(effect)), 5 + mana, 0.5, effect.getName() + " mana");
            pig.discard();
            pig = mob(EntityType.PIG, spot);
            aura(100, 0);
            // With the default Focus price, 1.5 Vis buys at most 37.5 Mana, rounded once per spell.
            int saving = Math.round(Math.min(mana / 2f, 1.5f / 0.04f));
            near(cast(player, pig, touch(effect, AugmentVisTapped.INSTANCE)), 5 + mana - saving, 0.5, effect.getName() + " mana, Vis-Tapped");
            near(100 - vis(), 1.5, 0.05, effect.getName() + " vis from the aura, Vis-Tapped");
            level.getEntitiesOfClass(WispEntity.class, new AABB(t.base).inflate(20)).forEach(Entity::discard);
            pig.discard();
        });
    }

    // --- Aspectize ---

    private static Set<ResourceLocation> known(ServerPlayer player) {
        return new HashSet<>(PlayerResearchAccess.of(player).knownEntries());
    }

    private interface Act {
        void run(ServerPlayer player);
    }

    private Set<ResourceLocation> learned(ServerPlayer player, Act act) {
        var before = known(player);
        act.run(player);
        var after = known(player);
        after.removeAll(before);
        return after;
    }

    private Set<ResourceLocation> lens(ServerPlayer player, Vec3 aim) {
        return learned(player, p -> {
            p.lookAt(EntityAnchorArgument.Anchor.EYES, aim);
            RealPathSelfTest.use(p, new ItemStack(TTItems.THAUMOMETER.get()));
            t.advance(26);
        });
    }

    private void aspectize() {
        var lens = t.login("ATLens");
        var player = t.login("ATAspect");
        RealPathSelfTest.stand(lens, t.base.south(9));
        level.setBlockAndUpdate(eye, Blocks.GLOWSTONE.defaultBlockState());
        var spell = learned(player, p -> cast(p, Vec3.atCenterOf(eye), touch(EffectAspectize.INSTANCE)));
        RealPathSelfTest.stand(player, t.base.south(9));
        RealPathSelfTest.stand(lens, t.base);
        var real = lens(lens, Vec3.atCenterOf(eye));
        say("Aspectize on glowstone taught {}, a Thaumometer {}", spell, real);
        t.check(!real.isEmpty(), "a Thaumometer taught nothing from glowstone, so Aspectize has nothing to match");
        t.check(spell.equals(real), "Aspectize taught " + spell + " from glowstone, a Thaumometer " + real);
        t.check(learned(player, p -> {
            RealPathSelfTest.stand(p, t.base);
            RealPathSelfTest.stand(lens, t.base.south(9));
            cast(p, Vec3.atCenterOf(eye), touch(EffectAspectize.INSTANCE));
        }).isEmpty(), "Aspectize taught the same block twice");
        level.removeBlock(eye, false);

        // A creature out of reach, by projectile.
        var pig = mob(EntityType.PIG, t.base.north(8));
        spell = learned(player, p -> {
            cast(p, pig, MethodProjectile.INSTANCE, EffectAspectize.INSTANCE);
            t.advance(30);
        });
        t.check(pig.hasEffect(MobEffects.GLOWING), "Aspectize by projectile did not mark a pig 8 blocks away");
        RealPathSelfTest.stand(player, t.base.south(9));
        RealPathSelfTest.stand(lens, t.base.north(5));
        // Give the Thaumometer the same target state as the spell, before its Glowing marker.
        pig.removeEffect(MobEffects.GLOWING);
        real = lens(lens, pig.getBoundingBox().getCenter());
        say("Aspectize on a pig taught {}, a Thaumometer {}", spell, real);
        t.check(!spell.isEmpty() && spell.equals(real), "Aspectize taught " + spell + " from a pig, a Thaumometer " + real);
        pig.discard();
        RealPathSelfTest.stand(player, t.base);
        RealPathSelfTest.stand(lens, t.base.south(9));

        // AOE at a block.
        level.setBlockAndUpdate(eye, Blocks.STONE.defaultBlockState());
        level.setBlockAndUpdate(eye.east(), Blocks.MAGMA_BLOCK.defaultBlockState());
        level.setBlockAndUpdate(eye.west(), Blocks.ICE.defaultBlockState());
        var cow = mob(EntityType.COW, spot.north());
        spell = learned(player, p -> cast(p, Vec3.atCenterOf(eye), touch(EffectAspectize.INSTANCE, AugmentAOE.INSTANCE)));
        say("Aspectize with AOE taught {}", spell);
        t.check(cow.hasEffect(MobEffects.GLOWING), "Aspectize with AOE missed a cow beside the block");
        t.check(!player.hasEffect(MobEffects.GLOWING), "Aspectize with AOE marked its caster");
        for (var block : List.of(eye.east(), eye.west())) {
            t.check(learned(player, p -> cast(p, Vec3.atCenterOf(block), touch(EffectAspectize.INSTANCE))).isEmpty(),
                    "Aspectize with AOE left " + level.getBlockState(block).getBlock() + " beside its target unscanned");
        }
        for (var pos : List.of(eye, eye.east(), eye.west())) level.removeBlock(pos, false);
        cow.discard();

        // AOE at a creature.
        var sheep = mob(EntityType.SHEEP, spot);
        var hen = mob(EntityType.CHICKEN, spot.east());
        cast(player, sheep, touch(EffectAspectize.INSTANCE, AugmentAOE.INSTANCE));
        t.check(sheep.hasEffect(MobEffects.GLOWING), "Aspectize did not mark a sheep");
        t.check(hen.hasEffect(MobEffects.GLOWING), "Aspectize with AOE aimed at a creature did not reach the one beside it");
    }

    // --- Seal Command ---

    private void sealCommand() {
        var other = t.login("ATOther");
        var player = t.login("ATSeal");
        RealPathSelfTest.stand(other, t.base.south(9));
        var mine = golem(player, t.base.south(5).west(3));
        var theirs = golem(other, t.base.south(5).east(3));
        // Let both golems make their first ReturnHomeGoal check while still on their home blocks.
        t.advance(40);
        BlockPos floor = t.base.north(3).below();
        Vec3 goal = Vec3.atBottomCenterOf(floor.above());
        double from = theirs.position().distanceTo(goal);
        cast(player, Vec3.atCenterOf(floor).add(0, 0.5, 0), touch(EffectSealCommand.INSTANCE));
        t.check(floor.above().equals(mine.getNavigation().getTargetPos()),
                "Seal Command sent the golem to " + mine.getNavigation().getTargetPos() + " instead of " + floor.above());
        t.check(!floor.above().equals(theirs.getNavigation().getTargetPos()), "Seal Command routed another player's golem");
        double nearest = 99, stranger = 99;
        for (int i = 0; i < 160; i++) {
            t.advance(1);
            nearest = Math.min(nearest, mine.position().distanceTo(goal));
            stranger = Math.min(stranger, theirs.position().distanceTo(goal));
        }
        say("Seal Command to a block: own golem came within {}, another player's within {} of {}", nearest, stranger, from);
        t.check(nearest < 2, "Seal Command brought a golem only within " + nearest + " blocks");
        t.check(stranger > from - 2, "Seal Command moved another player's golem");

        // The golem looks for its home every few seconds. A look in the middle of the walk must not turn it back.
        BlockPos home = t.base.south(5).west(3);
        mine.getNavigation().stop();
        mine.moveTo(home.getX() + 0.5, home.getY(), home.getZ() + 0.5);
        t.advance(4);
        cast(player, Vec3.atCenterOf(floor).add(0, 0.5, 0), touch(EffectSealCommand.INSTANCE));
        nextHomeCheck(mine, 10);
        nearest = 99;
        for (int i = 0; i < 160; i++) {
            t.advance(1);
            nearest = Math.min(nearest, mine.position().distanceTo(goal));
        }
        say("Seal Command with a home check on the way: own golem came within {}", nearest);
        t.check(nearest < 2, "a golem sent by Seal Command turned back " + nearest + " blocks short to go home");
        t.advance(200);
        double back = mine.position().distanceTo(Vec3.atBottomCenterOf(home));
        t.check(back < 4, "a golem sent by Seal Command never went home afterwards, " + back + " blocks away");

        var husk = mob(EntityType.HUSK, spot);
        husk.getAttribute(net.minecraft.world.entity.ai.attributes.Attributes.MAX_HEALTH).setBaseValue(200);
        husk.setHealth(200);
        cast(player, husk, touch(EffectSealCommand.INSTANCE));
        t.check(mine.getTarget() == husk, "Seal Command did not set a golem on a husk");
        t.check(theirs.getTarget() != husk, "Seal Command set another player's golem on a husk");
        t.advance(200);
        say("Seal Command: the husk lost {}", 200 - husk.getHealth());
        t.check(husk.getHealth() < 200, "the golem sent by Seal Command never hurt the husk");
        husk.discard();
        t.advance(2);

        // Creatures it must not be sent at.
        var villager = mob(EntityType.VILLAGER, spot);
        spares(player, mine, villager, "a villager");
        villager.discard();
        Wolf wolf = mob(EntityType.WOLF, spot);
        wolf.tame(other);
        spares(player, mine, wolf, "another player's wolf");
        wolf.discard();
        var friend = mob(EntityType.HUSK, spot);
        team(() -> spares(player, mine, friend, "a teammate"), player, friend);
        friend.discard();
        RealPathSelfTest.stand(other, spot);
        noPvp(() -> spares(player, mine, other, "a player with PvP off"));
        RealPathSelfTest.stand(other, t.base.south(9));

        // The owner's turret gives the same order.
        BlockPos turret = t.base.north(5);
        var target = mob(EntityType.HUSK, turret.east());
        mine.setTarget(null);
        turret(player, turret, touch(EffectSealCommand.INSTANCE));
        pulse(turret);
        t.check(mine.getTarget() == target, "Seal Command from its owner's turret did not reach the golem");
        t.check(theirs.getTarget() != target, "Seal Command from a turret set another player's golem on its target");
        mine.discard();
        theirs.discard();
        target.discard();

        // AOE: 14 blocks without, 20 with.
        BlockPos far = t.base.south(15);
        for (BlockPos pos : BlockPos.betweenClosed(far.offset(-1, -1, -1), far.offset(1, -1, 1))) level.setBlockAndUpdate(pos, Blocks.STONE.defaultBlockState());
        var distant = golem(player, far);
        var mark = mob(EntityType.HUSK, spot);
        cast(player, mark, touch(EffectSealCommand.INSTANCE));
        t.check(distant.getTarget() == null, "Seal Command without AOE reached a golem 17 blocks away");
        cast(player, mark, touch(EffectSealCommand.INSTANCE, AugmentAOE.INSTANCE));
        t.check(distant.getTarget() == mark, "Seal Command with AOE did not reach a golem 17 blocks away");
        distant.discard();
        for (BlockPos pos : BlockPos.betweenClosed(far.offset(-1, -1, -1), far.offset(1, -1, 1))) level.removeBlock(pos, false);
    }

    private void spares(ServerPlayer player, EntityThaumaturgeGolem golem, LivingEntity target, String who) {
        golem.setTarget(null);
        cast(player, target, touch(EffectSealCommand.INSTANCE));
        t.check(golem.getTarget() == null, "Seal Command set a golem on " + who);
    }

    // --- Essentia Siphon ---

    private void siphon() {
        var player = t.login("ATSiphon2");
        aura(100, 0);
        log(player, 1);
        near(100 - vis(), 1, 0.05, "Essentia Siphon vis for a block");
        log(player, 2, AugmentFortune.INSTANCE);
        log(player, 3, AugmentFortune.INSTANCE, AugmentFortune.INSTANCE);
        log(player, 3, AugmentFortune.INSTANCE, AugmentFortune.INSTANCE, AugmentFortune.INSTANCE);
        int warp = warp(player);
        log(player, 2, AugmentWarped.INSTANCE);
        near(warp(player) - warp, 2, 0, "Essentia Siphon warp with Warped");

        for (Block block : List.of(Blocks.BEDROCK, Blocks.OBSIDIAN)) {
            level.setBlockAndUpdate(eye, block.defaultBlockState());
            cast(player, Vec3.atCenterOf(eye), touch(EffectEssentiaSiphon.INSTANCE));
            t.check(level.getBlockState(eye).is(block) && crystals().isEmpty(), "Essentia Siphon dissolved " + block);
        }
        level.removeBlock(eye, false);
        halves(player, Blocks.OAK_DOOR);
        halves(player, Blocks.PEONY);

        var husk = mob(EntityType.HUSK, spot);
        cast(player, husk, touch(EffectEssentiaSiphon.INSTANCE));
        t.check(crystals().isEmpty(), "Essentia Siphon worked on a healthy husk");
        float low = husk.getMaxHealth() * 0.3f;
        husk.setHealth(low);
        cast(player, husk, touch(EffectEssentiaSiphon.INSTANCE));
        var got = crystals();
        say("Essentia Siphon on a weakened husk: {}, health {} of {}", got, husk.getHealth(), low);
        t.check(got.equals(Map.of("exanimis", 1)), "Essentia Siphon on a weakened husk gave " + got);
        cast(player, husk, touch(EffectEssentiaSiphon.INSTANCE));
        t.check(crystals().isEmpty(), "Essentia Siphon drew from the same husk twice at once");
        t.advance(205);
        husk.setHealth(low);
        cast(player, husk, touch(EffectEssentiaSiphon.INSTANCE, AugmentFortune.INSTANCE, AugmentFortune.INSTANCE, AugmentWarped.INSTANCE));
        got = crystals();
        t.check(got.equals(Map.of("exanimis", 4)), "Essentia Siphon with two Fortune and Warped gave " + got + " ten seconds later");
    }

    /** Either half of a door or a tall plant gives crystals, and never the item as well. */
    private void halves(ServerPlayer player, Block block) {
        var ground = eye.below();
        var under = level.getBlockState(ground);
        for (boolean upper : new boolean[] {false, true}) {
            level.setBlockAndUpdate(ground, Blocks.GRASS_BLOCK.defaultBlockState());
            int flags = Block.UPDATE_CLIENTS | Block.UPDATE_KNOWN_SHAPE;
            level.setBlock(eye, block.defaultBlockState().setValue(BlockStateProperties.DOUBLE_BLOCK_HALF, DoubleBlockHalf.LOWER), flags);
            level.setBlock(eye.above(), block.defaultBlockState().setValue(BlockStateProperties.DOUBLE_BLOCK_HALF, DoubleBlockHalf.UPPER), flags);
            crystals();
            cast(player, Vec3.atCenterOf(upper ? eye.above() : eye), touch(EffectEssentiaSiphon.INSTANCE));
            var items = level.getEntitiesOfClass(ItemEntity.class, new AABB(eye).inflate(3), e -> e.getItem().is(block.asItem()));
            String what = "the " + (upper ? "upper" : "lower") + " half of " + block;
            t.check(items.isEmpty(), "Essentia Siphon dropped the item from " + what);
            t.check(!crystals().isEmpty(), "Essentia Siphon gave nothing for " + what);
            t.check(level.isEmptyBlock(eye) && level.isEmptyBlock(eye.above()), "Essentia Siphon left a half after " + what);
            items.forEach(ItemEntity::discard);
        }
        level.setBlockAndUpdate(ground, under);
    }

    private void log(ServerPlayer player, int want, AbstractSpellPart... augments) {
        crystals();
        level.setBlockAndUpdate(eye, Blocks.OAK_LOG.defaultBlockState());
        var parts = new ArrayList<AbstractSpellPart>(List.of(MethodTouch.INSTANCE, EffectEssentiaSiphon.INSTANCE));
        parts.addAll(List.of(augments));
        cast(player, Vec3.atCenterOf(eye), parts.toArray(AbstractSpellPart[]::new));
        int logs = level.getEntitiesOfClass(ItemEntity.class, new AABB(eye).inflate(3), e -> e.getItem().is(Blocks.OAK_LOG.asItem())).size();
        var got = crystals();
        say("Essentia Siphon on a log with {} augments: {}", augments.length, got);
        t.check(got.equals(Map.of("herba", want)), "Essentia Siphon on a log with " + augments.length + " augments gave " + got + ", not " + want + " herba");
        t.check(level.isEmptyBlock(eye) && logs == 0, "Essentia Siphon left the log");
    }

    // --- Purify Aura ---

    private float scrub(ServerPlayer player, float flux, AbstractSpellPart... parts) {
        aura(100, flux);
        float before = flux();
        cast(player, Vec3.atCenterOf(eye), parts);
        return before - flux();
    }

    private void purify() {
        var player = t.login("ATPurify");
        level.setBlockAndUpdate(eye, Blocks.STONE.defaultBlockState());
        var purify = EffectPurifyAura.INSTANCE;
        crystals();
        near(scrub(player, 20, touch(purify)), 2.5, 0.05, "Purify Aura flux");
        near(scrub(player, 20, touch(purify, AugmentAmplify.INSTANCE)), 4, 0.05, "Purify Aura flux, Amplify");
        near(scrub(player, 20, touch(purify, AugmentAmplify.INSTANCE, AugmentAmplify.INSTANCE)), 5.5, 0.05, "Purify Aura flux, two Amplify");
        near(scrub(player, 20, touch(purify, AugmentVisTapped.INSTANCE)), 3.25, 0.05, "Purify Aura flux, Vis-Tapped");
        t.check(crystals().isEmpty(), "Purify Aura dropped a crystal without Extract");
        near(scrub(player, 20, touch(purify, AugmentExtract.INSTANCE)), 2.5, 0.05, "Purify Aura flux, Extract");
        var got = crystals();
        t.check(got.equals(Map.of("vitium", 1)), "Purify Aura with Extract gave " + got);
        near(scrub(player, 1, touch(purify, AugmentExtract.INSTANCE)), 1, 0.05, "Purify Aura flux, only 1 there");
        t.check(crystals().isEmpty(), "Purify Aura with Extract made a crystal from 1 flux");
        near(scrub(player, 0, touch(purify, AugmentExtract.INSTANCE)), 0, 0.01, "Purify Aura flux, none there");
        t.check(crystals().isEmpty(), "Purify Aura made a crystal from no flux");
        near(vis(), 100, 0.05, "Purify Aura vis left");
        near(scrub(player, 20, MethodSelf.INSTANCE, purify), 2.5, 0.05, "Purify Aura flux on oneself");
    }

    // --- Flux Lance ---

    private void fluxLance() {
        var player = t.login("ATLance");
        var golem = t.golemAt(spot);
        var lance = EffectFluxLance.INSTANCE;
        aura(100, 0);
        near(hit(player, golem, lance), 5, 0.05, "Flux Lance damage");
        say("Flux Lance left the auras {}", ElementAuras.get(golem));
        t.check(!ElementAuras.get(golem).isEmpty(), "Flux Lance left no element on its target, so it cannot set off a reaction");
        near(hit(player, golem, lance, AugmentAmplify.INSTANCE), 7.5, 0.05, "Flux Lance damage, Amplify");
        near(hit(player, golem, lance, AugmentVisTapped.INSTANCE), 6.25, 0.05, "Flux Lance damage, Vis-Tapped");
        int warp = warp(player);
        near(hit(player, golem, lance, AugmentWarped.INSTANCE), 5 + 1.25 * 2.5 + 3, 0.05, "Flux Lance damage, Warped");
        near(warp(player) - warp, 2, 0, "Flux Lance warp, Warped");
        aura(100, 10);
        near(hit(player, golem, lance), 12.5, 0.05, "Flux Lance damage in flux");
        near(flux(), 7, 0.05, "flux left after a Flux Lance");
        aura(100, 1);
        near(hit(player, golem, lance), 7.5, 0.05, "Flux Lance damage with 1 flux");

        aura(100, 10);
        team(() -> near(hit(player, golem, lance), 0, 0, "Flux Lance damage to a teammate"), player, golem);
        near(flux(), 10, 0.05, "flux left after a Flux Lance at a teammate");
        golem.discard();
        var victim = t.login("ATLanced");
        RealPathSelfTest.stand(player, t.base);
        RealPathSelfTest.stand(victim, spot);
        aura(100, 10);
        noPvp(() -> near(hit(player, victim, lance), 0, 0, "Flux Lance damage with PvP off"));
        near(flux(), 10, 0.05, "flux left after a Flux Lance with PvP off");
        RealPathSelfTest.stand(victim, t.base.south(9));

        level.setBlockAndUpdate(eye, Blocks.STONE.defaultBlockState());
        cast(player, Vec3.atCenterOf(eye), touch(lance));
        near(flux(), 10, 0.05, "flux left after a Flux Lance at a block");
        t.check(level.getBlockState(eye).is(Blocks.STONE), "Flux Lance changed a block");
    }

    // --- Runic Ward ---

    private void warded(LivingEntity who, int amplifier, int ticks, String what) {
        MobEffectInstance ward = who.getEffect(MobEffects.ABSORPTION);
        t.check(ward != null && ward.getAmplifier() == amplifier && Math.abs(ward.getDuration() - ticks) <= 1,
                what + " gave " + ward + ", not level " + (amplifier + 1) + " for " + ticks + " ticks");
        near(who.getAbsorptionAmount(), 4 * (amplifier + 1), 0, what + " absorption");
        who.removeEffect(MobEffects.ABSORPTION);
        who.setAbsorptionAmount(0);
    }

    private void ward() {
        var player = t.login("ATWard");
        var ward = EffectRunicWard.INSTANCE;
        Vec3 sky = player.getEyePosition().add(0, 5, -5);
        aura(100, 0);
        cast(player, sky, MethodSelf.INSTANCE, ward);
        player.setHealth(20);
        player.invulnerableTime = 0;
        player.hurt(level.damageSources().generic(), 3);
        near(player.getHealth(), 20, 0, "health behind a Runic Ward after a blow of 3");
        near(player.getAbsorptionAmount(), 1, 0.01, "Runic Ward left after a blow of 3");
        player.removeEffect(MobEffects.ABSORPTION);
        cast(player, sky, MethodSelf.INSTANCE, ward);
        warded(player, 0, 500, "Runic Ward");
        cast(player, sky, MethodSelf.INSTANCE, ward, AugmentAmplify.INSTANCE, AugmentAmplify.INSTANCE);
        warded(player, 2, 500, "Runic Ward with two Amplify");
        cast(player, sky, MethodSelf.INSTANCE, ward, AugmentExtendTime.INSTANCE);
        warded(player, 0, 800, "Runic Ward with Extend Time");
        cast(player, sky, MethodSelf.INSTANCE, ward, AugmentVisTapped.INSTANCE);
        warded(player, 1, 500, "Runic Ward with Vis-Tapped");

        cast(player, sky, MethodSelf.INSTANCE, ward);
        t.advance(510);
        t.check(!player.hasEffect(MobEffects.ABSORPTION) && player.getAbsorptionAmount() == 0, "a Runic Ward did not run out");
        level.setBlockAndUpdate(eye, Blocks.STONE.defaultBlockState());
        cast(player, Vec3.atCenterOf(eye), touch(ward));
        t.check(!player.hasEffect(MobEffects.ABSORPTION), "Runic Ward on a block warded the caster");
        level.removeBlock(eye, false);

        // A rune, set with a parchment, wards what steps on it.
        level.setBlockAndUpdate(spot, BlockRegistry.RUNE_BLOCK.get().defaultBlockState()
                .setValue(net.minecraft.world.level.block.state.properties.BlockStateProperties.FACING, Direction.UP));
        click(player, spot, Direction.UP, holder("spell_parchment", touch(ward)));
        var pig = mob(EntityType.PIG, spot);
        pig.setNoAi(false);
        t.advance(6);
        t.check(pig.hasEffect(MobEffects.ABSORPTION), "a rune with Runic Ward did not ward the pig on it");
    }

    // --- Vis-Tapped ---

    private void visTapped() {
        var player = t.login("ATTapped");
        var tap = AugmentVisTapped.INSTANCE;
        var ward = EffectRunicWard.INSTANCE;
        Vec3 sky = player.getEyePosition().add(0, 5, -5);
        aura(0, 0);
        near(cast(player, sky, MethodSelf.INSTANCE, ward, tap), 85, 0.5, "Vis-Tapped mana with no vis");
        warded(player, 0, 500, "Vis-Tapped Runic Ward with no vis");
        near(flux(), 0, 0.01, "Vis-Tapped flux with no vis");

        aura(100, 0);
        near(cast(player, sky, MethodSelf.INSTANCE, ward, tap, tap), 47.5, 1, "mana with two Vis-Tapped on one effect");
        near(100 - vis(), 1.5, 0.05, "vis with two Vis-Tapped on one effect");
        warded(player, 1, 500, "Runic Ward with two Vis-Tapped");
        near(flux(), 0, 0.01, "Vis-Tapped flux in a healthy chunk");

        // Only the paired effect is halved: Runic Ward 75 stays whole, Infuse Aspect 30 goes to 15.
        aura(100, 0);
        near(cast(player, sky, MethodSelf.INSTANCE, ward, EffectInfuseAspect.INSTANCE, tap), 10 + 75 + 15, 1, "mana with Vis-Tapped on the second effect");
        player.removeAllEffects();
        player.setAbsorptionAmount(0);

        int base = AuraHelper.getAuraBase(level, t.base);
        float low = base * 0.08f;
        aura(low, 0);
        cast(player, sky, MethodSelf.INSTANCE, ward, tap);
        float drawn = low - vis();
        say("Vis-Tapped at 8% of {}: drew {}, left {} flux", base, drawn, flux());
        t.check(drawn > 0 && flux() > 0, "Vis-Tapped below a tenth of the aura leaked no flux: drew " + drawn);
        player.removeAllEffects();
        player.setAbsorptionAmount(0);

        // Enough for half, not for the whole.
        aura(100, 0);
        RealPathSelfTest.book(player, 60, sky, MethodSelf.INSTANCE, ward, tap);
        t.check(player.hasEffect(MobEffects.ABSORPTION), "60 mana did not pay for a Vis-Tapped Runic Ward");
        player.removeAllEffects();
        player.setAbsorptionAmount(0);
        aura(100, 0);
        RealPathSelfTest.book(player, 20, sky, MethodSelf.INSTANCE, ward, tap);
        t.check(!player.hasEffect(MobEffects.ABSORPTION), "20 mana paid for a Vis-Tapped Runic Ward");
        near(vis(), 100, 0.01, "vis after a Vis-Tapped cast nobody could pay");
        near(CapabilityRegistry.getMana(player).getCurrentMana(), 20, 0, "mana after a cast nobody could pay");
    }

    // --- Warped ---

    private void warped() {
        var player = t.login("ATWarped");
        var lance = EffectFluxLance.INSTANCE;
        var golem = t.golemAt(spot);
        aura(100, 0);
        int warp = warp(player);
        float two = hit(player, golem, lance, AugmentWarped.INSTANCE, AugmentWarped.INSTANCE);
        say("Flux Lance with two Warped: {} damage, {} warp", two, warp(player) - warp);
        near(warp(player) - warp, 4, 0, "warp with two Warped");
        t.check(two > 11.2, "a second Warped added no damage: " + two);
        golem.discard();
        warp = warp(player);
        cast(player, player.getEyePosition().add(0, 5, -5), MethodProjectile.INSTANCE, lance, AugmentWarped.INSTANCE);
        t.advance(5);
        near(warp(player) - warp, 0, 0, "warp while a Warped projectile hits nothing");
        level.getEntities((Entity) null, new AABB(t.base).inflate(60), e -> e instanceof com.hollingsworth.arsnouveau.common.entity.EntityProjectileSpell).forEach(Entity::discard);

        BlockPos turret = t.base.north(5);
        golem = t.golemAt(turret.east());
        turret(player, turret, touch(lance, AugmentWarped.INSTANCE));
        aura(100, 0);
        warp = warp(player);
        pulse(turret);
        near(golem.getMaxHealth() - golem.getHealth(), 11.125, 0.1, "damage of a Warped turret");
        near(warp(player) - warp, 2, 0, "warp its owner takes for a Warped turret");
        t.logout(player);
        golem.setHealth(golem.getMaxHealth());
        ElementAuras.clear(golem);
        t.advance(20);
        aura(100, 0);
        pulse(turret);
        near(golem.getMaxHealth() - golem.getHealth(), 5, 0.1, "damage of a Warped turret whose owner is gone");
    }

    // --- Infuse Aspect ---

    private void infuseTable() {
        var player = t.login("ATInfuse");
        List<String> without = new ArrayList<>();
        int tested = 0;
        for (var aspect : level.registryAccess().registryOrThrow(IAspect.REGISTRY_KEY).keySet()) {
            var row = ATDataTables.infuseEffect(aspect);
            if (row == null) {
                without.add(aspect.getPath() + " (no row)");
                continue;
            }
            Block block = blockOf(aspect);
            if (block == null) {
                without.add(aspect.getPath());
                continue;
            }
            tested++;
            Holder<MobEffect> effect = row.effect() == null ? null : BuiltInRegistries.MOB_EFFECT.getHolder(row.effect()).orElseThrow();
            boolean helps = row.igniteSeconds() == 0 && effect != null && effect.value().isBeneficial();
            var pig = mob(EntityType.PIG, spot.west());
            player.removeAllEffects();
            player.getFoodData().setFoodLevel(10);
            level.setBlock(eye, block.defaultBlockState(), 2);
            cast(player, Vec3.atCenterOf(eye), touch(EffectInfuseAspect.INSTANCE));
            LivingEntity gets = helps ? player : pig;
            LivingEntity not = helps ? pig : player;
            String name = "Infuse Aspect on " + BuiltInRegistries.BLOCK.getKey(block) + " (" + aspect.getPath() + ")";
            if (row.igniteSeconds() > 0) {
                t.check(pig.getRemainingFireTicks() == row.igniteSeconds() * 20, name + " burns a pig for " + pig.getRemainingFireTicks() + " ticks");
                t.check(!player.isOnFire(), name + " burns its caster");
            }
            if (effect != null) {
                var got = gets.getEffect(effect);
                say("{}: {} for {}", name, got, helps ? "caster" : "pig");
                t.check(got != null && got.getAmplifier() == row.amplifier() && got.getDuration() == row.durationTicks(), name + " gave " + got);
                t.check(!not.hasEffect(effect), name + " also reached the " + (helps ? "pig" : "caster"));
            }
            if (aspect.getPath().equals("herba")) {
                t.advance(4);
                say("Infuse Aspect herba: food 10 to {}", player.getFoodData().getFoodLevel());
                t.check(player.getFoodData().getFoodLevel() > 10, "Infuse Aspect herba fed nobody");
            }
            pig.discard();
            level.setBlock(eye, Blocks.AIR.defaultBlockState(), 2);
        }
        say("Infuse Aspect: {} aspects tested on blocks, no plain block leads with {}", tested, without);
        t.check(tested >= 10, "only " + tested + " aspects could be tested on blocks");
    }

    private Block blockOf(ResourceLocation aspect) {
        for (Block block : BuiltInRegistries.BLOCK) {
            var state = block.defaultBlockState();
            if (block.asItem() == net.minecraft.world.item.Items.AIR || state.hasBlockEntity() || !state.isCollisionShapeFullBlock(level, eye)
                    || block instanceof net.minecraft.world.level.block.FallingBlock) continue;
            var best = EffectInfuseAspect.strongest(AspectIndexAccess.of(new ItemStack(block)));
            if (best.isPresent() && best.get().equals(aspect)) return block;
        }
        return null;
    }

    private void lasting(LivingEntity who, Holder<MobEffect> effect, int amplifier, int ticks, String what) {
        var got = who.getEffect(effect);
        say("{}: {}", what, got);
        t.check(got != null && got.getAmplifier() == amplifier && Math.abs(got.getDuration() - ticks) <= 1,
                what + " gave " + got + ", not level " + (amplifier + 1) + " for " + ticks + " ticks");
        who.removeAllEffects();
        who.setAbsorptionAmount(0);
    }

    private void infuse() {
        var player = t.login("ATInfused");
        var infuse = EffectInfuseAspect.INSTANCE;
        aura(100, 0);
        var snow = mob(EntityType.SNOW_GOLEM, spot);
        cast(player, snow, touch(infuse));
        lasting(snow, MobEffects.MOVEMENT_SLOWDOWN, 1, 120, "Infuse Aspect on a snow golem (gelum)");
        cast(player, snow, touch(infuse, AugmentExtendTime.INSTANCE));
        lasting(snow, MobEffects.MOVEMENT_SLOWDOWN, 1, 180, "Infuse Aspect with Extend Time");
        cast(player, snow, touch(infuse, AugmentDurationDown.INSTANCE));
        lasting(snow, MobEffects.MOVEMENT_SLOWDOWN, 1, 60, "Infuse Aspect with Duration Down");
        cast(player, snow, touch(infuse, AugmentAmplify.INSTANCE));
        lasting(snow, MobEffects.MOVEMENT_SLOWDOWN, 2, 120, "Infuse Aspect with Amplify");
        cast(player, snow, touch(infuse, AugmentVisTapped.INSTANCE));
        lasting(snow, MobEffects.MOVEMENT_SLOWDOWN, 2, 120, "Infuse Aspect with Vis-Tapped");
        snow.discard();
        var iron = t.golemAt(spot);
        cast(player, iron, touch(infuse));
        lasting(iron, MobEffects.DIG_SPEED, 0, 200, "Infuse Aspect on an iron golem (metallum)");
        iron.discard();
        var slime = mob(EntityType.SLIME, spot);
        slime.setSize(2, true);
        cast(player, slime, touch(infuse));
        say("Infuse Aspect on a slime: slime {}, caster {}", slime.getActiveEffects(), player.getActiveEffects());
        t.check(!slime.getActiveEffects().isEmpty() && player.getActiveEffects().isEmpty(), "a hostile slime did not keep its own aspect's effect");
        slime.discard();
        player.removeAllEffects();

        // Four Amplify stop at the cap of the row: terra 2.
        level.setBlockAndUpdate(eye, Blocks.DIRT.defaultBlockState());
        cast(player, Vec3.atCenterOf(eye), touch(infuse, AugmentAmplify.INSTANCE, AugmentAmplify.INSTANCE, AugmentAmplify.INSTANCE, AugmentAmplify.INSTANCE));
        lasting(player, MobEffects.DAMAGE_RESISTANCE, 1, 200, "Infuse Aspect on dirt with four Amplify");

        // A harmful block and creatures the caster may not hurt.
        level.setBlockAndUpdate(eye, Blocks.MAGMA_BLOCK.defaultBlockState());
        var friend = mob(EntityType.PIG, spot.west());
        team(() -> cast(player, Vec3.atCenterOf(eye), touch(infuse)), player, friend);
        t.check(!friend.isOnFire(), "Infuse Aspect on magma set a teammate on fire");
        friend.discard();
        var bystander = t.login("ATBystander");
        RealPathSelfTest.stand(player, t.base);
        RealPathSelfTest.stand(bystander, spot.west());
        noPvp(() -> cast(player, Vec3.atCenterOf(eye), touch(infuse)));
        t.check(!bystander.isOnFire(), "Infuse Aspect on magma set a player on fire with PvP off");
        bystander.clearFire();
        RealPathSelfTest.stand(bystander, t.base.south(9));

        // A block with no aspects.
        Block plain = null;
        for (Block block : BuiltInRegistries.BLOCK) {
            var state = block.defaultBlockState();
            if (!state.isAir() && !state.hasBlockEntity() && state.isCollisionShapeFullBlock(level, eye)
                    && EffectInfuseAspect.strongest(AspectIndexAccess.of(new ItemStack(block))).isEmpty()) {
                plain = block;
                break;
            }
        }
        say("Infuse Aspect: block with no aspects is {}", plain);
        if (plain != null) {
            level.setBlock(eye, plain.defaultBlockState(), 2);
            var pig = mob(EntityType.PIG, spot.west());
            cast(player, Vec3.atCenterOf(eye), touch(infuse));
            t.check(player.getActiveEffects().isEmpty() && pig.getActiveEffects().isEmpty() && !pig.isOnFire(), "Infuse Aspect did something on " + plain);
            pig.discard();
        }
        level.removeBlock(eye, false);

        BlockPos turret = t.base.north(5);
        var cold = mob(EntityType.SNOW_GOLEM, turret.east());
        turret(player, turret, touch(infuse));
        pulse(turret);
        t.check(cold.hasEffect(MobEffects.MOVEMENT_SLOWDOWN), "Infuse Aspect from a turret did not slow a snow golem");
    }

    // --- Summon Wisp ---

    private String state(ServerPlayer player) {
        Vec3 aim = Vec3.atCenterOf(spot.below()).add(0, 0.5, 0);
        return "caster at " + player.position() + ", stage at " + t.base + ", eyes " + player.getEyePosition().distanceTo(aim) + " from the aim, reach "
                + player.blockInteractionRange() + ", health " + player.getHealth() + ", looking at " + player.pick(player.blockInteractionRange(), 1, false).getType();
    }

    private WispEntity summon(ServerPlayer player, AbstractSpellPart... augments) {
        var before = new HashSet<>(level.getEntitiesOfClass(WispEntity.class, new AABB(t.base).inflate(30)));
        var parts = new ArrayList<AbstractSpellPart>(List.of(MethodTouch.INSTANCE, EffectSummonWisp.INSTANCE));
        parts.addAll(List.of(augments));
        // Wisps and other mobs push a waiting caster about.
        RealPathSelfTest.stand(player, t.base);
        cast(player, Vec3.atCenterOf(spot.below()).add(0, 0.5, 0), parts.toArray(AbstractSpellPart[]::new));
        var now = new ArrayList<>(level.getEntitiesOfClass(WispEntity.class, new AABB(t.base).inflate(30)));
        now.removeAll(before);
        if (now.size() != 1) throw new IllegalStateException("one cast called " + now.size() + " wisps, " + state(player));
        return now.getFirst();
    }

    /** The hardest single hit a husk takes from the wisp, with the caster standing by. */
    private float fight(ServerPlayer player, WispEntity wisp) {
        var husk = mob(EntityType.HUSK, t.base.north(6));
        float best = 0;
        for (int i = 0; i < 260; i++) {
            husk.setHealth(20);
            t.advance(1);
            best = Math.max(best, 20 - husk.getHealth());
            t.check(wisp.getTarget() != player, "a summoned Wisp turned on its caster");
            if (wisp.getTarget() == player) break;
        }
        husk.discard();
        return best;
    }

    private void wisp() {
        t.server.setDifficulty(net.minecraft.world.Difficulty.NORMAL, true);
        var player = t.login("ATWisp");
        aura(100, 0);
        var wisp = summon(player);
        BiomeAspects biome = level.getBiome(spot).getData(TTDataMaps.BIOME_ASPECTS);
        String aspect = wisp.aspect().unwrapKey().orElseThrow().location().toString();
        say("Summon Wisp: aspect {} in {} with {}", aspect, level.getBiome(spot).unwrapKey(), biome);
        t.check(biome == null || biome.aspects().isEmpty() || biome.aspects().getFirst().location().toString().equals(aspect),
                "the summoned Wisp is " + aspect + ", the biome's first aspect is another");
        near(wisp.getMaxHealth(), 22, 0, "Wisp health");
        player.setHealth(20);
        float plain = fight(player, wisp);
        // The caster hits it by mistake.
        player.lookAt(EntityAnchorArgument.Anchor.EYES, wisp.getBoundingBox().getCenter());
        player.attack(wisp);
        for (int i = 0; i < 80; i++) {
            t.advance(1);
            if (wisp.getTarget() == player) {
                t.check(false, "a summoned Wisp struck back at its caster");
                break;
            }
        }
        near(player.getHealth(), 20, 0, "health of a caster beside a summoned Wisp");
        wisp.discard();
        wisp = summon(player, AugmentAmplify.INSTANCE);
        near(wisp.getHealth(), 33, 0.01, "Wisp health, Amplify");
        float strong = fight(player, wisp);
        say("Summon Wisp: hardest hit {} plain, {} with Amplify", plain, strong);
        t.check(plain > 0, "a summoned Wisp never hurt a husk");
        t.check(strong > plain * 1.3, "a Wisp with Amplify hit for " + strong + ", without for " + plain);
    }

    /** A Wisp is paid for, so Peaceful neither stops the cast nor takes one that is already out. */
    private void wispPeaceful() {
        var normal = net.minecraft.world.Difficulty.NORMAL;
        var peaceful = net.minecraft.world.Difficulty.PEACEFUL;
        var player = t.login("ATWispPeace");
        aura(100, 0);
        try {
            for (boolean before : new boolean[] {true, false}) {
                String when = before ? "called in Peaceful" : "out when Peaceful began";
                crystals(player);
                RealPathSelfTest.stand(player, t.base);
                t.server.setDifficulty(before ? peaceful : normal, true);
                WispEntity wisp = summon(player, AugmentDurationDown.INSTANCE);
                String kind = wisp.aspect().unwrapKey().orElseThrow().location().getPath();
                t.server.setDifficulty(peaceful, true);
                int stayed = 0;
                while (!wisp.isRemoved() && stayed < 400) {
                    t.advance(1);
                    stayed++;
                }
                t.advance(2);
                var left = crystals(player);
                say("Summon Wisp: {}, gone after {}, left {}", when, stayed, left);
                t.check(Math.abs(stayed - 300) <= 12, "a Wisp " + when + " stayed " + stayed + " ticks, not 300");
                t.check(left.equals(Map.of(kind, 1)), "a Wisp " + when + " left " + left + ", expected one " + kind);
            }
            t.server.setDifficulty(peaceful, true);
            var wild = com.leclowndu93150.thaumaturge.registry.TTEntities.WISP.get().create(level);
            wild.moveTo(Vec3.atCenterOf(t.base.above(3)));
            level.addFreshEntity(wild);
            t.advance(5);
            t.check(wild.isRemoved(), "a wild Wisp stayed in Peaceful");
            wild.discard();
        } finally {
            t.server.setDifficulty(normal, true);
        }
    }

    private void wispTime() {
        t.server.setDifficulty(net.minecraft.world.Difficulty.NORMAL, true);
        var player = t.login("ATWispTime");
        aura(100, 0);
        crystals();
        Map<String, WispEntity> wisps = new LinkedHashMap<>();
        wisps.put("plain", summon(player));
        RealPathSelfTest.stand(player, t.base);
        wisps.put("Extend Time", summon(player, AugmentExtendTime.INSTANCE));
        RealPathSelfTest.stand(player, t.base);
        wisps.put("Duration Down", summon(player, AugmentDurationDown.INSTANCE));
        String aspect = wisps.get("plain").aspect().unwrapKey().orElseThrow().location().getPath();
        Map<String, Integer> gone = new HashMap<>();
        Map<String, Integer> left = new TreeMap<>();
        for (int i = 1; i <= 960; i++) {
            t.advance(1);
            for (var entry : wisps.entrySet()) {
                if (!entry.getValue().isRemoved() || gone.putIfAbsent(entry.getKey(), i) != null) continue;
                // A Wisp that fades beside its caster drops the crystal into their hands in the same tick.
                var dropped = crystals(player);
                String kind = entry.getValue().aspect().unwrapKey().orElseThrow().location().getPath();
                t.check(dropped.equals(Map.of(kind, 1)), entry.getKey() + " Wisp dropped " + dropped + ", expected one " + kind);
                dropped.forEach((id, count) -> left.merge(id, count, Integer::sum));
            }
        }
        say("Summon Wisp: gone after {}, left {}", gone, left);
        t.check(Math.abs(gone.getOrDefault("plain", 0) - 600) <= 12, "a Wisp stayed " + gone.get("plain") + " ticks, not 600");
        t.check(Math.abs(gone.getOrDefault("Extend Time", 0) - 900) <= 12, "a Wisp with Extend Time stayed " + gone.get("Extend Time") + " ticks, not 900");
        t.check(Math.abs(gone.getOrDefault("Duration Down", 0) - 300) <= 12, "a Wisp with Duration Down stayed " + gone.get("Duration Down") + " ticks, not 300");
        t.check(left.values().stream().mapToInt(Integer::intValue).sum() == 3 && left.getOrDefault(aspect, 0) >= 1, "three fading Wisps left " + left);

        // The same Wisp fading on top of its caster and far from them.
        for (boolean close : new boolean[] {true, false}) {
            crystals(player);
            // Wisps and other mobs push a waiting caster about.
            say("Summon Wisp: after the wait, {}", state(player));
            RealPathSelfTest.stand(player, t.base);
            WispEntity wisp = summon(player);
            String kind = wisp.aspect().unwrapKey().orElseThrow().location().getPath();
            wisp.setNoAi(true);
            wisp.setPos(player.position().add(close ? 0 : 6, 0.5, 0));
            var tag = wisp.getPersistentData().getCompound(com.arsthaumaturgia.glyph.EffectSummonWisp.TAG);
            tag.putLong("until", 0);
            wisp.getPersistentData().put(com.arsthaumaturgia.glyph.EffectSummonWisp.TAG, tag);
            for (int i = 0; i < 40 && !wisp.isRemoved(); i++) t.advance(1);
            t.advance(2);
            var ground = crystals();
            var bag = crystals(player);
            say("Summon Wisp: fading {} its caster left {} on the ground and {} in the inventory", close ? "on" : "away from", ground, bag);
            t.check((close ? bag : ground).equals(Map.of(kind, 1)) && (close ? ground : bag).isEmpty(),
                    "a Wisp fading " + (close ? "on" : "away from") + " its caster left " + ground + " on the ground and " + bag + " in the inventory, expected one " + kind);
        }
    }
}
