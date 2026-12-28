package com.arsthaumaturgia;

import com.arsthaumaturgia.critter.EssentiaCourierBehavior;
import com.arsthaumaturgia.critter.RitualSealBehavior;
import com.arsthaumaturgia.critter.SourceFerrySealBehavior;
import com.arsthaumaturgia.critter.SpilledSource;
import com.arsthaumaturgia.critter.WixieCrucibleCapBlockEntity;
import com.arsthaumaturgia.registry.ATCritters;
import com.arsthaumaturgia.registry.ATRegistry;
import com.hollingsworth.arsnouveau.api.registry.FamiliarRegistry;
import com.hollingsworth.arsnouveau.api.registry.RitualRegistry;
import com.hollingsworth.arsnouveau.api.registry.SpellCasterRegistry;
import com.hollingsworth.arsnouveau.api.source.ISourceCap;
import com.hollingsworth.arsnouveau.api.spell.Spell;
import com.hollingsworth.arsnouveau.api.spell.SpellCaster;
import com.hollingsworth.arsnouveau.common.block.tile.MobJarTile;
import com.hollingsworth.arsnouveau.common.block.tile.RitualBrazierTile;
import com.hollingsworth.arsnouveau.common.entity.EntityWixie;
import com.hollingsworth.arsnouveau.common.entity.Starbuncle;
import com.hollingsworth.arsnouveau.common.network.PacketSummonFamiliar;
import com.hollingsworth.arsnouveau.common.spell.effect.EffectIgnite;
import com.hollingsworth.arsnouveau.common.spell.method.MethodSelf;
import com.hollingsworth.arsnouveau.setup.registry.BlockRegistry;
import com.hollingsworth.arsnouveau.setup.registry.CapabilityRegistry;
import com.hollingsworth.arsnouveau.setup.registry.DataComponentRegistry;
import com.hollingsworth.arsnouveau.setup.registry.ItemsRegistry;
import com.hollingsworth.arsnouveau.setup.registry.ModEntities;
import com.leclowndu93150.thaumaturge.api.aspect.AspectInstance;
import com.leclowndu93150.thaumaturge.api.aspect.IAspect;
import com.leclowndu93150.thaumaturge.api.aspect.TTAspects;
import com.leclowndu93150.thaumaturge.api.aura.AuraHelper;
import com.leclowndu93150.thaumaturge.api.essentia.IEssentiaStorage;
import com.leclowndu93150.thaumaturge.api.golems.parts.GolemAddon;
import com.leclowndu93150.thaumaturge.api.golems.parts.GolemMaterial;
import com.leclowndu93150.thaumaturge.api.golems.seals.SealPos;
import com.leclowndu93150.thaumaturge.api.golems.seals.SealType;
import com.leclowndu93150.thaumaturge.content.golem.GolemProperties;
import com.leclowndu93150.thaumaturge.content.golem.EntityThaumaturgeGolem;
import com.leclowndu93150.thaumaturge.content.golem.seals.SealEntity;
import com.leclowndu93150.thaumaturge.content.golem.seals.SealHandler;
import com.leclowndu93150.thaumaturge.content.golem.tasks.TaskBoard;
import com.leclowndu93150.thaumaturge.registry.TTAttachments;
import com.leclowndu93150.thaumaturge.registry.TTBlocks;
import com.leclowndu93150.thaumaturge.registry.TTDataComponents;
import com.leclowndu93150.thaumaturge.registry.TTEntities;
import com.leclowndu93150.thaumaturge.registry.TTItems;
import com.leclowndu93150.thaumaturge.registry.TTRecipeTypes;
import com.mojang.authlib.GameProfile;
import io.netty.channel.embedded.EmbeddedChannel;
import net.minecraft.Util;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.Holder;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.NbtOps;
import net.minecraft.network.Connection;
import net.minecraft.network.chat.Component;
import net.minecraft.network.protocol.PacketFlow;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ClientInformation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.network.CommonListenerCookie;
import net.minecraft.world.Container;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.component.ItemContainerContents;
import net.minecraft.world.item.enchantment.Enchantments;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.GameRules;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.LeverBlock;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.AttachFace;
import net.minecraft.world.level.chunk.status.ChunkStatus;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.common.util.TriState;
import net.neoforged.neoforge.event.entity.player.ItemEntityPickupEvent;
import net.neoforged.neoforge.network.registration.NetworkRegistry;

import java.lang.reflect.Field;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import java.util.function.BooleanSupplier;
import java.util.function.Consumer;
import java.util.function.Predicate;

/** Creatures, golems, seals and jars left to work in a running level, started the way a player starts them. */
final class CritterFaultsSelfTest {
    interface Scene { void play() throws Exception; }

    final MinecraftServer server;
    final ServerLevel level;
    private final List<String> failures;
    private final Field nextTick;
    private final BlockPos origin;
    ServerPlayer player;
    private String scene = "";
    private int floors;
    BlockPos at;

    private CritterFaultsSelfTest(MinecraftServer server, List<String> failures) throws Exception {
        this.server = server;
        this.level = server.overworld();
        this.failures = failures;
        this.nextTick = MinecraftServer.class.getDeclaredField("nextTickTimeNanos");
        this.nextTick.setAccessible(true);
        this.origin = level.getSharedSpawnPos();
    }

    static void run(MinecraftServer server, List<String> failures) {
        try {
            new CritterFaultsSelfTest(server, failures).all();
        } catch (Throwable t) {
            ArsThaumaturgia.LOGGER.error("SELFTEST critter faults could not run", t);
            failures.add("Critter faults could not run: " + t);
        }
    }

    private void all() throws Exception {
        level.getGameRules().getRule(GameRules.RULE_DOMOBSPAWNING).set(false, server);
        level.getGameRules().getRule(GameRules.RULE_DO_IMMEDIATE_RESPAWN).set(true, server);
        ChunkPos mid = new ChunkPos(origin);
        for (int x = -2; x <= 2; x++) for (int z = -2; z <= 2; z++) level.setChunkForced(mid.x + x, mid.z + z, true);
        join();
        until(400, () -> level.isPositionEntityTicking(origin));

        scene("pech keeps nothing of value", this::pechValuables);
        scene("pech with a full inventory", this::pechFull);
        scene("pech and items meant for others", this::pechReserved);
        scene("pech and death drops", this::pechDeath);
        scene("ritual golem killed", () -> ritualLost(true));
        scene("ritual golem picked up", () -> ritualLost(false));
        scene("ritual golem reloaded, lever left on", this::ritualReload);
        scene("wisp binding with no player", this::bindingAlone);
        scene("golem and a binding for nobody", this::bindingGolem);
        scene("golem and a ritual with a chapter", this::chapterGolem);
        scene("ferry seal gone, jars full", () -> ferryStranded(true));
        scene("ferry seal gone, jars gone", () -> ferryStranded(false));
        scene("ferry golem killed", this::ferryKilled);
        scene("ferry golem killed, jars full", () -> ferryKilledNoRoom(true));
        scene("ferry golem killed, jars gone", () -> ferryKilledNoRoom(false));
        scene("ferry golem lost below the world", this::ferryVoid);
        scene("ferry golem in a containment jar", this::ferryJarred);
        scene("ferry golem let out of a containment jar", this::ferryReleased);
        scene("ritual golem let out of a containment jar", () -> ritualJarred(true));
        scene("ritual golem picked up from a containment jar", () -> ritualJarred(false));
        scene("summoned wisp in a containment jar", this::wispJarred);
        scene("bulwark in a containment jar", this::bulwarkJarred);
        scene("familiars and containment jars", this::familiarsJarred);
        scene("ferry takes the jar beside the marked jar", this::ferryBeside);
        scene("ferry at the edge of loaded land", this::ferryEdge);
        scene("cascading golem crosses deep water", this::deepWater);
        scene("pech jar barter", this::barter);
        scene("angry zombie grants research aspects", this::brainNotes);
        scene("courier dispelled and placed again", this::courierDispel);
        scene("courier switched off with cargo", this::courierOff);
        scene("courier with an aspect that is gone", this::courierGone);
        scene("wisp refunds", this::wisp);
        scene("wixie cap with split Source", () -> wixie(false));
        scene("wixie cap with one jar behind interfaces", () -> wixie(true));
        scene("reagent core", this::reagent);
        scene("bulwark dies", this::bulwark);
        new MachineFaultsSelfTest(this).all();
        scene("aura groves in new land", this::groves);
    }

    // --- pech familiar ---

