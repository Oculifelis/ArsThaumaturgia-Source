package com.arsthaumaturgia;

import com.arsthaumaturgia.config.ATConfig;
import com.arsthaumaturgia.glyph.EffectSummonWisp;
import com.arsthaumaturgia.ritual.RitualEldritchScrying;
import com.arsthaumaturgia.ritual.RitualFluxCleansing;
import com.arsthaumaturgia.ritual.RitualWarpSoothing;
import com.arsthaumaturgia.worldgen.ATWorldgen;
import com.hollingsworth.arsnouveau.api.registry.FamiliarRegistry;
import com.hollingsworth.arsnouveau.api.registry.GlyphRegistry;
import com.hollingsworth.arsnouveau.api.registry.RitualRegistry;
import com.leclowndu93150.thaumaturge.content.entity.WispEntity;
import com.leclowndu93150.thaumaturge.content.infusion.BlockEntityPedestal;
import com.hollingsworth.arsnouveau.common.crafting.recipes.SummonRitualRecipe;
import com.mojang.authlib.GameProfile;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.neoforged.fml.ModList;
import net.neoforged.neoforge.common.util.FakePlayer;

import java.util.List;
import java.util.UUID;

/**
 * 0.4.0 thematic additions: the three rituals, the Summon Wisp glyph, the Pech familiar, the Archwood Aura Grove
 * feature and grove check, and the ritual helpers (Vitium into a jar, scrying count, Warp soothing).
 */
final class ThematicSelfTest {

    static void run(ServerLevel level, List<String> failures) {
        for (ResourceLocation id : List.of(RitualFluxCleansing.ID, RitualWarpSoothing.ID, RitualEldritchScrying.ID)) {
            if (RitualRegistry.getRitual(id) == null) failures.add("thematic: ritual not registered " + id);
        }
        if (GlyphRegistry.getSpellPart(ArsThaumaturgia.id("glyph_summon_wisp")) == null) failures.add("thematic: Summon Wisp glyph not registered");
        if (!FamiliarRegistry.getFamiliarHolderMap().containsKey(ArsThaumaturgia.id("familiar_pech"))) failures.add("thematic: Pech familiar not registered");

        summoning(level, failures);

        BlockPos base = level.getSharedSpawnPos().offset(40, 0, 40).atY(200);
        for (int dx = -16; dx <= 16; dx += 16) for (int dz = -16; dz <= 16; dz += 16) level.getChunkAt(base.offset(dx, 0, dz));

        grove(level, base, failures);
        wisp(level, base.offset(0, 30, 0), failures);
        rituals(level, base.offset(0, 20, 0), failures);
    }

    /** Summon Animals recipes: base ones always load, addon ones only with their mod, and every mob id resolves. */
    private static void summoning(ServerLevel level, List<String> failures) {
        record Case(String name, String augment, String mod) {}
        var recipes = level.getServer().getRecipeManager();
        for (Case c : List.of(new Case("taint", "thaumaturge:tainted_goo", null),
                new Case("crimson_cult", "thaumaturge:curio_rites", null),
                new Case("crimson_gunners", "thaumaturgicbases:bloody_cloth", "thaumaturgicconcilium"),
                new Case("crimson_concilium", "thaumaturgicconcilium:crimson_annales", "thaumaturgicconcilium"))) {
            ResourceLocation id = ArsThaumaturgia.id("summon_ritual/" + c.name());
            var holder = recipes.byKey(id);
            boolean expected = c.mod() == null || ModList.get().isLoaded(c.mod());
            // Early Concilium builds have the Annales summons but no Crimson gunners.
            if (c.name().equals("crimson_gunners")) {
                expected = expected && ModList.get().isLoaded("thaumaturgicbases") && ATConfig.COMPAT_BASES.get()
                        && BuiltInRegistries.ENTITY_TYPE.containsKey(ResourceLocation.parse("thaumaturgicconcilium:crimson_duelist"));
            }
            if (holder.isPresent() != expected) {
                failures.add("thematic: summon recipe " + id + (expected ? " missing" : " loaded without its prerequisites"));
                continue;
            }
            if (holder.isEmpty()) continue;
            if (!(holder.get().value() instanceof SummonRitualRecipe recipe)) {
                failures.add("thematic: " + id + " is not a summon ritual recipe");
                continue;
            }
            Item augment = BuiltInRegistries.ITEM.get(ResourceLocation.parse(c.augment()));
            if (augment == Items.AIR || !recipe.matches(List.of(new ItemStack(augment)))) failures.add("thematic: " + id + " does not take " + c.augment());
            if (recipe.mobs.isEmpty()) failures.add("thematic: " + id + " has no mobs");
            for (var mob : recipe.mobs.unwrap()) {
                if (!BuiltInRegistries.ENTITY_TYPE.containsKey(mob.mob())) failures.add("thematic: " + id + " names unknown mob " + mob.mob());
            }
        }
    }

