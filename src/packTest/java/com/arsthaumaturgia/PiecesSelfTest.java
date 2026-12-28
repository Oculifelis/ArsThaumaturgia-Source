package com.arsthaumaturgia;

import com.fundamentum.boss.Bosses;
import com.fundamentum.flail.Flails;
import com.fundamentum.thrown.ThrownWeapons;
import com.fundamentum.whip.Whips;
import com.hollingsworth.arsnouveau.api.registry.FamiliarRegistry;
import com.hollingsworth.arsnouveau.api.registry.GlyphRegistry;
import com.hollingsworth.arsnouveau.common.entity.familiar.FamiliarEntity;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.ItemStack;

import java.util.List;
import java.util.Set;

/** The bosses, boss weapons and summons are all registered and joined up. What each one does is in its own test. */
final class PiecesSelfTest {
    static final Set<ResourceLocation> GLYPHS = Set.of(ArsThaumaturgia.id("glyph_summon_tortoise"), ArsThaumaturgia.id("glyph_summon_scholar"));

    /** Boss drops, which have no recipe. */
    static final Set<String> NO_RECIPE_YET = Set.of("archwood_heart", "loom_eye", "golem_fist", "blank_page");

    private PiecesSelfTest() {}

    static void run(List<String> failures) {
        for (String boss : List.of("archwood_serpent", "auric_loom_warden", "runebound_golem", "unwritten_hierophant")) {
            if (Bosses.spec(ArsThaumaturgia.id(boss)) == null) failures.add("pieces: " + boss + " has no boss fight");
        }
        for (String block : List.of("loom_frame", "empty_golem_body", "infusion_rings")) {
            if (!BuiltInRegistries.BLOCK.containsKey(ArsThaumaturgia.id(block))) failures.add("pieces: no block " + block);
        }
        for (String item : List.of("archwood_heart", "loom_eye", "golem_fist", "blank_page")) {
            if (stack(item).isEmpty()) failures.add("pieces: no item " + item);
        }
        for (String familiar : List.of("familiar_archwood_stag", "familiar_manuscript_moth")) {
            if (!FamiliarRegistry.getFamiliarHolderMap().containsKey(ArsThaumaturgia.id(familiar))) failures.add("pieces: no familiar " + familiar);
        }
        for (ResourceLocation glyph : GLYPHS) {
            if (!GlyphRegistry.getSpellpartMap().containsKey(glyph)) failures.add("pieces: no glyph " + glyph);
        }
        if (Flails.spec(ArsThaumaturgia.id("prism_flail")) == null) failures.add("pieces: the Prism Flail does not swing as a flail " + Flails.errors());
        if (Whips.definition(ArsThaumaturgia.id("threadbinder")) == null) failures.add("pieces: the Threadbinder does not swing as a whip");
        if (!ThrownWeapons.is(stack("weavers_shuttle"))) failures.add("pieces: the Weaver's Shuttle can't be thrown");
    }

    static ItemStack stack(String id) {
        return new ItemStack(BuiltInRegistries.ITEM.get(ArsThaumaturgia.id(id)));
    }

    /** Adds one to the world at spawn, ticks it for two seconds, then saves and loads it. */
    static void spawn(ServerLevel level, List<String> failures, String id) {
        var type = BuiltInRegistries.ENTITY_TYPE.get(ArsThaumaturgia.id(id));
        if (!(type.create(level) instanceof LivingEntity living)) {
            failures.add("pieces: " + id + " is not registered as a living entity");
            return;
        }
        if (living instanceof com.arsthaumaturgia.summon.ATSummon summon) summon.setTicksLeft(1200);
        var at = level.getSharedSpawnPos();
        living.moveTo(at.getX() + 0.5, at.getY() + 1, at.getZ() + 0.5);
        living.setInvulnerable(true);
        if (!level.addFreshEntity(living)) failures.add("pieces: " + id + " could not be added to the world");
        // A familiar without an owner leaves on its own.
        for (int i = 0; i < 40 && !(living instanceof FamiliarEntity); i++) living.tick();
        if (!(living instanceof FamiliarEntity) && !living.isAlive()) failures.add("pieces: " + id + " did not live for two seconds");
        CompoundTag tag = new CompoundTag();
        living.saveWithoutId(tag);
        var copy = (LivingEntity) type.create(level);
        copy.load(tag);
        if (copy.getHealth() != living.getHealth()) failures.add("pieces: " + id + " did not load the way it was saved");
        living.discard();
    }

    static void held(List<String> failures, String id) {
        ItemStack stack = stack(id);
        if (stack.isEmpty() || stack.getMaxStackSize() != 1) failures.add("pieces: " + id + " is missing or stacks");
    }
}
