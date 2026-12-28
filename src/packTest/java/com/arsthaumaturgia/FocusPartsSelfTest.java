package com.arsthaumaturgia;

import com.arsthaumaturgia.data.ATDataTables;
import com.arsthaumaturgia.glyph.AugmentWarped;
import com.arsthaumaturgia.glyph.EffectEssentiaSiphon;
import com.arsthaumaturgia.glyph.EffectFluxLance;
import com.arsthaumaturgia.item.SourceFocusItem;
import com.arsthaumaturgia.registry.ATRegistry;
import com.arsthaumaturgia.spell.SourceBloomBehavior;
import com.hollingsworth.arsnouveau.api.event.SpellResolveEvent;
import com.hollingsworth.arsnouveau.api.spell.AbstractSpellPart;
import com.hollingsworth.arsnouveau.api.spell.Spell;
import com.hollingsworth.arsnouveau.api.spell.SpellCaster;
import com.hollingsworth.arsnouveau.common.spell.augment.AugmentAmplify;
import com.hollingsworth.arsnouveau.common.spell.augment.AugmentFortune;
import com.hollingsworth.arsnouveau.common.spell.effect.EffectBlink;
import com.hollingsworth.arsnouveau.common.spell.effect.EffectHarm;
import com.hollingsworth.arsnouveau.common.spell.effect.EffectIgnite;
import com.hollingsworth.arsnouveau.common.spell.effect.EffectSlowfall;
import com.hollingsworth.arsnouveau.common.spell.method.MethodTouch;
import com.hollingsworth.arsnouveau.setup.registry.BlockRegistry;
import com.hollingsworth.arsnouveau.setup.registry.CapabilityRegistry;
import com.hollingsworth.arsnouveau.setup.registry.DataComponentRegistry;
import com.hollingsworth.arsnouveau.setup.registry.ItemsRegistry;
import com.leclowndu93150.thaumaturge.api.aspect.IAspect;
import com.leclowndu93150.thaumaturge.api.aspect.TTAspects;
import com.leclowndu93150.thaumaturge.api.capability.PlayerResearchAccess;
import com.leclowndu93150.thaumaturge.api.spell.CastStyle;
import com.leclowndu93150.thaumaturge.api.spell.SpellNode;
import com.leclowndu93150.thaumaturge.api.spell.Spells;
import com.leclowndu93150.thaumaturge.api.spell.cast.SpellContinuation;
import com.leclowndu93150.thaumaturge.api.spell.cast.SpellState;
import com.leclowndu93150.thaumaturge.api.spell.cast.SpellTarget;
import com.leclowndu93150.thaumaturge.content.research.ResearchManager;
import com.leclowndu93150.thaumaturge.content.spell.engine.SpellEngine;
import com.leclowndu93150.thaumaturge.content.spell.item.FocusItems;
import com.leclowndu93150.thaumaturge.content.wands.WandVisHelper;
import com.leclowndu93150.thaumaturge.registry.TTAttributes;
import com.leclowndu93150.thaumaturge.registry.TTItems;
import com.leclowndu93150.thaumaturge.content.casters.CasterManager;
import net.minecraft.commands.arguments.EntityAnchorArgument;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.animal.Wolf;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.common.NeoForge;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import java.util.function.Consumer;
import java.util.function.UnaryOperator;

/** The three Source Foci and the five focus parts of this mod, bound and cast by a logged-in player. */
final class FocusPartsSelfTest {
    /** The wand of these tests has Void caps, which take 80% of every price. */
    private static final double CAP = 0.8;

    private final RealPathSelfTest t;
    private final ServerLevel level;
    private final BlockPos base;

    private FocusPartsSelfTest(RealPathSelfTest t) {
        this.t = t;
        this.level = t.level;
        this.base = t.base;
    }

    static void run(ServerLevel level, List<String> failures) {
        var t = new RealPathSelfTest(level, failures);
        t.load();
        var f = new FocusPartsSelfTest(t);
        t.scene("Source Focus tiers", f::tiers);
        t.scene("Source Focus at a Scribe's Table", f::table);
        t.scene("Source Focus without research", f::unresearched);
        t.scene("Source Focus price", f::price);
        t.scene("Prism Ray", f::prismRay);
        t.scene("Fey Snare", f::feySnare);
        t.scene("Fey Snare after its cast", f::feySnareLater);
        t.scene("Mana-Channel", f::manaChannel);
        t.scene("Glyph Echo", f::glyphEcho);
        t.scene("Ars spell through Projectile and Chain", f::delivered);
        t.scene("Essentia Siphon on a fan", f::siphonFan);
        t.scene("Essentia Siphon at full Vis discount", f::siphonPrice);
        t.scene("Essentia Siphon crystals at full Vis discount", f::siphonWorth);
    }

