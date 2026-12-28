package com.arsthaumaturgia;

import com.arsthaumaturgia.boss.golem.FourArmedGolem;
import com.arsthaumaturgia.boss.golem.FourArmedGolemContent;
import com.arsthaumaturgia.boss.serpent.RootSerpent;
import com.hollingsworth.arsnouveau.api.registry.RitualRegistry;
import com.hollingsworth.arsnouveau.common.block.tile.RitualBrazierTile;
import com.hollingsworth.arsnouveau.setup.registry.BlockRegistry;
import com.leclowndu93150.thaumaturge.api.aspect.IAspect;
import com.leclowndu93150.thaumaturge.api.aspect.TTAspects;
import com.leclowndu93150.thaumaturge.api.capability.PlayerResearchAccess;
import com.leclowndu93150.thaumaturge.api.essentia.EssentiaCrystalAccess;
import com.leclowndu93150.thaumaturge.content.research.ResearchManager;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.Difficulty;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.LeverBlock;
import net.minecraft.world.level.block.ObserverBlock;
import net.minecraft.world.level.block.RepeaterBlock;
import net.minecraft.world.level.block.state.properties.AttachFace;
import net.minecraft.world.phys.AABB;

import java.util.List;

/** Redstone starts a ritual only for a brazier whose last user has finished the chapter. */
final class BrazierResearchSelfTest extends StageSelfTest {
    private static final ResourceLocation FLUX = ArsThaumaturgia.id("ritual_flux_cleansing"), FLUX_CHAPTER = ArsThaumaturgia.id("flux_cleansing");
    private static final ResourceLocation WILDEN = ResourceLocation.parse("ars_nouveau:ritual_wilden_summon"), AWAKENING = ResourceLocation.parse("ars_nouveau:ritual_awakening");
    private static final ResourceLocation SERPENT = ArsThaumaturgia.id("archwood_serpent"), GOLEM = ArsThaumaturgia.id("runebound_golem");

    private BrazierResearchSelfTest(ServerLevel level, List<String> failures) throws ReflectiveOperationException {
        super(level, failures, "Brazier research");
    }

    static void run(ServerLevel level, List<String> failures) throws ReflectiveOperationException {
        Difficulty before = level.getDifficulty();
        // Peaceful holds the serpent back.
        level.getServer().setDifficulty(Difficulty.NORMAL, true);
        try {
            new BrazierResearchSelfTest(level, failures).play();
        } finally {
            level.getServer().setDifficulty(before, true);
        }
    }

    @Override
    void scenes() {
        scene("lever", () -> signal(this::lever));
        scene("repeater", () -> signal(this::repeater));
        scene("observer", () -> signal(this::observer));
        scene("nobody used it", this::unused);
        scene("the last user counts", this::lastUser);
        scene("after a reload", this::reload);
        scene("the serpent's call", this::serpent);
        scene("the golem body", this::golem);
        scene("a golem body set down later", this::golemLater);
    }

    private RitualBrazierTile tile() {
        return (RitualBrazierTile) level.getBlockEntity(base);
    }

    private boolean runs() {
        return tile() != null && tile().ritual != null && tile().ritual.isRunning();
    }

    private static void forget(ServerPlayer player, ResourceLocation chapter) {
        PlayerResearchAccess.of(player).forget(chapter);
    }

    private static void finish(ServerPlayer player, ResourceLocation chapter) {
        ResearchManager.complete(player, chapter);
    }

    /** The tablet goes in by hand, so this player is the last user. */
    private void load(ServerPlayer player, ResourceLocation ritual) {
        put(base, BlockRegistry.RITUAL_BLOCK.get().defaultBlockState());
        useOn(player, base, new ItemStack(RitualRegistry.getRitualItemMap().get(ritual)));
        check(tile().ritual != null && ritual.equals(tile().ritual.getRegistryName()), "the tablet did not go in");
    }

    private void pulse() {
        put(base.west(), Blocks.AIR.defaultBlockState());
        advance(2);
        put(base.west(), Blocks.REDSTONE_BLOCK.defaultBlockState());
        advance(2);
    }

    // --- signals ---

    private void signal(Runnable send) {
        ServerPlayer player = login("at_signal");
        load(player, FLUX);
        forget(player, FLUX_CHAPTER);
        send.run();
        check(!runs() && tile().ritual != null, "it started without the chapter, or lost the tablet");
        finish(player, FLUX_CHAPTER);
        send.run();
        check(runs(), "it did not start with the chapter");
    }

    private void lever() {
        BlockPos at = base.north();
        put(at, Blocks.AIR.defaultBlockState());
        put(at, Blocks.LEVER.defaultBlockState().setValue(LeverBlock.FACE, AttachFace.FLOOR));
        useOn(online.getFirst(), at, ItemStack.EMPTY);
        check(level.getBlockState(at).getValue(LeverBlock.POWERED) && level.hasNeighborSignal(base), "the lever gives no signal");
        advance(2);
    }

    private void repeater() {
        BlockPos at = base.north();
        put(at.north(), Blocks.AIR.defaultBlockState());
        put(at, Blocks.REPEATER.defaultBlockState().setValue(RepeaterBlock.FACING, Direction.NORTH));
        advance(6);
        check(!level.hasNeighborSignal(base), "the repeater is on too early");
        put(at.north(), Blocks.REDSTONE_BLOCK.defaultBlockState());
        check(until(10, () -> level.hasNeighborSignal(base)), "the repeater gives no signal");
        advance(2);
    }

