package com.arsthaumaturgia;

import com.arsthaumaturgia.compat.OptionalCompat;
import com.arsthaumaturgia.data.ATDataTables;
import com.hollingsworth.arsnouveau.api.perk.ITickablePerk;
import com.hollingsworth.arsnouveau.api.registry.PerkRegistry;
import com.hollingsworth.arsnouveau.api.spell.AbstractSpellPart;
import com.hollingsworth.arsnouveau.api.spell.Spell;
import com.hollingsworth.arsnouveau.api.spell.SpellCaster;
import com.hollingsworth.arsnouveau.api.util.PerkUtil;
import com.hollingsworth.arsnouveau.common.items.PerkItem;
import com.hollingsworth.arsnouveau.common.network.PacketCastSpell;
import com.hollingsworth.arsnouveau.common.perk.RepairingPerk;
import com.hollingsworth.arsnouveau.common.spell.effect.EffectHarm;
import com.hollingsworth.arsnouveau.common.spell.method.MethodTouch;
import com.hollingsworth.arsnouveau.setup.registry.CapabilityRegistry;
import com.hollingsworth.arsnouveau.setup.registry.DataComponentRegistry;
import com.leclowndu93150.thaumaturge.api.items.GogglesAccess;
import com.leclowndu93150.thaumaturge.api.research.IResearchEntry;
import com.leclowndu93150.thaumaturge.api.warp.WarpHelper;
import com.leclowndu93150.thaumaturge.api.warp.WarpType;
import com.leclowndu93150.thaumaturge.content.research.ResearchManager;
import com.mojang.authlib.GameProfile;
import io.netty.buffer.Unpooled;
import io.netty.channel.embedded.EmbeddedChannel;
import net.minecraft.commands.arguments.EntityAnchorArgument;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.Connection;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.protocol.PacketFlow;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.network.CommonListenerCookie;
import net.minecraft.world.Difficulty;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.EquipmentSlotGroup;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.component.ItemAttributeModifiers;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.network.registration.NetworkRegistry;

import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

/** Logged-in players wear and use the gear while the server ticks. */
final class GearSelfTest {
    private final MinecraftServer server;
    private final ServerLevel level;
    private final List<String> failures;
    private final List<ServerPlayer> online = new ArrayList<>();
    private final BlockPos base;

    private GearSelfTest(ServerLevel level, List<String> failures) {
        this.server = level.getServer();
        this.level = level;
        this.failures = failures;
        var spawn = level.getChunkAt(level.getSharedSpawnPos()).getPos();
        this.base = new BlockPos(spawn.getBlockX(8), 180, spawn.getBlockZ(8));
    }

    static void run(ServerLevel level, List<String> failures) {
        new GearSelfTest(level, failures).runAll();
    }

    private interface Scene {
        void play() throws Exception;
    }

    private void runAll() {
        for (int x = -1; x <= 1; x++) for (int z = -1; z <= 1; z++) level.setChunkForced((base.getX() >> 4) + x, (base.getZ() >> 4) + z, true);
        Difficulty difficulty = level.getDifficulty();
        server.setDifficulty(Difficulty.NORMAL, true);
        scene("mage robes", this::robes);
        scene("threads on the mage robes", this::robeThreads);
        if (OptionalCompat.active(OptionalCompat.EXPLORATION)) {
            scene("threads on Meteor Boots", () -> threads("thaumaturgicexploration:meteor_boots"));
            scene("threads on Comet Boots", () -> threads("thaumaturgicexploration:comet_boots"));
            scene("Repairing on Meteor Boots", this::repairing);
        }
        scene("Thread of Revealing", this::revealing);
        scene("Thread of Runic Warding", this::runicWarding);
        clear();
        server.setDifficulty(difficulty, true);
    }