    // --- tools ---

    private void near(double got, double want, double slack, String what) {
        ArsThaumaturgia.LOGGER.info("SELFTEST focus parts {}: {} (wanted {})", what, got, want);
        t.check(Math.abs(got - want) <= slack, what + " was " + got + ", not " + want);
    }

    /** What one cast took: centivis from the wand, by primal, and mana. */
    private record Paid(int centivis, Map<ResourceKey<IAspect>, Integer> split, double mana) {}

    private Paid cast(ServerPlayer player, ItemStack focus, double held, Vec3 aim) {
        ready(player);
        var mana = CapabilityRegistry.getMana(player);
        mana.setMaxMana(1000);
        mana.setMana(held);
        var wand = RealPathSelfTest.wand(focus);
        Map<ResourceKey<IAspect>, Integer> split = new HashMap<>();
        for (var primal : TTAspects.PRIMALS) split.put(primal, WandVisHelper.getVis(wand, primal));
        player.lookAt(EntityAnchorArgument.Anchor.EYES, aim);
        RealPathSelfTest.use(player, wand);
        double spent = held - mana.getCurrentMana();
        int total = 0;
        for (var primal : TTAspects.PRIMALS) {
            int paid = split.get(primal) - WandVisHelper.getVis(player.getMainHandItem(), primal);
            split.put(primal, paid);
            total += paid;
        }
        split.values().removeIf(paid -> paid == 0);
        return new Paid(total, split, spent);
    }

    /** Lets the last hit wear off, so the next one counts in full, and skips the rest of the wand's cooldown. */
    private void ready(ServerPlayer player) {
        t.advance(20);
        CasterManager.setCooldown(player, 0);
        player.getCooldowns().removeCooldown(TTItems.WAND.get());
    }

    private Paid cast(ServerPlayer player, ItemStack focus, double held, LivingEntity aim) {
        return cast(player, focus, held, aim.getBoundingBox().getCenter());
    }

    private static ItemStack harm(UnaryOperator<SpellNode> around) {
        return RealPathSelfTest.design(RealPathSelfTest.harmFocus(), around);
    }

    /** A focus with Thaumaturge parts only, as the Focal Manipulator makes it. */
    private static ItemStack unbound(SpellNode branch) {
        var focus = new ItemStack(ATRegistry.SOURCE_FOCUS_ARCHMAGE.get());
        Spells.setSpell(focus, new com.leclowndu93150.thaumaturge.api.spell.Spell(CastStyle.INSTANT,
                SpellNode.of(com.leclowndu93150.thaumaturge.api.spell.Spell.ORIGIN).then(branch)));
        return focus;
    }

    private static SpellNode touch(SpellNode child) {
        return RealPathSelfTest.node("touch", Map.of(), child);
    }

    static SpellNode mine(String id, SpellNode... children) {
        return RealPathSelfTest.node("ars_thaumaturgia:" + id, Map.of(), children);
    }

    private static float lost(LivingEntity e) {
        return e.getMaxHealth() - e.getHealth();
    }

    private static ItemStack parchment(AbstractSpellPart... parts) {
        var paper = new ItemStack(ItemsRegistry.SPELL_PARCHMENT.get());
        paper.set(DataComponentRegistry.SPELL_CASTER.get(), new SpellCaster().setSpell(new Spell(parts)));
        return paper;
    }

    /** Sneak-uses a blank focus with a parchment in the other hand and tells whether the spell took. */
    private static boolean sneakBind(ServerPlayer player, SourceFocusItem item, AbstractSpellPart... parts) {
        player.setItemInHand(InteractionHand.OFF_HAND, parchment(parts));
        player.setShiftKeyDown(true);
        RealPathSelfTest.use(player, new ItemStack(item));
        player.setShiftKeyDown(false);
        player.setItemInHand(InteractionHand.OFF_HAND, ItemStack.EMPTY);
        return player.getMainHandItem().has(ATRegistry.BOUND_ARS_SPELL.get());
    }

