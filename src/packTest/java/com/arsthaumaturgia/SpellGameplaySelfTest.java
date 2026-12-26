package com.arsthaumaturgia;

import com.arsthaumaturgia.glyph.*;
import com.arsthaumaturgia.registry.ATRegistry;
import com.hollingsworth.arsnouveau.api.ArsNouveauAPI;
import com.hollingsworth.arsnouveau.api.registry.SpellCasterRegistry;
import com.hollingsworth.arsnouveau.api.spell.Spell;
import com.hollingsworth.arsnouveau.api.spell.SpellCaster;
import com.hollingsworth.arsnouveau.common.spell.method.MethodSelf;
import com.hollingsworth.arsnouveau.common.spell.method.MethodTouch;
import com.hollingsworth.arsnouveau.setup.registry.CapabilityRegistry;
import com.hollingsworth.arsnouveau.setup.registry.DataComponentRegistry;
import com.leclowndu93150.thaumaturge.api.aura.AuraHelper;
import com.leclowndu93150.thaumaturge.api.spell.CastStyle;
import com.leclowndu93150.thaumaturge.api.spell.SpellNode;
import com.leclowndu93150.thaumaturge.api.spell.Spells;
import com.leclowndu93150.thaumaturge.api.spell.cast.SpellTarget;
import com.leclowndu93150.thaumaturge.api.spell.part.SpellPart;
import com.leclowndu93150.thaumaturge.api.warp.WarpHelper;
import com.leclowndu93150.thaumaturge.api.warp.WarpType;
import com.leclowndu93150.thaumaturge.content.spell.engine.SpellEngine;
import com.leclowndu93150.thaumaturge.registry.TTEntities;
import com.mojang.authlib.GameProfile;
import net.minecraft.commands.arguments.EntityAnchorArgument;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResultHolder;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.common.util.FakePlayerFactory;

import java.util.List;
import java.util.UUID;

final class SpellGameplaySelfTest {
    private SpellGameplaySelfTest() {}

    static void run(ServerLevel level, List<String> failures) {
        var player = FakePlayerFactory.get(level, new GameProfile(UUID.randomUUID(), "ATSpellTest"));
        var spawn = level.getChunkAt(level.getSharedSpawnPos()).getPos();
        BlockPos origin = new BlockPos(spawn.getBlockX(5), level.getMaxBuildHeight() - 20, spawn.getBlockZ(5));
        player.setPos(Vec3.atBottomCenterOf(origin));
        var pig = EntityType.PIG.create(level);
        var golem = TTEntities.THAUMATURGE_GOLEM.get().create(level);
        pig.setPos(Vec3.atBottomCenterOf(origin.south(4)));
        golem.setPos(Vec3.atBottomCenterOf(origin.south(4).east(3)));
        golem.setOwner(player);
        level.addFreshEntity(pig);
        level.addFreshEntity(golem);
        try {
            SpellTarget target = SpellTarget.entity(pig, new Vec3(0, 0, 1));
            cast(level, player, new Spell(MethodTouch.INSTANCE, EffectAspectize.INSTANCE), target);
            if (!pig.hasEffect(MobEffects.GLOWING)) failures.add("Aspectize did not mark its target");

            cast(level, player, new Spell(MethodTouch.INSTANCE, EffectSealCommand.INSTANCE), target);
            if (golem.getTarget() != pig) {
                failures.add("Seal Command did not direct the golem to the target (nearby golem present: "
                        + level.getEntitiesOfClass(golem.getClass(), pig.getBoundingBox().inflate(14)).contains(golem) + ")");
            }

            AuraHelper.addVis(level, player.blockPosition(), 10);
            float vis = AuraHelper.getVis(level, player.blockPosition());
            cast(level, player, new Spell(MethodTouch.INSTANCE, EffectRunicWard.INSTANCE, AugmentVisTapped.INSTANCE), target);
            if (!pig.hasEffect(MobEffects.ABSORPTION) || AuraHelper.getVis(level, player.blockPosition()) >= vis) {
                failures.add("Vis-Tapped Runic Ward absorption=" + pig.hasEffect(MobEffects.ABSORPTION)
                        + ", Vis before=" + vis + ", after=" + AuraHelper.getVis(level, player.blockPosition()));
            }
            pig.removeEffect(MobEffects.ABSORPTION);
            pig.setAbsorptionAmount(0);

            BlockPos block = player.blockPosition().east(2);
            level.setBlockAndUpdate(block, Blocks.OAK_LOG.defaultBlockState());
            SpellTarget blockHit = SpellTarget.of(new BlockHitResult(Vec3.atCenterOf(block), Direction.UP, block, false), Vec3.ZERO);
            var crystal = BuiltInRegistries.ITEM.get(ResourceLocation.parse("thaumaturge:essentia_crystal"));
            AABB nearby = new AABB(block).inflate(2);
            int drops = level.getEntitiesOfClass(ItemEntity.class, nearby, e -> e.getItem().is(crystal)).size();
            var siphon = new Spell(MethodTouch.INSTANCE, EffectEssentiaSiphon.INSTANCE);
            // The cast below skips the wand, so nothing has paid for it until the test says so.
            cast(level, player, siphon, blockHit);
            int unpaid = level.getEntitiesOfClass(ItemEntity.class, nearby, e -> e.getItem().is(crystal)).size();
            if (level.isEmptyBlock(block) || unpaid != drops) {
                failures.add("Essentia Siphon with no Vis paid left " + level.getBlockState(block) + ", crystals before=" + drops
                        + ", after=" + unpaid);
            }
            level.setBlockAndUpdate(block, Blocks.OAK_LOG.defaultBlockState());
            com.arsthaumaturgia.compat.ATEvents.noteVisPaid(player, 100);
            cast(level, player, siphon, blockHit);
            int afterDrops = level.getEntitiesOfClass(ItemEntity.class, nearby, e -> e.getItem().is(crystal)).size();
            if (!level.isEmptyBlock(block) || afterDrops <= drops) {
                failures.add("Essentia Siphon left " + level.getBlockState(block) + ", crystals before=" + drops
                        + ", after=" + afterDrops);
            }

            AuraHelper.addFlux(level, block, 10);
            float flux = AuraHelper.getFlux(level, block);
            cast(level, player, new Spell(MethodTouch.INSTANCE, EffectPurifyAura.INSTANCE), blockHit);
            if (AuraHelper.getFlux(level, block) >= flux) failures.add("Purify Aura did not remove Flux");

            var mana = CapabilityRegistry.getMana(player);
            mana.setMaxMana(1000);
            testNativeSpellBook(level, player, pig, golem, block, failures);
            mana.setMana(100);
            var ray = part("prism_ray").then(part("fey_snare"));
            castWandParts(level, player, ray, SpellTarget.originTowards(player, pig.getBoundingBox().getCenter()));
            if (!pig.hasEffect(MobEffects.MOVEMENT_SLOWDOWN) || mana.getCurrentMana() <= 100) {
                failures.add("Prism Ray did not deliver Fey Snare and return Mana");
            }
            pig.setHealth(pig.getMaxHealth());
            pig.invulnerableTime = 0;
            float health = pig.getHealth();
            var warp = WarpHelper.getWarp(player);
            int beforeWarp = warp.get(WarpType.TEMPORARY);
            cast(level, player, new Spell(MethodTouch.INSTANCE, EffectFluxLance.INSTANCE, AugmentWarped.INSTANCE), target);
            if (pig.getHealth() >= health || warp.get(WarpType.TEMPORARY) != beforeWarp) {
                failures.add("Warped Flux Lance did not damage its target, or charged Warp to a caster nobody plays");
            }
        } finally {
            pig.discard();
            golem.discard();
        }
    }

