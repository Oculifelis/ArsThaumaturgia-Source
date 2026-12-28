package com.arsthaumaturgia;

import com.arsthaumaturgia.piece.PieceData;
import com.arsthaumaturgia.weapon.flail.PrismBeams;
import com.arsthaumaturgia.weapon.whip.LoomTies;
import com.fundamentum.flail.FlailSpec;
import com.fundamentum.flail.Flails;
import com.fundamentum.whip.WhipDefinition;
import com.fundamentum.whip.Whips;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.Mob;

import java.util.List;

/** The Prism Flail's chain and beams, and the Loom Whip's cord and threads. */
final class LoomFlailAndWhipSelfTest extends StageSelfTest {
    private LoomFlailAndWhipSelfTest(ServerLevel level, List<String> failures) throws ReflectiveOperationException {
        super(level, failures, "Flail and whip");
    }

    static void run(ServerLevel level, List<String> failures) throws ReflectiveOperationException {
        PiecesSelfTest.held(failures, "prism_flail");
        PiecesSelfTest.held(failures, "threadbinder");
        FlailSpec flail = Flails.spec(ArsThaumaturgia.id("prism_flail"));
        WhipDefinition whip = Whips.definition(ArsThaumaturgia.id("threadbinder"));
        // PiecesSelfTest reports a missing one.
        if (flail == null || whip == null) return;
        LoomCordPhysics.run(failures, flail, whip.tuning);
        new LoomFlailAndWhipSelfTest(level, failures).play();
    }

    @Override
    void scenes() {
        scene("Prism Flail beams", this::beams);
        scene("Threadbinder threads", this::threads);
    }

    private void beams() {
        ServerPlayer player = login("at_flail");
        Mob struck = mob(EntityType.IRON_GOLEM, base.north(2), true);
        Mob behind = mob(EntityType.IRON_GOLEM, base.north(6), true);
        advance(40);
        look(player, struck.getBoundingBox().getCenter());
        int hit = PrismBeams.fire(player, struck, struck.getBoundingBox().getCenter(), 10);
        check(hit == 1 && near(lost(behind), 10 * PieceData.number("prism_flail.beam_damage"), 0.1),
                "the beams struck " + hit + " creatures for " + lost(behind));
        check(lost(struck) == 0, "a beam came back to the creature the head hit");
    }

    private void threads() {
        ServerPlayer player = login("at_whip");
        Mob first = mob(EntityType.IRON_GOLEM, base.north(3), true);
        Mob second = mob(EntityType.IRON_GOLEM, base.east(3), true);
        Mob loose = mob(EntityType.IRON_GOLEM, base.south(3), true);
        advance(40);
        LoomTies.tie(player, first);
        LoomTies.tie(player, second);
        check(LoomTies.tied(player).size() == 2, "two hits tied " + LoomTies.tied(player).size() + " creatures");
        first.hurt(level.damageSources().magic(), 8);
        double share = PieceData.number("threadbinder.share");
        check(near(lost(first), 8, 0.1), "sharing cost the hurt creature " + lost(first));
        check(near(lost(second), 8 * share, 0.1), "the tied creature lost " + lost(second) + ", wanted " + 8 * share);
        check(lost(loose) == 0, "a creature with no thread lost " + lost(loose));

        second.moveTo(second.getX() + PieceData.number("threadbinder.tie_range") + 4, second.getY(), second.getZ());
        float before = lost(second);
        first.invulnerableTime = 0;
        first.hurt(level.damageSources().magic(), 8);
        check(lost(second) == before, "a thread still pulled out of its range");
    }
}
