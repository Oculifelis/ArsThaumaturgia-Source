package com.arsthaumaturgia;

import com.arsthaumaturgia.piece.PieceData;
import com.arsthaumaturgia.summon.stag.Stag;
import com.arsthaumaturgia.summon.stag.StagContent;
import com.arsthaumaturgia.summon.stag.StagMotion;
import com.hollingsworth.arsnouveau.api.util.ManaUtil;
import com.hollingsworth.arsnouveau.common.network.PacketDispelFamiliars;
import com.hollingsworth.arsnouveau.common.network.PacketSummonFamiliar;
import net.minecraft.core.BlockPos;
import net.minecraft.network.protocol.game.ServerboundMoveVehiclePacket;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.network.ServerGamePacketListenerImpl;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.PathfinderMob;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

import java.lang.reflect.Field;
import java.util.List;

/** The Stag called, ridden and put through each of its four antler powers. */
final class StagSelfTest extends StageSelfTest {
    /** Blocks a second of the fastest horse there is, a speed of 0.3375. */
    private static final double HORSE = 14.57;

    private StagSelfTest(ServerLevel level, List<String> failures) throws ReflectiveOperationException {
        super(level, failures, "stag");
    }

    static void run(ServerLevel level, List<String> failures) throws ReflectiveOperationException {
        PiecesSelfTest.spawn(level, failures, "familiar_archwood_stag");
        new StagSelfTest(level, failures).play();
    }

    @Override
    void scenes() {
        scene("call, mount and send away", this::mount);
        scene("ride and leap", this::ride);
        scene("gallop and land like a deer", this::gait);
        scene("Aer jumps again in the air", this::aer);
        scene("Aqua runs on water", this::aqua);
        scene("Terra climbs full blocks", this::terra);
        scene("Ignis burns what it charges into", this::ignis);
        scene("Ignis over the network", this::ignisByPacket);
        clear();
    }

    /** The rider's own game moves a mount. This one takes that part here, with the same code, so that keys can be pressed. */
    private static final class Ridden extends Stag {
        Ridden(EntityType<? extends PathfinderMob> type, Level level) {
            super(type, level);
        }

        @Override
        public boolean isControlledByLocalInstance() {
            return true;
        }
    }

    private Stag ridden(ServerPlayer player, BlockPos at) {
        Stag stag = new Ridden(StagContent.FAMILIAR_STAG.get(), level);
        stag.setOwnerID(player.getUUID());
        stag.moveTo(at.getX() + 0.5, at.getY(), at.getZ() + 0.5, 180, 0);
        level.addFreshEntity(stag);
        stand(player, at.east(2));
        advance(2);
        stag.moveTo(at.getX() + 0.5, at.getY(), at.getZ() + 0.5, 180, 0);
        click(player, stag, ItemStack.EMPTY);
        if (player.getVehicle() != stag) throw new IllegalStateException("the owner could not mount");
        player.setYRot(180);
        advance(3);
        return stag;
    }

    /** One tick with the forward key held this far. */
    private void push(ServerPlayer player, float forward) {
        player.xxa = 0;
        player.zza = forward;
        tick();
    }

    private Stag call(ServerPlayer player) {
        use(player, new ItemStack(item("ars_thaumaturgia:familiar_archwood_stag")));
        check(player.getMainHandItem().isEmpty(), "the Bound Script was not used up");
        new PacketSummonFamiliar(ArsThaumaturgia.id("familiar_archwood_stag")).onServerReceived(server, player);
        advance(5);
        var all = level.getEntitiesOfClass(Stag.class, new AABB(base).inflate(24), Stag::isAlive);
        if (all.size() != 1) throw new IllegalStateException("summoning gave " + all.size() + " Stags");
        check(all.getFirst().distanceTo(player) > 2.5, "the Archwood Stag came " + all.getFirst().distanceTo(player) + " blocks from its owner");
        return all.getFirst();
    }

