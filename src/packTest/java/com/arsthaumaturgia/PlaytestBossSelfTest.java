package com.arsthaumaturgia;

import com.arsthaumaturgia.boss.ATBoss;
import com.arsthaumaturgia.boss.golem.FourArmedGolem;
import com.arsthaumaturgia.boss.golem.GolemPart;
import com.arsthaumaturgia.boss.loom.LoomPart;
import com.arsthaumaturgia.boss.loom.WalkingLoom;
import com.fundamentum.boss.Bosses;
import com.hollingsworth.arsnouveau.api.perk.PerkAttributes;
import com.hollingsworth.arsnouveau.common.network.PacketDispelFamiliars;
import com.hollingsworth.arsnouveau.common.network.PacketSummonFamiliar;
import com.hollingsworth.arsnouveau.setup.registry.ItemsRegistry;
import com.leclowndu93150.thaumaturge.api.capability.PlayerResearchAccess;
import com.leclowndu93150.thaumaturge.api.research.IResearchEntry;
import com.leclowndu93150.thaumaturge.api.research.KnowledgeReward;
import com.leclowndu93150.thaumaturge.api.capability.KnowledgeType;
import com.leclowndu93150.thaumaturge.api.research.scan.ScanTarget;
import com.leclowndu93150.thaumaturge.api.research.scan.ScanningManager;
import com.leclowndu93150.thaumaturge.content.research.ResearchManager;
import com.leclowndu93150.thaumaturge.content.research.note.ResearchNoteData;
import com.mojang.brigadier.arguments.StringArgumentType;
import com.mojang.brigadier.builder.LiteralArgumentBuilder;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.commands.arguments.ResourceLocationArgument;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.Mth;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.Vec3;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.tick.ServerTickEvent;

import java.util.HashSet;
import java.util.List;
import java.util.Set;

/**
 * Test-only commands for tools/playtest/bosses.json (never in the jar): study a chapter the way the book does, step up to the part
 * of a boss that can be hit, and keep swinging the held weapon at it until the fight is over.
 * The playtestJar task also builds this class into the helper mod, so it uses no other class of this folder.
 */
@EventBusSubscriber(modid = ArsThaumaturgia.MODID)
public final class PlaytestBossSelfTest {
    private static final Set<String> SAW = new HashSet<>();
    private static ATBoss boss;
    private static CompoundTag before = new CompoundTag();
    private static boolean fighting;
    private static float lastHealth;
    private static int swings;

    private PlaytestBossSelfTest() {}

    private interface Step {
        int run(ServerPlayer player, ResourceLocation id);
    }

    private static int run(CommandSourceStack source, ResourceLocation id, Step step) {
        List<ServerPlayer> all = source.getServer().getPlayerList().getPlayers();
        return all.isEmpty() ? 0 : step.run(all.getFirst(), id);
    }

    private static LiteralArgumentBuilder<CommandSourceStack> on(String name, Step step) {
        return Commands.literal(name).then(Commands.argument("id", ResourceLocationArgument.id())
                .executes(c -> run(c.getSource(), ResourceLocationArgument.getId(c, "id"), step)));
    }

    private static LiteralArgumentBuilder<CommandSourceStack> just(String name, Step step) {
        return Commands.literal(name).executes(c -> run(c.getSource(), null, step));
    }

    private static int yes(boolean ok) {
        return ok ? 1 : 0;
    }

    @SubscribeEvent
    public static void onCommands(net.neoforged.neoforge.event.RegisterCommandsEvent event) {
        event.getDispatcher().register(Commands.literal("atboss").requires(s -> s.hasPermission(2))
                .then(just("scan", (p, id) -> {
                    ScanningManager.scan(p, ScanTarget.stack(new ItemStack(ItemsRegistry.SOURCE_GEM.get())));
                    return 1;
                }))
                .then(on("knows", (p, id) -> yes(PlayerResearchAccess.of(p).hasCompleted(id))))
                .then(on("parents", PlaytestBossSelfTest::parents))
                .then(on("open", (p, id) -> yes(ResearchManager.unlockRequested(p, id))))
                .then(on("theory", PlaytestBossSelfTest::theory))
                .then(on("study", (p, id) -> {
                    int stages = 0;
                    while (stages < 9 && !PlayerResearchAccess.of(p).hasCompleted(id) && ResearchManager.advanceStage(p, id)) stages++;
                    return stages;
                }))
                .then(just("bigmana", (p, id) -> {
                    p.getAttribute(PerkAttributes.MAX_MANA).setBaseValue(3000);
                    return 1;
                }))
                .then(on("call", (p, id) -> {
                    new PacketSummonFamiliar(id).onServerReceived(p.server, p);
                    return 1;
                }))
                .then(just("dismiss", (p, id) -> {
                    new PacketDispelFamiliars().onServerReceived(p.server, p);
                    return 1;
                }))
                .then(just("find", (p, id) -> yes(find(p))))
                .then(just("aim", (p, id) -> yes(boss != null && boss.isAlive() && stepUp(p) != null)))
                .then(just("look", (p, id) -> yes(boss != null && boss.isAlive() && look(p))))
                .then(just("settled", (p, id) -> yes(boss != null && apart() < 6 && seenAt.distanceTo(boss.position()) < 0.3)))
                .then(just("before", (p, id) -> {
                    before = state();
                    return 1;
                }))
                .then(just("wounded", (p, id) -> yes(!before.equals(state()))))
                .then(just("fight", (p, id) -> {
                    fighting = boss != null;
                    lastHealth = p.getHealth();
                    return yes(fighting);
                }))
                .then(just("stop", (p, id) -> {
                    fighting = false;
                    return 1;
                }))
                .then(Commands.literal("saw").then(Commands.argument("what", StringArgumentType.word())
                        .executes(c -> yes(SAW.contains(StringArgumentType.getString(c, "what")))))));
    }