    private void scene(String name, Scene scene) {
        clear();
        int before = failures.size();
        try {
            scene.play();
        } catch (Throwable t) {
            failures.add("gear, " + name + ": " + t);
            ArsThaumaturgia.LOGGER.error("Gear scene {} threw", name, t);
        }
        ArsThaumaturgia.LOGGER.info("SELFTEST gear {}: {}", name, failures.size() == before ? "ok" : "FAILED");
        for (ServerPlayer player : List.copyOf(online)) logout(player);
    }

    private void check(boolean ok, String message) {
        if (!ok) failures.add("gear, " + message);
    }

    // --- stage ---

    private void clear() {
        for (BlockPos pos : BlockPos.betweenClosed(base.offset(-10, -1, -10), base.offset(10, 8, 10))) {
            level.setBlock(pos, (pos.getY() < base.getY() ? Blocks.STONE : Blocks.AIR).defaultBlockState(), 2);
        }
        for (Entity e : level.getEntities((Entity) null, new AABB(base).inflate(24), e -> !(e instanceof ServerPlayer))) e.discard();
    }

    private void advance(int ticks) {
        for (int i = 0; i < ticks; i++) {
            server.tickServer(() -> true);
            for (ServerPlayer player : List.copyOf(online)) player.doTick();
        }
    }

    private ServerPlayer login(String name) {
        var profile = new GameProfile(UUID.randomUUID(), name);
        var cookie = CommonListenerCookie.createInitial(profile, false);
        var player = new ServerPlayer(server, level, profile, cookie.clientInformation());
        var connection = new Connection(PacketFlow.SERVERBOUND);
        new EmbeddedChannel(connection);
        NetworkRegistry.configureMockConnection(connection);
        server.getPlayerList().placeNewPlayer(connection, player, cookie);
        player.setGameMode(GameType.SURVIVAL);
        player.setNoGravity(true);
        online.add(player);
        stand(player, base);
        level.registryAccess().registryOrThrow(IResearchEntry.REGISTRY_KEY).keySet().forEach(id -> ResearchManager.complete(player, id));
        advance(80);
        stand(player, base);
        player.getInventory().clearContent();
        return player;
    }

    private void logout(ServerPlayer player) {
        online.remove(player);
        server.getPlayerList().remove(player);
    }

    private static void stand(ServerPlayer player, BlockPos pos) {
        player.moveTo(pos.getX() + 0.5, pos.getY(), pos.getZ() + 0.5, 180, 0);
        player.setYHeadRot(180);
        player.setDeltaMovement(Vec3.ZERO);
        player.setOnGround(true);
    }

    private static ItemStack stack(String id) {
        return new ItemStack(BuiltInRegistries.ITEM.get(ResourceLocation.parse(id)));
    }

    private static void use(ServerPlayer player, ItemStack stack) {
        player.setItemInHand(InteractionHand.MAIN_HAND, stack);
        player.gameMode.useItem(player, player.serverLevel(), stack, InteractionHand.MAIN_HAND);
    }

    private void click(ServerPlayer player, ItemStack held, BlockPos pos) {
        player.setItemInHand(InteractionHand.MAIN_HAND, held);
        player.gameMode.useItemOn(player, level, held, InteractionHand.MAIN_HAND,
                new BlockHitResult(Vec3.atCenterOf(pos).add(0, 0.5, 0), Direction.UP, pos, false));
    }

    private static double mana(ServerPlayer player) {
        return CapabilityRegistry.getMana(player).getCurrentMana();
    }

    private static void fill(ServerPlayer player) {
        var mana = CapabilityRegistry.getMana(player);
        mana.setMaxMana(1000);
        mana.setMana(1000);
    }

    private void advanceWithMana(ServerPlayer player, int ticks) {
        for (int i = 0; i < ticks; i++) {
            fill(player);
            advance(1);
        }
    }