    private static AbstractSpellPart[] ignite(int glyphs) {
        var parts = new AbstractSpellPart[glyphs];
        Arrays.fill(parts, AugmentAmplify.INSTANCE);
        parts[0] = MethodTouch.INSTANCE;
        parts[1] = EffectIgnite.INSTANCE;
        return parts;
    }

    // --- the foci ---

    private void tiers() {
        var player = t.login("ATTiers");
        var foci = List.of(ATRegistry.SOURCE_FOCUS_NOVICE.get(), ATRegistry.SOURCE_FOCUS_ADEPT.get(), ATRegistry.SOURCE_FOCUS_ARCHMAGE.get());
        // A glyph of tier 1, 2 and 3
        AbstractSpellPart[] glyphs = {EffectIgnite.INSTANCE, EffectSlowfall.INSTANCE, EffectBlink.INSTANCE};
        for (int i = 0; i < 3; i++) {
            var focus = foci.get(i);
            int most = 6 + 2 * i;
            t.check(sneakBind(player, focus, ignite(most)), focus + " refused a spell of " + most + " glyphs");
            t.check(!sneakBind(player, focus, ignite(most + 1)), focus + " took a spell of " + (most + 1) + " glyphs");
            for (int tier = 1; tier <= 3; tier++) {
                boolean took = sneakBind(player, focus, MethodTouch.INSTANCE, glyphs[tier - 1]);
                t.check(took == (tier <= i + 1), focus + (took ? " took" : " refused") + " a glyph of tier " + tier);
            }
            // Bound by hand, then cast. Harm costs 20 mana, less than the least price of 1 Vis.
            t.check(sneakBind(player, focus, MethodTouch.INSTANCE, EffectHarm.INSTANCE), focus + " refused Harm");
            var bound = player.getMainHandItem().copy();
            var golem = t.golemAt(base.north(3));
            var paid = cast(player, bound, 500, golem);
            near(paid.centivis, 100 * CAP, 1, focus + " centivis for Harm");
            near(paid.mana, 0, 0.01, focus + " mana for Harm");
            t.check(lost(golem) > 0, focus + " did not hurt its target");
            golem.discard();
        }
    }

    private void click(ServerPlayer player, BlockPos pos, ItemStack stack) {
        player.setItemInHand(InteractionHand.MAIN_HAND, stack);
        player.gameMode.useItemOn(player, level, player.getMainHandItem(), InteractionHand.MAIN_HAND,
                new BlockHitResult(Vec3.atCenterOf(pos).add(0, 0.5, 0), Direction.UP, pos, false));
    }

    private void table() {
        var player = t.login("ATTable");
        BlockPos foot = base.west(4), head = foot.north();
        RealPathSelfTest.stand(player, foot.south(2));
        click(player, foot.below(), new ItemStack(BlockRegistry.SCRIBES_BLOCK.get()));
        t.check(level.getBlockState(head).is(BlockRegistry.SCRIBES_BLOCK.get()), "the Scribe's Table was not placed");
        click(player, head, new ItemStack(ATRegistry.SOURCE_FOCUS_ARCHMAGE.get()));
        player.setShiftKeyDown(true);
        click(player, head, parchment(MethodTouch.INSTANCE, EffectHarm.INSTANCE));
        player.setShiftKeyDown(false);
        click(player, head, ItemStack.EMPTY);
        ItemStack back = ItemStack.EMPTY;
        for (ItemEntity lying : level.getEntitiesOfClass(ItemEntity.class, new AABB(foot).inflate(5), e -> e.getItem().is(ATRegistry.SOURCE_FOCUS_ARCHMAGE.get()))) {
            back = lying.getItem().copy();
            lying.discard();
        }
        t.check(back.has(ATRegistry.BOUND_ARS_SPELL.get()), "a focus sneak-clicked with a parchment on a Scribe's Table came back as " + back + " with no spell");
        if (back.isEmpty()) return;
        RealPathSelfTest.stand(player, base);
        var golem = t.golemAt(base.north(3));
        cast(player, back, 0, golem);
        t.check(lost(golem) > 0, "a focus bound at a Scribe's Table did not hurt its target");
    }

