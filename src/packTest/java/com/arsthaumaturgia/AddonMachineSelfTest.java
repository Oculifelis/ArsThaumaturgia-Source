package com.arsthaumaturgia;

import com.arsthaumaturgia.block.AurelianSourcelinkBlockEntity;
import com.arsthaumaturgia.block.SourcebloomNodes;
import com.arsthaumaturgia.compat.bases.BasesCompat;
import com.arsthaumaturgia.registry.ATRegistry;
import com.hollingsworth.arsnouveau.api.spell.AbstractSpellPart;
import com.hollingsworth.arsnouveau.api.spell.Spell;
import com.hollingsworth.arsnouveau.api.spell.SpellCaster;
import com.hollingsworth.arsnouveau.common.block.tile.MobJarTile;
import com.hollingsworth.arsnouveau.common.block.tile.RelayTile;
import com.hollingsworth.arsnouveau.common.block.tile.SourceJarTile;
import com.hollingsworth.arsnouveau.common.block.tile.SourcelinkTile;
import com.hollingsworth.arsnouveau.common.entity.EntityProjectileSpell;
import com.hollingsworth.arsnouveau.common.items.data.BlockFillContents;
import com.hollingsworth.arsnouveau.common.spell.effect.EffectHarm;
import com.hollingsworth.arsnouveau.common.spell.method.MethodProjectile;
import com.hollingsworth.arsnouveau.setup.registry.BlockRegistry;
import com.hollingsworth.arsnouveau.setup.registry.DataComponentRegistry;
import com.leclowndu93150.thaumaturge.api.aspect.AspectInstance;
import com.leclowndu93150.thaumaturge.api.aspect.AspectList;
import com.leclowndu93150.thaumaturge.api.nodes.NodeType;
import com.leclowndu93150.thaumaturge.content.aura.node.NodeGenerator;
import com.leclowndu93150.thaumaturge.registry.TTBlocks;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.MinecraftServer;
import net.minecraft.world.Container;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.animal.Cow;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.GameRules;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.material.Fluids;
import net.minecraft.world.phys.AABB;
import net.neoforged.fml.ModList;
import net.neoforged.neoforge.capabilities.Capabilities;
import net.neoforged.neoforge.fluids.FluidStack;
import net.neoforged.neoforge.fluids.capability.templates.FluidTank;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

/** Machines that come with Bases, Tainted, Exploration and Tinkerer, placed and left to run. */
final class AddonMachineSelfTest extends WorkshopStage {
    private AddonMachineSelfTest(MinecraftServer server, List<String> failures) throws Exception {
        super(server, failures);
    }

    static void run(MinecraftServer server, List<String> failures) {
        try {
            new AddonMachineSelfTest(server, failures).all();
        } catch (Exception e) {
            failures.add("AddonMachineSelfTest: " + e);
        }
    }

    @Override
    protected void scenes() {
        with("thaumaturgicbases", "Thauminite Relay and Source Jar", this::relay);
        with("thaumaturgicbases", "Thauminite Spell Turret", this::turret);
        with("thaumaturgicbases", "Sourcebloom node", this::sourcebloom);
        with("taintedmagic", "Umbral Sourcelink on taint", this::umbral);
        with("thaumaturgicexploration", "Volcanic Sourcelink with six urns", this::urns);
        with("thaumaturgictinkerer", "Soul Siphon by itself", this::soulSiphon);
    }

    private void with(String mod, String name, Scene play) {
        if (ModList.get().isLoaded(mod)) scene(name, play);
        else log("scene '{}' skipped, {} is not loaded", name, mod);
    }

    /** Runs up to the tick in which a machine at {@code pos} has its turn, and then that tick alone. */
    private void turn(BlockPos pos, int every, Runnable justBefore) {
        int want = Math.floorMod(pos.hashCode(), every);
        check(until(every, () -> (level.getGameTime() + 1) % every == want), "the turn of " + pos + " never came");
        justBefore.run();
        tick(1);
    }

    // --- Bases ---

