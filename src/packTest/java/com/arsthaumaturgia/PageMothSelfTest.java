package com.arsthaumaturgia;

import com.arsthaumaturgia.piece.PieceData;
import com.arsthaumaturgia.summon.moth.PageMoth;
import com.arsthaumaturgia.summon.moth.PageMothContent;
import com.arsthaumaturgia.summon.moth.PageMothFlight;
import com.arsthaumaturgia.summon.moth.PageMothFlight.Steering;
import com.arsthaumaturgia.summon.moth.PageMothFlight.Tuning;
import com.hollingsworth.arsnouveau.api.registry.FamiliarRegistry;
import com.hollingsworth.arsnouveau.common.network.PacketSummonFamiliar;
import com.hollingsworth.arsnouveau.common.spell.effect.EffectHarm;
import com.hollingsworth.arsnouveau.common.spell.method.MethodProjectile;
import com.hollingsworth.arsnouveau.setup.registry.CapabilityRegistry;
import net.minecraft.network.protocol.game.ServerboundMoveVehiclePacket;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.network.ServerGamePacketListenerImpl;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

import java.util.List;

/** The Page Moth: calling and riding it, filling it, what flight costs, what happens when it runs dry, and how it steers. */
final class PageMothSelfTest extends StageSelfTest {
    private static final ResourceLocation ID = ArsThaumaturgia.id("familiar_manuscript_moth");
    /** Fixed numbers, so a changed config default does not break the steering checks. */
    private static final Tuning PLAIN = new Tuning(0.8, 0.2, 0.4, 0, 0.15, 0.35, 0.1, 0, 0);

    private PageMothSelfTest(ServerLevel level, List<String> failures) throws ReflectiveOperationException {
        super(level, failures, "page moth");
    }

    static void run(ServerLevel level, List<String> failures) throws ReflectiveOperationException {
        PiecesSelfTest.spawn(level, failures, "familiar_manuscript_moth");
        new PageMothSelfTest(level, failures).play();
    }

    @Override
    void scenes() {
        scene("steering", this::steering);
        scene("riding", this::riding);
        scene("filling", this::filling);
        scene("flight", this::flight);
        scene("running dry", this::dry);
        scene("casting", this::casting);
    }

    private static Vec3 settle(Steering steer, boolean powered, boolean grounded, Tuning tuning) {
        Vec3 motion = Vec3.ZERO;
        for (int i = 0; i < 100; i++) motion = PageMothFlight.next(motion, steer, powered, grounded, i, tuning);
        return motion;
    }

    private void steering() {
        // Yaw 0 looks toward +Z, and +X is on the left.
        Vec3 ahead = settle(new Steering(0, 0, 1, 0, false), true, false, PLAIN);
        check(near(ahead.z, 0.8, 0.01) && near(ahead.y, 0, 0.01) && near(ahead.x, 0, 0.01), "level flight went " + ahead);
        Vec3 left = settle(new Steering(0, 0, 0, 1, false), true, false, PLAIN);
        check(left.x > 0.3 && near(left.z, 0, 0.01), "the left key went " + left);
        check(settle(new Steering(0, 0, 0, 0, false), true, false, PLAIN).length() < 0.01, "it does not hover without keys");
        check(near(settle(new Steering(0, 0, 0, 0, true), true, false, PLAIN).y, 0.4, 0.01), "the jump key does not lift it at climbing speed");
        check(near(settle(new Steering(0, -90, 1, 0, true), true, false, PLAIN).y, 0.4, 0.01), "it does not stop at its climbing speed");
        check(settle(new Steering(0, 45, 1, 0, false), true, false, PLAIN).y < -0.4, "looking down does not dive");
        Vec3 back = settle(new Steering(0, 45, -1, 0, false), true, false, PLAIN);
        check(back.z < -0.2 && near(back.y, 0, 0.01), "flying backwards went " + back);

        Vec3 dry = settle(new Steering(0, -90, 1, 0, true), false, false, PLAIN);
        check(near(dry.y, -0.1, 0.01) && near(dry.z, 0.35, 0.01), "an empty moth went " + dry);
        check(settle(new Steering(0, -45, 1, 0, true), false, true, PLAIN).y < 0, "an empty moth takes off");
        check(settle(new Steering(0, 0, 0, 0, true), true, true, PLAIN).y > 0, "a filled moth does not take off with the jump key");
        check(near(settle(new Steering(0, 0, 1, 0, false), true, true, PLAIN).z, 0.15, 0.01), "it does not walk at ground speed");

        Tuning restless = new Tuning(0.8, 0.2, 0.4, 0.5, 0.15, 0.35, 0.1, 0, 0);
        check(near(settle(new Steering(0, 0, 0, 0, false), true, false, restless).z, 0.5, 0.01), "the minimum speed does not keep it moving");
        Tuning beating = new Tuning(0.8, 0.2, 0.4, 0, 0.15, 0.35, 0.1, 20, 0.3);
        double low = 0, high = 0;
        Vec3 motion = Vec3.ZERO;
        for (int i = 0; i < 80; i++) {
            motion = PageMothFlight.next(motion, new Steering(0, 0, 0, 0, false), true, false, i, beating);
            low = Math.min(low, motion.y);
            high = Math.max(high, motion.y);
        }
        check(low < -0.05 && high > 0.05, "wingbeats do not rise and dip, " + low + " to " + high);
    }