    // --- research ---

    private static IResearchEntry entry(ServerPlayer player, ResourceLocation id) {
        return player.registryAccess().registryOrThrow(IResearchEntry.REGISTRY_KEY).getOptional(id)
                .orElseThrow(() -> new IllegalArgumentException("no chapter " + id));
    }

    /** Knows the Thaumaturge chapters a chapter of ours stands on. Ours are left to be studied. */
    private static int parents(ServerPlayer player, ResourceLocation id) {
        int learned = 0;
        for (var link : entry(player, id).parents()) {
            ResourceLocation parent = link.id();
            if (parent.getNamespace().equals(ArsThaumaturgia.MODID) || PlayerResearchAccess.of(player).hasCompleted(parent)) continue;
            ResearchManager.complete(player, parent);
            learned++;
        }
        return learned;
    }

    /** Finishes exactly the research notes the chapter asks for: one for each kind of theory. */
    private static int theory(ServerPlayer player, ResourceLocation id) {
        int notes = 0;
        for (var stage : entry(player, id).stages()) for (KnowledgeReward need : stage.requiredKnowledge()) {
            if (need.type() == KnowledgeType.THEORY) PlayerResearchAccess.of(player).learn(ResearchNoteData.learnKey(id, notes++));
            else ResearchManager.gainKnowledge(player, need.type(), need.category(), need.amount() * need.type().progression());
        }
        return notes;
    }

    // --- the fight ---

    private static boolean find(ServerPlayer player) {
        boss = null;
        fighting = false;
        swings = 0;
        SAW.clear();
        for (Entity e : player.serverLevel().getAllEntities()) if (e instanceof ATBoss b && b.isAlive()) boss = b;
        before = state();
        return boss != null;
    }

    private static CompoundTag state() {
        CompoundTag all = new CompoundTag();
        if (boss == null) return all;
        CompoundTag tag = boss.saveWithoutId(new CompoundTag());
        for (String key : List.of("Health", "Crystals", "CutThreads", "Threads")) if (tag.contains(key)) all.put(key, tag.get(key).copy());
        if (boss instanceof WalkingLoom loom) all.putInt("cut", loom.cutThreads());
        return all;
    }

    /** What is worth hitting now: a whole crystal, an uncut thread, a hand that draws, the jar of a kneeling golem, else the boss. */
    private static Entity target() {
        var parts = boss.getParts();
        if (parts == null) return boss;
        Entity body = boss;
        for (Entity part : parts) {
            if (part instanceof LoomPart loom && loom.thread == LoomPart.BODY || part instanceof GolemPart golem && golem.hand == GolemPart.BODY) {
                body = part;
                continue;
            }
            if (!part.isPickable()) continue;
            if (part instanceof GolemPart hand) {
                FourArmedGolem golem = (FourArmedGolem) boss;
                if (hand.isJar() ? !golem.isKneeling() : !golem.isDrawing() || golem.isStruck(hand.hand)) continue;
            }
            return part;
        }
        return body;
    }

    /** Puts the player within reach of the target, on the side away from the middle of the boss, looking at it. */
    private static Entity stepUp(ServerPlayer player) {
        Entity target = target();
        Vec3 middle = target.getBoundingBox().getCenter();
        Vec3 out = middle.subtract(boss.position()).multiply(1, 0, 1);
        if (out.lengthSqr() < 0.04) out = player.position().subtract(boss.position()).multiply(1, 0, 1);
        if (out.lengthSqr() < 0.04) out = new Vec3(0, 0, 1);
        Vec3 stand = middle.add(out.normalize().scale(target.getBbWidth() / 2 + 1.7));
        double y = boss.getY();
        Vec3 look = middle.subtract(stand.x, y + player.getEyeHeight(), stand.z);
        float yaw = (float) (Mth.atan2(look.z, look.x) * Mth.RAD_TO_DEG) - 90;
        float pitch = (float) -(Mth.atan2(look.y, look.horizontalDistance()) * Mth.RAD_TO_DEG);
        player.teleportTo(player.serverLevel(), stand.x, y, stand.z, yaw, pitch);
        return target;
    }

