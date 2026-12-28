package com.arsthaumaturgia;

import com.arsthaumaturgia.block.SourceStabilizerPylonBlockEntity;
import com.arsthaumaturgia.config.ATConfig;
import com.arsthaumaturgia.registry.ATRegistry;
import com.arsthaumaturgia.spell.ArsSpellBridgeBehavior;
import com.hollingsworth.arsnouveau.api.spell.Spell;
import com.hollingsworth.arsnouveau.common.block.tile.EnchantingApparatusTile;
import com.hollingsworth.arsnouveau.common.crafting.recipes.EnchantingApparatusRecipe;
import com.hollingsworth.arsnouveau.common.crafting.recipes.IEnchantingRecipe;
import com.hollingsworth.arsnouveau.common.items.data.MobJarData;
import com.hollingsworth.arsnouveau.common.spell.effect.EffectFreeze;
import com.hollingsworth.arsnouveau.common.spell.effect.EffectIgnite;
import com.hollingsworth.arsnouveau.common.spell.method.MethodSelf;
import com.hollingsworth.arsnouveau.setup.registry.BlockRegistry;
import com.hollingsworth.arsnouveau.setup.registry.CapabilityRegistry;
import com.hollingsworth.arsnouveau.setup.registry.DataComponentRegistry;
import com.leclowndu93150.thaumaturge.api.aspect.TTAspects;
import com.leclowndu93150.thaumaturge.api.spell.CastStyle;
import com.leclowndu93150.thaumaturge.api.spell.SpellNode;
import com.leclowndu93150.thaumaturge.api.spell.Spells;
import com.leclowndu93150.thaumaturge.api.spell.cast.SpellTarget;
import com.leclowndu93150.thaumaturge.api.spell.part.SpellPart;
import com.leclowndu93150.thaumaturge.content.research.ResearchManager;
import com.leclowndu93150.thaumaturge.content.spell.casting.SpellCasting;
import com.leclowndu93150.thaumaturge.content.spell.engine.SpellEngine;
import com.leclowndu93150.thaumaturge.content.spell.item.FocusItems;
import com.leclowndu93150.thaumaturge.content.wands.WandVisHelper;
import com.leclowndu93150.thaumaturge.registry.TTItems;
import com.mojang.authlib.GameProfile;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.item.crafting.Ingredient;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.common.util.FakePlayerFactory;

import java.util.List;
import java.util.UUID;

final class AuditSelfTest {
    private AuditSelfTest() {}

    static void run(ServerLevel level, List<String> failures) {
        var player = FakePlayerFactory.get(level, new GameProfile(UUID.randomUUID(), "ATAuditTest"));
        player.setPos(6.5, 150, 6.5);
        testFocus(level, player, failures);
        testProgression(level, player, failures);
        testManaChannel(level, player, failures);
        testPylons(level, failures);
    }

    private static void testManaChannel(ServerLevel level, ServerPlayer player, List<String> failures) {
        ResearchManager.complete(player, ArsThaumaturgia.id("archmage_source_focus"));
        ResearchManager.complete(player, ArsThaumaturgia.id("woven_focus_effects"));
        var focus = new ItemStack(ATRegistry.SOURCE_FOCUS_ARCHMAGE.get());
        var channel = ResourceKey.create(SpellPart.REGISTRY_KEY, ArsThaumaturgia.id("mana_channel"));
        var ray = ResourceKey.create(SpellPart.REGISTRY_KEY, ArsThaumaturgia.id("prism_ray"));
        var root = SpellNode.of(com.leclowndu93150.thaumaturge.api.spell.Spell.ORIGIN)
                .then(SpellNode.of(channel).then(SpellNode.of(ray)));
        Spells.setSpell(focus, new com.leclowndu93150.thaumaturge.api.spell.Spell(CastStyle.INSTANT, root));

        var wand = new ItemStack(TTItems.WAND.get());
        var mana = CapabilityRegistry.getMana(player);
        mana.setMaxMana(1000);
        mana.setMana(1000);
        double before = mana.getCurrentMana();
        SpellCasting.use(level, player, InteractionHand.MAIN_HAND, wand, focus);
        if (mana.getCurrentMana() != before) failures.add("Failed Vis payment consumed Mana-Channel mana");

        var summary = FocusItems.summary(focus, level.registryAccess(), player).orElseThrow();
        var reducedSupply = FocusItems.visSplit(summary, 0.70f, level.registryAccess());
        reducedSupply.forEach((aspect, cents) -> WandVisHelper.storeVis(wand, aspect, cents));
        SpellCasting.use(level, player, InteractionHand.MAIN_HAND, wand, focus);
        if (mana.getCurrentMana() >= before || reducedSupply.entrySet().stream()
                .noneMatch(entry -> WandVisHelper.getVis(wand, entry.getKey()) < entry.getValue())) {
            failures.add("Mana-Channel cast could not pay its adjusted price with less than the normal Vis supply");
        }
    }

