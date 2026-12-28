package com.arsthaumaturgia.glyph;

import com.arsthaumaturgia.ArsThaumaturgia;
import com.arsthaumaturgia.fx.ATFx;
import com.hollingsworth.arsnouveau.api.spell.*;
import com.hollingsworth.arsnouveau.common.spell.augment.AugmentAmplify;
import com.hollingsworth.arsnouveau.common.spell.augment.AugmentDurationDown;
import com.hollingsworth.arsnouveau.common.spell.augment.AugmentExtendTime;
import com.leclowndu93150.thaumaturge.api.aspect.IAspect;
import com.leclowndu93150.thaumaturge.api.aspect.TTAspects;
import com.leclowndu93150.thaumaturge.api.aura.BiomeAspects;
import com.leclowndu93150.thaumaturge.api.essentia.EssentiaCrystalAccess;
import com.leclowndu93150.thaumaturge.content.entity.WispEntity;
import com.leclowndu93150.thaumaturge.registry.TTDataMaps;
import com.leclowndu93150.thaumaturge.registry.TTEntities;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Holder;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.Containers;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.MobSpawnType;
import net.minecraft.world.entity.OwnableEntity;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.monster.Enemy;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.biome.Biome;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.event.entity.living.LivingChangeTargetEvent;
import net.neoforged.neoforge.event.entity.living.LivingIncomingDamageEvent;
import net.neoforged.neoforge.event.entity.living.MobDespawnEvent;
import net.neoforged.neoforge.event.tick.EntityTickEvent;

import javax.annotation.Nonnull;
import java.util.Comparator;
import java.util.List;
import java.util.Set;
import java.util.UUID;

/**
 * Summons a friendly Thaumaturge Wisp of the strongest aspect in the local biome. It fights the caster's foes and
 * leaves a small Vis Crystal of its aspect when it fades. Extend Time lengthens its stay, Amplify makes it stronger.
 */
public class EffectSummonWisp extends AbstractEffect {
    public static final EffectSummonWisp INSTANCE = new EffectSummonWisp();
    public static final String TAG = "ars_thaumaturgia_summoned_wisp";
    public static final int BASE_TICKS = 600;
    public static final int TICKS_PER_EXTEND = 300;
    static final List<ResourceKey<IAspect>> PRIMALS = List.of(TTAspects.AER, TTAspects.TERRA, TTAspects.IGNIS,
            TTAspects.AQUA, TTAspects.ORDO, TTAspects.PERDITIO);

    private EffectSummonWisp() {
        super(ArsThaumaturgia.id("glyph_summon_wisp"), "Summon Wisp");
    }

    @Override
    public void onResolve(HitResult hit, Level world, @Nonnull LivingEntity shooter, SpellStats stats, SpellContext ctx, SpellResolver resolver) {
        if (!(world instanceof ServerLevel level)) return;
        Vec3 pos = safelyGetHitPos(hit);
        int ticks = Math.max(100, (int) (BASE_TICKS + TICKS_PER_EXTEND * stats.getDurationMultiplier()));
        summon(level, BlockPos.containing(pos).above(), shooter, ticks, Math.max(0.0, stats.getAmpMultiplier()));
    }

    /** Spawns the Wisp; returns it, or null when it could not be placed. */
    public static WispEntity summon(ServerLevel level, BlockPos at, LivingEntity owner, int ticks, double amp) {
        WispEntity wisp = TTEntities.WISP.get().create(level);
        if (wisp == null) return null;
        ResourceKey<IAspect> aspect = localAspect(level, at);
        wisp.setAspect(aspect.location());
        wisp.moveTo(at.getX() + 0.5, at.getY() + 0.5, at.getZ() + 0.5, level.random.nextFloat() * 360F, 0);
        wisp.setPersistenceRequired();
        if (amp > 0) {
            var health = wisp.getAttribute(Attributes.MAX_HEALTH);
            if (health != null) {
                health.addPermanentModifier(new AttributeModifier(ArsThaumaturgia.id("summon_wisp_amp"), 0.5 * amp, AttributeModifier.Operation.ADD_MULTIPLIED_BASE));
                wisp.setHealth(wisp.getMaxHealth());
            }
        }
        CompoundTag tag = new CompoundTag();
        if (owner != null) tag.putUUID("owner", owner.getUUID());
        tag.putLong("until", level.getGameTime() + ticks);
        tag.putDouble("amp", amp);
        wisp.getPersistentData().put(TAG, tag);
        if (!level.addFreshEntity(wisp)) return null;
        ATFx.spawnEssentiaBubbles(level, at, wisp.aspect().value().color(), 10);
        return wisp;
    }

    /** First aspect the biome lists (its strongest), or a random primal. */
    public static ResourceKey<IAspect> localAspect(ServerLevel level, BlockPos pos) {
        Holder<Biome> biome = level.getBiome(pos);
        BiomeAspects data = biome.getData(TTDataMaps.BIOME_ASPECTS);
        if (data != null && !data.aspects().isEmpty()) return data.aspects().get(0);
        return PRIMALS.get(level.random.nextInt(PRIMALS.size()));
    }

