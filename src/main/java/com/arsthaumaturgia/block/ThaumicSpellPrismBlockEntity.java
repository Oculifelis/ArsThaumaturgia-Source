package com.arsthaumaturgia.block;

import net.minecraft.world.entity.Entity;
import java.util.ArrayList;
import java.util.List;
import com.arsthaumaturgia.data.ATDataTables;
import com.arsthaumaturgia.fx.ATFx;
import com.arsthaumaturgia.registry.ATRegistry;
import com.hollingsworth.arsnouveau.client.particle.ParticleColor;
import com.hollingsworth.arsnouveau.common.entity.EntityProjectileSpell;
import com.leclowndu93150.thaumaturge.api.aspect.AspectInstance;
import com.leclowndu93150.thaumaturge.api.aspect.AspectList;
import com.leclowndu93150.thaumaturge.api.aspect.IAspect;
import com.leclowndu93150.thaumaturge.api.essentia.EssentiaCapabilities;
import com.leclowndu93150.thaumaturge.api.essentia.EssentiaList;
import com.leclowndu93150.thaumaturge.api.essentia.IEssentiaTransport;
import com.leclowndu93150.thaumaturge.registry.TTDataComponents;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.Holder;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.component.DataComponentMap;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import org.jetbrains.annotations.Nullable;

/**
 * Buffers up to 16 units of one Essentia aspect and injects its data-driven Prism effect
 * onto Ars Nouveau spell projectiles passing through the Thaumic Spell Prism.
 */
public class ThaumicSpellPrismBlockEntity extends BlockEntity implements IEssentiaTransport {
    public static final String PROJ_ASPECT_TAG = "ars_thaumaturgia_prism_aspect";
    public static final int MAX_ESSENTIA = 16;
    /** Strong enough to pull through a tube from a labelled jar, which holds on to its essentia below 64. */
    private static final int SUCTION = 128;
    /** Blocks per tick a prism may speed a spell up to. */
    private static final double MAX_ACCELERATED_SPEED = 4.0;

    private @Nullable Holder<IAspect> storedAspect = null;
    private int storedAmount = 0;
    private int tickCounter = 0;

    public ThaumicSpellPrismBlockEntity(BlockPos pos, BlockState state) {
        super(ATRegistry.THAUMIC_SPELL_PRISM_BE.get(), pos, state);
    }

    public @Nullable Holder<IAspect> getStoredAspect() {
        return storedAspect;
    }

    public int getStoredAmount() {
        return storedAmount;
    }

    /** The aspects prisms have put on this spell, in the order it met them. */
    public static List<ResourceLocation> aspectsOn(Entity projectile) {
        List<ResourceLocation> out = new ArrayList<>();
        for (String id : projectile.getPersistentData().getString(PROJ_ASPECT_TAG).split(",")) {
            ResourceLocation aspect = id.isEmpty() ? null : ResourceLocation.tryParse(id);
            if (aspect != null) out.add(aspect);
        }
        return out;
    }

    public void infuseProjectile(ServerLevel level, EntityProjectileSpell projectile) {
        if (storedAspect == null || storedAmount <= 0) return;
        ResourceLocation aspectId = storedAspect.unwrapKey().map(ResourceKey::location).orElse(null);
        if (aspectId == null) return;

        ATDataTables.PrismAspectEffect effect = ATDataTables.prismEffect(aspectId);
        if (effect == null) return;
        // Each aspect works once on a spell, but every Motus prism speeds it up again.
        List<ResourceLocation> carried = aspectsOn(projectile);
        boolean repeat = carried.contains(aspectId);
        if (repeat && !"accelerate".equals(effect.effect())) return;
        ParticleColor color = ParticleColor.fromInt(storedAspect.value().color());

        storedAmount--;
        if (storedAmount <= 0) {
            storedAspect = null;
            storedAmount = 0;
        }
        setChanged();

        if (!repeat) {
            String before = projectile.getPersistentData().getString(PROJ_ASPECT_TAG);
            projectile.getPersistentData().putString(PROJ_ASPECT_TAG, before.isEmpty() ? aspectId.toString() : before + "," + aspectId);
        }
        if ("accelerate".equals(effect.effect())) {
            double speed = projectile.getDeltaMovement().length();
            if (speed > 0 && speed < MAX_ACCELERATED_SPEED) {
                projectile.setDeltaMovement(projectile.getDeltaMovement().scale(Math.min(1.6, MAX_ACCELERATED_SPEED / speed)));
            }
        }

        ATFx.spawnBurst(level, worldPosition, color, ATFx.BRASS_GOLD, 10);
    }

    public static void serverTick(Level level, BlockPos pos, BlockState state, ThaumicSpellPrismBlockEntity be) {
        if (!(level instanceof ServerLevel sl)) return;
        be.tickCounter++;
        if (be.tickCounter % 15 == 0 && be.storedAmount < MAX_ESSENTIA) {
            be.pullAdjacentEssentia(sl);
        }
    }