    private void pechValuables() {
        Entity pech = familiar("familiar_pech");
        var sharp = level.registryAccess().lookupOrThrow(Registries.ENCHANTMENT).getOrThrow(Enchantments.SHARPNESS);
        ItemStack sword = new ItemStack(Items.DIAMOND_SWORD);
        sword.enchant(sharp, 3);
        ItemStack shulker = new ItemStack(Items.SHULKER_BOX);
        shulker.set(net.minecraft.core.component.DataComponents.CONTAINER, ItemContainerContents.fromItems(List.of(new ItemStack(Items.DIAMOND, 64))));
        ItemStack apples = new ItemStack(Items.ENCHANTED_GOLDEN_APPLE, 2);
        ItemStack pick = new ItemStack(Items.IRON_PICKAXE);
        pick.setDamageValue(20);
        int given = 0, got = 0;
        for (int round = 0; round < 60; round++) {
            for (ItemStack s : List.of(sword, shulker, apples, pick)) {
                drop(s.copy(), pech.position());
                given += s.getCount();
            }
            ticks(45);
            got += held(s -> valuable(s)) + lying(s -> valuable(s));
            player.getInventory().clearContent();
            clearItems();
        }
        check(got == given, "Pech handed over " + got + " of " + given + " valuable items");
        for (int i = 0; i < 100; i++) {
            drop(new ItemStack(Items.IRON_INGOT, 8), pech.position());
            ticks(11);
        }
        ticks(40);
        int kept = 800 - held(s -> s.is(Items.IRON_INGOT)) - lying(s -> s.is(Items.IRON_INGOT));
        check(kept > 0 && kept < 40, "Pech kept " + kept + " plain ingots out of 100 stacks, wanted about 8");
        pech.discard();
    }

    private static boolean valuable(ItemStack s) {
        return s.is(Items.DIAMOND_SWORD) || s.is(Items.SHULKER_BOX) || s.is(Items.ENCHANTED_GOLDEN_APPLE) || s.is(Items.IRON_PICKAXE);
    }

    private void pechFull() {
        for (int i = 0; i < 36; i++) player.getInventory().setItem(i, new ItemStack(Items.DIRT, 64));
        Entity pech = familiar("familiar_pech");
        ItemEntity item = drop(new ItemStack(Items.COBBLESTONE, 16), pech.position());
        ticks(1200);
        check(item.isAlive() && item.getItem().getCount() == 16, "A full owner's cobblestone was picked up and dropped again, now "
                + lying(s -> s.is(Items.COBBLESTONE)) + " left");
        pech.discard();
    }

    private void pechReserved() {
        Entity pech = familiar("familiar_pech");
        ItemEntity other = drop(new ItemStack(Items.GOLD_INGOT, 4), pech.position());
        other.setTarget(UUID.randomUUID());
        Consumer<ItemEntityPickupEvent.Pre> deny = e -> {
            if (e.getItemEntity().getItem().is(Items.EMERALD)) e.setCanPickup(TriState.FALSE);
        };
        NeoForge.EVENT_BUS.addListener(ItemEntityPickupEvent.Pre.class, deny);
        ItemEntity denied = drop(new ItemStack(Items.EMERALD, 4), pech.position());
        drop(new ItemStack(Items.COAL, 1), pech.position());
        ticks(200);
        NeoForge.EVENT_BUS.unregister(deny);
        check(other.isAlive(), "Pech took an item reserved for another player");
        check(denied.isAlive(), "Pech took an item another mod had refused");
        check(held(s -> s.is(Items.COAL)) == 1, "Pech did not bring the free item beside the refused one");
        pech.discard();
    }

    private void pechDeath() {
        familiar("familiar_pech");
        for (int i = 0; i < 9; i++) player.getInventory().setItem(i, new ItemStack(Items.IRON_INGOT, 64));
        player.getInventory().setItem(10, new ItemStack(Items.NETHERITE_PICKAXE));
        player.hurt(level.damageSources().fellOutOfWorld(), 10000f);
        ticks(100);
        int left = lying(s -> s.is(Items.IRON_INGOT)), pick = lying(s -> s.is(Items.NETHERITE_PICKAXE));
        check(left == 576 && pick == 1, "While the owner was dead " + left + " of 576 ingots and " + pick + " of 1 pickaxe were left");
        player = server.getPlayerList().respawn(player, false, Entity.RemovalReason.KILLED);
        player.setGameMode(GameType.SURVIVAL);
        stand(at);
        Entity pech = familiar("familiar_pech");
        ticks(400);
        left = lying(s -> s.is(Items.IRON_INGOT)) + held(s -> s.is(Items.IRON_INGOT));
        pick = lying(s -> s.is(Items.NETHERITE_PICKAXE)) + held(s -> s.is(Items.NETHERITE_PICKAXE));
        check(left == 576 && pick == 1, "After respawning " + left + " of 576 ingots and " + pick + " of 1 pickaxe came back");
        pech.discard();
    }

    // --- golems and seals ---

    private BlockPos brazier, chest, lever;
    private SealPos ritualSeal;
    private ResourceLocation ritual;

    private void ritualSetup(int tablets) {
        ritualSetup(tablets, RitualRegistry.getRitualItemMap().keySet().stream().filter(k -> k.getPath().contains("restoration") || k.getPath().contains("healing")).findFirst().orElseThrow());
    }

    private void ritualSetup(int tablets, ResourceLocation wanted) {
        brazier = at.offset(-8, 0, 0);
        chest = brazier.offset(4, 0, 4);
        lever = brazier.north();
        ritual = wanted;
        put(brazier, BlockRegistry.RITUAL_BLOCK.get().defaultBlockState());
        put(chest, Blocks.CHEST.defaultBlockState());
        put(lever, Blocks.LEVER.defaultBlockState().setValue(LeverBlock.FACE, AttachFace.FLOOR));
        for (int i = 0; i < tablets; i++) ((Container) level.getBlockEntity(chest)).setItem(i, tablet());
        ritualSeal = seal(brazier, Direction.UP, "ritual", ATCritters.RITUAL.get());
        ticks(20);
    }

    private ItemStack tablet() {
        return new ItemStack(RitualRegistry.getRitualItemMap().get(ritual));
    }

    private void ritualLost(boolean kill) {
        ritualSetup(2);
        for (int i = 0; i < 2; i++) {
            ((Container) level.getBlockEntity(chest)).getItem(i).set(net.minecraft.core.component.DataComponents.CUSTOM_NAME, net.minecraft.network.chat.Component.literal("Marked"));
        }
        EntityThaumaturgeGolem golem = golem(at.offset(-4, 0, 2), "sourcewood", null);
        use(lever, ItemStack.EMPTY);
        if (!check(until(1200, () -> RitualSealBehavior.carried(golem) != null), "The golem never fetched the tablet")) return;
        if (kill) {
            golem.hurt(level.damageSources().genericKill(), 10000f);
        } else {
            player.setShiftKeyDown(true);
            player.setItemInHand(InteractionHand.MAIN_HAND, ItemStack.EMPTY);
            player.interactOn(golem, InteractionHand.MAIN_HAND);
            player.setShiftKeyDown(false);
        }
        ticks(40);
        check(golem.isRemoved(), "The golem is still there");
        int found = lying(s -> s.is(tablet().getItem())) + held(s -> s.is(tablet().getItem()));
        check(found == 1, "The golem was lost with its tablet, " + found + " came back");
        Predicate<ItemStack> marked = s -> s.is(tablet().getItem()) && s.has(net.minecraft.core.component.DataComponents.CUSTOM_NAME);
        check(lying(marked) + held(marked) == 1, "the tablet came back without its name");
        golem(at.offset(-4, 0, 2), "sourcewood", null);
        check(until(2400, this::ritualRuns), "A second golem never finished the ritual");
    }

    private boolean ritualRuns() {
        return level.getBlockEntity(brazier) instanceof RitualBrazierTile t && t.ritual != null && ritual.equals(t.ritual.getRegistryName()) && t.ritual.isRunning();
    }

    private static final ResourceLocation BINDING = ResourceLocation.parse("ars_nouveau:ritual_binding");

    private net.minecraft.world.entity.Mob still(EntityType<? extends net.minecraft.world.entity.Mob> type, BlockPos pos) {
        var mob = type.create(level);
        mob.setNoAi(true);
        mob.setNoGravity(true);
        mob.moveTo(Vec3.atBottomCenterOf(pos));
        level.addFreshEntity(mob);
        return mob;
    }