    /** Casts from a spell book and returns the Mana it took. */
    private static double cast(ServerPlayer player, Vec3 aim, AbstractSpellPart... parts) {
        var book = stack("ars_nouveau:archmage_spell_book");
        book.set(DataComponentRegistry.SPELL_CASTER.get(), new SpellCaster().setSpell(new Spell(parts)));
        fill(player);
        player.lookAt(EntityAnchorArgument.Anchor.EYES, aim);
        use(player, book);
        // The client answers the click with this packet, and the server casts.
        var buf = new RegistryFriendlyByteBuf(Unpooled.buffer(), player.registryAccess());
        buf.writeInt(0);
        buf.writeFloat(player.getXRot());
        buf.writeFloat(player.getYRot());
        buf.writeEnum(InteractionHand.MAIN_HAND);
        buf.writeBoolean(false);
        new PacketCastSpell(buf).onServerReceived(player.server, player);
        return 1000 - mana(player);
    }

    private Mob golem(BlockPos pos) {
        var golem = EntityType.IRON_GOLEM.create(level);
        golem.setNoAi(true);
        golem.setPos(Vec3.atBottomCenterOf(pos));
        level.addFreshEntity(golem);
        return golem;
    }

    // --- Brass Mage Robes ---

    private void robes() {
        var player = login("ATRobes");
        var golem = golem(base.north(2));
        Vec3 aim = golem.getBoundingBox().getCenter();
        AbstractSpellPart[] spell = {MethodTouch.INSTANCE, EffectHarm.INSTANCE, EffectHarm.INSTANCE};
        double plain = cast(player, aim, spell);
        advance(20);
        int promised = 0;
        for (String piece : List.of("circlet", "robe", "leggings", "boots")) {
            var stack = stack("ars_thaumaturgia:brass_mage_" + piece);
            promised += ATDataTables.mageRobe(BuiltInRegistries.ITEM.getKey(stack.getItem())).discount();
            use(player, stack);
        }
        check(!player.getItemBySlot(EquipmentSlot.HEAD).isEmpty() && !player.getItemBySlot(EquipmentSlot.FEET).isEmpty(), "the robes could not be put on");
        advance(20);
        double worn = cast(player, aim, spell);
        ArsThaumaturgia.LOGGER.info("SELFTEST robes: a {} Mana spell costs {} in the full set, promised {} less", plain, worn, promised);
        check(plain > promised, "the spell was not cast: " + plain);
        check(promised == 12, "the full set promises " + promised + " Mana off, not 12");
        check(Math.abs(plain - worn - promised) < 0.01, "the full set took " + (plain - worn) + " Mana off a spell, not " + promised);
    }

    // --- threads ---

    /** Puts one thread into gear at a real Alteration Table and returns the gear, or null when the table refused. */
    private ItemStack sew(ServerPlayer player, ItemStack gear, ItemStack thread) {
        BlockPos foot = base.north(2);
        BlockPos head = foot.north();
        if (level.isEmptyBlock(foot)) {
            player.setYRot(180);
            click(player, stack("ars_nouveau:alteration_table"), foot.below());
        }
        player.getInventory().clearContent();
        click(player, gear, head);
        if (!player.getMainHandItem().isEmpty()) return null;
        click(player, thread, foot);
        boolean taken = player.getMainHandItem().isEmpty();
        click(player, ItemStack.EMPTY, head);
        ItemStack back = player.getInventory().items.stream().filter(s -> s.is(gear.getItem()) || !s.isEmpty() && !(s.getItem() instanceof PerkItem))
                .findFirst().orElse(ItemStack.EMPTY).copy();
        player.getInventory().clearContent();
        return taken ? back : null;
    }

    private static ItemStack upgraded(String id) {
        var gear = stack(id);
        var holder = PerkUtil.getPerkHolder(gear);
        if (holder != null) gear.set(DataComponentRegistry.ARMOR_PERKS, holder.setTier(2));
        return gear;
    }

