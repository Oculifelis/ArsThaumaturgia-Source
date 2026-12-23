package com.arsthaumaturgia.critter;

import com.arsthaumaturgia.ArsThaumaturgia;
import com.arsthaumaturgia.compat.ATAspectNames;
import com.arsthaumaturgia.data.ATCritterTables;
import com.arsthaumaturgia.data.ATCritterTables.CourierConfig;
import com.hollingsworth.arsnouveau.api.entity.ChangeableBehavior;
import com.hollingsworth.arsnouveau.common.entity.Starbuncle;
import com.leclowndu93150.thaumaturge.api.aspect.AspectInstance;
import com.leclowndu93150.thaumaturge.api.aspect.IAspect;
import com.leclowndu93150.thaumaturge.api.essentia.EssentiaCapabilities;
import com.leclowndu93150.thaumaturge.api.essentia.IEssentiaStorage;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.Holder;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.NbtUtils;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import org.jetbrains.annotations.Nullable;

import java.util.function.Consumer;

/**
 * Starbuncle behavior that ferries essentia between two Thaumaturge jars. Link with a Dominion Wand like
 * a normal Starbuncle: the first linked block receives, the second gives.
 */
public class EssentiaCourierBehavior extends ChangeableBehavior {
    public static final ResourceLocation ID = ArsThaumaturgia.id("essentia_courier");

    public @Nullable BlockPos from;
    public @Nullable BlockPos to;
    public @Nullable ResourceLocation carriedAspect;
    public int carried;
    public int cooldown;

    public EssentiaCourierBehavior(Entity entity, CompoundTag tag) {
        super(entity, tag);
        if (tag.contains("at_from")) from = NbtUtils.readBlockPos(tag, "at_from").orElse(null);
        if (tag.contains("at_to")) to = NbtUtils.readBlockPos(tag, "at_to").orElse(null);
        if (tag.contains("at_aspect")) carriedAspect = ResourceLocation.tryParse(tag.getString("at_aspect"));
        carried = carriedAspect == null ? 0 : Math.max(0, tag.getInt("at_carried"));
        if (carried == 0) carriedAspect = null;
    }

    @Override
    public CompoundTag toTag(CompoundTag tag) {
        super.toTag(tag);
        tag.remove("at_from");
        tag.remove("at_to");
        tag.remove("at_aspect");
        if (from != null) tag.put("at_from", NbtUtils.writeBlockPos(from));
        if (to != null) tag.put("at_to", NbtUtils.writeBlockPos(to));
        if (carriedAspect != null && carried > 0) tag.putString("at_aspect", carriedAspect.toString());
        tag.putInt("at_carried", carried);
        return tag;
    }

    /** Keeps the data a dropped charm and the tooltip are made from up to date. */
    @Override
    public void syncTag() {
        if (!level.isClientSide && entity instanceof Starbuncle starby) starby.syncBehavior();
    }

    /** A wand only takes the behavior off once nothing is carried. */
    @Override
    public boolean clearOrRemove() {
        return !(level instanceof ServerLevel server) || unload(server);
    }

    @Override
    public void onWanded(Player player) {
        super.onWanded(player);
        if (carried > 0) return;
        from = null;
        to = null;
        syncTag();
    }

    /** Puts what it carries back into the source jar, or else into the target jar. Cargo of an aspect that is gone is dropped. True when nothing is left. */
    public boolean unload(ServerLevel level) {
        Holder<IAspect> aspect = carried > 0 && carriedAspect != null ? CritterJarBehaviors.aspect(level, carriedAspect) : null;
        if (aspect != null) {
            for (BlockPos pos : new BlockPos[]{from, to}) {
                IEssentiaStorage jar = carried > 0 ? storage(level, pos) : null;
                if (jar != null) carried -= jar.insert(aspect, carried, false);
            }
        } else {
            carried = 0;
        }
        if (carried <= 0) {
            carried = 0;
            carriedAspect = null;
        }
        syncTag();
        return carried <= 0;
    }

    @Override
    public ResourceLocation getRegistryName() {
        return ID;
    }