    /** Redstone has no research. The brazier may not burn a tablet for a Wisp it will not bind. */
    private void bindingAlone() {
        BlockPos pit = at.offset(-8, 0, 0), signal = pit.north();
        clearItems();
        put(pit, BlockRegistry.RITUAL_BLOCK.get().defaultBlockState());
        var tile = (RitualBrazierTile) level.getBlockEntity(pit);
        tile.setRitual(BINDING);
        var wisp = still(TTEntities.WISP.get(), pit.south(3));
        put(signal, Blocks.REDSTONE_BLOCK.defaultBlockState());
        tile.startRitual(null);
        ticks(120);
        check(tile.ritual != null && !tile.ritual.isRunning() && BINDING.equals(tile.ritual.getRegistryName()),
                "redstone burned the tablet of a Wisp binding, left " + (tile.ritual == null ? "nothing" : tile.ritual.getRegistryName() + ", running " + tile.ritual.isRunning()));
        check(wisp.isAlive() && lying(s -> true) == 0, "redstone bound a Wisp, alive " + wisp.isAlive() + ", on the ground "
                + level.getEntitiesOfClass(ItemEntity.class, new AABB(at).inflate(24, 6, 24)).stream().map(e -> e.getItem() + " at " + e.blockPosition().subtract(at)).toList());

        // Another creature beside the Wisp can still be bound with no player.
        put(signal, Blocks.AIR.defaultBlockState());
        var other = still(ModEntities.STARBUNCLE_TYPE.get(), pit.south(2));
        tile.startRitual(null);
        check(tile.ritual != null && tile.ritual.isRunning(), "redstone no longer binds a Starbuncle beside a Wisp");
        until(200, other::isRemoved);
        ticks(2);
        check(other.isRemoved() && wisp.isAlive(), "the binding took the Starbuncle " + other.isRemoved() + " and left the Wisp " + wisp.isAlive());
        wisp.discard();
    }

    private void bindingGolem() {
        ritualSetup(1, BINDING);
        var wisp = still(TTEntities.WISP.get(), brazier.south(3));
        EntityThaumaturgeGolem golem = golem(at.offset(-4, 0, 2), "sourcewood", null);
        use(lever, ItemStack.EMPTY);
        ticks(800);
        var stock = (Container) level.getBlockEntity(chest);
        check(stock.getItem(0).is(tablet().getItem()) && RitualSealBehavior.carried(golem) == null && !ritualRuns(),
                "the golem used a tablet on a Wisp nobody may bind, chest holds " + stock.getItem(0) + ", " + lying(s -> s.is(tablet().getItem())) + " on the ground");
        wisp.discard();
        use(lever, ItemStack.EMPTY);
        ticks(20);
        use(lever, ItemStack.EMPTY);
        check(until(2400, this::ritualRuns), "with the Wisp gone the golem did not start the ritual");
    }

    /** The golem lights a ritual with a chapter only for a brazier whose last user has finished it. */
    private void chapterGolem() {
        ResourceLocation chapter = ArsThaumaturgia.id("flux_cleansing");
        ritualSetup(1, ArsThaumaturgia.id("ritual_flux_cleansing"));
        use(brazier, ItemStack.EMPTY);
        com.leclowndu93150.thaumaturge.api.capability.PlayerResearchAccess.of(player).forget(chapter);
        golem(at.offset(-4, 0, 2), "sourcewood", null);
        use(lever, ItemStack.EMPTY);
        until(2400, () -> level.getBlockEntity(brazier) instanceof RitualBrazierTile t && t.ritual != null);
        ticks(100);
        var tile = (RitualBrazierTile) level.getBlockEntity(brazier);
        check(tile.ritual != null && !tile.ritual.isRunning(), "without the chapter the golem left " + (tile.ritual == null ? "no tablet" : "a ritual that runs"));
        com.leclowndu93150.thaumaturge.content.research.ResearchManager.complete(player, chapter);
        use(lever, ItemStack.EMPTY);
        ticks(20);
        use(lever, ItemStack.EMPTY);
        check(until(2400, this::ritualRuns), "with the chapter the golem did not start the ritual");
    }

    private static void fill(ISourceCap jar) {
        for (int i = 0; i < 1000 && jar.receiveSource(100000, false) > 0; i++) { }
    }

    /** The seal goes while the golem carries Source and no jar has room. The golem keeps it for the next seal. */
    private void ferryStranded(boolean full) {
        BlockPos dest = at.offset(-6, 0, 0), from = dest.offset(2, 1, 2);
        put(from.below(), Blocks.STONE.defaultBlockState());
        ISourceCap a = sourceJar(from, 1000), b = sourceJar(dest, 0);
        SealPos seal = seal(dest, Direction.UP, "source_ferry", ATCritters.SOURCE_FERRY.get());
        EntityThaumaturgeGolem golem = golem(at.offset(-2, 0, 1), "blazing_archwood", null);
        if (!check(until(1200, () -> SourceFerrySealBehavior.carried(golem) > 0), "The golem never collected Source")) return;
        int had = SourceFerrySealBehavior.carried(golem);
        if (full) {
            fill(a);
            fill(b);
        } else {
            put(from, Blocks.AIR.defaultBlockState());
            put(dest, Blocks.AIR.defaultBlockState());
        }
        SealHandler.removeSealEntity(level, seal, true);
        ticks(40);
        int kept = SourceFerrySealBehavior.carried(golem);
        check(kept == had, "The golem carried " + had + " Source, " + kept + " was left without its seal");
        if (SourceFerrySealBehavior.carried(golem) == 0) return;

        put(from, Blocks.AIR.defaultBlockState());
        put(dest, Blocks.AIR.defaultBlockState());
        ISourceCap fresh = sourceJar(dest, 0);
        seal(dest, Direction.UP, "source_ferry", ATCritters.SOURCE_FERRY.get());
        check(until(2400, () -> fresh.getSource() == had), "A new seal got " + fresh.getSource() + " of the " + had + " Source the golem had kept");
        check(SourceFerrySealBehavior.carried(golem) == 0, "The golem still carries " + SourceFerrySealBehavior.carried(golem));
    }

    private void ritualReload() {
        ritualSetup(1);
        EntityThaumaturgeGolem golem = golem(at.offset(-4, 0, 2), "sourcewood", null);
        use(lever, ItemStack.EMPTY);
        if (!check(until(1200, () -> RitualSealBehavior.carried(golem) != null), "The golem never fetched the tablet")) return;
        reload(ritualSeal, golem);
        check(until(2400, this::ritualRuns), "After a reload the golem never brought its tablet to the brazier");
        ((RitualBrazierTile) level.getBlockEntity(brazier)).ritual = null;
        ((Container) level.getBlockEntity(chest)).setItem(0, tablet());
        ticks(200);
        reload(ritualSeal, null);
        ticks(1000);
        check(!((Container) level.getBlockEntity(chest)).getItem(0).isEmpty(), "The lever was left on and a reload started another ritual");
        use(lever, ItemStack.EMPTY);
        ticks(20);
        use(lever, ItemStack.EMPTY);
        check(until(2400, this::ritualRuns), "A new pulse after the reload did not start the ritual");
    }

    /** What a chunk unload and load does: seals and golems go through their save data, open tasks are gone. */
    private void reload(SealPos pos, EntityThaumaturgeGolem golem) {
        CompoundTag body = new CompoundTag();
        if (golem != null) {
            golem.save(body);
            golem.setRemoved(Entity.RemovalReason.UNLOADED_TO_CHUNK);
        }
        var chunk = level.getChunkAt(pos.pos());
        var seals = chunk.getData(TTAttachments.SEALS).seals();
        SealHandler.unloadChunkSeals(level, chunk);
        TaskBoard.of(level).endAllFrom(pos);
        var ops = level.registryAccess().createSerializationContext(NbtOps.INSTANCE);
        seals.replaceAll(s -> SealEntity.CODEC.parse(ops, SealEntity.CODEC.encodeStart(ops, s).getOrThrow()).getOrThrow());
        SealHandler.loadChunkSeals(level, chunk);
        if (golem != null) level.addFreshEntity(EntityType.create(body, level).orElseThrow());
    }

    private void ferryKilled() {
        BlockPos dest = at.offset(-6, 0, 0), from = dest.offset(2, 1, 2);
        put(from.below(), Blocks.STONE.defaultBlockState());
        ISourceCap a = sourceJar(from, 1000), b = sourceJar(dest, 0);
        seal(dest, Direction.UP, "source_ferry", ATCritters.SOURCE_FERRY.get());
        EntityThaumaturgeGolem golem = golem(at.offset(-2, 0, 1), "blazing_archwood", null);
        if (!check(until(1200, () -> SourceFerrySealBehavior.carried(golem) > 0), "The golem never collected Source")) return;
        golem.hurt(level.damageSources().genericKill(), 10000f);
        ticks(40);
        check(a.getSource() + b.getSource() == 1000, "Killing the golem left " + (a.getSource() + b.getSource()) + " of 1000 Source");
        golem(at.offset(-2, 0, 1), "blazing_archwood", null);
        check(until(2400, () -> b.getSource() == 1000), "A second golem brought " + b.getSource() + " of 1000 Source");
    }

