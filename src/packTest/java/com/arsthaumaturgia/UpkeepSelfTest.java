package com.arsthaumaturgia;

import com.arsthaumaturgia.critter.ArchwoodGolemEvents;
import com.arsthaumaturgia.critter.FamiliarPech;
import com.arsthaumaturgia.critter.FamiliarWisp;
import com.arsthaumaturgia.data.ATGolemTables;
import com.arsthaumaturgia.glyph.CastTap;
import com.arsthaumaturgia.hooks.FeatureHooks;
import com.arsthaumaturgia.infusion.InfusionSource;
import com.arsthaumaturgia.registry.ATRegistry;
import com.arsthaumaturgia.spell.GlyphEchoBehavior;
import com.arsthaumaturgia.spell.SourceFocusCasts;
import com.hollingsworth.arsnouveau.api.registry.FamiliarRegistry;
import com.hollingsworth.arsnouveau.api.spell.Spell;
import com.hollingsworth.arsnouveau.api.spell.SpellContext;
import com.hollingsworth.arsnouveau.common.block.tile.ArcanePedestalTile;
import com.hollingsworth.arsnouveau.common.block.tile.EnchantingApparatusTile;
import com.hollingsworth.arsnouveau.common.crafting.recipes.EnchantingApparatusRecipe;
import com.hollingsworth.arsnouveau.common.network.PacketSummonFamiliar;
import com.hollingsworth.arsnouveau.common.spell.effect.EffectHarm;
import com.hollingsworth.arsnouveau.common.spell.method.MethodTouch;
import com.hollingsworth.arsnouveau.setup.registry.BlockRegistry;
import com.hollingsworth.arsnouveau.setup.registry.CapabilityRegistry;
import com.leclowndu93150.thaumaturge.api.spell.Spells;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.saveddata.SavedData;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;
import net.neoforged.bus.api.BusBuilder;
import net.neoforged.neoforge.event.server.ServerStoppedEvent;
import org.objectweb.asm.Opcodes;
import org.objectweb.asm.tree.ClassNode;
import org.objectweb.asm.tree.MethodInsnNode;
import org.objectweb.asm.tree.MethodNode;

import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;

/** What the mod keeps between casts, crafts and worlds: familiars, bound spells, hooks and held casts. */
final class UpkeepSelfTest {
    private final RealPathSelfTest t;
    private final ServerLevel level;

    private UpkeepSelfTest(RealPathSelfTest t) {
        this.t = t;
        this.level = t.level;
    }

    static void run(ServerLevel level, List<String> failures) {
        var t = new RealPathSelfTest(level, failures);
        t.load();
        var u = new UpkeepSelfTest(t);
        t.scene("whose familiar it is", u::familiar);
        t.scene("Novice focus made into an Adept focus", u::adeptSpell);
        t.scene("hooks in place and one lost", u::hooks);
        t.scene("held casts when the world closes", u::worldClosed);
        t.scene("a cast that goes on after a restart", u::castResumed);
    }

    // --- familiars ---