    /** One thread sewn on at the table for each piece, worn and taken off again. */
    private void robeThreads() {
        var player = login("ATRobeThreads");
        for (String piece : List.of("circlet", "robe", "leggings", "boots")) {
            String id = "ars_thaumaturgia:brass_mage_" + piece;
            for (PerkItem thread : PerkRegistry.getPerkItemMap().values()) {
                if (thread.perk == null || BuiltInRegistries.ITEM.getKey(thread).getPath().equals("blank_thread")) continue;
                String name = thread.perk.getRegistryName().toString();
                var sewn = sew(player, stack(id), new ItemStack(thread));
                if (thread.perk.minimumSlot().value() > 1) {
                    check(sewn == null, name + " needs a bigger slot, but " + id + " took it");
                    continue;
                }
                check(sewn != null, "the Alteration Table refused " + name + " for " + id);
                if (sewn == null) continue;
                var slot = ((net.minecraft.world.item.ArmorItem) sewn.getItem()).getType().getSlot();
                var expected = thread.perk.applyAttributeModifiers(ItemAttributeModifiers.EMPTY, sewn, 1, EquipmentSlotGroup.bySlot(slot)).modifiers();
                use(player, sewn);
                advance(2);
                check(PerkUtil.countForPerk(thread.perk, player) == 1, name + " is not worn with " + id);
                for (var entry : expected) {
                    var has = player.getAttribute(entry.attribute()) == null ? null : player.getAttribute(entry.attribute()).getModifier(entry.modifier().id());
                    check(has != null && has.amount() == entry.modifier().amount(), name + " on " + id + " gives " + (has == null ? "nothing" : has.amount()));
                }
                if (name.endsWith("runic_warding")) ticking(player, name, id);
                player.getInventory().armor.set(slot.getIndex(), ItemStack.EMPTY);
                advance(2);
                for (var entry : expected) {
                    check(player.getAttribute(entry.attribute()) == null || !player.getAttribute(entry.attribute()).hasModifier(entry.modifier().id()),
                            name + " stayed after " + id + " came off");
                }
                player.removeAllEffects();
            }
        }
    }

    private void threads(String id) {
        var player = login("ATThreads");
        int taken = 0;
        List<String> refused = new ArrayList<>();
        for (PerkItem thread : PerkRegistry.getPerkItemMap().values()) {
            if (thread.perk == null || BuiltInRegistries.ITEM.getKey(thread).getPath().equals("blank_thread")) continue;
            String name = thread.perk.getRegistryName().toString();
            var boots = sew(player, upgraded(id), new ItemStack(thread));
            if (boots == null) {
                refused.add(name);
                continue;
            }
            taken++;
            var expected = thread.perk.applyAttributeModifiers(ItemAttributeModifiers.EMPTY, boots, 3, EquipmentSlotGroup.FEET).modifiers();
            use(player, boots);
            advance(2);
            check(PerkUtil.countForPerk(thread.perk, player) == 3, name + " is not worn with " + id);
            for (var entry : expected) {
                var has = player.getAttribute(entry.attribute()) == null ? null : player.getAttribute(entry.attribute()).getModifier(entry.modifier().id());
                check(has != null && has.amount() == entry.modifier().amount(), name + " on " + id + " gives " + (has == null ? "nothing" : has.amount()));
            }
            if (thread.perk instanceof ITickablePerk) ticking(player, name, id);
            player.getInventory().armor.set(EquipmentSlot.FEET.getIndex(), ItemStack.EMPTY);
            advance(2);
            for (var entry : expected) {
                check(player.getAttribute(entry.attribute()) == null || !player.getAttribute(entry.attribute()).hasModifier(entry.modifier().id()),
                        name + " stayed after the boots came off");
            }
            player.removeAllEffects();
        }
        ArsThaumaturgia.LOGGER.info("SELFTEST {}: the table took {} threads, refused {}", id, taken, refused);
        check(refused.isEmpty(), "the Alteration Table refused " + refused.size() + " threads for " + id + ": " + refused);
    }