    // Casts through the same server route as Ars Nouveau's PacketCastSpell: a stored book spell aimed by the caster's look.
    private static void testNativeSpellBook(ServerLevel level, ServerPlayer player, LivingEntity pig, Mob golem,
            BlockPos block, List<String> failures) {
        var mana = CapabilityRegistry.getMana(player);
        BlockPos feet = player.blockPosition();

        // The full client run aimed this cast at the crab's chest. Ars uses a block entity in reach instead of casting.
        BlockPos chest = feet.north(3);
        level.setBlockAndUpdate(chest, Blocks.CHEST.defaultBlockState());
        player.setXRot(25);
        player.setYRot(180);
        player.setYHeadRot(180);
        player.removeEffect(MobEffects.ABSORPTION);
        var chestResult = bookCast(level, player, new Spell(MethodSelf.INSTANCE, EffectRunicWard.INSTANCE), null);
        boolean wardedThroughChest = player.hasEffect(MobEffects.ABSORPTION);
        player.setShiftKeyDown(true);
        bookCast(level, player, new Spell(MethodSelf.INSTANCE, EffectRunicWard.INSTANCE), null);
        player.setShiftKeyDown(false);
        boolean wardedSneaking = player.hasEffect(MobEffects.ABSORPTION);
        level.removeBlock(chest, false);
        ArsThaumaturgia.LOGGER.info("SELFTEST spellbook Self / Runic Ward aimed at a chest: result={}, warded={}, warded while sneaking={}",
                chestResult.getResult(), wardedThroughChest, wardedSneaking);

        player.removeEffect(MobEffects.ABSORPTION);
        player.setXRot(-30);
        var spell = new Spell(MethodSelf.INSTANCE, EffectRunicWard.INSTANCE);
        mana.setMana(1000);
        var result = bookCast(level, player, spell, null);
        if (!player.hasEffect(MobEffects.ABSORPTION)) {
            var errors = ArsNouveauAPI.getInstance().getSpellCastingSpellValidator().validate(spell.unsafeList());
            failures.add("Native spellbook failed Self / Runic Ward: " + result.getResult()
                    + ", parts=" + spell.unsafeList() + ", validation=" + errors
                    + ", mana=" + mana.getCurrentMana());
        }

        Vec3 pigCenter = pig.getBoundingBox().getCenter();
        pig.removeEffect(MobEffects.GLOWING);
        bookCast(level, player, new Spell(MethodTouch.INSTANCE, EffectAspectize.INSTANCE), pigCenter);
        if (!pig.hasEffect(MobEffects.GLOWING)) failures.add("Native spellbook Touch / Aspectize did not mark the pig");

        golem.setTarget(null);
        bookCast(level, player, new Spell(MethodTouch.INSTANCE, EffectSealCommand.INSTANCE), pigCenter);
        if (golem.getTarget() != pig) failures.add("Native spellbook Touch / Seal Command did not direct the golem");

        pig.removeEffect(MobEffects.ABSORPTION);
        bookCast(level, player, new Spell(MethodTouch.INSTANCE, EffectRunicWard.INSTANCE), pigCenter);
        if (!pig.hasEffect(MobEffects.ABSORPTION)) failures.add("Native spellbook Touch / Runic Ward did not shield the pig");
        pig.removeEffect(MobEffects.ABSORPTION);
        pig.setAbsorptionAmount(0);

        float health = pig.getHealth();
        bookCast(level, player, new Spell(MethodTouch.INSTANCE, EffectFluxLance.INSTANCE), pigCenter);
        if (pig.getHealth() >= health) failures.add("Native spellbook Touch / Flux Lance did not damage the pig");
        pig.setHealth(pig.getMaxHealth());

        level.setBlockAndUpdate(block, Blocks.OAK_LOG.defaultBlockState());
        bookCast(level, player, new Spell(MethodTouch.INSTANCE, EffectEssentiaSiphon.INSTANCE), Vec3.atCenterOf(block));
        if (!level.isEmptyBlock(block)) failures.add("Native spellbook Touch / Essentia Siphon left " + level.getBlockState(block));

        level.setBlockAndUpdate(block, Blocks.STONE.defaultBlockState());
        AuraHelper.addFlux(level, block, 10);
        float flux = AuraHelper.getFlux(level, block);
        bookCast(level, player, new Spell(MethodTouch.INSTANCE, EffectPurifyAura.INSTANCE), Vec3.atCenterOf(block));
        if (AuraHelper.getFlux(level, block) >= flux) failures.add("Native spellbook Touch / Purify Aura did not remove Flux");
        level.removeBlock(block, false);
        player.setItemInHand(InteractionHand.MAIN_HAND, ItemStack.EMPTY);
    }

