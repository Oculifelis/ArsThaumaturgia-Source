package com.arsthaumaturgia.glyph;

import net.neoforged.neoforge.event.server.ServerStoppedEvent;
import com.arsthaumaturgia.ArsThaumaturgia;
import com.arsthaumaturgia.data.ATDataTables;
import com.arsthaumaturgia.fx.ATFx;
import com.arsthaumaturgia.spell.SourceFocusCasts;
import com.hollingsworth.arsnouveau.api.event.SpellResolveEvent;
import com.hollingsworth.arsnouveau.api.spell.*;
import com.hollingsworth.arsnouveau.common.entity.EntitySpellArrow;
import com.hollingsworth.arsnouveau.common.items.SpellBow;
import com.hollingsworth.arsnouveau.common.items.SpellCrossbow;
import com.leclowndu93150.thaumaturge.api.aspect.IAspect;
import com.leclowndu93150.thaumaturge.api.aura.AuraHelper;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Holder;
import net.minecraft.core.component.DataComponents;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.Tag;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.CrossbowItem;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.component.CustomData;
import net.neoforged.neoforge.event.entity.EntityJoinLevelEvent;

import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

/**
 * What one cast has drawn from the aura for its Vis-Tapped effects and whether its Warp was taken. Every target and every
 * later part of the cast shares it.
 */
public final class CastTap implements IContextAttachment {
    private static final ResourceLocation ID = ArsThaumaturgia.id("cast_tap");
    /** Vis drawn for each Vis-Tapped effect. */
    private static final float VIS_PER_EFFECT = 1.5F;
    /** Flux left for each Vis drawn while the aura is below a tenth of its base. */
    private static final float FLUX_PER_VIS = 0.5F;

    private static final String CROSSBOW_SHOT = "ars_thaumaturgia_tap_crossbow";
    private static final String BOW_SHOT = "ars_thaumaturgia_tap_bow";
    private static final String BOW_TIME = "ars_thaumaturgia_tap_bow_time";
    private static final String ARROW_SHARE = "ars_thaumaturgia_tap_share";

    private static final int FOCUS_CAST_TICKS = 20 * 60 * 10;
    private static final Map<UUID, FocusCast> FOCUS_CASTS = new HashMap<>();

    private record FocusCast(CastTap tap, int until) {}

    private float share = -1;
    private boolean warpTaken;
    private boolean creatureSiphoned;
    private UUID focusCast;
    private MinecraftServer server;
    private transient SpellStats.Builder boosted;

    private CastTap() {}

    @Override
    public ResourceLocation id() {
        return ID;
    }

    public static CastTap of(SpellContext context) {
        return context.getOrCreateAttachment(ID, new CastTap());
    }

    /** Every landing and echo of one Source Focus cast shares what the first one drew and paid. */
    public static void share(SpellContext context, UUID castId, MinecraftServer server) {
        int now = server.getTickCount();
        FOCUS_CASTS.values().removeIf(cast -> cast.until() < now || cast.until() > now + FOCUS_CAST_TICKS);
        CastTap tap = FOCUS_CASTS.computeIfAbsent(castId, id -> new FocusCast(resume(server, id), now + FOCUS_CAST_TICKS)).tap();
        context.getOrCreateAttachment(ID, tap);
    }

    /** A cast whose carrier was saved in flight goes on with what it had already drawn and used up. */
    private static CastTap resume(MinecraftServer server, UUID castId) {
        CastTap tap = new CastTap();
        tap.focusCast = castId;
        tap.server = server;
        CompoundTag kept = SourceFocusCasts.tapOf(server.overworld(), castId);
        if (kept.contains("share", Tag.TAG_FLOAT)) tap.share = kept.getFloat("share");
        tap.warpTaken = kept.getBoolean("warp");
        tap.creatureSiphoned = kept.getBoolean("siphon");
        return tap;
    }

    private void keep() {
        if (focusCast == null) return;
        CompoundTag kept = new CompoundTag();
        if (share >= 0) kept.putFloat("share", share);
        kept.putBoolean("warp", warpTaken);
        kept.putBoolean("siphon", creatureSiphoned);
        SourceFocusCasts.keepTap(server.overworld(), focusCast, kept);
    }