    /** The golem dies with Source and no jar has room. The Source waits, also through a save, and flows into the first jar with room. */
    private void ferryKilledNoRoom(boolean full) {
        BlockPos dest = at.offset(-6, 0, 0), from = dest.offset(2, 1, 2);
        put(from.below(), Blocks.STONE.defaultBlockState());
        ISourceCap a = sourceJar(from, 1000), b = sourceJar(dest, 0);
        SealPos seal = seal(dest, Direction.UP, "source_ferry", ATCritters.SOURCE_FERRY.get());
        EntityThaumaturgeGolem golem = golem(at.offset(-2, 0, 1), "blazing_archwood", null);
        if (!check(until(1200, () -> SourceFerrySealBehavior.carried(golem) > 0), "The golem never collected Source")) return;
        int had = SourceFerrySealBehavior.carried(golem);
        long before = SpilledSource.waiting(level);
        if (full) {
            fill(a);
            fill(b);
        } else {
            put(from, Blocks.AIR.defaultBlockState());
            put(dest, Blocks.AIR.defaultBlockState());
        }
        golem.hurt(level.damageSources().genericKill(), 10000f);
        ticks(60);
        long waiting = SpilledSource.waiting(level) - before;
        if (!check(waiting == had, "The golem died with " + had + " Source and no room, " + waiting + " was kept")) return;
        var storage = level.getDataStorage();
        storage.set(SpilledSource.ID, SpilledSource.load(storage.get(SpilledSource.FACTORY, SpilledSource.ID)
                .save(new CompoundTag(), level.registryAccess()), level.registryAccess()));
        waiting = SpilledSource.waiting(level) - before;
        check(waiting == had, "After a save " + waiting + " of " + had + " Source was kept");

        SealHandler.removeSealEntity(level, seal, true);
        put(from, Blocks.AIR.defaultBlockState());
        put(dest, Blocks.AIR.defaultBlockState());
        ISourceCap fresh = sourceJar(dest, 0);
        check(until(400, () -> fresh.getSource() == had), "A jar with room got " + fresh.getSource() + " of the " + had + " Source the dead golem carried");
        ticks(60);
        check(fresh.getSource() == had && SpilledSource.waiting(level) == before, "The jar ended with " + fresh.getSource() + " Source, not " + had);
    }

    /** A golem lost under the world leaves its Source inside it, and the next jar at the old place gets it. */
    private void ferryVoid() {
        BlockPos dest = at.offset(-6, 0, 0), from = dest.offset(2, 1, 2);
        put(from.below(), Blocks.STONE.defaultBlockState());
        sourceJar(from, 1000);
        sourceJar(dest, 0);
        SealPos seal = seal(dest, Direction.UP, "source_ferry", ATCritters.SOURCE_FERRY.get());
        EntityThaumaturgeGolem golem = golem(at.offset(-2, 0, 1), "blazing_archwood", null);
        if (!check(until(1200, () -> SourceFerrySealBehavior.carried(golem) > 0), "The golem never collected Source")) return;
        int had = SourceFerrySealBehavior.carried(golem);
        long before = SpilledSource.waiting(level);
        put(from, Blocks.AIR.defaultBlockState());
        put(dest, Blocks.AIR.defaultBlockState());
        SealHandler.removeSealEntity(level, seal, true);
        golem.setPos(golem.getX(), level.getMinBuildHeight() - 70, golem.getZ());
        golem.discard();
        ticks(5);
        check(SpilledSource.waiting(level) - before == had, "Below the world " + (SpilledSource.waiting(level) - before) + " of " + had + " Source was kept");
        ISourceCap fresh = sourceJar(from, 0);
        check(until(400, () -> fresh.getSource() == had), "The jar got " + fresh.getSource() + " of the " + had + " Source lost below the world");
        check(SpilledSource.waiting(level) == before, "The Source lost below the world was given and still waits");
    }

    /** Catching a golem in a Containment Jar keeps its Source on it. Picking it up from the jar gives the Source back once. */
    private void ferryJarred() {
        BlockPos dest = at.offset(-6, 0, 0), from = dest.offset(2, 1, 2), mobJar = at.offset(-2, 0, 3);
        put(from.below(), Blocks.STONE.defaultBlockState());
        ISourceCap a = sourceJar(from, 1000), b = sourceJar(dest, 0);
        SealPos seal = seal(dest, Direction.UP, "source_ferry", ATCritters.SOURCE_FERRY.get());
        EntityThaumaturgeGolem golem = golem(at.offset(-2, 0, 1), "blazing_archwood", null);
        if (!check(until(1200, () -> SourceFerrySealBehavior.carried(golem) > 0), "The golem never collected Source")) return;
        int had = SourceFerrySealBehavior.carried(golem);
        long before = SpilledSource.waiting(level);
        MobJarTile tile = jarred(mobJar, golem);
        // Losing its seal makes a golem give its Source back, so the seal goes only once the golem is in the jar.
        SealHandler.removeSealEntity(level, seal, true);
        ticks(5);
        check(a.getSource() + b.getSource() == 1000 - had && SpilledSource.waiting(level) == before, "Catching the golem also gave back its Source");
        if (!check(tile.getEntity() instanceof EntityThaumaturgeGolem kept && SourceFerrySealBehavior.carried(kept) == had, "The caught golem lost its Source")) return;
        player.setShiftKeyDown(true);
        use(mobJar, ItemStack.EMPTY);
        player.setShiftKeyDown(false);
        ticks(60);
        check(tile.getEntity() == null, "The golem was not picked up from the jar");
        long total = a.getSource() + b.getSource() + SpilledSource.waiting(level) - before;
        check(total == 1000, "Picking the golem up from the jar left " + total + " of 1000 Source");
    }

    /** The same two steps as the Ritual of Containment. */
    private MobJarTile jarred(BlockPos pos, Entity caught) {
        put(pos, BlockRegistry.MOB_JAR.get().defaultBlockState());
        MobJarTile tile = (MobJarTile) level.getBlockEntity(pos);
        tile.setEntityData(caught);
        caught.remove(Entity.RemovalReason.UNLOADED_TO_CHUNK);
        return tile;
    }

    /** Lets the creature out the way a dispel does and returns it. Looks before the next tick, since a golem goes back to its home then. */
    private <T extends Entity> T released(MobJarTile tile, Class<T> type) {
        ticks(20);
        tile.onDispel(player);
        var out = level.getEntitiesOfClass(type, new AABB(tile.getBlockPos()).inflate(3));
        check(tile.getEntity() == null && out.size() == 1, "The jar let out " + out.size() + " of " + type.getSimpleName() + ", still inside " + tile.getEntity());
        if (out.isEmpty()) return null;
        T freed = out.getFirst();
        ticks(2);
        return check(!freed.isRemoved(), "The " + type.getSimpleName() + " let out of the jar was gone 2 ticks later") ? freed : null;
    }

    private void ferryReleased() {
        BlockPos dest = at.offset(-6, 0, 0), from = dest.offset(2, 1, 2);
        put(from.below(), Blocks.STONE.defaultBlockState());
        ISourceCap a = sourceJar(from, 1000), b = sourceJar(dest, 0);
        seal(dest, Direction.UP, "source_ferry", ATCritters.SOURCE_FERRY.get());
        EntityThaumaturgeGolem golem = golem(at.offset(-2, 0, 1), "blazing_archwood", null);
        if (!check(until(1200, () -> SourceFerrySealBehavior.carried(golem) > 0), "The golem never collected Source")) return;
        long before = SpilledSource.waiting(level);
        EntityThaumaturgeGolem out = released(jarred(at.offset(-2, 0, 3), golem), EntityThaumaturgeGolem.class);
        if (out == null) return;
        long total = a.getSource() + b.getSource() + SourceFerrySealBehavior.carried(out) + SpilledSource.waiting(level) - before;
        check(total == 1000, "A golem let out of the jar left " + total + " of 1000 Source");
        check(until(2400, () -> b.getSource() == 1000), "The golem let out of the jar did not finish its work, " + b.getSource() + " of 1000 Source brought");
    }