    private void unresearched() {
        var player = t.login("ATUnread");
        var golem = t.golemAt(base.north(3));
        PlayerResearchAccess.of(player).forget(ArsThaumaturgia.id("source_foci"));
        PlayerResearchAccess.of(player).forget(ArsThaumaturgia.id("archmage_source_focus"));
        t.check(!sneakBind(player, ATRegistry.SOURCE_FOCUS_NOVICE.get(), MethodTouch.INSTANCE, EffectHarm.INSTANCE), "a player without the research bound a Source Focus");
        var paid = cast(player, RealPathSelfTest.harmFocus(), 500, golem);
        t.check(paid.centivis == 0 && lost(golem) == 0, "a player without the research cast a traded focus for " + paid.centivis + " centivis and " + lost(golem) + " damage");
        ResearchManager.complete(player, ArsThaumaturgia.id("source_foci"));
        ResearchManager.complete(player, ArsThaumaturgia.id("archmage_source_focus"));
        paid = cast(player, RealPathSelfTest.harmFocus(), 500, golem);
        t.check(paid.centivis > 0 && lost(golem) > 0, "the same focus did not work once the research was done");
    }

    private void price() {
        var player = t.login("ATFocusPrice");
        var golem = t.golemAt(base.north(3));
        // 5 + 55 mana at 0.04 Vis a mana
        var paid = cast(player, RealPathSelfTest.bind(MethodTouch.INSTANCE, EffectFluxLance.INSTANCE), 500, golem);
        near(paid.centivis, 60 * 0.04 * 100 * CAP, 1, "centivis for Flux Lance");
        near(paid.mana, 0, 0.01, "mana for Flux Lance from a focus");
        t.check(paid.split.keySet().equals(Set.of(TTAspects.PERDITIO)), "Flux Lance from a focus took " + paid.split + ", not Perditio alone");
        t.check(lost(golem) > 0, "Flux Lance from a focus did not hurt its target");

        golem.setHealth(golem.getMaxHealth());
        ready(player);
        var empty = RealPathSelfTest.wand(RealPathSelfTest.harmFocus());
        for (var primal : TTAspects.PRIMALS) WandVisHelper.storeVis(empty, primal, 0);
        player.lookAt(EntityAnchorArgument.Anchor.EYES, golem.getBoundingBox().getCenter());
        RealPathSelfTest.use(player, empty);
        t.check(lost(golem) == 0, "an empty wand cast a Source Focus");
    }

    // --- the parts ---

    private void prism(BlockPos pos, Direction facing) {
        level.setBlockAndUpdate(pos, BlockRegistry.SPELL_PRISM.get().defaultBlockState().setValue(BlockStateProperties.FACING, facing));
    }

    private void prismRay() {
        var player = t.login("ATRay");
        var ray = harm(bridge -> mine("prism_ray", bridge));

        // 24 blocks
        RealPathSelfTest.stand(player, base.south(10));
        var golem = t.golemAt(base.north(10));
        cast(player, ray, 0, golem);
        t.check(lost(golem) > 0, "Prism Ray missed a golem 20 blocks away");
        golem.discard();
        RealPathSelfTest.stand(player, base.south(10).east(9));
        golem = t.golemAt(base.north(10).west(9));
        cast(player, ray, 0, golem);
        t.check(lost(golem) == 0, "Prism Ray hit a golem 27 blocks away");
        golem.discard();
        RealPathSelfTest.stand(player, base);

        // Four turns, and no fifth
        BlockPos first = base.north(4).above(), second = first.east(4), third = second.north(3), fourth = third.west(6), fifth = fourth.south(3);
        prism(first, Direction.EAST);
        golem = t.golemAt(second.below());
        cast(player, ray, 0, Vec3.atCenterOf(first));
        t.check(lost(golem) > 0, "Prism Ray did not turn at a Spell Prism");
        golem.discard();
        prism(second, Direction.NORTH);
        prism(third, Direction.WEST);
        prism(fourth, Direction.SOUTH);
        golem = t.golemAt(fifth.below());
        cast(player, ray, 0, Vec3.atCenterOf(first));
        t.check(lost(golem) > 0, "Prism Ray did not turn four times");
        golem.discard();
        prism(fifth, Direction.WEST);
        golem = t.golemAt(fifth.west(3).below());
        cast(player, ray, 0, Vec3.atCenterOf(first));
        t.check(lost(golem) == 0, "Prism Ray turned a fifth time");
        golem.discard();

        t.clear();
        golem = t.golemAt(base.north(6));
        level.setBlockAndUpdate(first, BlockRegistry.VOID_PRISM.get().defaultBlockState());
        cast(player, ray, 0, Vec3.atCenterOf(first));
        t.check(lost(golem) == 0, "Prism Ray passed a Void Prism");
        level.removeBlock(first, false);
        cast(player, ray, 0, golem);
        t.check(lost(golem) > 0, "Prism Ray missed the golem behind the Void Prism once that was gone");
    }