    private void familiar() throws Exception {
        var owner = t.login("ATOwner");
        var other = t.login("ATOther");
        var id = ArsThaumaturgia.id("familiar_wisp");
        CapabilityRegistry.getPlayerDataCap(owner).unlockFamiliar(FamiliarRegistry.getFamiliarHolderMap().get(id));
        new PacketSummonFamiliar(id).onServerReceived(t.server, owner);
        t.advance(5);
        var wisps = level.getEntitiesOfClass(FamiliarWisp.class, new AABB(owner.blockPosition()).inflate(16), Entity::isAlive);
        t.check(wisps.size() == 1, "one call brought " + wisps.size() + " Wisp familiars");
        t.check(FamiliarWisp.hasWisp(owner), "the owner's Wisp familiar was not found");
        t.check(!FamiliarWisp.hasWisp(other), "a player has another player's Wisp familiar");
        t.check(!FamiliarPech.hasPech(owner), "a Wisp familiar counts as a Pech");

        // A client only knows the owner from the synced data, and searches the creatures around the player.
        List<SynchedEntityData.DataValue<?>> sent = wisps.getFirst().getEntityData().getNonDefaultValues();
        t.check(sent != null && sent.stream().anyMatch(v -> Optional.of(owner.getUUID()).equals(v.value())), "the familiar's owner is not sent to clients");
        t.check(inSight(owner, FamiliarWisp.class), "a client would not find the owner's Wisp familiar");
        t.check(!inSight(other, FamiliarWisp.class), "a client would give a player another player's Wisp familiar");
        t.check(!inSight(owner, FamiliarPech.class), "a client would count a Wisp familiar as a Pech");

        wisps.forEach(Entity::discard);
        t.check(!FamiliarWisp.hasWisp(owner), "a Wisp familiar that is gone still counts");
        t.check(!inSight(owner, FamiliarWisp.class), "a client would still count a Wisp familiar that is gone");
    }

    private static boolean inSight(LivingEntity player, Class<?> kind) throws Exception {
        var look = Class.forName("com.arsthaumaturgia.critter.BoundFamiliar").getDeclaredMethod("inSight", LivingEntity.class, Class.class);
        look.setAccessible(true);
        return (boolean) look.invoke(null, player, kind);
    }

    // --- foci ---

    private void adeptSpell() {
        var player = t.login("ATAdept");
        var recipe = (EnchantingApparatusRecipe) level.getRecipeManager().byKey(ArsThaumaturgia.id("apparatus/source_focus_adept")).orElseThrow().value();
        BlockPos top = t.base.offset(0, 1, -2);
        level.setBlockAndUpdate(top.below(), BlockRegistry.ARCANE_CORE_BLOCK.get().defaultBlockState());
        level.setBlockAndUpdate(top, BlockRegistry.ENCHANTING_APP_BLOCK.get().defaultBlockState().setValue(BlockStateProperties.FACING, Direction.UP));
        level.setBlockAndUpdate(top.offset(5, -1, 0), BlockRegistry.CREATIVE_SOURCE_JAR.get().defaultBlockState());
        int placed = 0;
        for (int x = -2; x <= 2; x += 2) for (int z = -2; z <= 2; z += 2) {
            if (x == 0 && z == 0 || placed == recipe.pedestalItems().size()) continue;
            BlockPos pedestal = top.offset(x, 0, z);
            level.setBlockAndUpdate(pedestal, BlockRegistry.ARCANE_PEDESTAL.get().defaultBlockState());
            ((ArcanePedestalTile) level.getBlockEntity(pedestal)).setStack(recipe.pedestalItems().get(placed++).getItems()[0].copyWithCount(1));
        }
        RealPathSelfTest.stand(player, top.offset(1, -1, 3));

        Spell spell = new Spell(MethodTouch.INSTANCE, EffectHarm.INSTANCE);
        ItemStack novice = new ItemStack(ATRegistry.SOURCE_FOCUS_NOVICE.get());
        t.check(ATRegistry.SOURCE_FOCUS_NOVICE.get().bindSpell(novice, spell, player), "a Novice Source Focus did not take a spell");
        player.setItemInHand(InteractionHand.MAIN_HAND, novice);
        player.gameMode.useItemOn(player, level, novice, InteractionHand.MAIN_HAND, new BlockHitResult(Vec3.atCenterOf(top), Direction.UP, top, false));
        var apparatus = (EnchantingApparatusTile) level.getBlockEntity(top);
        t.check(apparatus.isCrafting, "the apparatus did not start on a Novice Source Focus with a spell");
        t.advance(EnchantingApparatusTile.craftingLength + 20);
        ItemStack made = apparatus.getStack();
        t.check(made.is(ATRegistry.SOURCE_FOCUS_ADEPT.get()), "the apparatus made " + made);
        t.check(spell.equals(made.get(ATRegistry.BOUND_ARS_SPELL.get())), "the Adept Source Focus holds " + made.get(ATRegistry.BOUND_ARS_SPELL.get()));
    }

