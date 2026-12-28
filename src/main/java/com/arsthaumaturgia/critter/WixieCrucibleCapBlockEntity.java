package com.arsthaumaturgia.critter;

import com.arsthaumaturgia.data.ATCritterTables;
import com.arsthaumaturgia.data.ATCritterTables.WixieCapConfig;
import com.arsthaumaturgia.registry.ATCritters;
import com.hollingsworth.arsnouveau.api.util.SourceUtil;
import com.hollingsworth.arsnouveau.api.client.ITooltipProvider;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import com.hollingsworth.arsnouveau.common.entity.EntityWixie;
import com.leclowndu93150.thaumaturge.api.aspect.AspectInstance;
import com.leclowndu93150.thaumaturge.api.essentia.EssentiaCapabilities;
import com.leclowndu93150.thaumaturge.api.aspect.IAspect;
import com.leclowndu93150.thaumaturge.api.essentia.IEssentiaStorage;
import com.leclowndu93150.thaumaturge.api.recipe.ResearchGate;
import com.leclowndu93150.thaumaturge.content.crucible.BlockEntityCrucible;
import com.leclowndu93150.thaumaturge.content.recipe.crucible.CrucibleRecipe;
import com.leclowndu93150.thaumaturge.registry.TTRecipeTypes;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.Holder;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.component.DataComponents;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.Tag;
import net.minecraft.network.protocol.Packet;
import net.minecraft.network.protocol.game.ClientGamePacketListener;
import net.minecraft.network.protocol.game.ClientboundBlockEntityDataPacket;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.crafting.RecipeHolder;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.neoforged.neoforge.capabilities.Capabilities;
import net.neoforged.neoforge.fluids.capability.IFluidHandler;
import net.neoforged.neoforge.items.IItemHandler;

import java.util.ArrayList;
import java.util.List;

public class WixieCrucibleCapBlockEntity extends BlockEntity implements ITooltipProvider {
    public enum SetResult {
        SET("set"), NO_RECIPE("no_recipe"), NO_RESEARCH("no_research");
        private final String key;
        SetResult(String key) { this.key = key; }
        public String key() { return key; }
    }

    public enum CraftResult { CRAFTED, NO_TARGET, NO_CRUCIBLE, NOT_BOILING, NO_WIXIE, NO_RECIPE, NO_CATALYST, NO_ESSENTIA, NO_SOURCE }

    public static final int BOILING_HEAT = 151;
    /** What the crucible itself uses up for one item, in mB. */
    private static final int WATER = 50;
    private ItemStack target = ItemStack.EMPTY;
    private int timer;

    public WixieCrucibleCapBlockEntity(BlockPos pos, BlockState state) {
        super(ATCritters.WIXIE_CRUCIBLE_CAP_BE.get(), pos, state);
    }

    public ItemStack getTarget() {
        return target;
    }

    @Override
    public void getTooltip(List<Component> tooltip) {
        tooltip.add(target.isEmpty()
                ? Component.translatable("ars_nouveau.no_stack_crafting").withStyle(ChatFormatting.GOLD)
                : Component.translatable("tooltip.ars_thaumaturgia.wixie_cap.recipe", target.getHoverName()));
    }

    public void setTarget(ItemStack stack) {
        this.target = stack.isEmpty() ? ItemStack.EMPTY : stack.copyWithCount(1);
        setChanged();
        if (level != null) level.sendBlockUpdated(worldPosition, getBlockState(), getBlockState(), 3);
    }

    public SetResult trySetTarget(ItemStack stack, Player player) {
        if (level == null) return SetResult.NO_RECIPE;
        CrucibleRecipe recipe = findRecipe(level, stack);
        if (recipe == null) return SetResult.NO_RECIPE;
        if (recipe.researchGate().isPresent() && !player.getAbilities().instabuild
                && !ResearchGate.passes(player, recipe.researchGate().get())) {
            return SetResult.NO_RESEARCH;
        }
        setTarget(stack);
        return SetResult.SET;
    }

