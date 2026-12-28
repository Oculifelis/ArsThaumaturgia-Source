package com.arsthaumaturgia.critter;

import com.arsthaumaturgia.ArsThaumaturgia;
import com.arsthaumaturgia.data.ATCritterTables;
import com.arsthaumaturgia.data.ATCritterTables.CrystalOut;
import com.arsthaumaturgia.data.ATCritterTables.MobJarConfig;
import com.hollingsworth.arsnouveau.api.item.inv.InventoryManager;
import com.hollingsworth.arsnouveau.api.mob_jar.JarBehavior;
import com.hollingsworth.arsnouveau.api.registry.JarBehaviorRegistry;
import com.hollingsworth.arsnouveau.api.util.SourceUtil;
import com.hollingsworth.arsnouveau.common.block.tile.MobJarTile;
import com.leclowndu93150.thaumaturge.api.aspect.IAspect;
import com.arsthaumaturgia.compat.ATAspectNames;
import com.leclowndu93150.thaumaturge.api.aura.AuraHelper;
import com.leclowndu93150.thaumaturge.api.capability.KnowledgeType;
import com.leclowndu93150.thaumaturge.api.essentia.EssentiaCrystalAccess;
import com.leclowndu93150.thaumaturge.api.warp.WarpHelper;
import com.leclowndu93150.thaumaturge.content.crucible.BlockEntityCrucible;
import com.leclowndu93150.thaumaturge.content.research.ResearchGrants;
import com.leclowndu93150.thaumaturge.registry.TTEntities;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.Holder;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.tags.TagKey;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.storage.loot.LootParams;
import net.minecraft.world.level.storage.loot.LootTable;
import net.minecraft.world.level.storage.loot.parameters.LootContextParamSets;
import net.minecraft.world.level.storage.loot.parameters.LootContextParams;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.capabilities.Capabilities;
import net.neoforged.neoforge.items.IItemHandler;
import net.neoforged.neoforge.items.IItemHandlerModifiable;
import net.neoforged.neoforge.items.ItemHandlerHelper;

import java.util.List;

/**
 * Contained Mob Jar behaviors for Thaumaturge creatures. Values come from the mob_jar data table.
 */
public final class CritterJarBehaviors {
    public static final TagKey<Item> JAR_REPAIRABLE = TagKey.create(Registries.ITEM, ArsThaumaturgia.id("jar_repairable"));
    public static final String VITIUM_KEY = "at_vitium";
    /** Flux that condenses into one Vitium. A Centrifuge can split Vitium into far richer essentia, so it is not one for one. */
    public static final int FLUX_PER_VITIUM = 4;
    public static final String KNOWLEDGE_KEY = "at_next_knowledge";
    public static final int SOURCE_RANGE = 6;

    private CritterJarBehaviors() {}

    public static void registerAll() {
        register(TTEntities.PECH.get(), new PechJar());
        register(TTEntities.THAUMIC_SLIME.get(), new SlimeJar());
        register(TTEntities.FIRE_BAT.get(), new FirebatJar());
        register(TTEntities.BRAINY_ZOMBIE.get(), new BrainyJar());
        register(TTEntities.CULTIST_CLERIC.get(), new ClericJar());
    }

    @SuppressWarnings({"unchecked", "rawtypes"})
    private static void register(EntityType<?> type, Base behavior) {
        JarBehaviorRegistry.register((EntityType) type, (JarBehavior) behavior);
    }

    /** Shared timing and crystal output for every Thaumaturge jar behavior. */
    public static class Base extends JarBehavior<Entity> {
        public MobJarConfig config(MobJarTile tile) {
            Entity e = tile.getEntity();
            if (e == null) return null;
            return ATCritterTables.mobJar(BuiltInRegistries.ENTITY_TYPE.getKey(e.getType()));
        }