    private static void testFocus(ServerLevel level, ServerPlayer player, List<String> failures) {
        var focusItem = ATRegistry.SOURCE_FOCUS_ADEPT.get();
        var ignis = new ItemStack(focusItem);
        var aqua = new ItemStack(focusItem);
        if (!focusItem.bindSpell(ignis, new Spell(MethodSelf.INSTANCE, EffectIgnite.INSTANCE), null)
                || !focusItem.bindSpell(aqua, new Spell(MethodSelf.INSTANCE, EffectFreeze.INSTANCE), null)) {
            failures.add("Could not bind elemental test spells to Source Foci");
            return;
        }
        var nativeIgnis = Spells.spellOf(ignis);
        if (!nativeIgnis.root().children().getFirst().part().location().equals(ArsThaumaturgia.id("ars_cast_ignis"))
                || !Spells.spellOf(aqua).root().children().getFirst().part().location().equals(ArsThaumaturgia.id("ars_cast_aqua"))) {
            failures.add("Source Foci did not select Ignis and Aqua for fire and water spells");
        }
        var summary = FocusItems.summary(ignis, level.registryAccess(), player).orElseThrow();
        if (!FocusItems.visSplit(summary, 1, level.registryAccess()).keySet().equals(java.util.Set.of(TTAspects.IGNIS))) {
            failures.add("Native Thaumaturge pricing did not use the Source Focus affinity");
        }
        var legacy = ignis.copy();
        var root = SpellNode.of(com.leclowndu93150.thaumaturge.api.spell.Spell.ORIGIN);
        Spells.setSpell(legacy, new com.leclowndu93150.thaumaturge.api.spell.Spell(CastStyle.INSTANT,
                root.then(SpellNode.of(ArsSpellBridgeBehavior.PART_KEY))));
        if (!nativeIgnis.equals(Spells.spellOf(legacy))) failures.add("Legacy Source Focus did not gain affinity");
        if (!SpellEngine.firePre(player, ignis, nativeIgnis, 10f, 1f).isCanceled()) {
            failures.add("Unresearched player could cast a transferred Source Focus");
        }

        player.setItemInHand(InteractionHand.MAIN_HAND, aqua);
        player.setItemInHand(InteractionHand.OFF_HAND, ignis);
        var target = EntityType.PIG.create(level);
        target.setPos(player.getX() + 1, player.getY(), player.getZ());
        SpellEngine.execute(player, ignis, nativeIgnis, List.of(SpellTarget.entity(target, Vec3.ZERO)), 1);
        if (!target.isOnFire()) failures.add("Thaumaturge cast did not execute the supplied offhand Source Focus");
        player.setItemInHand(InteractionHand.MAIN_HAND, ItemStack.EMPTY);
        player.setItemInHand(InteractionHand.OFF_HAND, ItemStack.EMPTY);

        var wandUser = FakePlayerFactory.get(level, new GameProfile(UUID.randomUUID(), "ATFocusCast"));
        wandUser.setPos(player.position());
        ResearchManager.complete(wandUser, ArsThaumaturgia.id("source_foci"));
        ResearchManager.complete(wandUser, ArsThaumaturgia.id("adept_source_focus"));
        var wand = new ItemStack(TTItems.WAND.get());
        var wandItem = TTItems.WAND.get();
        wandItem.socketFocus(wand, ignis);
        WandVisHelper.storeVis(wand, TTAspects.IGNIS, 10000);
        wandUser.setItemInHand(InteractionHand.MAIN_HAND, wand);
        wandItem.use(level, wandUser, InteractionHand.MAIN_HAND);
        if (!wandUser.isOnFire()) {
            failures.add("A researched player could not cast a bound Ignite spell through the wand: "
                    + FocusItems.summary(ignis, level.registryAccess(), wandUser).orElseThrow().problems());
        }
    }