    private void ritualJarred(boolean release) {
        ritualSetup(1);
        EntityThaumaturgeGolem golem = golem(at.offset(-4, 0, 2), "sourcewood", null);
        use(lever, ItemStack.EMPTY);
        if (!check(until(1200, () -> RitualSealBehavior.carried(golem) != null), "The golem never fetched the tablet")) return;
        BlockPos mobJar = at.offset(-2, 0, -3);
        MobJarTile tile = jarred(mobJar, golem);
        ticks(5);
        Predicate<ItemStack> tablet = s -> s.is(tablet().getItem());
        check(lying(tablet) + held(tablet) == 0, "Catching the golem also gave back its tablet");
        if (release) {
            EntityThaumaturgeGolem out = released(tile, EntityThaumaturgeGolem.class);
            if (out == null) return;
            check(until(2400, this::ritualRuns), "The golem let out of the jar never brought its tablet, carries " + RitualSealBehavior.carried(out));
            return;
        }
        player.setShiftKeyDown(true);
        use(mobJar, ItemStack.EMPTY);
        player.setShiftKeyDown(false);
        ticks(40);
        check(tile.getEntity() == null, "The golem was not picked up from the jar");
        check(lying(tablet) + held(tablet) == 1, "Picking the golem up from the jar gave " + (lying(tablet) + held(tablet)) + " tablets");
    }

    private void wispJarred() {
        var wisp = com.arsthaumaturgia.glyph.EffectSummonWisp.summon(level, at.offset(-2, 1, 2), player, 4000, 1);
        if (!check(wisp != null, "No Wisp was summoned")) return;
        var tag = wisp.getPersistentData().getCompound(com.arsthaumaturgia.glyph.EffectSummonWisp.TAG).copy();
        float health = wisp.getMaxHealth();
        var out = released(jarred(at.offset(-2, 0, 0), wisp), wisp.getClass());
        if (out == null) return;
        var kept = out.getPersistentData().getCompound(com.arsthaumaturgia.glyph.EffectSummonWisp.TAG);
        check(tag.hasUUID("owner") && tag.equals(kept), "The summoned Wisp came out of the jar with " + kept + " instead of " + tag);
        check(out.getMaxHealth() == health, "The summoned Wisp came out of the jar with " + out.getMaxHealth() + " of " + health + " health");
        out.discard();
    }

    private void bulwarkJarred() {
        BlockPos spot = at.offset(-5, 0, 0), mobJar = at.offset(6, 0, 0);
        use(spot.below(), new ItemStack(ATCritters.SOURCESTONE_BULWARK_ITEM.get()));
        ticks(5);
        var found = level.getEntitiesOfClass(com.arsthaumaturgia.critter.SourcestoneBulwark.class, new AABB(at).inflate(12));
        if (!check(found.size() == 1, "The Bulwark item placed " + found.size() + " Bulwarks")) return;
        var bulwark = found.getFirst();
        check(bulwark.getRestrictCenter().closerThan(spot, 2), "The Bulwark guards " + bulwark.getRestrictCenter().subtract(at) + ", not where it was set down");
        bulwark.setHealth(31);
        bulwark.setCustomName(net.minecraft.network.chat.Component.literal("Rook"));
        var out = released(jarred(mobJar, bulwark), com.arsthaumaturgia.critter.SourcestoneBulwark.class);
        if (out == null) return;
        check(out.getRestrictCenter().closerThan(mobJar, 3), "The Bulwark let out of the jar still guards " + out.getRestrictCenter().subtract(at));
        check(out.getHealth() >= 31 && out.getHealth() < out.getMaxHealth() && out.hasCustomName(), "The Bulwark came out of the jar with "
                + out.getHealth() + " health, named " + out.getCustomName());
        out.discard();
    }

    /** A familiar belongs to its owner, so the Ritual of Containment has to pass it by. */
    private void familiarsJarred() {
        var spared = net.minecraft.tags.TagKey.create(Registries.ENTITY_TYPE, ResourceLocation.parse("ars_nouveau:familiar"));
        for (String id : List.of("familiar_wisp", "familiar_pech")) {
            var type = net.minecraft.core.registries.BuiltInRegistries.ENTITY_TYPE.get(ArsThaumaturgia.id(id));
            check(type.is(spared), id + " can be caught in a Containment Jar");
        }
    }

    private void ferryBeside() {
        BlockPos dest = at.offset(-6, 0, 0);
        ISourceCap a = sourceJar(dest.west(2), 1000), b = sourceJar(dest, 0);
        seal(dest, Direction.UP, "source_ferry", ATCritters.SOURCE_FERRY.get());
        golem(at.offset(-2, 0, 1), "blazing_archwood", null);
        check(until(2400, () -> b.getSource() == 1000), "The jar two blocks beside the marked jar was not emptied, " + a.getSource() + " left");
    }

    private void ferryEdge() {
        ChunkPos forced = new ChunkPos(new ChunkPos(origin).x + 60, new ChunkPos(origin).z);
        level.setChunkForced(forced.x, forced.z, true);
        ticks(100);
        int edge = forced.x;
        while (level.hasChunk(edge + 1, forced.z)) edge++;
        BlockPos dest = new BlockPos(edge * 16 + 14, 250, forced.getMinBlockZ() + 8);
        ArsThaumaturgia.LOGGER.info("SELFTEST ferry edge: forced chunk {}, last loaded chunk {}", forced.x, edge);
        level.setBlock(dest, BlockRegistry.SOURCE_JAR.get().defaultBlockState(), Block.UPDATE_CLIENTS);
        SealPos seal = seal(dest, Direction.UP, "source_ferry", ATCritters.SOURCE_FERRY.get());
        check(!level.hasChunk(edge + 1, forced.z), "The next chunk was loaded before the seal worked");
        boolean loaded = until(300, () -> level.hasChunk(edgeOf(dest) + 1, forced.z));
        check(!loaded, "The Source Ferry seal loaded the chunk past the edge");
        SealHandler.removeSealEntity(level, seal, true);
        level.setChunkForced(forced.x, forced.z, false);
    }

    private static int edgeOf(BlockPos pos) {
        return pos.getX() >> 4;
    }

    private void deepWater() {
        // a straight pool, 4 long and 3 deep, across the whole width between two walls
        int y = at.getY() - 1;
        for (int x = -9; x <= 9; x++) for (int z = -3; z <= 3; z++) for (int d = -4; d <= 3; d++) {
            boolean wall = Math.abs(z) == 3 || Math.abs(x) == 9;
            boolean pool = !wall && x >= -2 && x <= 1 && d <= 0 && d > -3;
            BlockState s = wall || d <= 0 && !pool ? Blocks.STONE.defaultBlockState() : pool ? Blocks.WATER.defaultBlockState() : Blocks.AIR.defaultBlockState();
            level.setBlock(new BlockPos(at.getX() + x, y + d, at.getZ() + z), s, Block.UPDATE_CLIENTS);
        }
        BlockPos dest = at.offset(-4, 0, 0), from = at.offset(3, 0, 0);
        stand(at.offset(6, 0, 1));
        sourceJar(from, 1000);
        ISourceCap b = sourceJar(dest, 0);
        SealPos pos = seal(dest, Direction.EAST, "source_ferry", ATCritters.SOURCE_FERRY.get());
        SealHandler.getSealEntity(level, pos).setArea(new BlockPos(8, 2, 2));
        EntityThaumaturgeGolem golem = golem(at.offset(5, 0, 1), "cascading_archwood", null);
        boolean done = until(2400, () -> b.getSource() == 1000);
        check(done, "The Cascading golem stands at " + golem.blockPosition().subtract(at) + " with " + SourceFerrySealBehavior.carried(golem) + " Source, jar " + b.getSource());
        check(golem.isAlive(), "The Cascading golem died in the pool");
    }

    private void reagent() {
        BlockPos pit = at.offset(-6, 0, 0);
        put(pit, BlockRegistry.RITUAL_BLOCK.get().defaultBlockState());
        put(pit.east(2), Blocks.CHEST.defaultBlockState());
        Container store = (Container) level.getBlockEntity(pit.east(2));
        store.setItem(0, new ItemStack(ItemsRegistry.WILDEN_HORN.get(), 16));
        store.setItem(1, new ItemStack(Items.LAPIS_BLOCK, 16));
        RitualBrazierTile tile = (RitualBrazierTile) level.getBlockEntity(pit);
        tile.setRitual(ResourceLocation.parse("ars_nouveau:ritual_wilden_summon"));
        if (!check(tile.ritual != null, "No Wilden summoning ritual")) return;
        golem(at.offset(-3, 0, 2), "sourcewood", "reagent_core");
        ticks(600);
        check(tile.ritual.getConsumedItems().size() == 1, "The Reagent Core gave the Wilden ritual " + tile.ritual.getConsumedItems().size() + " horns");
        tile.setRitual(ResourceLocation.parse("ars_nouveau:ritual_scrying"));
        if (!check(tile.ritual != null && tile.ritual.getConsumedItems().isEmpty(), "No fresh Scrying ritual")) return;
        ticks(300);
        check(tile.ritual.getConsumedItems().isEmpty(), "The Reagent Core chose what the Scrying ritual looks for");
    }