    /**
     * The recipe that makes this very item. A name or lore of its own does not matter. An item that differs in more only
     * counts when the recipes leave no doubt about which one is meant.
     */
    public static CrucibleRecipe findRecipe(Level level, ItemStack stack) {
        if (stack.isEmpty()) return null;
        ItemStack plain = plain(stack);
        CrucibleRecipe unnamed = null, sameItem = null;
        boolean several = false;
        for (RecipeHolder<CrucibleRecipe> holder : level.getRecipeManager().getAllRecipesFor(TTRecipeTypes.CRUCIBLE.get())) {
            ItemStack result = holder.value().rawResult();
            if (ItemStack.isSameItemSameComponents(result, stack)) return holder.value();
            if (unnamed == null && ItemStack.isSameItem(result, stack) && ItemStack.isSameItemSameComponents(plain(result), plain)) unnamed = holder.value();
            if (!ItemStack.isSameItem(result, stack)) continue;
            if (sameItem == null) sameItem = holder.value();
            else if (!ItemStack.isSameItemSameComponents(sameItem.rawResult(), result)) several = true;
        }
        if (unnamed != null) return unnamed;
        return several ? null : sameItem;
    }

    private static ItemStack plain(ItemStack stack) {
        ItemStack plain = stack.copy();
        plain.remove(DataComponents.CUSTOM_NAME);
        plain.remove(DataComponents.LORE);
        plain.remove(DataComponents.REPAIR_COST);
        return plain;
    }

    public static void serverTick(Level level, BlockPos pos, BlockState state, WixieCrucibleCapBlockEntity be) {
        if (!(level instanceof ServerLevel server) || be.target.isEmpty()) return;
        WixieCapConfig cfg = ATCritterTables.wixieCap();
        if (++be.timer < cfg.craftTicks()) return;
        be.timer = 0;
        be.tryCraft(server, cfg);
    }

    public CraftResult tryCraft(ServerLevel level, WixieCapConfig cfg) {
        if (target.isEmpty()) return CraftResult.NO_TARGET;
        if (!(level.getBlockEntity(worldPosition.below()) instanceof BlockEntityCrucible crucible)) return CraftResult.NO_CRUCIBLE;
        if (crucible.getHeat() < BOILING_HEAT || crucible.getTank().getFluidAmount() < WATER) return CraftResult.NOT_BOILING;
        if (level.getEntitiesOfClass(EntityWixie.class, new AABB(worldPosition).inflate(cfg.wixieRange()), EntityWixie::isAlive).isEmpty()) return CraftResult.NO_WIXIE;
        CrucibleRecipe recipe = findRecipe(level, target);
        if (recipe == null) return CraftResult.NO_RECIPE;

        // Catalyst from a container touching the cap or the crucible.
        IItemHandler catalystHandler = null;
        int catalystSlot = -1;
        BlockPos catalystPos = worldPosition;
        search:
        for (BlockPos origin : new BlockPos[]{worldPosition, worldPosition.below()}) {
            for (Direction dir : Direction.Plane.HORIZONTAL) {
                BlockPos neighbor = origin.relative(dir);
                if (!level.isLoaded(neighbor)) continue;
                IItemHandler h = level.getCapability(Capabilities.ItemHandler.BLOCK, neighbor, dir.getOpposite());
                if (h == null) continue;
                for (int s = 0; s < h.getSlots(); s++) {
                    ItemStack st = h.getStackInSlot(s);
                    if (!st.isEmpty() && recipe.catalyst().test(st) && !h.extractItem(s, 1, true).isEmpty()) {
                        catalystHandler = h;
                        catalystPos = neighbor;
                        catalystSlot = s;
                        break search;
                    }
                }
            }
        }
        if (catalystHandler == null) return CraftResult.NO_CATALYST;

        List<IEssentiaStorage> storages = storagesInRange(level, cfg.jarRange());
        for (AspectInstance need : recipe.aspects().entries()) {
            int have = 0;
            for (IEssentiaStorage s : storages) {
                have += s.extract(need.aspect(), need.amount() - have, true);
                if (have >= need.amount()) break;
            }
            if (have < need.amount()) return CraftResult.NO_ESSENTIA;
        }
        if (cfg.sourceCost() > 0 && !SourceUtil.hasSourceNearby(worldPosition, level, cfg.wixieRange() + 2, cfg.sourceCost())) {
            return CraftResult.NO_SOURCE;
        }
        // Two blocks can answer for the same jar, so only what really came out counts as paid.
        List<Taken> taken = new ArrayList<>();
        for (AspectInstance need : recipe.aspects().entries()) {
            int left = need.amount();
            for (IEssentiaStorage s : storages) {
                int got = s.extract(need.aspect(), left, false);
                if (got > 0) taken.add(new Taken(s, need.aspect(), got));
                left -= got;
                if (left <= 0) break;
            }
            if (left > 0) {
                putBack(taken, storages, crucible);
                return CraftResult.NO_ESSENTIA;
            }
        }
        ItemStack paid = catalystHandler.extractItem(catalystSlot, 1, false);
        if (paid.isEmpty() || !recipe.catalyst().test(paid)) {
            putBack(taken, storages, crucible);
            if (!paid.isEmpty()) KilnKeeperWork.returnItem(level, catalystPos, catalystHandler, catalystSlot, paid);
            return CraftResult.NO_CATALYST;
        }
        if (cfg.sourceCost() > 0 && SourceUtil.takeSourceMultipleWithParticles(worldPosition, level, cfg.wixieRange() + 2, cfg.sourceCost()) == null) {
            putBack(taken, storages, crucible);
            KilnKeeperWork.returnItem(level, catalystPos, catalystHandler, catalystSlot, paid);
            return CraftResult.NO_SOURCE;
        }
        crucible.getTank().drain(WATER, IFluidHandler.FluidAction.EXECUTE);
        crucible.setChanged();
        level.sendBlockUpdated(crucible.getBlockPos(), crucible.getBlockState(), crucible.getBlockState(), 3);
        crucible.ejectItem(recipe.rawResult().copy());
        return CraftResult.CRAFTED;
    }