    private void ticking(ServerPlayer player, String name, String id) {
        if (name.endsWith("runic_warding")) {
            advanceWithMana(player, 110);
            check(player.getAbsorptionAmount() > 0, name + " on " + id + " gave no shield");
        } else if (name.endsWith("warp_warding")) {
            WarpHelper.addWarp(player, 5, WarpType.TEMPORARY);
            int before = WarpHelper.getWarp(player).get(WarpType.TEMPORARY);
            double lowest = 1000;
            for (int i = 0; i < 165; i++) {
                advance(1);
                lowest = Math.min(lowest, WarpHelper.getWarp(player).get(WarpType.TEMPORARY));
            }
            int left = (int) lowest;
            check(before - left >= 1 && before - left <= 2, name + " on " + id + " calmed " + (before - left) + " Warp in 165 ticks");
            WarpHelper.addWarp(player, -left, WarpType.TEMPORARY);
        }
    }

    private void repairing() {
        var player = login("ATRepair");
        var boots = sew(player, upgraded("thaumaturgicexploration:meteor_boots"), new ItemStack(PerkRegistry.getPerkItemMap().get(RepairingPerk.INSTANCE.getRegistryName())));
        check(boots != null, "the Alteration Table refused Repairing");
        if (boots == null) return;
        boots.setDamageValue(50);
        use(player, boots);
        advanceWithMana(player, 205);
        int mended = 50 - player.getItemBySlot(EquipmentSlot.FEET).getDamageValue();
        check(mended == 4 || mended == 8, "Repairing mended " + mended + " damage on the boots in 205 ticks");
        int before = player.getItemBySlot(EquipmentSlot.FEET).getDamageValue();
        float health = player.getHealth();
        player.hurt(level.damageSources().cactus(), 8);
        check(player.getHealth() < health, "the cactus did not hurt");
        check(player.getItemBySlot(EquipmentSlot.FEET).getDamageValue() == before, "boots with Repairing in a level 3 slot still wear out");
        // no thread, no free mending
        var plain = stack("thaumaturgicexploration:comet_boots");
        plain.setDamageValue(50);
        player.getInventory().clearContent();
        use(player, plain);
        advanceWithMana(player, 205);
        check(player.getItemBySlot(EquipmentSlot.FEET).getDamageValue() == 50, "boots without Repairing mend themselves");
        player.setHealth(20);
        player.invulnerableTime = 0;
        player.hurt(level.damageSources().cactus(), 8);
        check(player.getItemBySlot(EquipmentSlot.FEET).getDamageValue() > 50, "plain boots no longer wear out");
    }

    private void revealing() {
        var player = login("ATReveal");
        check(!GogglesAccess.wearsRevealingGear(player), "a bare head has goggle sight");
        var hood = sew(player, stack("ars_nouveau:sorcerer_hood"), stack("ars_thaumaturgia:thread_revealing"));
        check(hood != null, "the Alteration Table refused the Thread of Revealing");
        if (hood == null) return;
        use(player, hood);
        advance(2);
        check(GogglesAccess.wearsRevealingGear(player), "the Thread of Revealing gives no goggle sight");
        player.getInventory().armor.set(EquipmentSlot.HEAD.getIndex(), ItemStack.EMPTY);
        advance(2);
        check(!GogglesAccess.wearsRevealingGear(player), "goggle sight stayed after the thread came off");
    }

    private void runicWarding() {
        var player = login("ATWard");
        var hood = sew(player, stack("ars_nouveau:sorcerer_hood"), stack("ars_thaumaturgia:thread_runic_warding"));
        check(hood != null, "the Alteration Table refused the Thread of Runic Warding");
        if (hood == null) return;
        use(player, hood);
        for (int i = 0; i < 101 && player.getAbsorptionAmount() == 0; i++) advanceWithMana(player, 1);
        int bare = 0;
        int paid = 0;
        for (int i = 0; i < 1200; i++) {
            advanceWithMana(player, 1);
            if (player.getAbsorptionAmount() <= 0) bare++;
            if (mana(player) < 970) paid++;
        }
        ArsThaumaturgia.LOGGER.info("SELFTEST runic warding: {} of 1200 ticks without a shield, paid {} times", bare, paid);
        check(bare == 0, "Runic Warding left the wearer without a shield for " + bare + " of 1200 ticks");
        check(paid == 4, "Runic Warding took Mana " + paid + " times in 60 idle seconds, not 4");
    }
}