    private void bulwark() {
        BlockPos spot = at.offset(-4, 0, 0);
        use(spot.below(), new ItemStack(ATCritters.SOURCESTONE_BULWARK_ITEM.get()));
        ticks(5);
        var found = level.getEntitiesOfClass(com.arsthaumaturgia.critter.SourcestoneBulwark.class, new AABB(at).inflate(12));
        if (!check(found.size() == 1, "The Bulwark item placed " + found.size() + " Bulwarks")) return;
        player.getInventory().clearContent();
        found.get(0).hurt(level.damageSources().genericKill(), 100000f);
        ticks(40);
        check(lying(s -> s.is(ATCritters.SOURCESTONE_BULWARK_ITEM.get())) == 1, "The dead Bulwark gave its item back "
                + lying(s -> s.is(ATCritters.SOURCESTONE_BULWARK_ITEM.get())) + " times");
        check(lying(s -> s.is(ATCritters.SOURCESTONE_BULWARK_ITEM.get()) && s.has(ATRegistry.BULWARK_HEALTH.get())) == 1,
                "the dead Bulwark's item is as good as new");
    }

    // --- jars, courier, wisp, wixie ---

    private int primalPool() {
        return level.registryAccess().lookupOrThrow(IAspect.REGISTRY_KEY).listElements()
                .filter(h -> h.value().isPrimal())
                .mapToInt(h -> com.leclowndu93150.thaumaturge.content.research.pool.AspectPools.amount(player, h)).sum();
    }

    private void brainNotes() {
        BlockPos jar = at.offset(-2, 0, 0);
        put(jar, BlockRegistry.MOB_JAR.get().defaultBlockState());
        ((MobJarTile) level.getBlockEntity(jar)).setEntityData(TTEntities.BRAINY_ZOMBIE.get().create(level));
        ticks(20);
        int before = primalPool();
        use(jar, new ItemStack(Items.PAPER, 2));
        int after = primalPool();
        check(after >= before + 2 && player.getMainHandItem().getCount() == 1,
                "Angry Zombie failed to exchange one paper for two primal aspects");
        use(jar, new ItemStack(Items.PAPER));
        check(primalPool() == after && player.getMainHandItem().is(Items.PAPER),
                "Angry Zombie did not respect its cooldown");
    }

    private void barter() {
        BlockPos jar = at.offset(-2, 0, 0);
        put(jar, BlockRegistry.MOB_JAR.get().defaultBlockState());
        put(jar.west(), BlockRegistry.CREATIVE_SOURCE_JAR.get().defaultBlockState());
        ((MobJarTile) level.getBlockEntity(jar)).setEntityData(TTEntities.PECH.get().create(level));
        ticks(20);
        Item quick = BuiltInRegistries.ITEM.get(ResourceLocation.parse("thaumaturge:nugget_quicksilver"));
        Predicate<ItemStack> any = s -> true;
        int trades = 1500, back = 0, loot = 0;
        for (int i = 0; i < trades; i++) {
            player.getInventory().clearContent();
            use(jar, new ItemStack(Items.GOLD_NUGGET));
            back += held(s -> s.is(Items.GOLD_NUGGET)) + 9 * held(s -> s.is(Items.GOLD_INGOT)) + (quick == Items.AIR ? 0 : held(s -> s.is(quick)));
            loot += held(any);
            if (i % 50 == 0) { ticks(1); clearItems(); }
        }
        ArsThaumaturgia.LOGGER.info("SELFTEST barter: {} trades gave {} currency and {} items, quicksilver item {}", trades, back, loot, quick);
        check(loot > trades / 2, "The Pech jar gave only " + loot + " items for " + trades + " nuggets");
        check(back < trades * 0.8, "The Pech jar pays back " + back + " currency for " + trades);
    }

    private BlockPos jarA, jarB;

    private Starbuncle courier() {
        jarA = at.offset(-6, 0, 0);
        jarB = at.offset(-2, 0, 0);
        put(jarA, TTBlocks.JAR_NORMAL.get().defaultBlockState());
        put(jarB, TTBlocks.JAR_NORMAL.get().defaultBlockState());
        storage(jarA).insert(ordo(), 40, false);
        use(at.offset(-4, -1, 2), new ItemStack(ItemsRegistry.STARBUNCLE_CHARM.get()));
        com.leclowndu93150.thaumaturge.content.research.ResearchManager.complete(player, ArsThaumaturgia.id("critter_helpers"));
        Starbuncle starby = starby();
        click(starby, new ItemStack(TTItems.PHIAL.get()));
        check(starby.dynamicBehavior instanceof EssentiaCourierBehavior, "The Phial did not make a courier");
        ItemStack wand = new ItemStack(ItemsRegistry.DOMINION_ROD.get());
        use(jarA, wand);
        click(starby, wand);
        click(starby, wand);
        use(jarB, wand);
        var c = (EssentiaCourierBehavior) starby.dynamicBehavior;
        check(jarA.equals(c.from) && jarB.equals(c.to), "Wand links are " + c.from + " and " + c.to);
        return starby;
    }

    private Starbuncle starby() {
        return level.getEntitiesOfClass(Starbuncle.class, new AABB(at).inflate(16), Entity::isAlive).get(0);
    }

    private int essentia() {
        int sum = 0;
        for (BlockPos p : List.of(jarA, jarB)) for (AspectInstance i : storage(p).contents().entries()) sum += i.amount();
        for (Starbuncle s : level.getEntitiesOfClass(Starbuncle.class, new AABB(at).inflate(16), Entity::isAlive)) {
            if (s.dynamicBehavior instanceof EssentiaCourierBehavior c) sum += c.carried;
        }
        return sum;
    }

    private void courierDispel() {
        Starbuncle starby = courier();
        var c = (EssentiaCourierBehavior) starby.dynamicBehavior;
        if (!check(until(1200, () -> c.carried > 0), "The courier never picked anything up")) return;
        starby.saveWithoutId(new CompoundTag()); // the world saves while it walks
        if (!check(until(1200, () -> c.carried == 0), "The courier never delivered")) return;
        for (int i = 0; i < 2; i++) {
            starby().onDispel(player);
            ticks(2);
            ItemEntity charm = level.getEntitiesOfClass(ItemEntity.class, new AABB(at).inflate(16),
                    e -> e.getItem().is(ItemsRegistry.STARBUNCLE_CHARM.get())).get(0);
            ItemStack stack = charm.getItem().copy();
            charm.discard();
            use(at.offset(-4, -1, 2), stack);
            ticks(60);
        }
        check(until(2400, () -> storage(jarA).contents().entries().isEmpty()), "The courier lost its links when it was placed again");
        ticks(200);
        check(essentia() == 40, "40 essentia turned into " + essentia());
    }

    private void courierOff() {
        Starbuncle starby = courier();
        var c = (EssentiaCourierBehavior) starby.dynamicBehavior;
        if (!check(until(1200, () -> c.carried > 0), "The courier never picked anything up")) return;
        click(starby, new ItemStack(TTItems.PHIAL.get()));
        check(!(starby.dynamicBehavior instanceof EssentiaCourierBehavior), "The Phial did not switch the courier off");
        check(essentia() == 40, "Switching the courier off left " + essentia() + " of 40 essentia");
    }

    private void courierGone() {
        ItemStack wand = new ItemStack(ItemsRegistry.DOMINION_ROD.get());
        for (boolean phial : new boolean[]{true, false}) {
            clearItems();
            Starbuncle starby = courier();
            var c = (EssentiaCourierBehavior) starby.dynamicBehavior;
            c.carried = 16;
            c.carriedAspect = ResourceLocation.parse("another_mod:gone");
            ticks(200);
            check(c.carried == 16, "A courier threw its cargo away on the way, " + c.carried + " of 16 left");
            if (phial) {
                click(starby, new ItemStack(TTItems.PHIAL.get()));
                check(!(starby.dynamicBehavior instanceof EssentiaCourierBehavior), "The Phial did not switch off a courier whose aspect is gone");
            } else {
                player.setShiftKeyDown(true);
                click(starby, wand);
                player.setShiftKeyDown(false);
                check(c.carried == 0 && c.from == null && c.to == null, "The wand did not clear a courier whose aspect is gone, " + c.carried + " carried");
            }
            starby.discard();
        }
    }