    private void feySnare() {
        var player = t.login("ATSnare");
        var golem = t.golemAt(base.north(3));
        var snare = unbound(touch(mine("fey_snare")));
        double free = golem.getAttributeValue(Attributes.MOVEMENT_SPEED);
        var paid = cast(player, snare, 100, golem);
        var slow = golem.getEffect(MobEffects.MOVEMENT_SLOWDOWN);
        t.check(paid.centivis > 0 && slow != null && slow.getAmplifier() == 4 && Math.abs(slow.getDuration() - 70) <= 1, "Fey Snare gave " + slow);
        near(-paid.mana, 20, 0.1, "mana from Fey Snare on a creature");
        var second = t.golemAt(base.north(3).east(2));
        golem.removeAllEffects();
        paid = cast(player, unbound(RealPathSelfTest.node("chain", Map.of("jumps", 1), mine("fey_snare"))), 100, golem);
        t.check(golem.hasEffect(MobEffects.MOVEMENT_SLOWDOWN) && second.hasEffect(MobEffects.MOVEMENT_SLOWDOWN), "a chained Fey Snare did not reach both creatures");
        t.check(-paid.mana > 1 && -paid.mana <= 20.1, "a Fey Snare on two creatures gave " + -paid.mana + " mana");
        second.discard();
        ArsThaumaturgia.LOGGER.info("SELFTEST Fey Snare leaves {} of a creature's speed", golem.getAttributeValue(Attributes.MOVEMENT_SPEED) / free);
        golem.discard();
        for (LivingEntity spared : List.of(EntityType.WOLF.create(level), EntityType.ARMOR_STAND.create(level))) {
            if (spared instanceof Wolf wolf) {
                wolf.setNoAi(true);
                wolf.tame(player);
            }
            spared.setPos(Vec3.atBottomCenterOf(base.north(2)));
            level.addFreshEntity(spared);
            paid = cast(player, snare, 100, spared);
            t.check(!spared.hasEffect(MobEffects.MOVEMENT_SLOWDOWN), "Fey Snare caught " + spared);
            near(-paid.mana, 0, 0.01, "mana from Fey Snare on " + spared);
            spared.discard();
        }
        BlockPos wall = base.north(3).above();
        level.setBlockAndUpdate(wall, Blocks.STONE.defaultBlockState());
        paid = cast(player, snare, 100, Vec3.atCenterOf(wall));
        near(-paid.mana, 0, 0.01, "mana from Fey Snare on a block");
    }

    /** One later part of a cast, as a Delay or Pulse brings it. */
    private void snareLater(UUID caster, UUID cast, LivingEntity target) {
        SpellEngine.resume(level, new SpellContinuation(List.of(mine("fey_snare")), SpellState.DEFAULT, Optional.of(caster), cast),
                List.of(SpellTarget.entity(target, Vec3.ZERO)));
    }

    private void feySnareLater() {
        var player = t.login("ATSnareLater");
        var other = t.login("ATSnareOther");
        StageSelfTest.stand(other, base.north(3));
        var golem = t.golemAt(base.north(3).east(2));
        snareLater(UUID.randomUUID(), UUID.randomUUID(), other);
        t.check(!other.hasEffect(MobEffects.MOVEMENT_SLOWDOWN), "Fey Snare caught a player for a caster who is gone");
        snareLater(UUID.randomUUID(), UUID.randomUUID(), golem);
        t.check(golem.hasEffect(MobEffects.MOVEMENT_SLOWDOWN), "Fey Snare let a golem go because its caster is gone");

        var mana = CapabilityRegistry.getMana(player);
        UUID cast = UUID.randomUUID();
        mana.setMana(0);
        snareLater(player.getUUID(), cast, golem);
        near(mana.getCurrentMana(), 20, 0.1, "mana from the first pulse of a Fey Snare");
        for (int i = 0; i < 300; i++) snareLater(player.getUUID(), UUID.randomUUID(), golem);
        mana.setMana(0);
        snareLater(player.getUUID(), cast, golem);
        near(mana.getCurrentMana(), 0, 0.1, "mana from a later pulse after 300 other casts");
    }