        @Override
        public void tick(MobJarTile tile) {
            if (!(tile.getLevel() instanceof ServerLevel level)) return;
            MobJarConfig cfg = config(tile);
            if (cfg == null) return;
            BlockPos pos = tile.getBlockPos();
            long t = level.getGameTime() + (pos.asLong() & 0xFFFFL);
            if (t % cfg.interval() == 0) {
                pulse(level, pos, tile, cfg);
            }
            if (!cfg.crystals().isEmpty() && t % cfg.crystalInterval() == 0) {
                produceCrystals(level, pos, tile, cfg);
            }
        }

        public void pulse(ServerLevel level, BlockPos pos, MobJarTile tile, MobJarConfig cfg) {}

        public boolean produceCrystals(ServerLevel level, BlockPos pos, MobJarTile tile, MobJarConfig cfg) {
            if (cfg.sourceCost() > 0 && SourceUtil.takeSourceMultipleWithParticles(pos, level, SOURCE_RANGE, cfg.sourceCost()) == null) {
                return false;
            }
            for (CrystalOut out : cfg.crystals()) {
                Holder<IAspect> aspect = aspect(level, out.aspect());
                if (aspect != null) {
                    output(level, pos, tile, EssentiaCrystalAccess.create(aspect, out.count()));
                }
            }
            return true;
        }

        /** Fills containers beside the jar. The rest lands still on the lid, so it cannot roll into a boiling crucible. */
        private static void output(ServerLevel level, BlockPos pos, MobJarTile tile, ItemStack stack) {
            ItemStack left = InventoryManager.fromTile(tile).insertStack(stack);
            if (left.isEmpty()) return;
            var top = pos.above().getCenter();
            ItemEntity item = new ItemEntity(level, top.x, top.y, top.z, left, 0.0, 0.0, 0.0);
            item.setDefaultPickUpDelay();
            level.addFreshEntity(item);
        }

        public static CompoundTag extra(MobJarTile tile) {
            CompoundTag tag = tile.getExtraDataTag();
            return tag == null ? new CompoundTag() : tag;
        }
    }

    /** Pech: trades currency for loot rolls, from the player's hand or a container beneath the jar. */
    public static class PechJar extends Base {
        @Override
        public void use(BlockState state, Level world, BlockPos pos, Player player, InteractionHand hand, BlockHitResult hit, MobJarTile tile) {
            if (!(world instanceof ServerLevel level)) return;
            MobJarConfig cfg = config(tile);
            if (cfg == null || cfg.barterLoot() == null) return;
            ItemStack held = player.getItemInHand(hand);
            if (!isCurrency(cfg, held)) return;
            if (cfg.barterSource() > 0 && SourceUtil.takeSourceMultipleWithParticles(pos, level, SOURCE_RANGE, cfg.barterSource()) == null) {
                player.displayClientMessage(Component.translatable("message.ars_thaumaturgia.jar.no_source"), true);
                return;
            }
            held.shrink(1);
            for (ItemStack loot : roll(level, pos, cfg)) {
                ItemHandlerHelper.giveItemToPlayer(player, loot);
            }
        }

        @Override
        public void pulse(ServerLevel level, BlockPos pos, MobJarTile tile, MobJarConfig cfg) {
            if (cfg.barterLoot() == null) return;
            IItemHandler below = level.getCapability(Capabilities.ItemHandler.BLOCK, pos.below(), Direction.UP);
            if (below == null) return;
            for (int slot = 0; slot < below.getSlots(); slot++) {
                ItemStack stack = below.getStackInSlot(slot);
                if (!isCurrency(cfg, stack)) continue;
                if (below.extractItem(slot, 1, true).isEmpty()) continue;
                if (cfg.barterSource() > 0 && SourceUtil.takeSourceMultipleWithParticles(pos, level, SOURCE_RANGE, cfg.barterSource()) == null) return;
                below.extractItem(slot, 1, false);
                for (ItemStack loot : roll(level, pos, cfg)) {
                    insertOrCreateItem(tile, loot);
                }
                return;
            }
        }