    public static void onServerStopped(ServerStoppedEvent event) {
        FOCUS_CASTS.clear();
    }

    /** Created before the first effect, so that delayed and lingering parts share it too. */
    public static void onResolve(SpellResolveEvent.Pre event) {
        if (event.context.getSpell().getInstanceCount(AugmentVisTapped.INSTANCE) > 0
                || event.context.getSpell().getInstanceCount(AugmentWarped.INSTANCE) > 0
                || event.context.getSpell().getInstanceCount(EffectEssentiaSiphon.INSTANCE) > 0) of(event.context);
    }

    /** The share of the wanted Vis this cast got, drawn on the first call. */
    float draw(ServerLevel level, BlockPos pos, Spell spell) {
        if (share >= 0) return share;
        float wanted = VIS_PER_EFFECT * Math.max(1, tapped(spell, false));
        float before = AuraHelper.getVis(level, pos);
        float drained = AuraHelper.drainVis(level, pos, wanted, false);
        share = Math.min(1, drained / wanted);
        keep();
        if (drained > 0) {
            ATFx.spawnAuraRing(level, pos, ATFx.AURA_TEAL, 6, 0.7, 0.9);
            if (before / Math.max(1, AuraHelper.getAuraBase(level, pos)) < 0.10f) {
                AuraHelper.addFlux(level, pos, drained * FLUX_PER_VIS);
            }
        }
        return share;
    }

    /** True once for each set of stats, so more copies on one effect add nothing. */
    boolean boost(SpellStats.Builder builder) {
        if (boosted == builder) return false;
        boosted = builder;
        return true;
    }

    /**
     * How many of {@code wanted} crystals this cast may still give. Crystals burn to Source, so those of a Source Focus
     * cast are never worth more than the Vis it took from the wand. A spell paid with mana has no such limit.
     */
    int crystalsLeft(ServerLevel level, Holder<IAspect> aspect, int wanted) {
        int each = sourceEach(aspect);
        if (focusCast == null || each <= 0) return wanted;
        return Math.min(wanted, SourceFocusCasts.returnLeft(level, focusCast) / each);
    }

    /** Takes crystals just given off what this cast may still give. */
    void spendCrystals(ServerLevel level, Holder<IAspect> aspect, int given) {
        int each = sourceEach(aspect);
        if (focusCast != null && each > 0) SourceFocusCasts.spendReturn(level, focusCast, each * given);
    }

    private static int sourceEach(Holder<IAspect> aspect) {
        return aspect.unwrapKey().map(key -> ATDataTables.aspectValue(key.location()).source()).orElse(0);
    }

    /** True for the first creature this cast siphons only. */
    boolean takeSiphon() {
        if (creatureSiphoned) return false;
        creatureSiphoned = true;
        keep();
        return true;
    }

    /** True the first time only. */
    boolean takeWarp() {
        if (warpTaken) return false;
        warpTaken = true;
        keep();
        return true;
    }

    /**
     * Mana the Vis-Tapped effects of this cast save: half of each one's own cost, never more than its Vis is worth at the
     * Source Focus rate, and only for Vis the aura really has. Asking draws nothing.
     */
    public static int saving(SpellContext context) {
        Spell spell = context.getSpell();
        if (spell.getInstanceCount(AugmentVisTapped.INSTANCE) == 0) return 0;
        float share = 1;
        var caster = context.getUnwrappedCaster();
        if (caster != null && caster.level() instanceof ServerLevel level) {
            CastTap tap = (CastTap) context.getAttachment(ID);
            if (tap != null && tap.share >= 0) share = tap.share;
            else share = Math.min(1, AuraHelper.getVis(level, caster.blockPosition()) / (VIS_PER_EFFECT * Math.max(1, tapped(spell, false))));
        }
        return Math.round(tapped(spell, true) * share);
    }