    private void relay() {
        BlockPos from = at.offset(-30, 0, 0), relayPos = at.offset(25, 0, 0), to = at.offset(28, 0, 0), distant = at.offset(31, 0, 0);
        try {
            Block jarBlock = id("ars_thaumaturgia:thauminite_source_jar").block();
            for (BlockPos p : List.of(from, relayPos, to, distant)) put(p.below(), Blocks.STONE);
            put(from, jarBlock);
            put(to, jarBlock);
            put(relayPos, id("ars_thaumaturgia:thauminite_relay").block());
            put(distant, id("ars_thaumaturgia:thauminite_relay").block());
            SourceJarTile source = be(from), target = be(to);
            source.setSource(40000);
            check(source.getSource() == 40000, "a Thauminite Source Jar holds " + source.getSource());

            ItemStack wand = id("ars_nouveau:dominion_wand").stack();
            stand(player, relayPos.south(2));
            use(from, wand);
            use(distant, wand);
            use(from, wand);
            use(relayPos, wand);
            use(relayPos, wand);
            use(to, wand);
            RelayTile relay = be(relayPos), tooFar = be(distant);
            check(tooFar.getFromPos() == null, "a relay linked to a jar 61 blocks away");
            if (!check(from.equals(relay.getFromPos()) && to.equals(relay.getToPos()), "the wand linked the relay from " + relay.getFromPos() + " to " + relay.getToPos())) return;

            check(until(21, () -> target.getSource() > 0), "the relay moved nothing over 55 blocks");
            check(target.getSource() == 3000 && source.getSource() == 37000, "one pulse moved " + target.getSource() + " Source, wanted 3000");
            relay = reload(relayPos);
            check(from.equals(relay.getFromPos()) && to.equals(relay.getToPos()), "a reload lost the relay's links");
            tick(20);
            check(target.getSource() == 6000, "after a reload one pulse moved " + (target.getSource() - 3000) + " Source");
            until(260, () -> target.getSource() == 40000);
            check(target.getSource() == 40000 && source.getSource() + relay.getSource() == 0,
                    "40,000 Source became " + source.getSource() + ", " + relay.getSource() + " and " + target.getSource());

            // The full jar is mined, and the relay keeps what it still takes in.
            source.setSource(9000);
            stand(player, to.south(2));
            mine(to, id("minecraft:iron_pickaxe").stack());
            List<ItemStack> drops = dropsNear(to, 2);
            if (!check(drops.size() == 1 && drops.getFirst().is(jarBlock.asItem()), "the mined jar gave " + drops)) return;
            ItemStack full = drops.getFirst().copy();
            check(BlockFillContents.get(full) == 40000, "the mined jar kept " + BlockFillContents.get(full) + " Source");
            tick(60);
            check(relay.getSource() + source.getSource() == 9000, "with its target gone the relay lost " + (9000 - relay.getSource() - source.getSource()) + " Source");
            use(to.below(), full);
            tick(2);
            SourceJarTile again = be(to);
            check(again.getSource() == 40000 && full.isEmpty(), "the placed jar holds " + again.getSource() + " Source, wanted 40,000");
        } finally {
            for (BlockPos p : List.of(from, relayPos, to, distant)) {
                put(p, Blocks.AIR);
                put(p.below(), Blocks.AIR);
            }
        }
    }

    /** Spells seen in the air, by the ticks they came out at. */
    private List<Integer> shots(int ticks, Runnable afterFirst) {
        Set<Integer> seen = new HashSet<>();
        List<Integer> when = new ArrayList<>();
        for (int t = 1; t <= ticks; t++) {
            tick(1);
            for (var spell : level.getEntitiesOfClass(EntityProjectileSpell.class, new AABB(at).inflate(16))) {
                if (!seen.add(spell.getId())) continue;
                when.add(t);
                if (when.size() == 1) afterFirst.run();
            }
        }
        return when;
    }