    private void wisp() throws Exception {
        Entity wisp = familiar("familiar_wisp");
        BlockPos here = player.blockPosition();
        AuraHelper.drainVis(level, here, 100, false);
        var mana = CapabilityRegistry.getMana(player);
        mana.setMana(mana.getMaxMana());
        double manaBefore = mana.getCurrentMana();
        float visBefore = AuraHelper.getVis(level, here);
        var book = new ItemStack(BuiltInRegistries.ITEM.get(ResourceLocation.parse("ars_nouveau:archmage_spell_book")));
        book.set(DataComponentRegistry.SPELL_CASTER.get(), book.getOrDefault(DataComponentRegistry.SPELL_CASTER.get(), new SpellCaster())
                .setSpell(new Spell(MethodSelf.INSTANCE, EffectIgnite.INSTANCE)));
        player.setItemInHand(InteractionHand.MAIN_HAND, book);
        var caster = SpellCasterRegistry.from(book);
        caster.castSpell(level, player, InteractionHand.MAIN_HAND, Component.literal("invalid"), caster.getSpell());
        double paid = manaBefore - mana.getCurrentMana();
        float gain = AuraHelper.getVis(level, here) - visBefore;
        ArsThaumaturgia.LOGGER.info("SELFTEST wisp: Ars cast paid {} mana and gave {} vis", paid, gain);
        check(paid > 0, "The Ars cast cost no mana");
        check(gain > 0 && gain <= paid * 0.002, "The Wisp gave " + gain + " vis for " + paid + " mana");

        var focus = new ItemStack(com.arsthaumaturgia.registry.ATRegistry.SOURCE_FOCUS_NOVICE.get());
        com.arsthaumaturgia.registry.ATRegistry.SOURCE_FOCUS_NOVICE.get().bindSpell(focus, new Spell(MethodSelf.INSTANCE, EffectIgnite.INSTANCE), null);
        com.leclowndu93150.thaumaturge.content.research.ResearchManager.complete(player, ArsThaumaturgia.id("source_foci"));
        var wand = new ItemStack(TTItems.WAND.get());
        TTItems.WAND.get().socketFocus(wand, focus);
        var primals = TTAspects.PRIMALS;
        for (var p : primals) com.leclowndu93150.thaumaturge.content.wands.WandVisHelper.storeVis(wand, p, 2000);
        player.setItemInHand(InteractionHand.MAIN_HAND, wand);
        mana.setMana(10);
        int before = 0, after = 0;
        for (var p : primals) before += com.leclowndu93150.thaumaturge.content.wands.WandVisHelper.getVis(wand, p);
        TTItems.WAND.get().use(level, player, InteractionHand.MAIN_HAND);
        for (var p : primals) after += com.leclowndu93150.thaumaturge.content.wands.WandVisHelper.getVis(wand, p);
        float vis = (before - after) / 100f;
        double refund = mana.getCurrentMana() - 10;
        ArsThaumaturgia.LOGGER.info("SELFTEST wisp: wand cast paid {} vis and gave {} mana", vis, refund);
        check(vis > 0, "The wand cast cost no vis");
        check(refund > 0 && refund <= vis * 5.01, "The Wisp gave " + refund + " mana for " + vis + " vis");
        player.clearFire();
        wisp.discard();
    }

    private void wixie(boolean interfaces) throws Exception {
        Block face = BuiltInRegistries.BLOCK.get(ResourceLocation.parse("thaumaturgictinkerer:transvector_interface"));
        if (interfaces && face == Blocks.AIR) {
            ArsThaumaturgia.LOGGER.info("SELFTEST wixie interfaces skipped, Thaumaturgic Tinkerer is not loaded");
            return;
        }
        BlockPos pot = at.offset(-4, 1, 0), cap = pot.above();
        put(pot.below(), Blocks.MAGMA_BLOCK.defaultBlockState());
        put(pot, TTBlocks.CRUCIBLE.get().defaultBlockState());
        use(pot, new ItemStack(Items.WATER_BUCKET));
        var crucible = (com.leclowndu93150.thaumaturge.content.crucible.BlockEntityCrucible) level.getBlockEntity(pot);
        check(until(400, () -> crucible.getHeat() >= WixieCrucibleCapBlockEntity.BOILING_HEAT + 20), "The crucible never boiled");
        put(cap, ATCritters.WIXIE_CRUCIBLE_CAP.get().defaultBlockState());
        var recipes = level.getRecipeManager().getAllRecipesFor(TTRecipeTypes.CRUCIBLE.get()).stream().map(h -> h.value()).toList();
        var recipe = recipes.stream()
                .filter(r -> recipes.stream().filter(o -> ItemStack.isSameItem(o.rawResult(), r.rawResult())).count() == 1)
                .filter(r -> r.catalyst().getItems().length > 0 && r.aspects().entries().size() == 1 && r.aspects().entries().get(0).amount() >= 2)
                .findFirst().orElseThrow();
        AspectInstance need = recipe.aspects().entries().get(0);
        put(cap.north(), Blocks.CHEST.defaultBlockState());
        Container store = (Container) level.getBlockEntity(cap.north());
        store.setItem(0, recipe.catalyst().getItems()[0].copyWithCount(1));
        ArsThaumaturgia.LOGGER.info("SELFTEST wixie makes {} from {} and {}", recipe.rawResult(), store.getItem(0), need);
        BlockPos jar = cap.offset(-2, 0, 2);
        put(jar, TTBlocks.JAR_NORMAL.get().defaultBlockState());
        storage(jar).insert(need.aspect(), interfaces ? need.amount() / 2 : need.amount(), false);
        if (interfaces) for (BlockPos p : List.of(jar.west(), jar.south(), jar.above())) {
            put(p, face.defaultBlockState());
            BlockEntity be = level.getBlockEntity(p);
            be.getClass().getMethod("link", BlockPos.class).invoke(be, jar);
        }
        ISourceCap s1 = sourceJar(cap.offset(2, 0, 1), interfaces ? 1000 : 60), s2 = sourceJar(cap.offset(2, 0, -1), interfaces ? 0 : 60);
        // Ars kills an unbound Wixie on its first tick. Give it a real home beside the crucible.
        BlockPos home = pot.east();
        put(home, BlockRegistry.WIXIE_CAULDRON.get().defaultBlockState());
        // A new cauldron takes 50 Source for itself and calls a second Wixie, so it starts filled and settled.
        var cauldron = (com.hollingsworth.arsnouveau.common.block.tile.WixieCauldronTile) level.getBlockEntity(home);
        cauldron.hasSource = true;
        cauldron.converted = true;
        EntityWixie wixie = new EntityWixie(level, home);
        wixie.moveTo(cap.getX() + 1.5, cap.getY(), cap.getZ() + 0.5);
        level.addFreshEntity(wixie);
        cauldron.entityID = wixie.getId();
        ((WixieCrucibleCapBlockEntity) level.getBlockEntity(cap)).setTarget(recipe.rawResult());
        boolean crafted = until(400, () -> store.getItem(0).isEmpty() || !ItemStack.isSameItem(store.getItem(0), recipe.catalyst().getItems()[0]));
        check(wixie.isAlive(), "Wixie died before the cap could work");
        if (interfaces) {
            check(!crafted, "The cap crafted " + recipe.rawResult() + " with " + need.amount() / 2 + " of " + need.amount() + " essentia");
            check(s1.getSource() == 1000, "A refused craft left " + s1.getSource() + " of 1000 Source");
            int left = storage(jar).contents().entries().stream().mapToInt(AspectInstance::amount).sum();
            check(left == need.amount() / 2, "A refused craft left " + left + " essentia");
        } else {
            check(crafted, "The cap did not craft " + recipe.rawResult() + " with 60 Source in each of two jars, heat " + crucible.getHeat()
                    + ", essentia " + storage(jar).contents().entries() + ", chest " + store.getItem(0) + ", wixie alive " + wixie.isAlive());
            check(crucible.getTank().getFluidAmount() == 950, "The craft left " + crucible.getTank().getFluidAmount() + " water, wanted 950");
            for (var each : recipes) {
                ItemStack named = each.rawResult().copy();
                named.set(net.minecraft.core.component.DataComponents.CUSTOM_NAME, net.minecraft.network.chat.Component.literal("Mine"));
                var found = WixieCrucibleCapBlockEntity.findRecipe(level, named);
                check(found != null && ItemStack.isSameItemSameComponents(found.rawResult(), each.rawResult()), "A renamed " + each.rawResult() + " is not known to the cap");
            }
            check(s1.getSource() + s2.getSource() == 20, "The craft left " + (s1.getSource() + s2.getSource()) + " Source, wanted 20");
        }
        wixie.discard();
    }

    // --- world generation ---

