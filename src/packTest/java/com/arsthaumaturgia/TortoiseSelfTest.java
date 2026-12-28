package com.arsthaumaturgia;

import com.arsthaumaturgia.summon.tortoise.EffectSummonTortoise;
import com.arsthaumaturgia.summon.tortoise.Tortoise;
import com.arsthaumaturgia.summon.tortoise.TortoiseContent;
import com.hollingsworth.arsnouveau.api.spell.AbstractSpellPart;
import com.hollingsworth.arsnouveau.common.spell.augment.AugmentExtendTime;
import com.hollingsworth.arsnouveau.common.spell.method.MethodTouch;
import com.hollingsworth.arsnouveau.setup.registry.ModPotions;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

import java.util.List;

/** The Tortoise is called for a minute, draws monsters, shields and heals those beside it and stomps only on foes. */
final class TortoiseSelfTest extends StageSelfTest {
    private TortoiseSelfTest(ServerLevel level, List<String> failures) throws ReflectiveOperationException {
        super(level, failures, "tortoise");
    }

    static void run(ServerLevel level, List<String> failures) throws ReflectiveOperationException {
        PiecesSelfTest.spawn(level, failures, "summoned_archwood_tortoise");
        new TortoiseSelfTest(level, failures).play();
    }

    @Override
    void scenes() {
        scene("the glyph calls it for a minute", () -> {
            ServerPlayer player = login("TortoiseCaster");
            bigMana(player);
            Tortoise first = call(player);
            if (first == null) return;
            check(near(first.getTicksLeft(), 1200, 5), "it stays " + first.getTicksLeft() + " ticks, not 1200");
            check(player.getUUID().equals(first.getOwnerUUID()), "it does not know its caster");
            check(first.distanceTo(player) > 3.5, "it came " + first.distanceTo(player) + " blocks from its caster");
            check(player.hasEffect(ModPotions.SUMMONING_SICKNESS_EFFECT), "its caster has no Summoning Sickness");
            check(first.getMaxHealth() == 100, "it has " + first.getMaxHealth() + " health");
            first.discard();
            player.removeAllEffects();
            mana(player).setMana(mana(player).getMaxMana());
            Tortoise longer = call(player, AugmentExtendTime.INSTANCE);
            if (longer != null) check(near(longer.getTicksLeft(), 2400, 5), "with Extend Time it stays " + longer.getTicksLeft() + " ticks, not 2400");
        });
        scene("it leaves when its time is up", () -> {
            Tortoise tortoise = tortoise(login("TortoiseTimer"), 3, true);
            tortoise.setTicksLeft(20);
            advance(15);
            check(tortoise.isAlive(), "it left too soon");
            advance(10);
            check(tortoise.isRemoved(), "it is still here after its time");
        });
        scene("monsters turn on it", () -> {
            ServerPlayer player = login("TortoiseBait");
            var husk = mob(EntityType.HUSK, base.offset(0, 0, -9), false);
            husk.setTarget(player);
            Tortoise tortoise = tortoise(player, 3, true);
            check(until(40, () -> husk.getTarget() == tortoise), "a Husk after the player went for " + husk.getTarget());
            var enderman = mob(EntityType.ENDERMAN, base.offset(8, 0, 8), false);
            advance(25);
            check(enderman.getTarget() == null, "it angered an Enderman at peace");
        });
        scene("the shell cuts damage", () -> {
            ServerPlayer owner = login("TortoiseOwner");
            ServerPlayer friend = login("TortoiseFriend");
            tortoise(owner, 3, true);
            Tortoise second = tortoise(owner, -3, true);
            advance(2);
            check(near(magic(owner), 7, 0.01), "its caster lost " + lost(owner) + " of 10, not 7");
            check(near(magic(friend), 7, 0.01), "another player lost " + lost(friend) + " of 10, not 7");
            var pig = mob(EntityType.PIG, base.offset(0, 0, 2), true);
            check(near(magic(pig, 5), 5, 0.01), "a wild Pig was shielded");
            var husk = mob(EntityType.HUSK, base.offset(0, 0, -2), true);
            check(near(magic(husk), 10, 0.01), "a Husk was shielded");
            stand(friend, base.offset(0, 0, 12));
            advance(22);
            friend.setHealth(friend.getMaxHealth());
            check(near(magic(friend), 10, 0.01), "a player 12 blocks away lost " + lost(friend) + " of 10");
            owner.setHealth(owner.getMaxHealth());
            owner.invulnerableTime = 0;
            owner.hurt(level.damageSources().starve(), 4);
            check(near(lost(owner), 4, 0.01), "the shell helped against hunger");
            second.discard();
        });
        scene("the canopy heals", () -> {
            ServerPlayer near = login("TortoiseHurt");
            ServerPlayer far = login("TortoiseFar");
            stand(far, base.offset(0, 0, 10));
            tortoise(near, 3, true);
            for (ServerPlayer player : List.of(near, far)) {
                // Too hungry to heal on their own.
                player.getFoodData().setFoodLevel(10);
                player.setHealth(5);
            }
            advance(90);
            saw("health went from 5 to {} beside it and {} away from it", near.getHealth(), far.getHealth());
            check(near.getHealth() >= 7 && near.getHealth() <= 8, "4.5 seconds under it healed " + (near.getHealth() - 5));
            check(far.getHealth() == 5, "it healed a player 10 blocks away");
        });
        scene("it stomps on foes only", () -> {
            ServerPlayer player = login("TortoiseStomp");
            stand(player, base.offset(0, 0, 3));
            Tortoise tortoise = tortoise(player, 0, false);
            var husk = mob(EntityType.HUSK, base.offset(0, 0, -3), true);
            var pig = mob(EntityType.PIG, base.offset(2, 0, 0), true);
            check(until(200, () -> lost(husk) > 0), "it never hit a Husk 3 blocks away, its target is " + tortoise.getTarget());
            float first = lost(husk);
            check(first > 0 && first <= 8, "one stomp took " + first);
            advance(25);
            check(lost(husk) == first, "it stomped twice within 25 ticks");
            check(lost(pig) == 0 && lost(player) == 0, "it hurt a Pig or its caster");
        });
    }

    private Tortoise call(ServerPlayer player, AbstractSpellPart... more) {
        AbstractSpellPart[] parts = new AbstractSpellPart[2 + more.length];
        parts[0] = MethodTouch.INSTANCE;
        parts[1] = EffectSummonTortoise.INSTANCE;
        System.arraycopy(more, 0, parts, 2, more.length);
        double spent = book(player, Vec3.atBottomCenterOf(base.offset(0, 0, -2)), parts);
        var called = level.getEntitiesOfClass(Tortoise.class, new AABB(base).inflate(8), LivingEntity::isAlive);
        check(called.size() == 1, called.size() + " came");
        check(spent > 0, "it cost no Mana");
        return called.isEmpty() ? null : called.getFirst();
    }

    private Tortoise tortoise(ServerPlayer owner, int x, boolean still) {
        Tortoise tortoise = mob(TortoiseContent.SUMMONED_TORTOISE.get(), base.offset(x, 0, 0), still);
        tortoise.setOwnerID(owner.getUUID());
        tortoise.setTicksLeft(1200);
        return tortoise;
    }

    private float magic(LivingEntity entity) {
        return magic(entity, 10);
    }

    private float magic(LivingEntity entity, float amount) {
        entity.invulnerableTime = 0;
        entity.hurt(level.damageSources().magic(), amount);
        return lost(entity);
    }
}