    private List<Integer> pulse(BlockPos turret, Runnable afterFirst) {
        put(turret.below(), Blocks.REDSTONE_BLOCK);
        List<Integer> out = shots(30, afterFirst);
        put(turret.below(), Blocks.AIR);
        tick(2);
        return out;
    }

    private void turret() {
        BlockPos pos = at.offset(-3, 1, 0);
        for (int x = -1; x <= 1; x++) for (int y = -1; y <= 1; y++) put(pos.offset(x, y, -6), Blocks.STONE);
        put(pos, id("ars_thaumaturgia:thauminite_spell_turret").block());
        AbstractSpellPart[] parts = new AbstractSpellPart[9];
        Arrays.fill(parts, EffectHarm.INSTANCE);
        parts[0] = MethodProjectile.INSTANCE;
        Spell spell = new Spell(parts);
        int half = spell.getCost() / 2;
        ItemStack book = id("ars_nouveau:archmage_spell_book").stack();
        book.set(DataComponentRegistry.SPELL_CASTER.get(), new SpellCaster().setSpell(spell));
        use(pos, book);
        SourceJarTile jar = sourceJar(at.offset(-3, 0, 4), 5000);

        List<Integer> shots = pulse(pos, () -> {});
        check(shots.size() == 2 && shots.get(1) - shots.get(0) == 11, "one pulse fired at ticks " + shots + ", wanted two shots 11 ticks apart");
        check(5000 - jar.getSource() == 2 * half, "two shots took " + (5000 - jar.getSource()) + " Source, wanted " + 2 * half + ", half of " + spell.getCost() + " each");

        jar.setSource(2 * half - 1);
        shots = pulse(pos, () -> {});
        check(shots.size() == 1 && jar.getSource() == half - 1, "Source for one shot fired " + shots.size() + " and left " + jar.getSource());
        shots = pulse(pos, () -> {});
        check(shots.isEmpty() && jar.getSource() == half - 1, "too little Source fired " + shots.size() + " and left " + jar.getSource());

        jar.setSource(5000);
        shots = pulse(pos, () -> reload(pos));
        check(shots.size() == 2, "a reload after the first shot left " + shots.size() + " shots");

        // With a Source Focus inside the aura pays.
        ItemStack focus = new ItemStack(ATRegistry.SOURCE_FOCUS_NOVICE.get());
        use(pos, focus);
        check(focus.isEmpty(), "the turret took no Source Focus");
        reload(pos);
        jar.setSource(5000);
        setAura(200, 0);
        float[] last = {aura(0, 0).getVis(), 0};
        put(pos.below(), Blocks.REDSTONE_BLOCK);
        shots = new ArrayList<>();
        for (int i = 0; i < 30; i++) {
            shots.addAll(shots(1, () -> {}));
            float vis = aura(0, 0).getVis();
            if (last[0] - vis > 0.8f) last[1] += last[0] - vis;
            last[0] = vis;
        }
        put(pos.below(), Blocks.AIR);
        float wanted = 2 * Math.max(1, spell.getCost() / 2f / 25);
        check(jar.getSource() == 5000 && Math.abs(last[1] - wanted) < 0.3f,
                "two shots with a focus took " + (5000 - jar.getSource()) + " Source and " + last[1] + " Vis, wanted " + wanted + " Vis");
        setAura(0, 0);
        shots = pulse(pos, () -> {});
        check(shots.size() == 2 && 5000 - jar.getSource() == 2 * half, "with no Vis in the air " + shots.size() + " shots took " + (5000 - jar.getSource()) + " Source");

        mine(pos, id("minecraft:iron_pickaxe").stack());
        List<ItemStack> drops = dropsNear(pos, 2);
        check(drops.size() == 2 && drops.stream().anyMatch(s -> s.is(ATRegistry.SOURCE_FOCUS_NOVICE.get())), "the broken turret gave " + drops);
    }