    private void pullAdjacentEssentia(ServerLevel level) {
        for (Direction dir : Direction.values()) {
            BlockPos neighbor = worldPosition.relative(dir);
            if (!level.isLoaded(neighbor)) continue;
            IEssentiaTransport transport = level.getCapability(EssentiaCapabilities.TRANSPORT, neighbor, dir.getOpposite());
            if (transport == null || !transport.canOutputTo(dir.getOpposite())) continue;
            if (transport.getMinimumSuction() > SUCTION) continue;

            Holder<IAspect> aspect = transport.getEssentiaType(dir.getOpposite());
            if (aspect == null) aspect = transport.getEssentiaType(null);
            if (aspect == null) continue;
            if (storedAspect != null && !storedAspect.equals(aspect)) continue;

            ResourceLocation rl = aspect.unwrapKey().map(ResourceKey::location).orElse(null);
            if (rl == null || ATDataTables.prismEffect(rl) == null) continue;

            int taken = transport.takeEssentia(aspect, 1, dir.getOpposite());
            if (taken > 0) {
                storedAspect = aspect;
                storedAmount = Math.min(MAX_ESSENTIA, storedAmount + taken);
                setChanged();
                ATFx.spawnEssentiaBubbles(level, worldPosition, aspect.value().color(), 4);
                return;
            }
        }
    }

    @Override
    public int addEssentia(Holder<IAspect> type, int count, Direction side) {
        if (type == null || count <= 0 || storedAmount >= MAX_ESSENTIA) return 0;
        if (storedAspect != null && !storedAspect.equals(type)) return 0;
        ResourceLocation rl = type.unwrapKey().map(ResourceKey::location).orElse(null);
        if (rl == null || ATDataTables.prismEffect(rl) == null) return 0;
        int accept = Math.min(count, MAX_ESSENTIA - storedAmount);
        storedAspect = type;
        storedAmount += accept;
        setChanged();
        return accept;
    }

    @Override
    public int takeEssentia(Holder<IAspect> type, int count, Direction side) {
        return 0;
    }

    @Override
    public @Nullable Holder<IAspect> getEssentiaType(@Nullable Direction side) {
        return storedAspect;
    }

    @Override
    public int getEssentiaAmount(@Nullable Direction side) {
        return storedAmount;
    }

    @Override
    public void setSuction(@Nullable Holder<IAspect> type, int count) {}

    @Override
    public @Nullable Holder<IAspect> getSuctionType(@Nullable Direction side) {
        return storedAspect;
    }

    @Override
    public int getSuctionAmount(@Nullable Direction side) {
        return storedAmount < MAX_ESSENTIA ? SUCTION : 0;
    }

    @Override
    public int getMinimumSuction() {
        return 128;
    }

    @Override
    public boolean canOutputTo(Direction side) {
        return false;
    }

    @Override
    public boolean canInputFrom(Direction side) {
        return true;
    }

    @Override
    public boolean isConnectable(Direction side) {
        return true;
    }

    /** A mined prism keeps its essentia. An empty one carries nothing, so empty prisms still stack. */
    @Override
    protected void collectImplicitComponents(DataComponentMap.Builder components) {
        super.collectImplicitComponents(components);
        if (storedAspect != null && storedAmount > 0) {
            components.set(TTDataComponents.ESSENTIA_CONTENTS.get(), new EssentiaList(AspectList.EMPTY.add(storedAspect, storedAmount)));
        }
    }

    @Override
    protected void applyImplicitComponents(DataComponentInput input) {
        super.applyImplicitComponents(input);
        storedAspect = null;
        storedAmount = 0;
        for (AspectInstance held : input.getOrDefault(TTDataComponents.ESSENTIA_CONTENTS.get(), EssentiaList.EMPTY).contents().entries()) {
            addEssentia(held.aspect(), held.amount(), Direction.UP);
        }
    }

    @Override
    @SuppressWarnings("deprecation")
    public void removeComponentsFromTag(CompoundTag tag) {
        super.removeComponentsFromTag(tag);
        tag.remove("Amount");
        tag.remove("Aspect");
    }

    @Override
    protected void saveAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.saveAdditional(tag, registries);
        tag.putInt("Amount", storedAmount);
        if (storedAspect != null) {
            storedAspect.unwrapKey().ifPresent(k -> tag.putString("Aspect", k.location().toString()));
        }
    }

    @Override
    protected void loadAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.loadAdditional(tag, registries);
        storedAmount = Math.clamp(tag.getInt("Amount"), 0, MAX_ESSENTIA);
        storedAspect = null;
        if (tag.contains("Aspect") && storedAmount > 0) {
            ResourceLocation rl = ResourceLocation.tryParse(tag.getString("Aspect"));
            if (rl != null) {
                registries.lookup(IAspect.REGISTRY_KEY)
                        .flatMap(l -> l.get(ResourceKey.create(IAspect.REGISTRY_KEY, rl)))
                        .ifPresent(h -> storedAspect = h);
            }
        }
        if (storedAspect == null) storedAmount = 0;
    }
}
