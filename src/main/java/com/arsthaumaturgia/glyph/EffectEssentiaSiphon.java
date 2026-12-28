package com.arsthaumaturgia.glyph;

import com.arsthaumaturgia.ArsThaumaturgia;
import com.arsthaumaturgia.fx.ATFx;
import com.hollingsworth.arsnouveau.api.spell.*;
import com.hollingsworth.arsnouveau.api.util.BlockUtil;
import com.hollingsworth.arsnouveau.common.datagen.BlockTagProvider;
import com.hollingsworth.arsnouveau.common.spell.augment.AugmentFortune;
import com.leclowndu93150.thaumaturge.api.aspect.AspectList;
import com.leclowndu93150.thaumaturge.api.aspect.IAspect;
import com.leclowndu93150.thaumaturge.api.aura.AuraHelper;
import com.leclowndu93150.thaumaturge.api.essentia.EssentiaCrystalAccess;
import com.leclowndu93150.thaumaturge.api.research.scan.ScanningManager;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Holder;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.Containers;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.DoubleBlockHalf;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.EntityHitResult;

import javax.annotation.Nonnull;
import java.util.Set;

/**
 * Tier 2 Effect: dissolves a harvestable block or weakened mob (<35% HP, cooldown-guarded) into
 * matching Thaumaturge Vis Crystals of its dominant aspect.
 */
public class EffectEssentiaSiphon extends AbstractEffect {
    public static final EffectEssentiaSiphon INSTANCE = new EffectEssentiaSiphon();
    private static final String SIPHON_COOLDOWN_TAG = "ars_thaumaturgia_siphon_cd";

    private EffectEssentiaSiphon() {
        super(ArsThaumaturgia.id("glyph_essentia_siphon"), "Essentia Siphon");
    }

    @Override
    public void onResolveBlock(BlockHitResult hit, Level world, LivingEntity shooter, SpellStats stats, SpellContext ctx, SpellResolver resolver) {
        if (!(world instanceof ServerLevel sl)) return;
        BlockPos pos = wholeBlock(sl, hit.getBlockPos());
        if (!canBlockBeHarvested(stats, sl, pos)) return;

        BlockState state = sl.getBlockState(pos);
        // Nothing drops, so whatever a block entity holds would be lost with the block.
        if (state.hasBlockEntity() || state.is(BlockTagProvider.BREAK_BLACKLIST)) return;
        ItemStack blockStack = new ItemStack(state.getBlock().asItem());
        if (blockStack.isEmpty()) return;

        AspectList aspects = ScanningManager.itemAspects(blockStack);
        Holder<IAspect> dominant = dominantAspect(aspects);
        if (dominant == null) return;

        CastTap tap = CastTap.of(ctx);
        int count = tap.crystalsLeft(sl, dominant, crystals(stats, shooter));
        if (count <= 0) return;
        Player player = getPlayer(shooter, sl);
        if (!sl.mayInteract(player, pos) || !BlockUtil.destroyRespectsClaim(player, sl, pos)) return;
        if (!sl.destroyBlock(pos, false, shooter)) return;
        tap.spendCrystals(sl, dominant, count);
        AuraHelper.drainVis(sl, pos, 1.0f, false);
        Containers.dropItemStack(sl, pos.getX() + 0.5, pos.getY() + 0.5, pos.getZ() + 0.5, EssentiaCrystalAccess.create(dominant, count));
        ATFx.spawnEssentiaBubbles(sl, pos, dominant.value().color(), 8);
    }

    /** The lower half of a door or a tall plant. The item belongs to it, and it drops when the upper half goes first. */
    private static BlockPos wholeBlock(ServerLevel level, BlockPos pos) {
        BlockState state = level.getBlockState(pos);
        if (state.getOptionalValue(BlockStateProperties.DOUBLE_BLOCK_HALF).orElse(null) != DoubleBlockHalf.UPPER) return pos;
        BlockState below = level.getBlockState(pos.below());
        return below.is(state.getBlock()) && below.getValue(BlockStateProperties.DOUBLE_BLOCK_HALF) == DoubleBlockHalf.LOWER ? pos.below() : pos;
    }

    @Override
    public void onResolveEntity(EntityHitResult hit, Level world, LivingEntity shooter, SpellStats stats, SpellContext ctx, SpellResolver resolver) {
        if (!(world instanceof ServerLevel sl) || !(hit.getEntity() instanceof LivingEntity target)) return;
        if (target == shooter || target.getHealth() > target.getMaxHealth() * 0.35f) return;

        long now = sl.getGameTime();
        long until = target.getPersistentData().getLong(SIPHON_COOLDOWN_TAG);
        if (now < until) return;

        AspectList aspects = ScanningManager.entityAspects(target);
        Holder<IAspect> dominant = dominantAspect(aspects);
        // One creature a cast, or a piercing spell gets more out of a row than it costs.
        if (dominant == null) return;
        CastTap tap = CastTap.of(ctx);
        int count = tap.crystalsLeft(sl, dominant, crystals(stats, shooter));
        if (count <= 0 || !tap.takeSiphon()) return;
        tap.spendCrystals(sl, dominant, count);

        target.getPersistentData().putLong(SIPHON_COOLDOWN_TAG, now + 200L);
        Containers.dropItemStack(sl, target.getX(), target.getY() + 0.5, target.getZ(), EssentiaCrystalAccess.create(dominant, count));
        ATFx.spawnEssentiaBubbles(sl, target.blockPosition(), dominant.value().color(), 10);
    }

    private static int crystals(SpellStats stats, LivingEntity shooter) {
        return 1 + Math.min(2, stats.getBuffCount(AugmentFortune.INSTANCE)) + (AugmentWarped.empowers(stats, shooter) ? 1 : 0);
    }

    private static Holder<IAspect> dominantAspect(AspectList list) {
        if (list == null || list.isEmpty()) return null;
        Holder<IAspect> best = null;
        int bestAmt = -1;
        for (var entry : list.entries()) {
            if (entry.amount() > bestAmt) {
                bestAmt = entry.amount();
                best = entry.aspect();
            }
        }
        return best;
    }

    @Override
    public int getDefaultManaCost() {
        return 70;
    }

    @Override
    public SpellTier defaultTier() {
        return SpellTier.TWO;
    }

    @Nonnull
    @Override
    protected Set<AbstractAugment> getCompatibleAugments() {
        return augmentSetOf(AugmentFortune.INSTANCE, AugmentVisTapped.INSTANCE, AugmentWarped.INSTANCE);
    }

    @Nonnull
    @Override
    protected Set<SpellSchool> getSchools() {
        return setOf(SpellSchools.MANIPULATION, SpellSchools.CONJURATION);
    }

    @Override
    public void addAugmentDescriptions(java.util.Map<AbstractAugment, String> map) {
        super.addAugmentDescriptions(map);
        map.put(AugmentFortune.INSTANCE, "Increases the number of Vis Crystals extracted.");
        map.put(AugmentVisTapped.INSTANCE, "Draws local chunk Vis to lower Mana cost.");
        map.put(AugmentWarped.INSTANCE, "Extracts one more crystal at the cost of Temporary Warp.");
    }

    @Override
    public String getBookDescription() {
        return "Dissolves a block or extracts from a weakened mob (below 35% HP) to crystallize its dominant Thaumaturge aspect into Vis Crystals. One cast draws from one mob.";
    }
}