    // --- hooks ---

    @SuppressWarnings("unchecked")
    private void hooks() throws Exception {
        for (String hook : FeatureHooks.known()) t.check(FeatureHooks.ok(hook), hook + " is not in place");
        t.check(FeatureHooks.missingGates().isEmpty(), "missing checks: " + FeatureHooks.missingGates());

        // A lost hook turns off its own feature and nothing else.
        var field = FeatureHooks.class.getDeclaredField("MISSING");
        field.setAccessible(true);
        var missing = (Set<String>) field.get(null);
        boolean had = missing.contains("InfusionSourceMixin");
        t.check(InfusionSource.enabled(), "infusions take no Source to begin with");
        missing.add("InfusionSourceMixin");
        try {
            t.check(!InfusionSource.enabled(), "infusions still ask for Source without their hook");
            t.check(InfusionSource.costFor(level, t.base, null, ArsThaumaturgia.id("source_focus_archmage")) == 0, "an infusion still has a Source cost without its hook");
            t.check(FeatureHooks.missingGates().contains("Source cost of infusions"), "the lost hook is not reported, only " + FeatureHooks.missingGates());
            t.check(FeatureHooks.ok("GlyphMixin"), "one lost hook took another with it");
        } finally {
            if (!had) missing.remove("InfusionSourceMixin");
        }

        // A focus holding an Ars spell cannot be paid for or run without the engine hook, so its cast is refused.
        for (String hook : List.of("ThaumaturgeSpellEngineMixin", "ArsSpellPaymentMixin", "ThaumaturgeSpellPricingMixin", "SourceFocusSpellMixin",
                "SourceFocusValidationMixin", "CastRunAccessor", "LastHurtAccessor")) {
            t.check(FeatureHooks.known().contains(hook), hook + " can still stop the game from starting");
        }

        // The check behind it: a handler counts only when every method it hooks calls it.
        var target = new ClassNode();
        target.name = "a/Target";
        target.methods.add(caller("one", "handler$abc000$ars_thaumaturgia$check"));
        target.methods.add(caller("two", "somethingElse"));
        t.check(unused(target, "check").isEmpty(), "a hook in place was called lost: " + unused(target, "check"));
        t.check(unused(target, "check", "one").isEmpty(), "a hook in its method was called lost: " + unused(target, "check", "one"));
        t.check(unused(target, "check", "one", "two").size() == 1, "a hook lost from one of two methods gave " + unused(target, "check", "one", "two"));
        t.check(unused(target, "gone").size() == 1, "a hook nothing calls was not noticed");
    }

    private static MethodNode caller(String name, String callee) {
        var method = new MethodNode(Opcodes.ACC_PUBLIC, name, "()V", null, null);
        method.instructions.add(new MethodInsnNode(Opcodes.INVOKESPECIAL, "a/Target", callee, "()V", false));
        return method;
    }

    private static List<?> unused(ClassNode target, String handler, String... callers) throws Exception {
        var record = Class.forName("com.arsthaumaturgia.hooks.FeatureHooks$Handler").getDeclaredConstructor(String.class, List.class);
        record.setAccessible(true);
        var look = FeatureHooks.class.getDeclaredMethod("unused", ClassNode.class, List.class);
        look.setAccessible(true);
        return (List<?>) look.invoke(null, target, List.of(record.newInstance(handler, List.of(callers))));
    }

    // --- the world closes ---