    private void observer() {
        BlockPos at = base.north();
        put(at, Blocks.OBSERVER.defaultBlockState().setValue(ObserverBlock.FACING, Direction.NORTH));
        advance(6);
        put(at.north(), level.getBlockState(at.north()).isAir() ? Blocks.STONE.defaultBlockState() : Blocks.AIR.defaultBlockState());
        check(until(10, () -> level.hasNeighborSignal(base)), "the observer gives no signal");
        advance(6);
    }

    // --- whose research ---

    private void unused() {
        ServerPlayer player = login("at_unused");
        put(base, BlockRegistry.RITUAL_BLOCK.get().defaultBlockState());
        tile().setRitual(FLUX);
        pulse();
        check(!runs(), "a brazier nobody used started a ritual that has a chapter");
        useOn(player, base, ItemStack.EMPTY);
        check(runs(), "it did not start by hand");
        // One use is enough from then on.
        tile().setRitual(FLUX);
        pulse();
        check(runs(), "redstone did not start it after a player used it");
        put(base, Blocks.AIR.defaultBlockState());
        put(base, BlockRegistry.RITUAL_BLOCK.get().defaultBlockState());
        tile().setRitual(ResourceLocation.parse("ars_nouveau:ritual_moonfall"));
        pulse();
        check(runs(), "a ritual of Ars Nouveau now waits for a user");
        // Placing it counts as well.
        put(base, Blocks.AIR.defaultBlockState());
        stand(player, base.offset(0, 0, 3));
        useOn(player, base.below(), new ItemStack(BlockRegistry.RITUAL_BLOCK.get()));
        if (!check(tile() != null, "the brazier was not placed")) return;
        tile().setRitual(FLUX);
        pulse();
        check(runs(), "the player who placed it does not count");
    }

    private void lastUser() {
        ServerPlayer knows = login("at_knows"), not = login("at_knows_not");
        forget(not, FLUX_CHAPTER);
        load(knows, FLUX);
        useOn(not, base, ItemStack.EMPTY);
        check(!runs(), "it started by hand without the chapter");
        pulse();
        check(!runs(), "a player who stood by counted instead of the last user");
        useOn(knows, base, new ItemStack(Blocks.STONE));
        pulse();
        check(runs(), "the new last user did not count");
    }

    private void reload() {
        for (boolean knows : new boolean[]{false, true}) {
            ServerPlayer player = login("at_reload_" + knows);
            if (!knows) forget(player, FLUX_CHAPTER);
            load(player, FLUX);
            CompoundTag saved = tile().saveWithFullMetadata(level.registryAccess());
            restore(saved);
            pulse();
            check(runs() == knows, "online, chapter finished " + knows + ", started " + runs());
            // Saved again once the player is gone, so only what the brazier kept can answer.
            restore(saved);
            logout(player);
            pulse();
            check(runs() == knows, "offline, chapter finished " + knows + ", started " + runs());
        }
    }

    private void restore(CompoundTag saved) {
        put(base.west(), Blocks.AIR.defaultBlockState());
        put(base, Blocks.AIR.defaultBlockState());
        put(base, BlockRegistry.RITUAL_BLOCK.get().defaultBlockState());
        tile().loadWithComponents(saved, level.registryAccess());
        check(tile().ritual != null && !runs(), "the saved brazier came back without its waiting tablet");
    }

    // --- bosses ---

    private boolean near(Class<? extends Entity> type) {
        return !level.getEntitiesOfClass(type, new AABB(base).inflate(24)).isEmpty();
    }

    private void serpent() {
        ServerPlayer player = login("at_serpent_call");
        player.setInvulnerable(true);
        load(player, WILDEN);
        for (var aspect : List.of(TTAspects.IGNIS, TTAspects.AQUA, TTAspects.TERRA, TTAspects.AER)) {
            useOn(player, base, EssentiaCrystalAccess.create(level.registryAccess().lookupOrThrow(IAspect.REGISTRY_KEY).getOrThrow(aspect), 1));
        }
        forget(player, SERPENT);
        pulse();
        check(!runs() && tile().ritual.getConsumedItems().size() == 4, "the call started without the chapter, or lost its crystals");
        finish(player, SERPENT);
        pulse();
        check(runs(), "the call did not start with the chapter");
        // The signal pauses a running ritual.
        put(base.west(), Blocks.AIR.defaultBlockState());
        check(until(400, () -> near(RootSerpent.class)), "no serpent came");
    }

    private void golem() {
        ServerPlayer player = login("at_golem_call");
        player.setInvulnerable(true);
        put(base.north(), FourArmedGolemContent.EMPTY_GOLEM_BODY.get().defaultBlockState());
        load(player, AWAKENING);
        forget(player, GOLEM);
        useOn(player, base, ItemStack.EMPTY);
        check(!runs(), "a hand started it without the chapter");
        pulse();
        check(!runs(), "redstone started it without the chapter");
        finish(player, GOLEM);
        pulse();
        check(runs(), "it did not start with the chapter");
        put(base.west(), Blocks.AIR.defaultBlockState());
        check(until(400, () -> near(FourArmedGolem.class)), "the golem did not wake");
    }

    private void golemLater() {
        ServerPlayer player = login("at_golem_late");
        player.setInvulnerable(true);
        load(player, AWAKENING);
        forget(player, GOLEM);
        pulse();
        check(runs(), "the ritual alone now has a chapter");
        put(base.west(), Blocks.AIR.defaultBlockState());
        put(base.north(), FourArmedGolemContent.EMPTY_GOLEM_BODY.get().defaultBlockState());
        advance(300);
        check(!near(FourArmedGolem.class), "a body set down later woke without the chapter");
        finish(player, GOLEM);
        check(until(100, () -> near(FourArmedGolem.class)), "the body did not wake once the chapter was finished");
    }
}