        public static boolean isCurrency(MobJarConfig cfg, ItemStack stack) {
            if (stack.isEmpty()) return false;
            ResourceLocation id = BuiltInRegistries.ITEM.getKey(stack.getItem());
            return cfg.currency().contains(id);
        }

        public static List<ItemStack> roll(ServerLevel level, BlockPos pos, MobJarConfig cfg) {
            LootTable table = level.getServer().reloadableRegistries()
                    .getLootTable(ResourceKey.create(Registries.LOOT_TABLE, cfg.barterLoot()));
            LootParams params = new LootParams.Builder(level)
                    .withParameter(LootContextParams.ORIGIN, Vec3.atCenterOf(pos))
                    .create(LootContextParamSets.CHEST);
            return table.getRandomItems(params);
        }
    }

    /** Thaumic Slime: scrubs Flux from the aura and stores it as Vitium essentia that tubes can draw out. */
    public static class SlimeJar extends Base {
        @Override
        public void pulse(ServerLevel level, BlockPos pos, MobJarTile tile, MobJarConfig cfg) {
            CompoundTag tag = extra(tile);
            if (!tag.getBoolean("at_cap")) {
                tag.putBoolean("at_cap", true);
                tile.setExtraDataTag(tag);
                level.invalidateCapabilities(pos);
            }
            float stored = tag.getFloat(VITIUM_KEY);
            float room = cfg.vitiumCap() - stored;
            if (room <= 0.0f || cfg.fluxScrub() <= 0.0f) return;
            float drained = AuraHelper.drainFlux(level, pos, Math.min(room * FLUX_PER_VITIUM, cfg.fluxScrub()), false);
            if (drained > 0.0f) {
                tag.putFloat(VITIUM_KEY, stored + drained / FLUX_PER_VITIUM);
                tile.setExtraDataTag(tag);
                tile.setChanged();
                tile.updateBlock();
            }
        }

        @Override
        public int getAnalogPower(MobJarTile tile) {
            MobJarConfig cfg = config(tile);
            if (cfg == null || cfg.vitiumCap() <= 0) return 0;
            return Math.round(15.0f * extra(tile).getFloat(VITIUM_KEY) / cfg.vitiumCap());
        }

        @Override
        public void getTooltip(MobJarTile tile, List<Component> tooltip) {
            Component name = ATAspectNames.localName(tile.getLevel(), SlimeJarEssentia.VITIUM);
            tooltip.add(Component.translatable("tooltip.ars_thaumaturgia.jar.essentia", (int) extra(tile).getFloat(VITIUM_KEY), name));
        }
    }

    /** Firebat: keeps a neighboring crucible boiling and condenses Ignis and Potentia crystals. */
    public static class FirebatJar extends Base {
        @Override
        public void pulse(ServerLevel level, BlockPos pos, MobJarTile tile, MobJarConfig cfg) {
            if (cfg.heat() <= 0) return;
            for (Direction dir : Direction.values()) {
                if (dir == Direction.UP) continue;
                BlockEntity be = level.getBlockEntity(pos.relative(dir));
                if (be instanceof BlockEntityCrucible crucible && !crucible.getTank().isEmpty()) {
                    warmCrucible(level, crucible, cfg.heat(), cfg.heatCap());
                }
            }
        }

        public static boolean warmCrucible(ServerLevel level, BlockEntityCrucible crucible, int heat, int cap) {
            short current = crucible.getHeat();
            if (current >= cap) return false;
            CompoundTag tag = crucible.saveWithoutMetadata(level.registryAccess());
            tag.putShort("Heat", (short) Math.min(cap, current + heat));
            crucible.loadWithComponents(tag, level.registryAccess());
            crucible.setChanged();
            BlockState state = crucible.getBlockState();
            level.sendBlockUpdated(crucible.getBlockPos(), state, state, 3);
            return true;
        }
    }

