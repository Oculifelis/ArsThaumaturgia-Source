package com.arsthaumaturgia;

import java.util.function.Consumer;
import java.util.ArrayList;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.bus.api.EventPriority;
import com.hollingsworth.arsnouveau.api.event.SpellDamageEvent;
import com.arsthaumaturgia.summon.scholar.EffectSummonScholar;
import com.arsthaumaturgia.summon.scholar.PageScholar;
import com.arsthaumaturgia.summon.scholar.PageScholarContent;
import com.hollingsworth.arsnouveau.api.spell.AbstractSpellPart;
import com.hollingsworth.arsnouveau.common.spell.effect.EffectBreak;
import com.hollingsworth.arsnouveau.common.spell.effect.EffectBurst;
import com.hollingsworth.arsnouveau.common.spell.effect.EffectDelay;
import com.hollingsworth.arsnouveau.common.spell.effect.EffectExplosion;
import com.hollingsworth.arsnouveau.common.spell.effect.EffectFangs;
import com.hollingsworth.arsnouveau.common.spell.effect.EffectHarm;
import com.hollingsworth.arsnouveau.common.spell.effect.EffectKnockback;
import com.hollingsworth.arsnouveau.common.spell.effect.EffectLightning;
import com.hollingsworth.arsnouveau.common.spell.method.MethodProjectile;
import com.hollingsworth.arsnouveau.common.spell.method.MethodSelf;
import com.hollingsworth.arsnouveau.common.spell.method.MethodTouch;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.animal.IronGolem;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

import java.util.List;
import java.util.UUID;

/** A Page Scholar repeats the damaging spells of its caster at 40 percent, for free, and nothing else. */
final class PageScholarSelfTest extends StageSelfTest {
    private PageScholarSelfTest(ServerLevel level, List<String> failures) throws ReflectiveOperationException {
        super(level, failures, "page scholar");
    }

    static void run(ServerLevel level, List<String> failures) throws ReflectiveOperationException {
        PiecesSelfTest.spawn(level, failures, "summoned_scholar");
        new PageScholarSelfTest(level, failures).play();
    }