    /**
     * Says what each click landed on, on both sides. A click only on the client was thrown away by the server, so this also says
     * where the server has that same box.
     */
    @SubscribeEvent(priority = net.neoforged.bus.api.EventPriority.LOWEST, receiveCanceled = true)
    public static void onAttack(net.neoforged.neoforge.event.entity.player.AttackEntityEvent event) {
        if (boss == null || fighting) return;
        var player = event.getEntity();
        Entity hit = event.getTarget();
        String where = "";
        Entity[] ours = boss.getParts();
        if (ours != null && hit instanceof LoomPart part) {
            Entity[] theirs = part.getParent().getParts();
            for (int i = 0; i < theirs.length; i++) if (theirs[i] == hit) {
                where = String.format(" box %d at %s, server box id %d at %s, turned %.1f, server turned %.1f, body %s, server body %s", i, hit.position(),
                        ours[i].getId(), ours[i].position(), part.getParent().yBodyRot, boss.yBodyRot, part.getParent().position(), boss.position());
            }
            where += " thread " + part.thread;
        }
        ArsThaumaturgia.LOGGER.info("PLAYTEST {} click on {} id {}{}, player {} reach {} strength {} cancelled {} safe {} {}",
                player.level().isClientSide ? "client" : "server", hit.getClass().getSimpleName(), hit.getId(), where, player.position(),
                Math.sqrt(hit.getBoundingBox().distanceToSqr(player.getEyePosition())), player.getAttackStrengthScale(0.5F), event.isCanceled(),
                boss.invulnerableTime, state());
    }

    // Where the client last had the boss. It trails the server by a few ticks, like every mob.
    private static volatile float seenTurned;
    private static volatile Vec3 seenAt = Vec3.ZERO;

    @SubscribeEvent
    public static void onClientBoss(net.neoforged.neoforge.event.tick.EntityTickEvent.Post event) {
        if (!(event.getEntity() instanceof ATBoss seen) || !seen.level().isClientSide) return;
        seenTurned = seen.yBodyRot;
        seenAt = seen.position();
    }

    private static float apart() {
        return Mth.degreesDifferenceAbs(seenTurned, boss.yBodyRot);
    }

    /** Turns the player to the nearest box without a step, so the boss has no reason to turn after them. */
    private static boolean look(ServerPlayer player) {
        Vec3 eye = player.getEyePosition();
        Entity nearest = null;
        for (Entity part : boss.getParts()) {
            if (part.isPickable() && (nearest == null || part.getBoundingBox().distanceToSqr(eye) < nearest.getBoundingBox().distanceToSqr(eye))) nearest = part;
        }
        if (nearest == null) return false;
        Vec3 to = nearest.getBoundingBox().getCenter().subtract(eye);
        player.teleportTo(player.serverLevel(), player.getX(), player.getY(), player.getZ(), (float) (Mth.atan2(to.z, to.x) * Mth.RAD_TO_DEG) - 90,
                (float) -(Mth.atan2(to.y, to.horizontalDistance()) * Mth.RAD_TO_DEG));
        return true;
    }

    @SubscribeEvent
    public static void onTick(ServerTickEvent.Post event) {
        if (boss == null) return;
        List<ServerPlayer> all = event.getServer().getPlayerList().getPlayers();
        if (all.isEmpty()) return;
        ServerPlayer player = all.getFirst();
        if (boss.isDeadOrDying()) {
            SAW.add("dead");
            ArsThaumaturgia.LOGGER.info("PLAYTEST {} fell after {} swings, saw {}", boss.getType(), swings, SAW);
            fighting = false;
            boss = null;
            return;
        }
        watch(player);
        if (!fighting || !player.isAlive() || player.getAttackStrengthScale(0) < 1 || boss.invulnerableTime > 10) return;
        Entity target = stepUp(player);
        player.attack(target);
        player.swing(InteractionHand.MAIN_HAND, true);
        swings++;
        if (swings % 40 == 0) ArsThaumaturgia.LOGGER.info("PLAYTEST {} at {} after {} swings, saw {}", boss.getType(), boss.getHealth(), swings, SAW);
    }

    private static void watch(ServerPlayer player) {
        if (player.getHealth() < lastHealth) SAW.add("hurt");
        lastHealth = player.getHealth();
        if (boss instanceof WalkingLoom loom) {
            if (loom.cutThreads() == WalkingLoom.THREADS) SAW.add("open");
            SAW.add(loom.act().name().toLowerCase());
        } else if (boss instanceof FourArmedGolem golem) {
            if (golem.isKneeling()) SAW.add("open");
        } else if (boss.tickCount % 5 == 0 && boss.saveWithoutId(new CompoundTag()).getInt("JawsOpen") > 0) {
            SAW.add("open");
        }
        var bar = Bosses.get(boss);
        if (bar != null && bar.phase() != null) SAW.add("phase_" + bar.phase());
    }
}