    static CompoundTag data(Entity e) {
        return e instanceof WispEntity && e.getPersistentData().contains(TAG) ? e.getPersistentData().getCompound(TAG) : null;
    }

    static boolean isFriend(CompoundTag data, Entity target) {
        if (target == null) return false;
        if (target instanceof Player) return true;
        if (data(target) != null) return true;
        if (data.hasUUID("owner")) {
            UUID owner = data.getUUID("owner");
            if (owner.equals(target.getUUID())) return true;
            if (target instanceof OwnableEntity pet && owner.equals(pet.getOwnerUUID())) return true;
        }
        return false;
    }

    public static void init(IEventBus bus) {
        bus.addListener(EffectSummonWisp::onTick);
        bus.addListener(EffectSummonWisp::onChangeTarget);
        bus.addListener(EffectSummonWisp::onDamage);
        bus.addListener(EffectSummonWisp::onDespawn);
    }

    private static void onTick(EntityTickEvent.Post event) {
        if (!(event.getEntity() instanceof WispEntity wisp) || !(wisp.level() instanceof ServerLevel level)) return;
        // One that was killed has dropped its crystal already, but it still ticks while it falls.
        if (wisp.tickCount % 10 != 0 || !wisp.isAlive()) return;
        CompoundTag data = data(wisp);
        if (data == null) return;
        if (level.getGameTime() >= data.getLong("until")) {
            fade(level, wisp);
            return;
        }
        LivingEntity target = wisp.getTarget();
        if (target == null || !target.isAlive() || isFriend(data, target)) {
            LivingEntity foe = level.getEntitiesOfClass(LivingEntity.class, wisp.getBoundingBox().inflate(16),
                            e -> e instanceof Enemy && e.isAlive() && !isFriend(data, e))
                    .stream().min(Comparator.comparingDouble(wisp::distanceToSqr)).orElse(null);
            wisp.setTarget(foe);
        }
    }

    /** Leaves a small Vis Crystal of the Wisp's aspect and removes it. */
    public static void fade(ServerLevel level, WispEntity wisp) {
        Containers.dropItemStack(level, wisp.getX(), wisp.getY(), wisp.getZ(), EssentiaCrystalAccess.create(wisp.aspect(), 1));
        ATFx.spawnEssentiaBubbles(level, wisp.blockPosition(), wisp.aspect().value().color(), 8);
        wisp.discard();
    }

    private static void onChangeTarget(LivingChangeTargetEvent event) {
        CompoundTag data = data(event.getEntity());
        if (data != null && isFriend(data, event.getNewAboutToBeSetTarget())) event.setCanceled(true);
    }

    /** Peaceful removes every hostile kind of mob. A summoned Wisp is paid for and friendly, so it stays its full time. */
    private static void onDespawn(MobDespawnEvent event) {
        if (data(event.getEntity()) != null) event.setResult(MobDespawnEvent.Result.DENY);
    }

    private static void onDamage(LivingIncomingDamageEvent event) {
        Entity src = event.getSource().getEntity();
        CompoundTag data = data(src);
        if (data == null) return;
        if (isFriend(data, event.getEntity())) {
            event.setCanceled(true);
            return;
        }
        double amp = data.getDouble("amp");
        if (amp > 0) event.setAmount((float) (event.getAmount() * (1.0 + 0.5 * amp)));
    }

    @Override
    public int getDefaultManaCost() {
        return 150;
    }

    @Override
    public SpellTier defaultTier() {
        return SpellTier.TWO;
    }

    @Nonnull
    @Override
    protected Set<AbstractAugment> getCompatibleAugments() {
        return augmentSetOf(AugmentAmplify.INSTANCE, AugmentExtendTime.INSTANCE, AugmentDurationDown.INSTANCE, AugmentVisTapped.INSTANCE);
    }

    @Nonnull
    @Override
    protected Set<SpellSchool> getSchools() {
        return setOf(SpellSchools.CONJURATION);
    }

    @Override
    public void addAugmentDescriptions(java.util.Map<AbstractAugment, String> map) {
        super.addAugmentDescriptions(map);
        map.put(AugmentAmplify.INSTANCE, "The Wisp has more health and hits harder.");
        map.put(AugmentExtendTime.INSTANCE, "The Wisp stays longer.");
        map.put(AugmentDurationDown.INSTANCE, "The Wisp fades sooner.");
        map.put(AugmentVisTapped.INSTANCE, "Draws local chunk Vis to lower Mana cost.");
    }

    @Override
    public String getBookDescription() {
        return "Calls a friendly Wisp of the strongest aspect in the local aura. It fights for the caster and leaves a small Vis Crystal of its aspect when it fades.";
    }
}