    @Override
    void scenes() {
        scene("the glyph calls it for a minute", () -> {
            ServerPlayer player = login("ScholarCaster");
            bigMana(player);
            book(player, Vec3.atBottomCenterOf(base.offset(0, 0, -2)), MethodTouch.INSTANCE, EffectSummonScholar.INSTANCE);
            var called = level.getEntitiesOfClass(PageScholar.class, new AABB(base).inflate(8), LivingEntity::isAlive);
            if (!check(called.size() == 1, called.size() + " came")) return;
            check(near(called.getFirst().getTicksLeft(), 1200, 5), "it stays " + called.getFirst().getTicksLeft() + " ticks, not 1200");
            check(player.getUUID().equals(called.getFirst().getOwnerUUID()), "it does not know its caster");
            check(called.getFirst().distanceTo(player) > 3, "it came " + called.getFirst().distanceTo(player) + " blocks from its caster");
        });
        scene("it floats after its caster", () -> {
            ServerPlayer player = login("ScholarWalker");
            PageScholar scholar = scholar(player.getUUID(), false);
            stand(player, base.offset(0, 0, 13));
            check(until(200, () -> scholar.distanceTo(player) < 6), "it stayed " + scholar.distanceTo(player) + " blocks away");
        });
        scene("it backs off from a caster who comes too near", () -> {
            ServerPlayer player = login("ScholarCrowd");
            PageScholar scholar = scholar(player.getUUID(), false);
            stand(player, base.offset(2, 0, 2));
            check(until(100, () -> scholar.distanceTo(player) >= 3.5), "it stayed " + scholar.distanceTo(player) + " blocks away");
            advance(60);
            check(scholar.distanceTo(player) >= 3 && scholar.distanceTo(player) < 8, "it came to rest " + scholar.distanceTo(player) + " blocks away");
        });
        scene("Harm comes again at 40 percent", () -> repeated("ScholarHarm", true, MethodProjectile.INSTANCE, EffectHarm.INSTANCE));
        scene("Fangs come again at 40 percent", () -> repeated("ScholarFangs", true, MethodProjectile.INSTANCE, EffectFangs.INSTANCE));
        scene("Lightning comes again at 40 percent", () -> {
            ServerPlayer player = login("ScholarBolt");
            bigMana(player);
            scholar(player.getUUID(), true);
            // A bolt burns what it hits and can flash more than once, so this is measured hit by hit on a mob fire can't harm.
            var blaze = mob(EntityType.BLAZE, base.offset(0, 0, -6), true);
            blaze.getAttribute(Attributes.MAX_HEALTH).setBaseValue(500);
            blaze.setHealth(500);
            book(player, middle(blaze), MethodProjectile.INSTANCE, EffectLightning.INSTANCE);
            if (!check(until(80, () -> lost(blaze) > 0), "the bolt never hit")) return;
            float first = lost(blaze);
            boolean copied = false;
            for (int i = 0; i < 80; i++) {
                float before = lost(blaze);
                blaze.invulnerableTime = 0;
                // Shocked adds to every later bolt.
                blaze.removeAllEffects();
                tick();
                float hit = lost(blaze) - before;
                copied |= near(hit, first * 0.4, 0.02);
                // Both bolts can strike in one tick, which is more than the first hit alone.
                check(hit == 0 || near(hit, first * 0.4, 0.02) || hit > first - 0.02, "after a bolt of " + first + " came a hit of " + hit);
            }
            check(copied, "a bolt of " + first + " did not come again at 40 percent");
        });
        scene("a Burst comes again at 40 percent", () -> repeated("ScholarBurst", true, MethodProjectile.INSTANCE, EffectBurst.INSTANCE, EffectHarm.INSTANCE));
        scene("a delayed Harm comes again at 40 percent",
                () -> repeated("ScholarDelay", true, MethodProjectile.INSTANCE, EffectDelay.INSTANCE, EffectHarm.INSTANCE));
        scene("an Explosion comes again and breaks no more blocks", () -> {
            for (BlockPos pos : BlockPos.betweenClosed(base.offset(-3, -1, -9), base.offset(3, -1, -4))) {
                put(pos.immutable(), net.minecraft.world.level.block.Blocks.DIRT.defaultBlockState());
            }
            repeated("ScholarBlast", false, MethodProjectile.INSTANCE, EffectExplosion.INSTANCE);
        });
        scene("only damage comes again", () -> {
            ServerPlayer player = login("ScholarPush");
            bigMana(player);
            PageScholar scholar = scholar(player.getUUID(), true);
            IronGolem golem = target();
            book(player, middle(golem), MethodProjectile.INSTANCE, EffectKnockback.INSTANCE);
            check(!until(30, () -> scholar.waiting() > 0), "it took up a spell that does no damage");
            // Breaking a block keeps it from the whole spell.
            once(player, scholar, golem, MethodProjectile.INSTANCE, EffectHarm.INSTANCE, EffectBreak.INSTANCE);
        });
        scene("a totem works in full against a copy", () -> {
            ServerPlayer player = login("ScholarTotem");
            bigMana(player);
            scholar(player.getUUID(), true);
            IronGolem golem = target();
            book(player, middle(golem), MethodProjectile.INSTANCE, EffectHarm.INSTANCE);
            if (!check(until(80, () -> lost(golem) > 0), "the spell never hit")) return;
            golem.setHealth(0.1F);
            golem.setItemInHand(net.minecraft.world.InteractionHand.OFF_HAND, new net.minecraft.world.item.ItemStack(net.minecraft.world.item.Items.TOTEM_OF_UNDYING));
            check(until(60, () -> golem.getOffhandItem().isEmpty()), "the copy never used up the totem");
            check(golem.isAlive() && golem.hasEffect(net.minecraft.world.effect.MobEffects.REGENERATION), "the totem gave no Regeneration");
        });
        scene("it only listens to its caster", () -> {
            ServerPlayer player = login("ScholarStranger");
            bigMana(player);
            once(player, scholar(UUID.randomUUID(), true), target(), MethodProjectile.INSTANCE, EffectHarm.INSTANCE);
        });
        scene("it never hurts its caster", () -> {
            ServerPlayer player = login("ScholarSelf");
            bigMana(player);
            player.getFoodData().setFoodLevel(10);
            scholar(player.getUUID(), true);
            // Fundamentum lets no player hurt themselves, so the health says nothing here. The spell's own event does.
            List<Boolean> stopped = new ArrayList<>();
            Consumer<SpellDamageEvent.Pre> watch = event -> {
                if (event.target == player) stopped.add(event.isCanceled());
            };
            NeoForge.EVENT_BUS.addListener(EventPriority.LOWEST, true, SpellDamageEvent.Pre.class, watch);
            try {
                check(book(player, Vec3.atCenterOf(base.offset(0, 1, -5)), MethodSelf.INSTANCE, EffectHarm.INSTANCE) > 0, "the spell cost no Mana");
                check(stopped.equals(List.of(false)), "the caster's own Harm: " + stopped);
                float first = lost(player);
                until(80, () -> stopped.size() > 1);
                check(stopped.equals(List.of(false, true)), "the copy was not stopped: " + stopped);
                advance(10);
                check(lost(player) == first, "its caster lost " + lost(player) + " after a hit of " + first);
            } finally {
                NeoForge.EVENT_BUS.unregister(watch);
            }
        });
    }