    private void sourcebloom() {
        BlockPos node = at.offset(0, 2, -4), manipulator = node.above(), near = at.offset(0, 0, -1), far = at.offset(3, 0, 7);
        NodeGenerator.createNodeAt(level, node, NodeType.NORMAL, null, AspectList.of(new AspectInstance(aspect("aer"), 50)));
        put(manipulator, id("thaumaturgicbases:node_manipulator").block());
        ItemStack focus = BasesCompat.sourcebloomFocus();
        use(manipulator, focus);
        check(focus.isEmpty(), "the manipulator took no Sourcebloom focus");
        tick(41);
        check(!level.getBlockEntity(node).getPersistentData().getBoolean(SourcebloomNodes.MARK), "the node changed at once");
        // Ten minutes of work, joined for the last seconds.
        BlockEntity worker = be(manipulator);
        CompoundTag saved = worker.saveWithFullMetadata(level.registryAccess());
        if (!check(saved.getInt("work_time") > 0, "the manipulator does no work: " + saved)) return;
        saved.putInt("work_time", 11980);
        var state = level.getBlockState(manipulator);
        level.removeBlockEntity(manipulator);
        level.setBlockEntity(BlockEntity.loadStatic(manipulator, state, saved, level.registryAccess()));
        tick(61);
        reload(node);
        check(level.getBlockEntity(node).getPersistentData().getBoolean(SourcebloomNodes.MARK), "the focus finished and the node is no Sourcebloom node");

        put(near, ATRegistry.AURELIAN_SOURCELINK.get());
        put(far, ATRegistry.AURELIAN_SOURCELINK.get());
        AurelianSourcelinkBlockEntity close = be(near), away = be(far);
        until(40, () -> {
            setAura(500, 0);
            return false;
        });
        check(close.getSource() == 80 && away.getSource() == 40,
                "beside a Sourcebloom node a link made " + close.getSource() + " Source in two seconds and one 11 blocks off " + away.getSource() + ", wanted 80 and 40");
    }

    // --- Tainted ---

    private int count(BlockPos middle, Block block) {
        int n = 0;
        for (BlockPos p : BlockPos.betweenClosed(middle.offset(-5, -5, -5), middle.offset(5, 5, 5))) if (level.getBlockState(p).is(block)) n++;
        return n;
    }

    private void umbral() {
        BlockPos pos = at.offset(-5, 0, -5);
        Block taint = TTBlocks.TAINT_ROCK.get();
        GameRules.IntegerValue randomTicks = level.getGameRules().getRule(GameRules.RULE_RANDOMTICKING);
        int speed = randomTicks.get();
        // Taint far from its source withers by itself, which would spoil the count.
        randomTicks.set(0, server);
        try {
            for (int x = -5; x <= 5; x++) for (int z = -5; z <= 5; z++) for (int y = 1; y <= 2; y++) put(pos.offset(x, -y, z), taint);
            put(pos, id("ars_thaumaturgia:umbral_sourcelink").block());
            SourcelinkTile link = be(pos);
            int before = count(pos, taint);
            tick(200);
            int eaten = before - count(pos, taint);
            log("umbral sourcelink ate {} taint blocks in ten seconds", eaten);
            check(eaten >= 4 && eaten <= 10, "ate " + eaten + " taint blocks in ten seconds, at most one a second");
            check(link.getSource() == 40 * eaten, eaten + " taint blocks made " + link.getSource() + " Source, wanted 40 each");
            for (int i = -5; i <= 5; i++) check(level.getBlockState(pos.offset(5, -1, i)).is(taint), "it ate taint five blocks away");
            link = reload(pos);
            check(link.getSource() == 40 * eaten, "a reload left " + link.getSource() + " Source");

            int max = link.getMaxSource();
            link.setSource(max - 40);
            before = count(pos, taint);
            tick(200);
            check(link.getSource() == max && before - count(pos, taint) == 1, "with room for one block it ate " + (before - count(pos, taint)) + " and holds " + link.getSource() + " of " + max);
            link.setSource(max - 39);
            before = count(pos, taint);
            tick(100);
            check(before == count(pos, taint) && link.getSource() == max - 39, "a full link still ate taint");
            link.setSource(0);
            mine(pos, id("minecraft:iron_pickaxe").stack());
            tick(60);
            check(before == count(pos, taint), "a broken link still ate taint");
        } finally {
            randomTicks.set(speed, server);
        }
    }