    private static void testProgression(ServerLevel level, ServerPlayer player, List<String> failures) {
        var unlock = ArsThaumaturgia.id("unlock_ars_thaumaturgia");
        var jars = ArsThaumaturgia.id("critter_jars");
        ResearchManager.complete(player, unlock);
        if (ResearchManager.unlockRequested(player, jars) || ResearchManager.advanceStage(player, jars)) {
            failures.add("Thaumic Critter Jars should need progress in both mods before completion");
        }

        var jar = new ItemStack(BlockRegistry.MOB_JAR.get().asItem());
        var contents = new CompoundTag();
        contents.putString("id", "thaumaturge:pech");
        jar.set(DataComponentRegistry.MOB_JAR, new MobJarData(contents, new CompoundTag()));
        var support = new BlockPos(6, 149, 6);
        level.setBlockAndUpdate(support, net.minecraft.world.level.block.Blocks.STONE.defaultBlockState());
        level.removeBlock(support.above(), false);
        var hit = new BlockHitResult(Vec3.atCenterOf(support).add(0, 0.5, 0), Direction.UP, support, false);
        var hand = InteractionHand.MAIN_HAND;
        player.setPos(9, 150, 6);
        player.setItemInHand(hand, jar);
        var context = new BlockPlaceContext(player, hand, jar, hit);
        var blockItem = (BlockItem) jar.getItem();
        if (blockItem.place(context).consumesAction() || jar.getCount() != 1) {
            failures.add("Unresearched player could place a filled Thaumic Mob Jar");
        }
        var pech = net.minecraft.world.entity.EntityType.byString("thaumaturge:pech").orElseThrow().create(level);
        var capture = new com.hollingsworth.arsnouveau.common.ritual.RitualMobCapture();
        capture.tile = new com.hollingsworth.arsnouveau.common.block.tile.RitualBrazierTile(support, BlockRegistry.RITUAL_BLOCK.get().defaultBlockState());
        capture.tile.setLevel(level);
        capture.onStart(player);
        if (capture.canJar(pech)) failures.add("Unresearched player could catch a Pech with the Ritual of Containment");
        if (!capture.canJar(net.minecraft.world.entity.EntityType.COW.create(level))) failures.add("The jar chapter kept a cow out of a Containment Jar");
        level.setBlockAndUpdate(support, BlockRegistry.MOB_JAR.get().defaultBlockState());
        var egg = net.minecraft.world.item.SpawnEggItem.byId(pech.getType());
        if (egg != null) {
            var eggs = new ItemStack(egg, 2);
            player.setItemInHand(hand, eggs);
            player.gameMode.useItemOn(player, level, eggs, hand, hit);
            if (eggs.getCount() != 2) failures.add("Unresearched player filled a Containment Jar with a Pech spawn egg");
        }
        level.setBlockAndUpdate(support, net.minecraft.world.level.block.Blocks.STONE.defaultBlockState());
        player.setItemInHand(hand, jar);
        if (!ResearchManager.complete(player, jars) || !blockItem.place(context).consumesAction()) {
            failures.add("Thaumic Mob Jar could not be placed after completing its chapter");
        }
        capture.onStart(player);
        if (!capture.canJar(pech)) failures.add("Ritual of Containment refused a Pech after the chapter was done");
        level.removeBlock(support.above(), false);
        level.removeBlock(support, false);

        for (String familiar : List.of("familiar_wisp", "familiar_pech")) {
            var script = new ItemStack(BuiltInRegistries.ITEM.get(ArsThaumaturgia.id(familiar)));
            player.setItemInHand(hand, script);
            if (script.getItem().use(level, player, hand).getResult().consumesAction() || script.getCount() != 1) {
                failures.add("The script of " + familiar + " bypassed its Thaumonomicon research");
            }
        }

        var state = BlockRegistry.ENCHANTING_APP_BLOCK.get().defaultBlockState();
        var reagent = new ItemStack(ATRegistry.SOURCE_FOCUS_NOVICE.get());
        var recipe = new EnchantingApparatusRecipe(Ingredient.of(reagent.getItem()),
                new ItemStack(ATRegistry.SOURCE_FOCUS_ADEPT.get()), List.of(), 0, false);
        var apparatus = new EnchantingApparatusTile(BlockPos.ZERO, state) {
            @Override
            public IEnchantingRecipe getRecipe(ItemStack stack, Player user) {
                return recipe;
            }
        };
        apparatus.setLevel(level);
        var foci = ArsThaumaturgia.id("adept_source_focus");
        if (apparatus.craftingPossible(reagent, player)) failures.add("Locked Adept Focus apparatus recipe passed");
        ResearchManager.complete(player, foci);
        if (!apparatus.craftingPossible(reagent, player)) failures.add("Unlocked Adept Focus apparatus recipe failed");
    }

    private static void testPylons(ServerLevel level, List<String> failures) {
        var matrix = new BlockPos(8, 160, 8);
        int cost = ATConfig.STABILIZER_SOURCE_PER_SURGE.get();
        var first = placePylon(level, matrix.offset(-3, -1, 0), cost);
        var second = placePylon(level, matrix.offset(3, -1, 0), cost - 1);
        var stray = placePylon(level, matrix.offset(1, -1, 3), cost);
        if (SourceStabilizerPylonBlockEntity.absorbSurge(level, matrix)
                || first.getSource() != cost || second.getSource() != cost - 1 || stray.getSource() != cost) {
            failures.add("Incomplete or unpaired pylons were charged");
        }
        second.getSourceStorage().receiveSource(1, false);
        if (!SourceStabilizerPylonBlockEntity.absorbSurge(level, matrix)
                || first.getSource() != 0 || second.getSource() != 0 || stray.getSource() != cost
                || SourceStabilizerPylonBlockEntity.absorbSurge(level, matrix)) {
            failures.add("Only the two participating pylons should pay for one surge");
        }
        for (var pylon : List.of(first, second, stray)) level.removeBlock(pylon.getBlockPos(), false);
    }

    private static SourceStabilizerPylonBlockEntity placePylon(ServerLevel level, BlockPos pos, int source) {
        level.removeBlock(pos, false);
        level.setBlockAndUpdate(pos, ATRegistry.SOURCE_STABILIZER_PYLON.get().defaultBlockState());
        var pylon = (SourceStabilizerPylonBlockEntity) level.getBlockEntity(pos);
        pylon.getSourceStorage().receiveSource(source, false);
        return pylon;
    }
}