    /** Draws the Vis for a cast whose mana was really spent. */
    public static void pay(SpellContext context) {
        Spell spell = context.getSpell();
        var caster = context.getUnwrappedCaster();
        if (caster == null || !(caster.level() instanceof ServerLevel level)) return;
        String shot = shotKey(context.getCasterTool());
        if (spell.getInstanceCount(AugmentVisTapped.INSTANCE) == 0) {
            if (shot != null) caster.getPersistentData().remove(shot);
            return;
        }
        float drawn = of(context).draw(level, caster.blockPosition(), spell);
        if (shot == null) return;
        caster.getPersistentData().putFloat(shot, drawn);
        if (shot.equals(BOW_SHOT)) caster.getPersistentData().putLong(BOW_TIME, level.getGameTime());
    }

    /** Moves the share a Spell Crossbow just drew onto the crossbow itself. */
    public static void onLoaded(LivingEntity shooter, ItemStack crossbow) {
        if (shooter.level().isClientSide()) return;
        CompoundTag data = shooter.getPersistentData();
        if (!data.contains(CROSSBOW_SHOT, Tag.TAG_FLOAT)) return;
        float drawn = data.getFloat(CROSSBOW_SHOT);
        data.remove(CROSSBOW_SHOT);
        if (CrossbowItem.isCharged(crossbow)) CustomData.update(DataComponents.CUSTOM_DATA, crossbow, tag -> tag.putFloat(CROSSBOW_SHOT, drawn));
    }

    /** A Spell Bow pays as it shoots and a Spell Crossbow as it loads, each with another context than its arrows get. */
    private static String shotKey(ItemStack weapon) {
        if (weapon == null) return null;
        if (weapon.getItem() instanceof SpellCrossbow) return CROSSBOW_SHOT;
        return weapon.getItem() instanceof SpellBow ? BOW_SHOT : null;
    }

    /** An arrow lands with the share its shot already drew. */
    public static void onArrow(EntityJoinLevelEvent event) {
        if (event.getLevel().isClientSide() || !(event.getEntity() instanceof EntitySpellArrow arrow)
                || arrow.resolver() == null || arrow.resolver().spellContext == null) return;
        CompoundTag saved = arrow.getPersistentData();
        if (!saved.contains(ARROW_SHARE, Tag.TAG_FLOAT)) {
            String shot = shotKey(arrow.getWeaponItem());
            if (event.loadedFromDisk() || shot == null) return;
            CompoundTag data;
            if (shot.equals(CROSSBOW_SHOT)) data = arrow.getWeaponItem().getOrDefault(DataComponents.CUSTOM_DATA, CustomData.EMPTY).copyTag();
            else if (arrow.getOwner() != null) data = arrow.getOwner().getPersistentData();
            else return;
            if (!data.contains(shot, Tag.TAG_FLOAT)) return;
            // A shot that paid nothing, as in Creative, must not read the share of an earlier one.
            if (shot.equals(BOW_SHOT) && data.getLong(BOW_TIME) != event.getLevel().getGameTime()) return;
            // Kept on the arrow too, so that one saved in flight does not draw again.
            saved.putFloat(ARROW_SHARE, data.getFloat(shot));
        }
        of(arrow.resolver().spellContext).share = saved.getFloat(ARROW_SHARE);
    }

    /** The number of Vis-Tapped effects, or with {@code mana} the most mana they can save together. */
    private static float tapped(Spell spell, boolean mana) {
        float most = (float) (VIS_PER_EFFECT / ATDataTables.focusPricing().visPerMana());
        float total = 0;
        float cost = 0;
        boolean tapped = false;
        AbstractSpellPart effect = null;
        for (AbstractSpellPart part : spell.recipe()) {
            if (part instanceof AbstractAugment augment) {
                if (effect == null) continue;
                cost += augment.getCostForPart(effect);
                tapped |= augment == AugmentVisTapped.INSTANCE;
            } else {
                if (tapped) total += mana ? Math.min(cost / 2, most) : 1;
                effect = part;
                cost = part.getCastingCost();
                tapped = false;
            }
        }
        if (tapped) total += mana ? Math.min(cost / 2, most) : 1;
        return total;
    }
}