    private void riding() throws Exception {
        ServerPlayer owner = login("MothOwner");
        ServerPlayer other = login("MothOther");
        PageMoth moth = call(owner);
        check(moth.source() == 0, "a new moth starts with " + moth.source() + " Source");
        check(near(moth.getManaReserveModifier(), PieceData.number("moth.mana_reserve"), 1.0E-6), "it does not hold back the Mana from the config");
        click(other, moth, ItemStack.EMPTY);
        check(!other.isPassenger(), "someone who does not own the moth can ride it");
        mount(owner, moth);
        check(moth.getControllingPassenger() == owner, "the owner does not steer the moth");
        check(owner.getY() > moth.getY() + 0.3, "the rider sits at " + (owner.getY() - moth.getY()));
        owner.stopRiding();
        advance(2);
        check(!owner.isPassenger() && !moth.isVehicle(), "the owner can't get off");

        moth.setSource(1234);
        PageMoth again = call(owner);
        check(again != moth && again.source() == 1234, "called again it holds " + again.source() + " Source, not 1234");
        check(moth.isRemoved(), "the first moth stays after a second call");
    }

    private void filling() throws Exception {
        ServerPlayer owner = login("MothFiller");
        PageMoth moth = call(owner);
        var jar = sourceJar(moth.blockPosition().offset(2, 0, 0), 1500);
        int held = jar.getSource();
        until(200, () -> jar.getSource() == 0);
        advance(5);
        check(held > 0 && jar.getSource() == 0, "the jar still holds " + jar.getSource() + " of " + held);
        check(moth.source() == held, "the moth took " + moth.source() + " of " + held);
        moth.setSource(PageMoth.capacity() - 100);
        jar.setSource(1000);
        advance(60);
        check(moth.source() == PageMoth.capacity() && jar.getSource() == 900,
                "topping up left " + moth.source() + " in the moth and " + jar.getSource() + " in the jar");
    }

    private void flight() throws Exception {
        ServerPlayer owner = login("MothFlyer");
        PageMoth moth = call(owner);
        moth.setSource(5000);
        mount(owner, moth);
        advance(60);
        check(moth.source() == 5000, "standing still on the ground burned " + (5000 - moth.source()));

        boolean allowed = server.isFlightAllowed();
        server.setFlightAllowed(false);
        try {
            Vec3 at = moth.position();
            for (int i = 1; i <= 10; i++) fly(owner, moth, at.add(0, i * 0.4, -i * 0.5));
            Vec3 high = moth.position();
            check(near(high.y, at.y + 4, 0.1) && near(high.z, at.z - 5, 0.1), "the moth did not follow its rider, it is at " + high);
            check(moth.airborne(), "it does not count as flying in the air");
            int before = moth.source();
            // Longer than the 80 ticks after which a server drops a player for floating.
            for (int i = 0; i < 120; i++) fly(owner, moth, high);
            int cost = PieceData.whole("moth.source_per_second");
            check(near(before - moth.source(), 6 * cost, cost), "six seconds in the air burned " + (before - moth.source()));
            check(owner.getVehicle() == moth && !owner.hasDisconnected(), "the server dropped a hovering rider");
            check(near(moth.getY(), high.y, 0.1), "it drifted from " + high.y + " to " + moth.getY() + " while hovering");
        } finally {
            server.setFlightAllowed(allowed);
        }
    }

