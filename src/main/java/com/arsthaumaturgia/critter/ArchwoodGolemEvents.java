package com.arsthaumaturgia.critter;

import com.arsthaumaturgia.ArsThaumaturgia;
import com.arsthaumaturgia.config.ATFeatures;
import com.arsthaumaturgia.data.ATGolemTables;
import com.arsthaumaturgia.data.ATGolemTables.BulwarkConfig;
import com.arsthaumaturgia.data.ATGolemTables.ElementConfig;
import com.arsthaumaturgia.data.ATGolemTables.WorkConfig;
import com.arsthaumaturgia.registry.ATCritters;
import com.fundamentum.damage.Elements;
import com.fundamentum.element.ElementAuras;
import com.fundamentum.element.ElementRef;
import com.hollingsworth.arsnouveau.api.util.SourceUtil;
import com.hollingsworth.arsnouveau.common.block.ArchfruitPod;
import com.leclowndu93150.thaumaturge.api.golems.GolemTrait;
import com.leclowndu93150.thaumaturge.api.golems.IGolemAPI;
import com.leclowndu93150.thaumaturge.api.golems.IGolemProperties;
import com.leclowndu93150.thaumaturge.api.golems.parts.GolemMaterial;
import com.leclowndu93150.thaumaturge.api.golems.seals.SealArea;
import com.leclowndu93150.thaumaturge.api.golems.seals.SealType;
import com.leclowndu93150.thaumaturge.api.golems.tasks.Task;
import com.leclowndu93150.thaumaturge.content.golem.EntityThaumaturgeGolem;
import com.leclowndu93150.thaumaturge.content.golem.seals.SealEntity;
import com.leclowndu93150.thaumaturge.content.golem.seals.SealHandler;
import com.leclowndu93150.thaumaturge.registry.TTSeals;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.tags.BlockTags;
import net.minecraft.tags.TagKey;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.MobCategory;
import net.minecraft.world.entity.MobSpawnType;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.BonemealableBlock;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.CocoaBlock;
import net.minecraft.world.level.block.FarmBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.event.entity.living.FinalizeSpawnEvent;
import net.neoforged.neoforge.event.entity.living.LivingDamageEvent;
import net.neoforged.neoforge.event.tick.EntityTickEvent;

import java.util.Iterator;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Work traits, elements and passives for the Archwood golems, and the Sourcestone Bulwark ward.
 */
public final class ArchwoodGolemEvents {
    public static final TagKey<Item> ARCHWOOD_SAPLINGS = TagKey.create(Registries.ITEM, ArsThaumaturgia.id("archwood_saplings"));
    public static final TagKey<Block> ARCHFRUIT_PODS = TagKey.create(Registries.BLOCK, ArsThaumaturgia.id("archfruit_pods"));
    private static final int MAX_AREA_BLOCKS = 4096;

    /** Active Bulwark wards per dimension, keyed by golem id. Spawns during world generation read them from other threads. */
    private static final Map<ResourceKey<Level>, Map<UUID, Ward>> WARDS = new ConcurrentHashMap<>();

    public record Ward(BlockPos pos, int radius, long expires) {}

    private ArchwoodGolemEvents() {}

    public static void register(IEventBus bus) {
        boolean golems = ATFeatures.GOLEMS.on();
        if (golems) {
            bus.addListener(ArchwoodGolemEvents::onTick);
            Elements.registerClassifier(ArchwoodGolemEvents::strikesWithEarth);
            bus.addListener(ArchwoodGolemEvents::onDamage);
        }
        // Sourcestone golems and the Sourcestone Bulwark both keep wards.
        if (!golems && !ATFeatures.BULWARK.on()) return;
        bus.addListener(ArchwoodGolemEvents::onFinalizeSpawn);
        bus.addListener(ArchwoodGolemEvents::onJoin);
        bus.addListener((net.neoforged.neoforge.event.server.ServerStoppedEvent e) -> WARDS.clear());
    }

