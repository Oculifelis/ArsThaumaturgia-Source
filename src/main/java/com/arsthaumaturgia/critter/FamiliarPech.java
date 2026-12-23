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
import net.minecraft.stats.Stats;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.PathfinderMob;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Rarity;
import net.minecraft.world.level.Level;
import net.neoforged.neoforge.event.EventHooks;
import net.neoforged.neoforge.event.entity.living.LivingDropsEvent;
import software.bernie.geckolib.animation.AnimatableManager;

import java.util.Comparator;
import java.util.HashSet;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.atomic.AtomicBoolean;

/**
 * Pech familiar. Gathers dropped items near its owner and hands them over, now and then keeping one and paying a
 * small Vis Crystal of that item's main aspect instead. Only plain items from a stack are ever kept. Perditio Thaumaturge spells cost its owner a little less Vis.
 */
public class FamiliarPech extends FamiliarEntity {
    public static final ResourceLocation TEXTURE = ArsThaumaturgia.id("textures/entity/familiar_pech.png");
    public static final double GATHER_RANGE = 6.0;
    public static final double OWNER_RANGE = 10.0;
    public static final float TRADE_CHANCE = 0.08F;
    public static final float PERDITIO_DISCOUNT = 0.15F;
    private static final String DEATH_DROP_KEY = "ars_thaumaturgia_death_drop";

    /** Items another mod did not let the owner pick up; tried again after a while. */
    private final Set<UUID> refused = new HashSet<>();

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
        if (tickCount % 200 == 0) refused.clear();
        if (!(getOwner() instanceof Player owner) || !owner.isAlive() || owner.isSpectator() || owner.distanceToSqr(this) > OWNER_RANGE * OWNER_RANGE * 4) return;
        ItemEntity target = level.getEntitiesOfClass(ItemEntity.class, getBoundingBox().inflate(GATHER_RANGE),
                        e -> mayGather(owner, e)
                                && e.distanceToSqr(owner) < OWNER_RANGE * OWNER_RANGE)
                .stream().min(Comparator.comparingDouble(this::distanceToSqr)).orElse(null);
        if (target == null) return;
        if (distanceToSqr(target) > 2.5) {
            getNavigation().moveTo(target, 1.3);
            return;
        }
        gather(level, owner, target);
    }

    /** Leaves alone what the owner threw, what is meant for someone else and what the owner has no room for. */
    private boolean mayGather(Player owner, ItemEntity item) {
        return item.isAlive() && !item.hasPickUpDelay() && item.getOwner() != owner
                && (item.getTarget() == null || item.getTarget().equals(owner.getUUID()))
                && !item.getPersistentData().getBoolean("PreventRemoteMovement")
                && !refused.contains(item.getUUID())
                && hasRoom(owner, item.getItem());
    }

    private static boolean hasRoom(Player owner, ItemStack stack) {
        return owner.getInventory().getFreeSlot() >= 0 || owner.getInventory().getSlotWithRemainingSpace(stack) >= 0;
    }

    /** Picks the item up for the owner; sometimes keeps one from the stack and gives a Vis Crystal in its place. */
    public boolean gather(ServerLevel level, Player owner, ItemEntity item) {
        ItemStack stack = item.getItem();
        if (stack.isEmpty()) return false;
        if (EventHooks.fireItemPickupPre(item, owner).canPickup().isFalse()) {
            refused.add(item.getUUID());
            return false;
        }
        if (mayKeep(item) && random.nextFloat() < TRADE_CHANCE) {
            Holder<IAspect> aspect = mainAspect(stack);
            if (aspect != null && owner.getInventory().add(EssentiaCrystalAccess.create(aspect, 1))) {
                stack.shrink(1);
                ATFx.spawnEssentiaBubbles(level, blockPosition(), aspect.value().color(), 6);
            }
        }
        ItemStack before = stack.copy();
        if (!owner.getInventory().add(stack)) {
            item.setItem(stack.copy());
            return false;
        }
        EventHooks.fireItemPickupPost(item, owner, before);
        int taken = before.getCount() - stack.getCount();
        owner.take(item, taken);
        if (stack.isEmpty()) item.discard();
        else item.setItem(stack.copy());
        owner.awardStat(Stats.ITEM_PICKED_UP.get(before.getItem()), taken);
        return true;
    }

    /** Only a plain, common item out of a larger stack may be kept, never something a player threw or dropped by dying. */
    private static boolean mayKeep(ItemEntity item) {
        ItemStack stack = item.getItem();
        return stack.getCount() > 1 && stack.isStackable() && stack.getComponentsPatch().isEmpty()
                && stack.getRarity() == Rarity.COMMON && item.getOwner() == null
                && !item.getPersistentData().getBoolean(DEATH_DROP_KEY);
    }

    public static void onLivingDrops(LivingDropsEvent event) {
        if (!(event.getEntity() instanceof Player)) return;
        for (ItemEntity drop : event.getDrops()) drop.getPersistentData().putBoolean(DEATH_DROP_KEY, true);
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
