package com.arsthaumaturgia.critter;

import com.arsthaumaturgia.ArsThaumaturgia;
import com.arsthaumaturgia.fx.ATFx;
import com.hollingsworth.arsnouveau.common.entity.familiar.FamiliarEntity;
import com.leclowndu93150.thaumaturge.api.aspect.AspectList;
import com.leclowndu93150.thaumaturge.api.aspect.IAspect;
import com.leclowndu93150.thaumaturge.api.aspect.TTAspects;
import com.leclowndu93150.thaumaturge.api.essentia.EssentiaCrystalAccess;
import com.leclowndu93150.thaumaturge.api.research.scan.ScanningManager;
import com.leclowndu93150.thaumaturge.api.spell.Spell;
import com.leclowndu93150.thaumaturge.api.spell.SpellNode;
import com.leclowndu93150.thaumaturge.api.spell.part.SpellPart;
import net.minecraft.core.Holder;
import net.minecraft.core.RegistryAccess;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.PathfinderMob;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import software.bernie.geckolib.animation.AnimatableManager;

import java.util.Comparator;
import java.util.Optional;
import java.util.concurrent.atomic.AtomicBoolean;

/**
 * Pech familiar. Gathers dropped items near its owner and hands them over, now and then keeping one and paying a
 * small Vis Crystal of that item's main aspect instead. Perditio Thaumaturge spells cost its owner a little less Vis.
 */
public class FamiliarPech extends FamiliarEntity {
    public static final ResourceLocation TEXTURE = ArsThaumaturgia.id("textures/entity/familiar_pech.png");
    public static final double GATHER_RANGE = 6.0;
    public static final double OWNER_RANGE = 10.0;
    public static final float TRADE_CHANCE = 0.08F;
    public static final float PERDITIO_DISCOUNT = 0.15F;

    public FamiliarPech(EntityType<? extends PathfinderMob> type, Level level) {
        super(type, level);
    }

    @Override
    public ResourceLocation getTexture() {
        return TEXTURE;
    }

    @Override
    public void registerControllers(AnimatableManager.ControllerRegistrar data) {
        // drawn with the vanilla Pech model, no geckolib animation
    }

    @Override
    public void tick() {
        super.tick();
        if (!(level() instanceof ServerLevel level) || tickCount % 10 != 0) return;
        if (!(getOwner() instanceof Player owner) || owner.distanceToSqr(this) > OWNER_RANGE * OWNER_RANGE * 4) return;
        ItemEntity target = level.getEntitiesOfClass(ItemEntity.class, getBoundingBox().inflate(GATHER_RANGE),
                        e -> e.isAlive() && !e.hasPickUpDelay() && e.getOwner() != owner
                                && e.distanceToSqr(owner) < OWNER_RANGE * OWNER_RANGE)
                .stream().min(Comparator.comparingDouble(this::distanceToSqr)).orElse(null);
        if (target == null) return;
        if (distanceToSqr(target) > 2.5) {
            getNavigation().moveTo(target, 1.3);
            return;
        }
        gather(level, owner, target);
    }

    /** Hands the item stack to the owner; sometimes keeps one item and gives a Vis Crystal in its place. */
    public boolean gather(ServerLevel level, Player owner, ItemEntity item) {
        ItemStack stack = item.getItem().copy();
        if (stack.isEmpty()) return false;
        if (random.nextFloat() < TRADE_CHANCE) {
            Holder<IAspect> aspect = mainAspect(stack);
            if (aspect != null) {
                stack.shrink(1);
                give(owner, EssentiaCrystalAccess.create(aspect, 1));
                ATFx.spawnEssentiaBubbles(level, blockPosition(), aspect.value().color(), 6);
            }
        }
        if (!stack.isEmpty()) give(owner, stack);
        item.discard();
        return true;
    }

    private static void give(Player owner, ItemStack stack) {
        if (!owner.getInventory().add(stack) && !stack.isEmpty()) owner.drop(stack, false);
    }

    static Holder<IAspect> mainAspect(ItemStack stack) {
        AspectList aspects = ScanningManager.itemAspects(stack);
        if (aspects == null || aspects.isEmpty()) return null;
        Holder<IAspect> best = null;
        int bestAmt = -1;
        for (var entry : aspects.entries()) {
            if (entry.amount() > bestAmt) {
                bestAmt = entry.amount();
                best = entry.aspect();
            }
        }
        return best;
    }

    /** True when the player has a living Pech familiar bound to them. */
    public static boolean hasPech(LivingEntity player) {
        if (!(player instanceof Player)) return false;
        for (FamiliarEntity f : FamiliarEntity.FAMILIAR_SET) {
            if (f instanceof FamiliarPech && !f.isRemoved() && player.getUUID().equals(f.getOwnerID())) return true;
        }
        return false;
    }

    /** True when any part of the spell is aspected Perditio, chosen or by default. */
    public static boolean usesPerditio(Spell spell, RegistryAccess access) {
        var parts = access.registry(SpellPart.REGISTRY_KEY);
        AtomicBoolean found = new AtomicBoolean();
        for (SpellNode root : spell.nodes()) {
            root.forEach(node -> {
                Optional<ResourceKey<IAspect>> aspect = node.aspect();
                if (aspect.isEmpty() && parts.isPresent()) {
                    SpellPart part = parts.get().get(node.part());
                    if (part != null) aspect = part.aspect().defaultAspect();
                }
                if (aspect.isPresent() && aspect.get().equals(TTAspects.PERDITIO)) found.set(true);
            });
        }
        return found.get();
    }
}