    /** A Bulwark let out of a Containment Jar, or sent to another dimension, guards the place it is in now. */
    private static void onJoin(net.neoforged.neoforge.event.entity.EntityJoinLevelEvent event) {
        if (!event.getLevel().isClientSide() && !event.loadedFromDisk() && event.getEntity() instanceof SourcestoneBulwark bulwark) {
            bulwark.setHome(bulwark.blockPosition());
        }
    }

    static boolean has(IGolemAPI golem, net.neoforged.neoforge.registries.DeferredHolder<GolemTrait, GolemTrait> trait) {
        IGolemProperties p = golem.properties();
        return p != null && trait.isBound() && p.hasTrait(trait.get());
    }

    public static ResourceLocation materialId(Level level, IGolemAPI golem) {
        IGolemProperties p = golem.properties();
        if (p == null || p.material() == null) return null;
        return level.registryAccess().registry(GolemMaterial.REGISTRY_KEY).map(r -> r.getKey(p.material())).orElse(null);
    }

    public static void onTick(EntityTickEvent.Post event) {
        if (!(event.getEntity() instanceof IGolemAPI golem)) return;
        LivingEntity body = golem.asEntity();
        if (!(body.level() instanceof ServerLevel level) || golem.properties() == null) return;
        WorkConfig work = ATGolemTables.work();

        if (has(golem, ATCritters.TIDEBOUND)) {
            if (body.isInWater()) {
                Vec3 v = body.getDeltaMovement();
                if (v.y < work.waterLift()) body.setDeltaMovement(v.x, work.waterLift(), v.z);
            }
            // paths have to follow the surface it is held at, from the shore on; the navigation is rebuilt now and then
            if (body instanceof Mob mob && !mob.getNavigation().canFloat()) mob.getNavigation().setCanFloat(true);
        }
        if (has(golem, ATCritters.GUSTING) && body.tickCount % 10 == 0) gustPickup(level, golem, work);

        int phase = (int) (Math.abs(body.getUUID().getLeastSignificantBits()) % Math.max(1, work.pulseTicks()));
        if (work.pulseTicks() > 0 && body.tickCount % work.pulseTicks() == phase
                && net.neoforged.neoforge.event.EventHooks.canEntityGrief(level, body)) {
            if (has(golem, ATCritters.TIDEBOUND)) tidebound(level, golem, work);
            if (has(golem, ATCritters.VERDANT)) verdant(level, golem, work);
        }
        if (has(golem, ATCritters.KILN_KEEPER)) {
            int kilnTicks = Math.max(1, ATGolemTables.kiln().pulseTicks());
            if (body.tickCount % kilnTicks == phase % kilnTicks) KilnKeeperWork.pulse(level, golem);
        }
        if (has(golem, ATCritters.ELEMENTAL)) {
            ElementConfig el = ATGolemTables.element(materialId(level, golem));
            if (el != null && "heal".equals(el.passive()) && el.passiveTicks() > 0 && body.tickCount % el.passiveTicks() == 0) {
                healAllies(level, golem, el);
            }
        }
        if (has(golem, ATCritters.BULWARK)) {
            BulwarkConfig cfg = ATGolemTables.bulwark();
            if (body.tickCount % cfg.pulseTicks() == 0) bulwarkPulse(level, body, cfg);
        }
    }

    // --- Tidebound ---

    static void tidebound(ServerLevel level, IGolemAPI golem, WorkConfig work) {
        for (AABB box : workAreas(level, golem, work, null)) {
            forEachIn(box, pos -> {
                BlockState state = level.getBlockState(pos);
                if (state.is(BlockTags.FIRE)) {
                    level.removeBlock(pos, false);
                } else if (state.getBlock() instanceof FarmBlock && state.getValue(FarmBlock.MOISTURE) < FarmBlock.MAX_MOISTURE) {
                    level.setBlock(pos, state.setValue(FarmBlock.MOISTURE, FarmBlock.MAX_MOISTURE), Block.UPDATE_CLIENTS);
                }
            });
        }
    }