    private record Taken(IEssentiaStorage storage, Holder<IAspect> aspect, int amount) {}

    private static void putBack(List<Taken> taken, List<IEssentiaStorage> storages, BlockEntityCrucible crucible) {
        // Restore every original jar before trying to rehome draws from output-only alembics.
        List<Taken> remainder = new ArrayList<>();
        for (Taken t : taken) {
            int left = t.amount() - t.storage().insert(t.aspect(), t.amount(), false);
            if (left > 0) remainder.add(new Taken(t.storage(), t.aspect(), left));
        }
        for (Taken t : remainder) {
            int left = t.amount();
            for (IEssentiaStorage storage : storages) {
                if (storage == t.storage()) continue;
                left -= storage.insert(t.aspect(), left, false);
                if (left <= 0) break;
            }
            if (left > 0) crucible.addAspects(t.aspect(), left);
        }
    }

    private List<IEssentiaStorage> storagesInRange(ServerLevel level, int range) {
        List<IEssentiaStorage> out = new ArrayList<>();
        for (BlockPos p : BlockPos.betweenClosed(worldPosition.offset(-range, -range, -range), worldPosition.offset(range, range, range))) {
            if (!level.isLoaded(p) || level.getBlockEntity(p) == null) continue;
            if (p.equals(worldPosition.below())) continue;
            IEssentiaStorage s = EssentiaCourierBehavior.storage(level, p.immutable());
            if (s != null && out.stream().noneMatch(known -> known == s)) out.add(s);
        }
        return out;
    }

    @Override
    protected void saveAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.saveAdditional(tag, registries);
        if (!target.isEmpty()) tag.put("target", target.save(registries));
    }

    @Override
    protected void loadAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.loadAdditional(tag, registries);
        target = tag.contains("target", Tag.TAG_COMPOUND)
                ? ItemStack.parse(registries, tag.getCompound("target")).orElse(ItemStack.EMPTY)
                : ItemStack.EMPTY;
    }

    @Override
    public CompoundTag getUpdateTag(HolderLookup.Provider registries) {
        // An empty tag would never reach the client, which would go on showing a recipe that was cleared.
        CompoundTag tag = saveWithoutMetadata(registries);
        tag.putBoolean("has_target", !target.isEmpty());
        return tag;
    }

    @Override
    public Packet<ClientGamePacketListener> getUpdatePacket() {
        return ClientboundBlockEntityDataPacket.create(this);
    }
}