    private static InteractionResultHolder<ItemStack> bookCast(ServerLevel level, ServerPlayer player, Spell spell, Vec3 aim) {
        var book = new ItemStack(BuiltInRegistries.ITEM.get(ResourceLocation.parse("ars_nouveau:archmage_spell_book")));
        var caster = book.getOrDefault(DataComponentRegistry.SPELL_CASTER.get(), new SpellCaster());
        book.set(DataComponentRegistry.SPELL_CASTER.get(), caster.setSpell(spell));
        player.setItemInHand(InteractionHand.MAIN_HAND, book);
        if (aim != null) player.lookAt(EntityAnchorArgument.Anchor.EYES, aim);
        CapabilityRegistry.getMana(player).setMana(1000);
        var held = SpellCasterRegistry.from(book);
        return held.castSpell(level, player, InteractionHand.MAIN_HAND, Component.literal("Invalid spell"), held.getSpell());
    }

    private static SpellNode part(String id) {
        return SpellNode.of(ResourceKey.create(SpellPart.REGISTRY_KEY, ArsThaumaturgia.id(id)));
    }

    private static void castWandParts(ServerLevel level, ServerPlayer player, SpellNode branch, SpellTarget target) {
        var focus = new ItemStack(ATRegistry.SOURCE_FOCUS_ARCHMAGE.get());
        var root = SpellNode.of(com.leclowndu93150.thaumaturge.api.spell.Spell.ORIGIN).then(branch);
        var spell = new com.leclowndu93150.thaumaturge.api.spell.Spell(CastStyle.INSTANT, root);
        Spells.setSpell(focus, spell);
        SpellEngine.execute(player, focus, spell, List.of(target), 1);
    }

    private static void cast(ServerLevel level, ServerPlayer player, Spell spell, SpellTarget target) {
        var focusItem = ATRegistry.SOURCE_FOCUS_ARCHMAGE.get();
        var focus = new ItemStack(focusItem);
        if (!focusItem.bindSpell(focus, spell, null)) throw new IllegalStateException("Unable to bind " + spell.getDisplayString());
        SpellEngine.execute(player, focus, Spells.spellOf(focus), List.of(target), 1);
    }
}