    // --- Verdant ---

    static void verdant(ServerLevel level, IGolemAPI golem, WorkConfig work) {
        int[] meals = {work.bonemealPerPulse()};
        for (AABB box : workAreas(level, golem, work, List.of(TTSeals.HARVEST.get(), TTSeals.LUMBER.get()))) {
            forEachIn(box, pos -> {
                BlockState state = level.getBlockState(pos);
                if ((state.getBlock() instanceof ArchfruitPod || state.is(ARCHFRUIT_PODS)) && state.hasProperty(CocoaBlock.AGE)
                        && state.getValue(CocoaBlock.AGE) >= CocoaBlock.MAX_AGE) {
                    for (ItemStack drop : Block.getDrops(state, level, pos, null)) Block.popResource(level, pos, drop);
                    level.setBlock(pos, state.setValue(CocoaBlock.AGE, 0), Block.UPDATE_ALL);
                    golem.animateSwing();
                } else if (meals[0] > 0 && state.getBlock() instanceof BonemealableBlock crop && state.is(BlockTags.CROPS)
                        && crop.isValidBonemealTarget(level, pos, state)) {
                    if (work.bonemealSource() > 0 && SourceUtil.takeSourceMultipleWithParticles(pos, level, 8, work.bonemealSource()) == null) {
                        meals[0] = 0;
                        return;
                    }
                    crop.performBonemeal(level, level.random, pos, state);
                    level.levelEvent(1505, pos, 15);
                    meals[0]--;
                }
            });
            replant(level, golem, box);
        }
    }

    static void replant(ServerLevel level, IGolemAPI golem, AABB box) {
        for (ItemEntity item : level.getEntitiesOfClass(ItemEntity.class, box, e -> e.isAlive() && e.getItem().is(ARCHWOOD_SAPLINGS))) {
            if (!(item.getItem().getItem() instanceof BlockItem bi)) continue;
            BlockPos spot = findPlantSpot(level, box, bi.getBlock());
            if (spot == null) return;
            if (!level.setBlock(spot, bi.getBlock().defaultBlockState(), Block.UPDATE_ALL)) return;
            item.getItem().shrink(1);
            if (item.getItem().isEmpty()) item.discard();
            golem.animateSwing();
        }
    }

    private static BlockPos findPlantSpot(ServerLevel level, AABB box, Block sapling) {
        BlockPos[] found = {null};
        forEachIn(box, pos -> {
            if (found[0] != null) return;
            if (level.getBlockState(pos).isAir() && sapling.defaultBlockState().canSurvive(level, pos)
                    && level.getBlockState(pos.below()).is(BlockTags.DIRT)) {
                for (BlockPos n : BlockPos.betweenClosed(pos.offset(-1, 0, -1), pos.offset(1, 0, 1))) {
                    if (level.getBlockState(n).is(BlockTags.SAPLINGS) || level.getBlockState(n).is(BlockTags.LOGS)) return;
                }
                found[0] = pos.immutable();
            }
        });
        return found[0];
    }

    // --- Gusting ---

    static void gustPickup(ServerLevel level, IGolemAPI golem, WorkConfig work) {
        if (work.pickupRadius() <= 0 || !(golem instanceof EntityThaumaturgeGolem g)) return;
        Task task = g.getTask();
        if (task == null || task.origin() == null) return;
        SealEntity seal = SealHandler.getSealEntity(level, task.origin());
        if (seal == null || (seal.type() != TTSeals.PICKUP.get() && seal.type() != TTSeals.PICKUP_ADVANCED.get())) return;
        ItemStack wanted = task.entity() instanceof ItemEntity ie ? ie.getItem() : ItemStack.EMPTY;
        LivingEntity body = golem.asEntity();
        for (ItemEntity item : level.getEntitiesOfClass(ItemEntity.class, body.getBoundingBox().inflate(work.pickupRadius()),
                e -> e.isAlive() && !e.hasPickUpDelay() && e != task.entity())) {
            ItemStack stack = item.getItem();
            boolean match = (!wanted.isEmpty() && ItemStack.isSameItemSameComponents(stack, wanted)) || golem.hands().holds(stack);
            if (!match || !golem.hands().canTake(stack, true)) continue;
            ItemStack left = golem.hands().hold(stack.copy());
            if (left.isEmpty()) item.discard();
            else item.setItem(left);
        }
    }