    /** Casts once and measures the hit, the copy, the Mana and the floor. */
    private void repeated(String name, boolean exact, AbstractSpellPart... parts) {
        ServerPlayer player = login(name);
        bigMana(player);
        PageScholar scholar = scholar(player.getUUID(), true);
        IronGolem golem = target();
        check(book(player, middle(golem), parts) > 0, "the spell cost no Mana");
        if (!check(until(80, () -> lost(golem) > 0), "the spell never hit")) return;
        float first = lost(golem);
        double mana = mana(player).getCurrentMana();
        int floor = floor();
        if (!check(until(60, () -> lost(golem) > first + 0.01), "it was not repeated, " + scholar.waiting() + " waiting")) return;
        float copy = lost(golem) - first;
        saw("a hit of {} came again as {}", first, copy);
        if (exact) check(near(copy, first * 0.4, 0.02), "a hit of " + first + " came again as " + copy);
        else check(copy < first * 0.6, "a hit of " + first + " came again as " + copy);
        check(mana(player).getCurrentMana() >= mana, "the copy cost Mana");
        check(floor() == floor, "the copy broke blocks");
        float both = lost(golem);
        advance(60);
        check(near(lost(golem), both, 0.01), "the copy was repeated too, " + (lost(golem) - both) + " more");
    }

    private void once(ServerPlayer player, PageScholar scholar, IronGolem golem, AbstractSpellPart... parts) {
        book(player, middle(golem), parts);
        if (!check(until(80, () -> lost(golem) > 0), "the spell never hit")) return;
        float first = lost(golem);
        check(scholar.waiting() == 0, "it took the spell up");
        advance(40);
        check(lost(golem) == first, "it was repeated for " + (lost(golem) - first));
    }

    private PageScholar scholar(UUID owner, boolean still) {
        PageScholar scholar = mob(PageScholarContent.SUMMONED_SCHOLAR.get(), base.offset(3, 0, 2), still);
        scholar.setOwnerID(owner);
        scholar.setTicksLeft(1200);
        return scholar;
    }

    private IronGolem target() {
        return mob(EntityType.IRON_GOLEM, base.offset(0, 0, -6), true);
    }

    private static Vec3 middle(LivingEntity entity) {
        return entity.getBoundingBox().getCenter();
    }

    private int floor() {
        int solid = 0;
        for (BlockPos pos : BlockPos.betweenClosed(base.offset(-6, -2, -12), base.offset(6, -1, 0))) if (!level.getBlockState(pos).isAir()) solid++;
        return solid;
    }
}