    private void mount() {
        var player = login("ATStag");
        var stranger = login("ATStranger");
        float free = ManaUtil.calcMaxMana(player).Reserve();
        Stag stag = call(player);
        float held = ManaUtil.calcMaxMana(player).Reserve() - free;
        check(near(held, 0.15, 0.001), "the Archwood Stag holds back " + held + " of the mana pool, wanted 0.15");
        check(near(stag.maxUpStep(), PieceData.number("stag.climb"), 0.001), "without a rider it climbs " + stag.maxUpStep());

        click(stranger, stag, ItemStack.EMPTY);
        check(!stag.isVehicle() && !stranger.startRiding(stag), "a stranger could mount");
        player.setShiftKeyDown(true);
        click(player, stag, ItemStack.EMPTY);
        check(!stag.isVehicle(), "a sneaking owner mounted");
        player.setShiftKeyDown(false);
        click(player, stag, new ItemStack(Items.STICK));
        check(player.getVehicle() == stag && stag.getControllingPassenger() == player, "the owner does not steer the Archwood Stag");
        advance(5);
        check(player.getY() > stag.getY() + 1, "the rider sits " + (player.getY() - stag.getY()) + " blocks up");

        player.setShiftKeyDown(true);
        advance(2);
        player.setShiftKeyDown(false);
        check(!player.isPassenger() && stag.isAlive(), "sneaking did not get the rider off");
        check(level.noCollision(player), "the rider got off into a block");

        click(player, stag, ItemStack.EMPTY);
        check(player.getVehicle() == stag, "the owner could not mount again");
        new PacketDispelFamiliars().onServerReceived(server, player);
        advance(5);
        check(stag.isRemoved() && !player.isPassenger() && player.isAlive(), "sending the Archwood Stag away left its rider on it");
        check(near(ManaUtil.calcMaxMana(player).Reserve(), free, 0.001), "the mana did not come back");
    }

    private void ride() {
        var player = login("ATRide");
        Stag stag = ridden(player, base.south(12));
        Vec3 start = stag.position();
        double fastest = 0;
        for (int i = 0; i < 25; i++) {
            Vec3 from = stag.position();
            push(player, 0.98F);
            fastest = Math.max(fastest, stag.position().subtract(from).horizontalDistance() * 20);
        }
        saw("ran {} blocks a second, went {}", fastest, stag.position().subtract(start));
        check(fastest > HORSE, "it ran " + fastest + " blocks a second, no faster than a horse");
        check(start.z - stag.getZ() > 12 && near(stag.getX(), start.x, 0.1), "it did not run where the rider looked");
        check(player.getVehicle() == stag && player.position().distanceTo(stag.position()) < 3, "the rider was left behind");

        double tap = apex(player, stag, 0), full = apex(player, stag, 100);
        saw("leapt {} from a tap and {} fully charged", tap, full);
        check(tap > 0.4 && tap < 2, "a tap leapt " + tap + " blocks");
        check(full > 4, "a full charge leapt only " + full + " blocks");
        check(lost(player) == 0 && lost(stag) == 0, "landing hurt");
    }