    private void worldClosed() {
        var player = t.login("ATClosed");
        // This mod's own listeners on a bus of their own, because other mods let go of the running server at this event.
        var bus = BusBuilder.builder().build();
        bus.addListener(CastTap::onServerStopped);
        GlyphEchoBehavior.init(bus);
        ArchwoodGolemEvents.register(bus);

        UUID cast = UUID.randomUUID();
        CastTap tap = shared(player, cast);
        t.check(shared(player, cast) == tap, "two landings of one cast did not share what they paid");

        int[] echoes = {0};
        GlyphEchoBehavior.schedule(level, player, early -> echoes[0]++);
        t.advance(GlyphEchoBehavior.DELAY_TICKS + 5);
        t.check(echoes[0] == 1, "a waiting echo played " + echoes[0] + " times");
        GlyphEchoBehavior.schedule(level, player, early -> echoes[0]++);

        var guard = t.golemAt(t.base.north(3));
        ArchwoodGolemEvents.clearWards();
        ArchwoodGolemEvents.bulwarkPulse(level, guard, new ATGolemTables.BulwarkConfig(8, 8, 0, 100, 0));
        t.check(ArchwoodGolemEvents.isWarded(level, guard.blockPosition()), "a ward that needs no Source did not start");

        bus.post(new ServerStoppedEvent(t.server));
        t.check(!ArchwoodGolemEvents.isWarded(level, guard.blockPosition()), "a ward outlived its world");
        t.check(shared(player, cast) != tap, "what a cast paid outlived its world");
        t.advance(GlyphEchoBehavior.DELAY_TICKS + 5);
        t.check(echoes[0] == 1, "a waiting echo outlived its world");
    }

    /** A delivery still in flight at a restart keeps its Glyph Echo and what its cast already took. */
    private void castResumed() throws Exception {
        var player = t.login("ATResumed");
        var bus = BusBuilder.builder().build();
        bus.addListener(CastTap::onServerStopped);
        var focus = RealPathSelfTest.harmFocus();
        UUID plain = UUID.randomUUID(), cast = UUID.randomUUID();
        SourceFocusCasts.capture(level, plain, focus, Spells.spellOf(focus));
        t.check(!SourceFocusCasts.echoes(level, plain), "a cast without Glyph Echo repeats");
        RealPathSelfTest.design(focus, bridge -> FocusPartsSelfTest.mine("glyph_echo", bridge));
        SourceFocusCasts.capture(level, cast, focus, Spells.spellOf(focus));
        t.check(SourceFocusCasts.echoes(level, cast), "a cast with Glyph Echo was not remembered");

        var take = CastTap.class.getDeclaredMethod("takeWarp");
        take.setAccessible(true);
        t.check((boolean) take.invoke(shared(player, cast)), "the first landing of a cast took no Warp");
        bus.post(new ServerStoppedEvent(t.server));
        t.check(!(boolean) take.invoke(shared(player, cast)), "a cast took its Warp again after a restart");

        var storage = level.getServer().overworld().getDataStorage();
        var load = SourceFocusCasts.class.getDeclaredMethod("load", CompoundTag.class, HolderLookup.Provider.class);
        load.setAccessible(true);
        var id = SourceFocusCasts.class.getDeclaredField("ID");
        id.setAccessible(true);
        var factory = SourceFocusCasts.class.getDeclaredField("FACTORY");
        factory.setAccessible(true);
        @SuppressWarnings("unchecked")
        var data = storage.computeIfAbsent((SavedData.Factory<SourceFocusCasts>) factory.get(null), (String) id.get(null));
        var again = (SourceFocusCasts) load.invoke(null, data.save(new CompoundTag(), level.registryAccess()), level.registryAccess());
        storage.set((String) id.get(null), again);
        bus.post(new ServerStoppedEvent(t.server));
        t.check(SourceFocusCasts.echoes(level, cast), "Glyph Echo was not saved with its cast");
        t.check(!(boolean) take.invoke(shared(player, cast)), "the Warp a cast took was not saved");
        t.check((boolean) take.invoke(shared(player, plain)), "another cast could not take its Warp");
    }

    private CastTap shared(ServerPlayer player, UUID cast) {
        var context = SpellContext.fromEntity(new Spell(MethodTouch.INSTANCE, EffectHarm.INSTANCE), player, ItemStack.EMPTY);
        CastTap.share(context, cast, t.server);
        return CastTap.of(context);
    }
}