    /** Brainy Zombie: turns paper into primal research aspects on a cooldown and condenses Cognitio crystals. */
    public static class BrainyJar extends Base {
        @Override
        public void use(BlockState state, Level world, BlockPos pos, Player player, InteractionHand hand, BlockHitResult hit, MobJarTile tile) {
            if (!(world instanceof ServerLevel level) || !(player instanceof ServerPlayer sp)) return;
            MobJarConfig cfg = config(tile);
            if (cfg == null || cfg.knowledge() <= 0 || cfg.knowledgeItem() == null) return;
            ItemStack held = player.getItemInHand(hand);
            if (held.isEmpty() || !BuiltInRegistries.ITEM.getKey(held.getItem()).equals(cfg.knowledgeItem())) return;
            CompoundTag tag = extra(tile);
            long now = level.getGameTime();
            if (now < tag.getLong(KNOWLEDGE_KEY)) {
                player.displayClientMessage(Component.translatable("message.ars_thaumaturgia.jar.brain_tired"), true);
                return;
            }
            if (grantKnowledge(sp, cfg.knowledge())) {
                held.shrink(1);
                tag.putLong(KNOWLEDGE_KEY, now + cfg.knowledgeCooldown());
                tile.setExtraDataTag(tag);
                tile.setChanged();
                player.displayClientMessage(Component.translatable("message.ars_thaumaturgia.jar.brain_notes"), true);
            }
        }

        public static boolean grantKnowledge(ServerPlayer player, int amount) {
            if (amount <= 0 || player.registryAccess().lookupOrThrow(IAspect.REGISTRY_KEY)
                    .listElements().noneMatch(h -> h.value().isPrimal())) return false;
            ResearchGrants.grantConvertedKnowledge(player, KnowledgeType.OBSERVATION, amount);
            return true;
        }
    }

    /** Crimson Cleric: mends void gear in neighboring containers, condenses Alienis, and signals nearby warp. */
    public static class ClericJar extends Base {
        @Override
        public void pulse(ServerLevel level, BlockPos pos, MobJarTile tile, MobJarConfig cfg) {
            if (cfg.repair() <= 0) return;
            for (Direction dir : Direction.values()) {
                IItemHandler handler = level.getCapability(Capabilities.ItemHandler.BLOCK, pos.relative(dir), dir.getOpposite());
                if (!(handler instanceof IItemHandlerModifiable mod)) continue;
                for (int slot = 0; slot < mod.getSlots(); slot++) {
                    ItemStack stack = mod.getStackInSlot(slot);
                    if (stack.isEmpty() || !stack.isDamaged() || !stack.is(JAR_REPAIRABLE)) continue;
                    if (cfg.repairSource() > 0 && SourceUtil.takeSourceMultipleWithParticles(pos, level, SOURCE_RANGE, cfg.repairSource()) == null) return;
                    ItemStack fixed = stack.copy();
                    fixed.setDamageValue(Math.max(0, fixed.getDamageValue() - cfg.repair()));
                    mod.setStackInSlot(slot, fixed);
                    return;
                }
            }
        }

        @Override
        public int getAnalogPower(MobJarTile tile) {
            MobJarConfig cfg = config(tile);
            Level level = tile.getLevel();
            if (cfg == null || level == null || cfg.warpRadius() <= 0) return 0;
            int highest = 0;
            Vec3 c = Vec3.atCenterOf(tile.getBlockPos());
            for (Player p : level.players()) {
                if (p.distanceToSqr(c) <= (double) cfg.warpRadius() * cfg.warpRadius()) {
                    highest = Math.max(highest, WarpHelper.getActualWarp(p));
                }
            }
            return Math.min(15, (highest + 3) / 4);
        }
    }

    public static Holder<IAspect> aspect(Level level, ResourceLocation id) {
        return level.registryAccess().registryOrThrow(IAspect.REGISTRY_KEY)
                .getHolder(ResourceKey.create(IAspect.REGISTRY_KEY, id)).map(h -> (Holder<IAspect>) h).orElse(null);
    }
}