    /** The motion alone, at full speed over flat ground and then over one leap. */
    private void gait() {
        StagMotion motion = new StagMotion();
        double step = 15.5 / 20, z = 0;
        int[] order = {2, 3, 1, 0};
        boolean[] was = new boolean[4];
        StringBuilder touched = new StringBuilder();
        int stretched = 0, gathered = 0, last = -1;
        double miss = 0;
        for (int i = 0; i < 180; i++) {
            motion.tick(0, 0, z += step, 0, true, 1, 0);
            motion.frame(1, 0, z, 0, 0, 0, 0);
            boolean any = false;
            for (int leg : order) {
                boolean down = motion.down(leg);
                if (i >= 60 && down) {
                    any = true;
                    miss = Math.max(miss, motion.miss[leg]);
                    if (!was[leg]) touched.append(leg);
                    last = leg;
                }
                was[leg] = down;
            }
            if (i >= 60 && !any && last >= 0) {
                if (last > 1) stretched++;
                else gathered++;
            }
        }
        saw("hooves came down {}, {} ticks at full stretch, {} gathered", touched, stretched, gathered);
        check(touched.length() >= 24 && "2310".repeat(12).contains(touched), "the hooves came down in the order " + touched);
        check(stretched > gathered && gathered > 0, "it hung " + stretched + " ticks at full stretch and " + gathered + " gathered");
        check(miss < 0.1, "a planted hoof was " + miss + " pixels out of reach");

        double y = 0, up = 1;
        for (int i = 0; i < 60 && (y += up) > 0; i++) {
            up = (up - 0.08) * 0.98;
            motion.tick(0, y, z += step, 0, false, 1, 0);
        }
        int fore = -1, hind = -1;
        for (int i = 0; i < 20; i++) {
            motion.tick(0, 0, z += step, 0, true, 1, 0);
            if (fore < 0 && (motion.down(0) || motion.down(1))) fore = i;
            if (hind < 0 && (motion.down(2) || motion.down(3))) hind = i;
        }
        saw("after the leap a fore hoof was down after {} ticks and a hind one after {}", fore, hind);
        check(fore >= 0 && fore <= 1 && hind > fore && hind < 10, "it landed on its fore hooves after " + fore + " ticks and its hind ones after " + hind);
    }

    /** Height of one leap on the spot, back on the ground when it returns. */
    private double apex(ServerPlayer player, Stag stag, int power) {
        until(60, stag::onGround);
        double floor = stag.getY(), top = floor;
        stag.onPlayerJump(power);
        for (int i = 0; i < 80 && (i < 3 || !stag.onGround()); i++) {
            push(player, 0);
            top = Math.max(top, stag.getY());
        }
        check(stag.onGround(), "it never came down");
        return top - floor;
    }

    private void rising(ServerPlayer player, Stag stag) {
        for (int i = 0; i < 40; i++) {
            double y = stag.getY();
            push(player, 0);
            if (stag.getY() <= y) return;
        }
        throw new IllegalStateException("it never stopped rising");
    }

    private void aer() {
        var player = login("ATAer");
        Stag stag = ridden(player, base);
        for (int round = 1; round <= 2; round++) {
            double floor = stag.getY();
            stag.onPlayerJump(100);
            rising(player, stag);
            double first = stag.getY() - floor;
            check(stag.canJump(), "in the air the jump key does nothing");
            stag.onPlayerJump(0);
            rising(player, stag);
            double second = stag.getY() - floor;
            double y = stag.getY();
            stag.onPlayerJump(100);
            for (int i = 0; i < 3; i++) push(player, 0);
            saw("round {} reached {}, then {}", round, first, second);
            check(second > first + 1.5, "round " + round + ": the second jump went from " + first + " to " + second);
            check(stag.getY() < y, "round " + round + ": a third jump lifted it");
            check(until(80, stag::onGround), "round " + round + ": it never came down");
            advance(3);
        }
        check(lost(player) == 0, "coming down from two jumps cost the rider " + lost(player));
    }

    private void aqua() {
        var player = login("ATAqua");
        for (BlockPos pos : BlockPos.betweenClosed(base.offset(-4, -1, -6), base.offset(4, -1, 6))) put(pos, Blocks.WATER.defaultBlockState());
        Stag stag = ridden(player, base.south(11));
        double lowest = base.getY();
        int wet = 0;
        for (int i = 0; i < 40 && stag.getZ() > base.getZ() - 10; i++) {
            push(player, 0.98F);
            lowest = Math.min(lowest, stag.getY());
            if (level.getFluidState(BlockPos.containing(stag.getX(), base.getY() - 1, stag.getZ())).isSource()) wet++;
        }
        saw("{} ticks over water, lowest {} under the bank", wet, base.getY() - lowest);
        check(wet > 5 && stag.getZ() < base.getZ() - 7, "it did not cross the water, " + wet + " ticks on it");
        // Water holds it at half a block, as lava does a Strider. The stone under it is a whole block down.
        check(lowest > base.getY() - 0.6, "it sank " + (base.getY() - lowest) + " blocks");

        stag.moveTo(base.getX() + 0.5, base.getY() - 1, base.getZ() + 0.5, 180, 0);
        stag.setDeltaMovement(Vec3.ZERO);
        for (int i = 0; i < 40; i++) push(player, 0);
        check(stag.getY() > base.getY() - 0.6, "under water it did not come up, " + (base.getY() - stag.getY()) + " blocks down");
        double leap = apex(player, stag, 100);
        check(leap > 3.5, "from the water it leapt " + leap + " blocks");
    }