    // --- Elements and passives ---

    public static void onDamage(LivingDamageEvent.Post event) {
        Entity src = event.getSource().getEntity();
        if (!(src instanceof IGolemAPI golem) || golem.properties() == null) return;
        LivingEntity target = event.getEntity();
        if (!(target.level() instanceof ServerLevel level)) return;
        LivingEntity body = golem.asEntity();
        // A golem that is both elemental and gusting pushes once, with the stronger of the two.
        float push = has(golem, ATCritters.GUSTING) ? ATGolemTables.work().guardKnockback() : 0;
        if (has(golem, ATCritters.ELEMENTAL)) {
            ElementConfig el = ATGolemTables.element(materialId(level, golem));
            if (el != null) {
                applyElement(target, el, event);
                switch (el.passive()) {
                    case "burn" -> target.igniteForTicks((int) (el.passiveStrength() * 20));
                    case "slow" -> target.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SLOWDOWN, Math.max(20, el.passiveTicks()),
                            Math.max(0, (int) el.passiveStrength() - 1)), body);
                    case "knockback" -> push = Math.max(push, el.passiveStrength());
                    default -> {}
                }
            }
        }
        knock(body, target, push);
    }

    /** A golem of an earth material strikes with earth, so its blow can start a reaction as well as leave the aura. */
    private static boolean strikesWithEarth(Elements.Element element, DamageSource source) {
        if (element != Elements.EARTH || !(source.getEntity() instanceof IGolemAPI golem) || !has(golem, ATCritters.ELEMENTAL)) return false;
        ElementConfig el = ATGolemTables.element(materialId(source.getEntity().level(), golem));
        return el != null && el.element().equals("#" + Elements.EARTH.damageTypes().location());
    }

    private static void applyElement(LivingEntity target, ElementConfig el, LivingDamageEvent.Post event) {
        if (el.element().isEmpty() || el.auraTicks() <= 0) return;
        try {
            ElementRef ref = ElementRef.parse(el.element());
            ElementAuras.apply(target, ref, new ElementAuras.AuraDef(java.util.Optional.of(ref), el.auraStrength(), el.auraTicks(), 0.0f, 3, 0.0f),
                    event.getSource());
        } catch (RuntimeException e) {
            ArsThaumaturgia.LOGGER.debug("Golem element {} could not apply: {}", el.element(), e.toString());
        }
    }

    private static void knock(LivingEntity from, LivingEntity target, float strength) {
        if (strength <= 0) return;
        target.knockback(strength, from.getX() - target.getX(), from.getZ() - target.getZ());
    }

    static void healAllies(ServerLevel level, IGolemAPI golem, ElementConfig el) {
        LivingEntity body = golem.asEntity();
        for (LivingEntity e : level.getEntitiesOfClass(LivingEntity.class, body.getBoundingBox().inflate(el.healRadius()),
                e -> e.isAlive() && (e instanceof Player || e instanceof IGolemAPI))) {
            if (e.getHealth() < e.getMaxHealth()) e.heal(el.passiveStrength());
        }
    }

    // --- Bulwark ---

    /** One ward pulse for a Bulwark golem or the standalone Sourcestone Bulwark. True while it is fed. */
    public static boolean bulwarkPulse(ServerLevel level, LivingEntity body, BulwarkConfig cfg) {
        Map<UUID, Ward> wards = WARDS.computeIfAbsent(level.dimension(), k -> new ConcurrentHashMap<>());
        boolean fed = cfg.sourcePerPulse() <= 0
                || SourceUtil.takeSourceMultipleWithParticles(body.blockPosition(), level, cfg.jarRange(), cfg.sourcePerPulse()) != null;
        if (!fed) {
            wards.remove(body.getUUID());
            return false;
        }
        wards.put(body.getUUID(), new Ward(body.blockPosition(), cfg.wardRadius(), level.getGameTime() + cfg.pulseTicks() * 2L));
        if (cfg.tauntRadius() > 0) {
            for (Mob mob : level.getEntitiesOfClass(Mob.class, body.getBoundingBox().inflate(cfg.tauntRadius()),
                    m -> m.isAlive() && m.getType().getCategory() == MobCategory.MONSTER)) {
                if (mob.getTarget() != body) mob.setTarget(body);
            }
        }
        return true;
    }

    public static void removeWard(Level level, UUID id) {
        Map<UUID, Ward> wards = WARDS.get(level.dimension());
        if (wards != null) wards.remove(id);
    }

    public static boolean isWarded(Level level, BlockPos pos) {
        Map<UUID, Ward> wards = WARDS.get(level.dimension());
        if (wards == null || wards.isEmpty()) return false;
        long now = level.getGameTime();
        Iterator<Ward> it = wards.values().iterator();
        while (it.hasNext()) {
            Ward w = it.next();
            if (w.expires() < now) {
                it.remove();
                continue;
            }
            if (w.pos().distSqr(pos) <= (double) w.radius() * w.radius()) return true;
        }
        return false;
    }

    public static void onFinalizeSpawn(FinalizeSpawnEvent event) {
        MobSpawnType type = event.getSpawnType();
        if (type != MobSpawnType.NATURAL && type != MobSpawnType.CHUNK_GENERATION && type != MobSpawnType.PATROL
                && type != MobSpawnType.REINFORCEMENT) return;
        if (event.getEntity().getType().getCategory() != MobCategory.MONSTER) return;
        Level level = event.getEntity().level();
        if (isWarded(level, BlockPos.containing(event.getX(), event.getY(), event.getZ()))) event.setSpawnCancelled(true);
    }

    // --- Area helpers ---

    /** Areas of matching seals near the golem (same color or uncolored), plus a small radius around itself. */
    static List<AABB> workAreas(ServerLevel level, IGolemAPI golem, WorkConfig work, List<SealType> types) {
        LivingEntity body = golem.asEntity();
        List<AABB> boxes = new java.util.ArrayList<>();
        for (SealEntity seal : SealHandler.getSealsInRange(level, body.blockPosition(), work.sealRange())) {
            if (types != null && !types.contains(seal.type())) continue;
            if (seal.color() != 0 && seal.color() != golem.color()) continue;
            boxes.add(SealArea.bounds(seal));
        }
        if (work.selfRadius() > 0) boxes.add(new AABB(body.blockPosition()).inflate(work.selfRadius(), 1, work.selfRadius()));
        return boxes;
    }

    static void forEachIn(AABB box, java.util.function.Consumer<BlockPos> action) {
        BlockPos min = BlockPos.containing(box.minX, box.minY, box.minZ);
        BlockPos max = BlockPos.containing(box.maxX - 1.0E-4, box.maxY - 1.0E-4, box.maxZ - 1.0E-4);
        int n = 0;
        for (BlockPos pos : BlockPos.betweenClosed(min, max)) {
            if (++n > MAX_AREA_BLOCKS) return;
            action.accept(pos);
        }
    }

    /** Used by the self-test. */
    public static void clearWards() {
        WARDS.clear();
    }

    static boolean isFire(BlockState s) {
        return s.is(Blocks.FIRE) || s.is(BlockTags.FIRE);
    }
}