    // --- Exploration ---

    private void urns() {
        BlockPos pos = at.offset(-4, 0, 0);
        put(pos, BlockRegistry.VOLCANIC_BLOCK.get());
        SourcelinkTile link = be(pos);
        List<FluidTank> tanks = new ArrayList<>();
        for (int[] p : new int[][] {{1, 0}, {-1, 0}, {0, 1}, {0, -1}, {2, 2}, {-2, -2}}) {
            BlockPos urn = pos.offset(p[0], 0, p[1]);
            put(urn, id("thaumaturgicexploration:everburn_urn").block());
            tanks.add((FluidTank) level.getCapability(Capabilities.FluidHandler.BLOCK, urn, Direction.UP));
        }
        int[][] rounds = {{100, 100, 100, 100, 100, 100, 200}, {80, 0, 0, 40, 0, 39, 100}, {0, 0, 0, 0, 0, 0, 0}};
        for (int[] round : rounds) {
            int[] start = {0};
            turn(pos, 100, () -> {
                // An empty aura, so the urns make nothing in this tick.
                setAura(0, 0);
                for (int i = 0; i < 6; i++) tanks.get(i).setFluid(round[i] == 0 ? FluidStack.EMPTY : new FluidStack(Fluids.LAVA, round[i]));
                start[0] = link.getSource();
            });
            int lava = -tanks.stream().mapToInt(FluidTank::getFluidAmount).sum();
            for (int i = 0; i < 6; i++) lava += round[i];
            int made = link.getSource() - start[0];
            check(made == round[6] && lava == made / 50 * 40, "urns with " + Arrays.toString(Arrays.copyOf(round, 6)) + " mB gave " + made + " Source for " + lava + " mB, wanted " + round[6]);
        }
    }

    // --- Tinkerer ---

    private void soulSiphon() {
        BlockPos chestPos = at.offset(-3, 0, 0), pos = chestPos.above();
        put(chestPos, Blocks.CHEST);
        put(pos, BlockRegistry.MOB_JAR.get());
        SourceJarTile jar = sourceJar(chestPos.offset(0, 0, -4), 1000);
        MobJarTile mob = be(pos);
        mob.setEntityData(new Cow(EntityType.COW, level));
        Container chest = be(chestPos);
        turn(pos, 600, () -> check(jar.getSource() == 1000, "it took " + (1000 - jar.getSource()) + " Source before its turn"));
        check(jar.getSource() == 800, "one turn took " + (1000 - jar.getSource()) + " Source, wanted 200");
        ItemStack got = chest.getItem(0);
        check(got.getCount() == 1 && soul(got.getItem()), "the chest below got " + got);

        // The chest is full on the next turn, half a minute later.
        for (int i = 0; i < chest.getContainerSize(); i++) chest.setItem(i, new ItemStack(Items.DIRT, 64));
        mob = reload(pos);
        check(mob.getEntity() instanceof Cow, "a reload lost the cow");
        turn(pos, 600, () -> {});
        check(jar.getSource() == 600, "the second turn took " + (800 - jar.getSource()) + " Source, wanted 200");
        List<ItemStack> drops = dropsNear(pos, 3);
        check(drops.size() == 1 && soul(drops.getFirst().getItem()), "with a full chest it dropped " + drops);

        jar.setSource(199);
        chest.clearContent();
        turn(pos, 600, () -> {});
        check(jar.getSource() == 199 && chest.isEmpty() && dropsNear(pos, 3).size() == 1, "199 Source still paid for a turn");
    }

    private static boolean soul(Item item) {
        var id = BuiltInRegistries.ITEM.getKey(item);
        return id.getNamespace().equals("thaumaturgictinkerer") && id.getPath().startsWith("soul_aspect_");
    }
}