    private void terra() {
        var player = login("ATTerra");
        for (int up = 0; up < 3; up++) {
            for (BlockPos pos : BlockPos.betweenClosed(base.offset(-4, up, -12), base.offset(4, up, 2 - up * 3))) put(pos, Blocks.STONE.defaultBlockState());
        }
        Stag stag = ridden(player, base.south(9));
        for (int i = 0; i < 60 && stag.getZ() > base.getZ() - 9; i++) push(player, 0.98F);
        saw("climbed {}", stag.getY() - base.getY());
        check(near(stag.getY() - base.getY(), 3, 0.05), "it stands " + (stag.getY() - base.getY()) + " blocks up, wanted 3");
    }

    private void ignis() {
        var player = login("ATIgnis");
        Stag stag = ridden(player, base.south(12));
        var walked = mob(EntityType.HUSK, base.offset(0, 0, 8), true);
        for (int i = 0; i < 60 && stag.getZ() > walked.getZ() - 1; i++) push(player, 0.4F);
        check(stag.getZ() <= walked.getZ() - 1 && !walked.isOnFire() && lost(walked) == 0, "it burned a husk at a walk");
        walked.discard();

        stag.moveTo(base.getX() + 0.5, base.getY(), base.getZ() + 12.5, 180, 0);
        stag.setDeltaMovement(Vec3.ZERO);
        advance(3);
        var husk = mob(EntityType.HUSK, base.offset(0, 0, -4), true);
        var cow = mob(EntityType.COW, base.offset(0, 0, -6), true);
        for (int i = 0; i < 40 && stag.getZ() > base.getZ() - 10; i++) push(player, 0.98F);
        burned(husk, cow, player, stag);
    }

    private void burned(LivingEntity husk, LivingEntity cow, ServerPlayer player, Stag stag) {
        saw("the husk lost {}, on fire {}", lost(husk), husk.isOnFire());
        check(husk.isOnFire() && lost(husk) > 0, "the charge did not burn the husk");
        check(husk.getLastHurtByMob() == player, "the burn does not count as the rider's");
        check(!cow.isOnFire() && lost(cow) == 0, "the charge burned a cow");
        check(!player.isOnFire() && !stag.isOnFire() && lost(player) == 0, "the charge burned its own side");
    }

    /** The real familiar, moved with the packet a rider's game sends. */
    private void ignisByPacket() throws ReflectiveOperationException {
        var player = login("ATPacket");
        Stag stag = call(player);
        stag.moveTo(base.getX() + 0.5, base.getY(), base.getZ() + 12.5, 180, 0);
        click(player, stag, ItemStack.EMPTY);
        check(player.getVehicle() == stag, "the owner could not mount");
        advance(3);
        Field waiting = ServerGamePacketListenerImpl.class.getDeclaredField("awaitingPositionFromClient");
        waiting.setAccessible(true);
        var husk = mob(EntityType.HUSK, base.offset(0, 0, 0), true);
        var cow = mob(EntityType.COW, base.offset(0, 0, -3), true);
        var ghost = EntityType.PIG.create(level);
        for (int i = 1; i <= 28; i++) {
            waiting.set(player.connection, null);
            player.connection.tick();
            ghost.moveTo(base.getX() + 0.5, base.getY(), base.getZ() + 12.5 - i * 0.7, 180, 0);
            player.connection.handleMoveVehicle(new ServerboundMoveVehiclePacket(ghost));
            tick();
        }
        check(near(stag.getZ(), base.getZ() + 12.5 - 28 * 0.7, 0.1), "the packets moved it to " + stag.position());
        burned(husk, cow, player, stag);
    }
}