    private void manaChannel() {
        var player = t.login("ATChannel");
        var focus = RealPathSelfTest.design(RealPathSelfTest.bind(MethodTouch.INSTANCE, EffectFluxLance.INSTANCE), bridge -> mine("mana_channel", touch(bridge)));
        var golem = t.golemAt(base.north(3));
        var poor = cast(player, focus, 5, golem);
        t.check(poor.centivis > 0 && lost(golem) > 0, "a Mana-Channel focus was not cast with 5 mana: "
                + FocusItems.summary(focus, level.registryAccess(), player).orElseThrow().problems());
        near(poor.mana, 0, 0.01, "mana Mana-Channel took from a player who had too little");
        golem.setHealth(golem.getMaxHealth());
        var rich = cast(player, focus, 1000, golem);
        near(rich.centivis, poor.centivis * 0.6, 4, "centivis with Mana-Channel, " + poor.centivis + " without the mana");
        near(rich.mana, poor.centivis / CAP / 100 * 15, 1, "mana for Mana-Channel");
        t.check(lost(golem) > 0, "a Mana-Channel focus did not hurt its target");
    }

    private void glyphEcho() {
        var player = t.login("ATEcho");
        var golem = t.golemAt(base.north(3));
        var plain = cast(player, harm(bridge -> touch(bridge)), 0, golem);
        golem.setHealth(golem.getMaxHealth());
        var echo = cast(player, harm(bridge -> mine("glyph_echo", touch(bridge))), 0, golem);
        float first = lost(golem);
        t.advance(8);
        float still = lost(golem);
        t.advance(5);
        float second = lost(golem) - first;
        ArsThaumaturgia.LOGGER.info("SELFTEST Glyph Echo: first hit {}, second {}", first, second);
        t.check(first > 0 && still == first, "Glyph Echo hit for " + first + " and had done " + still + " after 8 ticks");
        t.check(second > 0 && second < first, "the second hit of Glyph Echo did " + second + " against " + first);
        // The part itself is 3 complexity at 0.2 and 0.5 Vis.
        near(echo.centivis, 1.5 * (plain.centivis + 110 * CAP), 6, "centivis with Glyph Echo, " + plain.centivis + " without");

        var nothing = unbound(mine("glyph_echo", touch(RealPathSelfTest.node("fire", Map.of()))));
        double own = FocusItems.summary(nothing, level.registryAccess(), player).orElseThrow().vis() * 100 * CAP;
        near(cast(player, nothing, 0, golem).centivis, own, 6, "centivis with Glyph Echo and no Ars spell to repeat");

        t.advance(20);
        golem.setHealth(golem.getMaxHealth());
        cast(player, harm(bridge -> mine("glyph_echo", touch(bridge))), 0, golem);
        first = lost(golem);
        t.advance(2);
        t.logout(player);
        t.check(first > 0 && lost(golem) > first, "a caster who left after a Glyph Echo cast lost its second hit");
    }

    // --- an Ars spell below a delivery ---

    private void delivered() {
        var player = t.login("ATDelivered");
        List<Mob> row = new ArrayList<>();
        for (int x = 0; x <= 8; x += 2) row.add(t.golemAt(base.north(3).east(x)));
        int one = cast(player, harm(bridge -> touch(bridge)), 0, row.getFirst()).centivis;
        row.forEach(golem -> golem.setHealth(golem.getMaxHealth()));
        int bolt = cast(player, harm(bridge -> RealPathSelfTest.node("projectile", Map.of(), bridge)), 0, row.getFirst()).centivis;
        t.advance(40);
        long struck = row.stream().filter(golem -> lost(golem) > 0).count();
        t.check(bolt > 0 && struck == 1, "an Ars spell under a Projectile hurt " + struck + " golems for " + bolt + " centivis");
        row.forEach(golem -> golem.setHealth(golem.getMaxHealth()));
        int chain = cast(player, harm(bridge -> RealPathSelfTest.node("chain", Map.of("jumps", 4), bridge)), 0, row.getFirst()).centivis;
        struck = row.stream().filter(golem -> lost(golem) > 0).count();
        ArsThaumaturgia.LOGGER.info("SELFTEST focus delivered: touch {} centivis, projectile {}, chain {} for {} golems", one, bolt, chain, struck);
        t.check(struck == 5, "an Ars spell under a Chain of four jumps hurt " + struck + " golems of five");
        t.check(chain >= 5 * 125 * CAP - 2, "a Chain that lands five times cost " + chain + " centivis against " + one + " for one");
    }