    private void groves() {
        var key = ResourceKey.create(Registries.BIOME, ResourceLocation.parse("thaumaturge:magical_forest"));
        var found = level.findClosestBiome3d(b -> b.is(key), origin, 6400, 32, 64);
        if (!check(found != null, "No Magical Forest within 6400 blocks")) return;
        ChunkPos mid = new ChunkPos(found.getFirst());
        Block pedestal = BuiltInRegistries.BLOCK.get(ResourceLocation.parse("thaumaturge:pedestal_ancient"));
        int forest = 0, groves = 0;
        for (int x = -10; x <= 10; x++) for (int z = -10; z <= 10; z++) {
            var chunk = level.getChunk(mid.x + x, mid.z + z, ChunkStatus.FULL, true);
            BlockPos c = chunk.getPos().getMiddleBlockPosition(0);
            int y = chunk.getHeight(net.minecraft.world.level.levelgen.Heightmap.Types.WORLD_SURFACE, c.getX(), c.getZ());
            if (level.getBiome(c.atY(y)).is(key)) forest++;
            for (BlockPos p : chunk.getBlockEntitiesPos()) if (chunk.getBlockState(p).is(pedestal)) groves++;
            touch();
        }
        ArsThaumaturgia.LOGGER.info("SELFTEST groves: {} pedestals in {} Magical Forest chunks of 441", groves, forest);
        check(forest > 40, "Only " + forest + " Magical Forest chunks to look at");
        check(groves > 0, "No Aura Grove grew in " + forest + " Magical Forest chunks");
        check(groves <= forest / 10 + 2, groves + " Aura Groves in " + forest + " Magical Forest chunks is too many");
    }

    // --- helpers ---

    void scene(String name, Scene play) {
        scene = name;
        int before = failures.size();
        long start = Util.getMillis();
        try {
            at = new BlockPos(origin.getX(), 140 + 12 * (floors++ % 12), origin.getZ());
            clearFloor();
            player.getInventory().clearContent();
            player.setHealth(player.getMaxHealth());
            stand(at);
            play.play();
        } catch (Throwable t) {
            ArsThaumaturgia.LOGGER.error("SELFTEST {} threw", name, t);
            failures.add(name + ": " + t);
        }
        discardEntities();
        for (SealEntity s : SealHandler.getSealsInRange(level, at, 24)) SealHandler.removeSealEntity(level, s.pos(), true);
        // Later tests build close above and below. A Sourcelink left standing here would fill their jars.
        clearFloor();
        discardEntities();
        ArsThaumaturgia.LOGGER.info("SELFTEST scene '{}' {} in {} ms", name, failures.size() == before ? "passed" : "FAILED", Util.getMillis() - start);
    }

    private void clearFloor() {
        for (int x = -14; x <= 14; x++) for (int z = -8; z <= 8; z++) for (int y = -5; y <= 6; y++) {
            level.setBlock(at.offset(x, y, z), (y == -1 ? Blocks.STONE : Blocks.AIR).defaultBlockState(), Block.UPDATE_CLIENTS);
        }
    }

    private void discardEntities() {
        for (Entity e : level.getEntities((Entity) null, new AABB(at).inflate(20, 7, 20), e -> !(e instanceof net.minecraft.world.entity.player.Player))) e.discard();
    }

    boolean check(boolean ok, String message) {
        if (!ok) failures.add(scene + ": " + message);
        return ok;
    }

    private void touch() {
        try {
            nextTick.setLong(server, Util.getNanos());
        } catch (IllegalAccessException e) {
            throw new IllegalStateException(e);
        }
    }

    void ticks(int count) {
        until(count, () -> false);
    }

    boolean until(int max, BooleanSupplier done) {
        for (int i = 0; i < max; i++) {
            if (done.getAsBoolean()) return true;
            touch();
            server.tickServer(() -> true);
            while (level.getChunkSource().pollTask()) touch();
        }
        return done.getAsBoolean();
    }

    private void join() {
        var info = ClientInformation.createDefault();
        var profile = new GameProfile(UUID.randomUUID(), "CritterTester");
        player = new ServerPlayer(server, level, profile, info);
        Connection connection = new Connection(PacketFlow.SERVERBOUND);
        new EmbeddedChannel(connection);
        NetworkRegistry.configureMockConnection(connection);
        server.getPlayerList().placeNewPlayer(connection, player, new CommonListenerCookie(profile, 0, info, false));
        player.setGameMode(GameType.SURVIVAL);
    }

    void stand(BlockPos pos) {
        player.moveTo(pos.getX() + 0.5, pos.getY(), pos.getZ() + 0.5, 0, 0);
        player.setDeltaMovement(Vec3.ZERO);
    }

    void put(BlockPos pos, BlockState state) {
        level.setBlockAndUpdate(pos, state);
    }

    void use(BlockPos pos, ItemStack stack) {
        player.setItemInHand(InteractionHand.MAIN_HAND, stack);
        player.gameMode.useItemOn(player, level, player.getMainHandItem(), InteractionHand.MAIN_HAND,
                new BlockHitResult(Vec3.atCenterOf(pos).add(0, 0.5, 0), Direction.UP, pos, false));
    }

    private void click(Entity target, ItemStack stack) {
        player.setItemInHand(InteractionHand.MAIN_HAND, stack);
        player.interactOn(target, InteractionHand.MAIN_HAND);
    }

    ItemEntity drop(ItemStack stack, Vec3 pos) {
        ItemEntity item = new ItemEntity(level, pos.x, pos.y + 0.2, pos.z, stack, 0, 0, 0);
        level.addFreshEntity(item);
        return item;
    }

    private int held(Predicate<ItemStack> want) {
        int n = 0;
        for (int i = 0; i < player.getInventory().getContainerSize(); i++) {
            ItemStack s = player.getInventory().getItem(i);
            if (!s.isEmpty() && want.test(s)) n += s.getCount();
        }
        return n;
    }

    int lying(Predicate<ItemStack> want) {
        return level.getEntitiesOfClass(ItemEntity.class, new AABB(at).inflate(24, 6, 24), e -> e.isAlive() && want.test(e.getItem()))
                .stream().mapToInt(e -> e.getItem().getCount()).sum();
    }

    void clearItems() {
        level.getEntitiesOfClass(ItemEntity.class, new AABB(at).inflate(24, 6, 24)).forEach(Entity::discard);
    }

    private Entity familiar(String name) {
        var id = ArsThaumaturgia.id(name);
        CapabilityRegistry.getPlayerDataCap(player).unlockFamiliar(FamiliarRegistry.getFamiliarHolderMap().get(id));
        new PacketSummonFamiliar(id).onServerReceived(server, player);
        ticks(5);
        var type = BuiltInRegistries.ENTITY_TYPE.get(id);
        var found = level.getEntities((Entity) null, new AABB(at).inflate(16), e -> e.getType() == type && e.isAlive());
        if (found.isEmpty()) throw new IllegalStateException(name + " was not summoned");
        return found.get(0);
    }

    private EntityThaumaturgeGolem golem(BlockPos pos, String material, String addon) {
        GolemMaterial mat = ATCritters.GOLEM_MATERIALS.getEntries().stream().filter(h -> h.getId().getPath().equals(material)).findFirst().orElseThrow().get();
        GolemProperties props = GolemProperties.createDefault().withMaterial(mat);
        if (addon != null) {
            GolemAddon part = ATCritters.GOLEM_ADDONS.getEntries().stream().filter(h -> h.getId().getPath().equals(addon)).findFirst().orElseThrow().get();
            props = props.withAddon(part);
        }
        ItemStack placer = new ItemStack(TTItems.GOLEM_PLACER.get());
        placer.set(TTDataComponents.GOLEM_PROPERTIES.get(), props);
        use(pos.below(), placer);
        List<EntityThaumaturgeGolem> found = new ArrayList<>(level.getEntitiesOfClass(EntityThaumaturgeGolem.class, new AABB(pos).inflate(2), Entity::isAlive));
        if (found.isEmpty()) throw new IllegalStateException("No golem was placed");
        return found.get(0);
    }

    private SealPos seal(BlockPos pos, Direction face, String id, SealType type) {
        SealPos seal = new SealPos(pos, face);
        if (!SealHandler.place(level, seal, ArsThaumaturgia.id(id), type, player)) throw new IllegalStateException("Seal " + id + " was not placed");
        return seal;
    }

    ISourceCap sourceJar(BlockPos pos, int source) {
        put(pos, BlockRegistry.SOURCE_JAR.get().defaultBlockState());
        ISourceCap cap = level.getCapability(CapabilityRegistry.SOURCE_CAPABILITY, pos, null);
        if (source > 0) cap.receiveSource(source, false);
        return cap;
    }

    IEssentiaStorage storage(BlockPos pos) {
        return EssentiaCourierBehavior.storage(level, pos);
    }

    private Holder<IAspect> ordo() {
        return level.registryAccess().registryOrThrow(IAspect.REGISTRY_KEY).getHolderOrThrow(TTAspects.ORDO);
    }
}