    @Override
    public void onFinishedConnectionFirst(@Nullable BlockPos storedPos, @Nullable Direction side, @Nullable LivingEntity storedEntity, Player player) {
        if (storedPos == null) return;
        to = storedPos.immutable();
        player.displayClientMessage(Component.translatable("message.ars_thaumaturgia.courier.to"), true);
        syncTag();
    }

    @Override
    public void onFinishedConnectionLast(@Nullable BlockPos storedPos, @Nullable Direction side, @Nullable LivingEntity storedEntity, Player player) {
        if (storedPos == null) return;
        from = storedPos.immutable();
        player.displayClientMessage(Component.translatable("message.ars_thaumaturgia.courier.from"), true);
        syncTag();
    }

    @Override
    public void getTooltip(Consumer<Component> tooltip) {
        tooltip.accept(Component.translatable("tooltip.ars_thaumaturgia.courier"));
        if (carried > 0 && carriedAspect != null) {
            tooltip.accept(Component.translatable("tooltip.ars_thaumaturgia.courier.carrying", carried,
                    ATAspectNames.localName(level, carriedAspect)));
        }
    }

    @Override
    public void tick() {
        super.tick();
        if (!(level instanceof ServerLevel server) || !(entity instanceof Starbuncle starby)) return;
        if (to == null || (carried == 0 && from == null)) return;
        CourierConfig cfg = ATCritterTables.courier();
        if (cooldown > 0) {
            cooldown--;
            return;
        }
        BlockPos goal = carried > 0 ? to : from;
        if (!goal.closerToCenterThan(starby.position(), cfg.linkRange() * 2.0)) return;
        if (goal.closerToCenterThan(starby.position(), 2.5)) {
            if (carried > 0) deliver(server); else pickUp(server, cfg.maxPerTrip());
            cooldown = cfg.tripCooldown();
        } else if (starby.tickCount % 10 == 0) {
            starby.getNavigation().moveTo(goal.getX() + 0.5, goal.getY() + 1.0, goal.getZ() + 0.5, 1.2);
        }
    }

    /** Takes up to max essentia of one aspect the target jar accepts from the source jar. */
    public boolean pickUp(ServerLevel level, int max) {
        if (carried > 0 || max <= 0) return false;
        IEssentiaStorage source = storage(level, from);
        IEssentiaStorage target = storage(level, to);
        if (source == null || target == null || from.equals(to)) return false;
        for (AspectInstance inst : source.contents().entries()) {
            ResourceLocation id = inst.aspect().unwrapKey().map(k -> k.location()).orElse(null);
            if (id == null || inst.amount() <= 0) continue;
            int fits = target.insert(inst.aspect(), Math.min(max, inst.amount()), true);
            if (fits <= 0) continue;
            int took = source.extract(inst.aspect(), fits, false);
            if (took > 0) {
                carried = took;
                carriedAspect = id;
                syncTag();
                return true;
            }
        }
        return false;
    }

    /** Puts what it carries into the target jar. Anything that does not fit stays carried. */
    public boolean deliver(ServerLevel level) {
        IEssentiaStorage target = storage(level, to);
        if (target == null || carriedAspect == null) return false;
        Holder<IAspect> aspect = CritterJarBehaviors.aspect(level, carriedAspect);
        // Keep the trip intact if a data reload temporarily removes this aspect.
        if (aspect == null || carried <= 0) return false;
        int put = target.insert(aspect, carried, false);
        if (put <= 0) return false;
        carried -= put;
        if (carried <= 0) {
            carried = 0;
            carriedAspect = null;
        }
        syncTag();
        return true;
    }

    @Nullable
    public static IEssentiaStorage storage(Level level, @Nullable BlockPos pos) {
        if (pos == null || !level.isLoaded(pos)) return null;
        IEssentiaStorage s = level.getCapability(EssentiaCapabilities.STORAGE, pos, null);
        if (s == null) s = level.getCapability(EssentiaCapabilities.STORAGE, pos, Direction.UP);
        return s;
    }
}