    /** Pays for every landing, but one cast draws crystals from one creature. */
    private void siphonFan() {
        var player = t.login("ATSiphonFan");
        for (int x = -1; x <= 1; x++) {
            var shulker = EntityType.SHULKER.create(level);
            shulker.setNoAi(true);
            shulker.setPersistenceRequired();
            shulker.setPos(Vec3.atBottomCenterOf(base.north(3).above().east(x)));
            level.addFreshEntity(shulker);
            shulker.setHealth(4);
        }
        int[] landed = {0};
        Consumer<SpellResolveEvent.Post> count = event -> {
            if (event.shooter == player) landed[0]++;
        };
        NeoForge.EVENT_BUS.addListener(SpellResolveEvent.Post.class, count);
        var focus = RealPathSelfTest.design(RealPathSelfTest.bind(MethodTouch.INSTANCE, EffectEssentiaSiphon.INSTANCE),
                bridge -> RealPathSelfTest.node("fan", Map.of("count", 7, "arc", 30), touch(bridge)));
        cast(player, focus, 0, Vec3.atCenterOf(base.north(3).above()));
        NeoForge.EVENT_BUS.unregister(count);
        t.check(landed[0] >= 3, "a fan with Essentia Siphon landed " + landed[0] + " times");
        near(t.crystalCount(), 1, 0, "crystals from one fan with Essentia Siphon over three shulkers");
    }

    /** With every discount there is, a siphoning focus still takes 1 Vis from the wand. Other spells keep the discount. */
    private void siphonPrice() {
        var player = t.login("ATSiphonPrice");
        player.getAttribute(TTAttributes.VIS_DISCOUNT).setBaseValue(0.9);
        var golem = t.golemAt(base.north(3));
        int harm = cast(player, RealPathSelfTest.bind(MethodTouch.INSTANCE, EffectHarm.INSTANCE), 1000, golem).centivis();
        int siphon = cast(player, RealPathSelfTest.bind(MethodTouch.INSTANCE, EffectEssentiaSiphon.INSTANCE), 1000, golem).centivis();
        t.check(harm > 0 && harm < 100, "Harm at full Vis discount cost " + harm + " centivis");
        t.check(siphon >= 100 && siphon <= 112, "Essentia Siphon at full Vis discount cost " + siphon + " centivis, wanted 100");
    }

    /** The crystals of a cast never burn to more Source than the Vis it took is worth, whatever the discount and augments. */
    private void siphonWorth() {
        var player = t.login("ATSiphonWorth");
        player.getAttribute(TTAttributes.VIS_DISCOUNT).setBaseValue(0.9);
        var shulker = EntityType.SHULKER.create(level);
        shulker.setNoAi(true);
        shulker.setPersistenceRequired();
        shulker.setPos(Vec3.atBottomCenterOf(base.north(3).above()));
        level.addFreshEntity(shulker);
        shulker.setHealth(4);
        int paid = cast(player, RealPathSelfTest.bind(MethodTouch.INSTANCE, EffectEssentiaSiphon.INSTANCE, AugmentFortune.INSTANCE,
                AugmentFortune.INSTANCE, AugmentWarped.INSTANCE), 1000, shulker).centivis();
        int each = ATDataTables.aspectValue(TTAspects.ALIENIS.location()).source();
        int got = t.crystalCount();
        int limit = SourceBloomBehavior.sourceFor(paid);
        ArsThaumaturgia.LOGGER.info("SELFTEST focus parts siphon worth: {} centivis, {} crystals of {} Source, limit {}", paid, got, each, limit);
        t.check(got > 0, "Essentia Siphon at full Vis discount gave no crystal");
        t.check(got * each <= limit, "Essentia Siphon took " + paid + " centivis and gave " + got + " crystals worth " + got * each + " Source, limit " + limit);
    }
}
