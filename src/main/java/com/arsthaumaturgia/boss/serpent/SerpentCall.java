package com.arsthaumaturgia.boss.serpent;

import com.arsthaumaturgia.ArsThaumaturgia;
import com.arsthaumaturgia.boss.serpent.SerpentFight.Element;
import com.arsthaumaturgia.data.ATProgression;
import com.fundamentum.boss.BossEvents;
import com.hollingsworth.arsnouveau.api.ritual.AbstractRitual;
import com.hollingsworth.arsnouveau.common.ritual.RitualWildenSummoning;
import com.leclowndu93150.thaumaturge.api.aspect.IAspect;
import com.leclowndu93150.thaumaturge.api.essentia.EssentiaCrystalAccess;
import net.minecraft.advancements.AdvancementHolder;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.Holder;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.RandomSource;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

/** Calling the serpent: the Summon Wilden tablet with one Ignis, Aqua, Terra and Aer Vis Crystal. */
public final class SerpentCall {
    private SerpentCall() {}

    public static @Nullable Element element(ItemStack stack) {
        Holder<IAspect> aspect = stack.isEmpty() ? null : EssentiaCrystalAccess.aspect(stack);
        if (aspect == null) return null;
        for (Element element : Element.ALL) if (aspect.is(element.aspect)) return element;
        return null;
    }

    /** True for a crystal the brazier still needs. It takes one of each, and none once a Wilden part is in. */
    public static boolean takes(List<ItemStack> burnt, ItemStack stack) {
        Element element = RootSerpentContent.REGISTER.on() ? element(stack) : null;
        return element != null && burnt.stream().map(SerpentCall::element).noneMatch(e -> e == null || e == element);
    }

    /** True once a crystal is in, so Wilden parts are left alone. */
    public static boolean begun(List<ItemStack> burnt) {
        return RootSerpentContent.REGISTER.on() && burnt.stream().anyMatch(s -> element(s) != null);
    }

    public static boolean complete(List<ItemStack> burnt) {
        return RootSerpentContent.REGISTER.on() && burnt.stream().map(SerpentCall::element).filter(e -> e != null).distinct().count() == Element.ALL.length;
    }

    /** The chapter for lighting a brazier with all four crystals in it, so Wilden offerings stay as they are. */
    public static Optional<ResourceLocation> chapter(AbstractRitual ritual) {
        if (!(ritual instanceof RitualWildenSummoning) || !complete(ritual.getConsumedItems())) return Optional.empty();
        return ATProgression.chapterFor(ATProgression.RITUALS, ArsThaumaturgia.id("archwood_serpent"));
    }

    /** Everyone who fought it gets the advancement, not only the player with the last hit. */
    static void defeated(BossEvents.Defeated event) {
        if (!(event.entity() instanceof RootSerpent serpent) || serpent.getServer() == null) return;
        AdvancementHolder advancement = serpent.getServer().getAdvancements().get(ArsThaumaturgia.id("archwood_serpent"));
        if (advancement == null) return;
        for (UUID id : event.fighters()) {
            ServerPlayer player = serpent.getServer().getPlayerList().getPlayer(id);
            if (player != null) player.getAdvancements().award(advancement, "killed");
        }
    }

    /** Grows the serpent out of the ground near the brazier, or on top of it where no spot is free. Null when it fits nowhere. No block is broken for it. */
    public static @Nullable RootSerpent summon(ServerLevel level, BlockPos brazier, RandomSource random) {
        RootSerpent serpent = RootSerpentContent.ROOT_SERPENT.get().create(level);
        if (serpent == null) return null;
        Vec3 at = spot(level, brazier, random, serpent);
        if (at == null) return null;
        serpent.moveTo(at.x, at.y, at.z, random.nextFloat() * 360, 0);
        return level.addFreshEntity(serpent) ? serpent : null;
    }

    private static @Nullable Vec3 spot(ServerLevel level, BlockPos brazier, RandomSource random, RootSerpent serpent) {
        for (int i = 0; i < 60; i++) {
            double turn = random.nextDouble() * Math.PI * 2, away = 4 + random.nextDouble() * 3;
            BlockPos column = brazier.offset((int) Math.round(Math.cos(turn) * away), 0, (int) Math.round(Math.sin(turn) * away));
            for (int y = 2; y >= -3; y--) {
                BlockPos feet = column.above(y);
                Vec3 at = Vec3.atBottomCenterOf(feet);
                if (level.getBlockState(feet.below()).isFaceSturdy(level, feet.below(), Direction.UP) && fits(level, serpent, at)) return at;
            }
        }
        Vec3 top = Vec3.atBottomCenterOf(brazier.above());
        return fits(level, serpent, top) ? top : null;
    }

    /** Room for the crystals too, or a wall would hide one. */
    private static boolean fits(ServerLevel level, RootSerpent serpent, Vec3 at) {
        return level.noCollision(serpent, serpent.getDimensions(serpent.getPose()).makeBoundingBox(at).inflate(SerpentCrystal.SIZE, 0, SerpentCrystal.SIZE))
                && RootSerpent.fits(level, at, 0);
    }
}
