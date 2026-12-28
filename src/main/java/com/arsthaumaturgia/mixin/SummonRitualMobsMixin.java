package com.arsthaumaturgia.mixin;

import com.arsthaumaturgia.ArsThaumaturgia;
import com.hollingsworth.arsnouveau.api.ritual.AbstractRitual;
import com.hollingsworth.arsnouveau.common.crafting.recipes.SummonRitualRecipe;
import com.hollingsworth.arsnouveau.common.ritual.RitualAnimalSummoning;
import com.hollingsworth.arsnouveau.setup.registry.RecipeRegistry;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.random.WeightedRandomList;
import net.minecraft.world.Difficulty;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.MobSpawnType;
import net.minecraft.world.entity.SpawnGroupData;
import net.minecraft.world.entity.monster.Zombie;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.crafting.RecipeHolder;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.AABB;
import net.neoforged.neoforge.event.EventHooks;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

/**
 * The Summoning Ritual only spawns vanilla spawner entries, so a summon_ritual recipe with a mob list
 * (the taint and Crimson Cult summons) never spawned anything and never finished. This spawns the
 * recipe's own mob list on the same 60 tick rhythm and finishes after the recipe's count.
 */
@Mixin(value = RitualAnimalSummoning.class, remap = false)
abstract class SummonRitualMobsMixin extends AbstractRitual {
    @Shadow private Optional<RecipeHolder<SummonRitualRecipe>> recipe;

    @Shadow
    private Optional<RecipeHolder<SummonRitualRecipe>> getRecipe() {
        throw new AssertionError();
    }

    /**
     * The ritual takes every offering that any recipe knows, but one of ours starts on a single one. A second would leave
     * the brazier with a pile that fits nothing.
     */
    @Inject(method = "canConsumeItem", at = @At("HEAD"), cancellable = true)
    private void arsThaumaturgia$oneOffering(ItemStack stack, CallbackInfoReturnable<Boolean> cir) {
        if (getConsumedItems().isEmpty()) return;
        Optional<RecipeHolder<SummonRitualRecipe>> ready = getRecipe();
        if (ready.isEmpty() || !ready.get().id().getNamespace().equals(ArsThaumaturgia.MODID)) return;
        List<ItemStack> more = new ArrayList<>(getConsumedItems());
        more.add(stack.copyWithCount(1));
        if (getWorld().getRecipeManager().getAllRecipesFor(RecipeRegistry.SUMMON_RITUAL_TYPE.get()).stream()
                .noneMatch(holder -> holder.value().matches(more))) cir.setReturnValue(false);
    }

    @Inject(method = "tick", at = @At("HEAD"), cancellable = true)
    private void arsThaumaturgia$summonRecipeMobs(CallbackInfo ci) {
        Level world = getWorld();
        if (world == null || getPos() == null) return;
        if (recipe == null) recipe = getRecipe();
        if (recipe.isEmpty()) return;
        SummonRitualRecipe r = recipe.get().value();
        if (r.mobSource != SummonRitualRecipe.MobSource.MOB_LIST || r.mobs.isEmpty()) return;
        ci.cancel();
        if (world.isClientSide || world.getGameTime() % 60L != 0L) return;

        BlockPos summonPos = getPos().above()
                .east(rand.nextInt(3) - rand.nextInt(6))
                .north(rand.nextInt(3) - rand.nextInt(6));
        // the roll is only among mobs that are installed, so every summon brings one
        var installed = WeightedRandomList.create(r.mobs.unwrap().stream()
                .filter(entry -> BuiltInRegistries.ENTITY_TYPE.containsKey(entry.mob())).toList());
        if (installed.isEmpty()) {
            setFinished();
            return;
        }
        installed.getRandom(rand).ifPresent(entry -> {
            Entity mob = BuiltInRegistries.ENTITY_TYPE.get(entry.mob()).create(world);
            if (mob != null) {
                if (arsThaumaturgia$leavesInPeaceful(mob, summonPos)) {
                    // the offering is already burnt, so the ritual waits for another difficulty and does not count this roll
                    Component wait = Component.translatable("message.ars_thaumaturgia.summoning.peaceful");
                    world.getEntitiesOfClass(Player.class, new AABB(getPos()).inflate(8)).forEach(p -> p.displayClientMessage(wait, true));
                    return;
                }
                if (mob instanceof Mob m && world instanceof ServerLevel server) arsThaumaturgia$dress(m, server, summonPos);
                ((RitualAnimalSummoning) (Object) this).summon(mob, summonPos);
            }
            // a mob that could not be made still counts, so the ritual cannot hang forever
            incrementProgress();
        });
        if (getProgress() >= r.count) setFinished();
    }

    /** Asks a mob that is not in the world yet whether Peaceful would take it away at once. */
    @Unique
    private static boolean arsThaumaturgia$leavesInPeaceful(Entity entity, BlockPos pos) {
        if (entity.level().getDifficulty() != Difficulty.PEACEFUL || !(entity instanceof Mob mob)) return false;
        mob.setPos(pos.getX(), pos.getY(), pos.getZ());
        mob.checkDespawn();
        return mob.isRemoved();
    }

    /** A summoned mob gets its gear the way a natural spawn does, but never a rider or a mount: one roll is one mob. */
    @Unique
    private static void arsThaumaturgia$dress(Mob mob, ServerLevel level, BlockPos pos) {
        mob.setPos(pos.getX(), pos.getY(), pos.getZ());
        SpawnGroupData group = mob instanceof Zombie ? new Zombie.ZombieGroupData(Zombie.getSpawnAsBabyOdds(level.getRandom()), false) : null;
        EventHooks.finalizeMobSpawn(mob, level, level.getCurrentDifficultyAt(pos), MobSpawnType.MOB_SUMMONED, group);
        List.copyOf(mob.getPassengers()).forEach(Entity::discard);
        Entity mount = mob.getVehicle();
        if (mount != null) {
            mob.stopRiding();
            mount.discard();
        }
    }
}