    private static void grove(ServerLevel level, BlockPos base, List<String> failures) {
        var key = ResourceKey.create(Registries.CONFIGURED_FEATURE, ArsThaumaturgia.id("aura_grove"));
        var feature = level.registryAccess().registryOrThrow(Registries.CONFIGURED_FEATURE).getHolder(key);
        if (feature.isEmpty()) {
            failures.add("thematic: no aura_grove configured feature");
            return;
        }
        // the test world is kept between runs, so clear the grove, brazier and wisp stones an earlier run left here
        for (BlockPos p : BlockPos.betweenClosed(base.offset(-10, 1, -10), base.offset(10, 40, 10))) {
            if (!level.getBlockState(p).isAir()) level.setBlock(p, Blocks.AIR.defaultBlockState(), Block.UPDATE_CLIENTS);
        }
        for (BlockPos p : BlockPos.betweenClosed(base.offset(-10, 0, -10), base.offset(10, 0, 10))) {
            level.setBlock(p, Blocks.GRASS_BLOCK.defaultBlockState(), Block.UPDATE_CLIENTS);
        }
        BlockPos centre = base.above();
        try {
            boolean placed = feature.get().value().place(level, level.getChunkSource().getGenerator(), level.random, centre);
            if (!placed) {
                failures.add("thematic: aura grove did not place on a grass platform");
                return;
            }
        } catch (Exception e) {
            failures.add("thematic: aura grove threw " + e);
            return;
        }
        BlockState pedestal = level.getBlockState(centre);
        if (!BuiltInRegistries.BLOCK.getKey(pedestal.getBlock()).equals(ResourceLocation.parse("thaumaturge:pedestal_ancient"))) {
            failures.add("thematic: grove centre is " + pedestal + ", expected an ancient pedestal");
        } else if (!(level.getBlockEntity(centre) instanceof BlockEntityPedestal be) || be.getItem().isEmpty()) {
            failures.add("thematic: grove pedestal holds nothing");
        }
        if (!level.getBlockState(centre.above(3)).is(ATWorldgen.GROVE_HEART)) failures.add("thematic: no Aura Node above the grove pedestal");
        int trunks = 0;
        for (BlockPos p : BlockPos.betweenClosed(centre.offset(-8, -1, -8), centre.offset(8, 8, 8))) {
            if (level.getBlockState(p).is(ATWorldgen.GROVE_TRUNK)) trunks++;
        }
        if (trunks < ATWorldgen.GROVE_MIN_TRUNKS) failures.add("thematic: grove has only " + trunks + " trunk blocks");
        if (!ATWorldgen.isInGrove(level, centre)) failures.add("thematic: isInGrove false at a placed grove");
        if (ATWorldgen.isInGrove(level, centre.offset(0, 40, 0))) failures.add("thematic: isInGrove true far above a grove");
    }

    private static void wisp(ServerLevel level, BlockPos at, List<String> failures) {
        level.setBlock(at.below(), Blocks.STONE.defaultBlockState(), Block.UPDATE_CLIENTS);
        WispEntity wisp = EffectSummonWisp.summon(level, at, null, 200, 1.0);
        if (wisp == null) {
            failures.add("thematic: Summon Wisp spawned nothing");
            return;
        }
        if (!wisp.getPersistentData().contains(EffectSummonWisp.TAG)) failures.add("thematic: summoned Wisp has no summon tag");
        if (wisp.getMaxHealth() <= 0) failures.add("thematic: summoned Wisp has no health");
        EffectSummonWisp.fade(level, wisp);
        if (!wisp.isRemoved()) failures.add("thematic: faded Wisp still present");
        var drops = level.getEntitiesOfClass(ItemEntity.class, new AABB(at).inflate(3));
        if (drops.isEmpty()) failures.add("thematic: faded Wisp left no crystal");
        drops.forEach(ItemEntity::discard);
    }

    private static void rituals(ServerLevel level, BlockPos brazier, List<String> failures) {
        level.setBlock(brazier.below(), Blocks.STONE.defaultBlockState(), Block.UPDATE_CLIENTS);
        Block jar = BuiltInRegistries.BLOCK.get(ResourceLocation.parse("thaumaturge:jar_normal"));
        if (jar == Blocks.AIR) {
            failures.add("thematic: no thaumaturge:jar_normal");
        } else {
            level.setBlock(brazier.relative(Direction.NORTH), jar.defaultBlockState(), Block.UPDATE_ALL);
            int moved = RitualFluxCleansing.fillJar(level, brazier, 8);
            if (moved <= 0) failures.add("thematic: Flux Cleansing sent no Vitium into a jar beside the brazier");
            level.setBlock(brazier.relative(Direction.NORTH), Blocks.AIR.defaultBlockState(), Block.UPDATE_ALL);
        }

        Block cinnabar = BuiltInRegistries.BLOCK.get(ResourceLocation.parse("thaumaturge:ore_cinnabar"));
        BlockPos ore = brazier.offset(3, 0, 2);
        level.setBlock(ore, cinnabar.defaultBlockState(), Block.UPDATE_CLIENTS);
        if (RitualEldritchScrying.countAround(level, brazier) < 1) failures.add("thematic: Eldritch Scrying found no cinnabar ore");
        level.setBlock(ore, Blocks.AIR.defaultBlockState(), Block.UPDATE_CLIENTS);

        try {
            FakePlayer player = new FakePlayer(level, new GameProfile(UUID.randomUUID(), "WarpSoother"));
            if (RitualWarpSoothing.soothe(player) < 0) failures.add("thematic: Warp Soothing removed negative Warp");
        } catch (Exception e) {
            failures.add("thematic: Warp Soothing threw " + e);
        }
    }

    private ThematicSelfTest() {}
}