    private void dry() throws Exception {
        ServerPlayer owner = login("MothEmpty");
        PageMoth moth = call(owner);
        moth.setSource(1);
        mount(owner, moth);
        Vec3 at = moth.position();
        for (int i = 1; i <= 30; i++) fly(owner, moth, at.add(0, Math.min(5, i * 0.5), 0));
        check(moth.source() == 0, "the last Source was not burned, " + moth.source() + " left");
        Vec3 fall = settle(new Steering(0, 0, 0, 0, true), moth.source() > 0, false, Tuning.config());
        check(fall.y < 0, "an empty moth does not sink with the config's numbers");
        for (int i = 0; i < 200 && moth.airborne(); i++) fly(owner, moth, moth.position().add(0, Math.max(fall.y, at.y - moth.getY()), 0));
        check(!moth.airborne() && owner.getVehicle() == moth, "it did not land with its rider");
        check(lost(owner) == 0, "the rider was hurt by " + lost(owner));
        check(PageMothContent.FAMILIAR_MOTH.get().create(level).source() == 0, "a moth starts with Source");
    }

    private void casting() throws Exception {
        ServerPlayer owner = login("MothCaster");
        bigMana(owner);
        PageMoth moth = call(owner);
        moth.setSource(5000);
        mount(owner, moth);
        var husk = mob(EntityType.HUSK, base.offset(0, 0, -7), true);
        advance(2);
        double paid = book(owner, husk.getBoundingBox().getCenter(), MethodProjectile.INSTANCE, EffectHarm.INSTANCE);
        check(paid > 0, "the spell took no Mana");
        check(until(60, () -> lost(husk) > 0), "a spell cast from the saddle did not hit");
        check(lost(moth) == 0 && owner.getVehicle() == moth, "the spell hit the moth or threw the rider");
    }

    /** Unlocks the moth once, then calls it with the packet the familiar screen sends. */
    private PageMoth call(ServerPlayer owner) {
        var holder = FamiliarRegistry.getFamiliarHolderMap().get(ID);
        if (holder == null) throw new IllegalStateException("the Manuscript Moth is not a familiar");
        var cap = CapabilityRegistry.getPlayerDataCap(owner);
        if (!cap.ownsFamiliar(holder)) cap.unlockFamiliar(holder);
        new PacketSummonFamiliar(ID).onServerReceived(server, owner);
        advance(2);
        PageMoth moth = level.getEntitiesOfClass(PageMoth.class, new AABB(base).inflate(30), m -> m.isAlive() && owner.getUUID().equals(m.getOwnerID()))
                .stream().findFirst().orElseThrow(() -> new IllegalStateException("no Manuscript Moth came"));
        check(moth.distanceTo(owner) > 2.5, "the Manuscript Moth came " + moth.distanceTo(owner) + " blocks from its owner");
        return moth;
    }

    private void mount(ServerPlayer owner, PageMoth moth) throws ReflectiveOperationException {
        click(owner, moth, ItemStack.EMPTY);
        if (owner.getVehicle() != moth) throw new IllegalStateException("a right click does not mount the moth");
        // Getting on moves the player, and the client has to agree to that before its moves count.
        var waiting = ServerGamePacketListenerImpl.class.getDeclaredField("awaitingPositionFromClient");
        waiting.setAccessible(true);
        waiting.set(owner.connection, null);
        advance(2);
    }

    /** Moves the moth with the packet the rider's client sends, then lets one tick pass. */
    private void fly(ServerPlayer owner, PageMoth moth, Vec3 to) {
        owner.connection.tick();
        var there = EntityType.MARKER.create(level);
        there.moveTo(to.x, to.y, to.z, moth.getYRot(), 0);
        owner.connection.handleMoveVehicle(new ServerboundMoveVehiclePacket(there));
        tick();
    }
}
