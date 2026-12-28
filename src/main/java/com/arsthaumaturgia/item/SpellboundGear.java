package com.arsthaumaturgia.item;

import com.arsthaumaturgia.ArsThaumaturgia;
import com.arsthaumaturgia.data.ATCrossoverTables;
import com.arsthaumaturgia.fx.ATFx;
import com.arsthaumaturgia.mixin.LastHurtAccessor;
import com.arsthaumaturgia.piece.PieceData;
import com.arsthaumaturgia.registry.ATRegistry;
import com.arsthaumaturgia.spell.VisBackedSpellResolver;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.hollingsworth.arsnouveau.api.registry.SpellCasterRegistry;
import com.hollingsworth.arsnouveau.api.spell.AbstractCaster;
import com.hollingsworth.arsnouveau.api.spell.Spell;
import com.hollingsworth.arsnouveau.api.spell.SpellContext;
import com.hollingsworth.arsnouveau.api.util.SourceUtil;
import com.hollingsworth.arsnouveau.common.spell.method.MethodSelf;
import com.hollingsworth.arsnouveau.common.block.ScribesBlock;
import com.hollingsworth.arsnouveau.common.block.tile.ScribesTile;
import com.leclowndu93150.thaumaturge.api.aura.AuraHelper;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.tags.TagKey;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.EntityHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.event.entity.living.LivingFallEvent;
import net.neoforged.neoforge.event.entity.player.ItemTooltipEvent;
import net.neoforged.neoforge.event.entity.player.PlayerInteractEvent;

import java.math.BigDecimal;

/**
 * Gear in {@code ars_thaumaturgia:spellbound_gear} takes an Ars spell at the Scribe's Table, like a Source Focus.
 * What sets the spell off is data: {@code ars_thaumaturgia/crossover/spellbound_gear.json} maps an item id to a
 * trigger ({@code land}, {@code smash_land}, {@code full_sprint}). The spell is paid in Vis from the aura.
 * A weapon casts from its own move, so for a weapon the trigger only picks the tooltip line.
 */
public final class SpellboundGear {
    public static final TagKey<Item> TAG = TagKey.create(Registries.ITEM, ArsThaumaturgia.id("spellbound_gear"));
    /** Gear that takes Source from nearby jars each time a spell is written on it. */
    public static final TagKey<Item> COSTS_SOURCE = TagKey.create(Registries.ITEM, ArsThaumaturgia.id("spell_writing_costs_source"));
    static final String F = "spellbound_gear";

    private SpellboundGear() {}

    public static void init(IEventBus gameBus) {
        gameBus.addListener(EventPriority.HIGH, SpellboundGear::onScribe);
        gameBus.addListener(SpellboundGear::onTooltip);
        gameBus.addListener(SpellboundGear::onFall);
    }

    private static Component hint(String key) {
        return Component.translatable("tooltip.ars_thaumaturgia.spellbound." + key).withStyle(ChatFormatting.GRAY);
    }

    /** The trigger name for this item, or "" when data gives it none. */
    public static String trigger(ItemStack stack) {
        JsonObject t = ATCrossoverTables.obj(F, "triggers");
        if (t == null || disabled(stack)) return "";
        JsonElement e = t.get(BuiltInRegistries.ITEM.getKey(stack.getItem()).toString());
        return e != null && e.isJsonPrimitive() ? e.getAsString() : "";
    }

    private static boolean disabled(ItemStack stack) {
        return com.arsthaumaturgia.compat.OptionalCompat.switchedOff(BuiltInRegistries.ITEM.getKey(stack.getItem()));
    }

    public static Spell spell(ItemStack stack) {
        if (stack.isEmpty() || !stack.is(TAG) || disabled(stack)) return null;
        Spell s = stack.get(ATRegistry.BOUND_ARS_SPELL.get());
        return s == null || s.isEmpty() ? null : s;
    }

    static void onScribe(PlayerInteractEvent.RightClickBlock event) {
        // The event also comes for a spectator, and for a table that a claim keeps shut.
        if (event.getEntity().isSpectator() || event.getUseBlock().isFalse()) return;
        if (!(event.getLevel().getBlockState(event.getPos()).getBlock() instanceof ScribesBlock)) return;
        if (!(event.getLevel().getBlockEntity(event.getPos()) instanceof ScribesTile tile)) return;
        ScribesTile logic = tile.getLogicTile();
        if (logic == null) return;
        ItemStack onTable = logic.getStack();
        if (onTable.isEmpty() || !onTable.is(TAG) || disabled(onTable)) return;
        AbstractCaster<?> caster = SpellCasterRegistry.from(event.getItemStack());
        if (caster == null) return;
        Spell spell = caster.getSpell();
        if (spell == null || spell.isEmpty()) return;
        if (event.getLevel() instanceof ServerLevel level && payForWriting(level, event.getPos(), event.getEntity(), onTable, spell)) {
            ItemStack bound = onTable.copy();
            bound.set(ATRegistry.BOUND_ARS_SPELL.get(), spell);
            logic.setStack(bound);
            event.getEntity().displayClientMessage(
                    Component.translatable("message.ars_thaumaturgia.gear_inscribed", bound.getHoverName()), true);
            event.getLevel().playSound(null, event.getPos(), SoundEvents.BOOK_PAGE_TURN, SoundSource.BLOCKS, 1.0F, 1.0F);
        }
        event.setCanceled(true);
        event.setCancellationResult(InteractionResult.SUCCESS);
    }

    /** Source it takes to write a spell on this item. */
    public static int writingCost(ItemStack stack) {
        return stack.is(COSTS_SOURCE) ? PieceData.whole("spell_writing.source") : 0;
    }

    /** Takes the Source for a new spell from jars near the table. The spell already on the gear is free. */
    private static boolean payForWriting(ServerLevel level, BlockPos table, Player player, ItemStack gear, Spell spell) {
        int cost = writingCost(gear);
        if (cost <= 0 || player.getAbilities().instabuild || spell.equals(gear.get(ATRegistry.BOUND_ARS_SPELL.get()))) return true;
        int range = PieceData.whole("spell_writing.source_range");
        if (SourceUtil.takeSourceMultipleWithParticles(table, level, range, cost) != null) return true;
        player.displayClientMessage(Component.translatable("message.ars_thaumaturgia.gear_needs_source", cost, range), true);
        return false;
    }

    static void onTooltip(ItemTooltipEvent event) {
        String trigger = event.getItemStack().is(TAG) ? trigger(event.getItemStack()) : "";
        Spell s = spell(event.getItemStack());
        if (!trigger.isEmpty()) {
            if (s == null) event.getToolTip().add(hint("empty"));
            Component when = switch (trigger) {
                case "land" -> Component.translatable("tooltip.ars_thaumaturgia.spellbound.land",
                        BigDecimal.valueOf(ATCrossoverTables.f(F, "land_min_fall", 4.0F)).stripTrailingZeros().toPlainString())
                        .withStyle(ChatFormatting.GRAY);
                case "smash_land", "full_sprint", "hit", "circle", "crack", "fourth_arrow", "fourth_swing", "slam", "line", "fan_close",
                        "exit_pool", "throw", "thorns" -> hint(trigger);
                default -> null;
            };
            if (when != null) event.getToolTip().add(when);
            event.getToolTip().add(hint("cost"));
            int writing = writingCost(event.getItemStack());
            if (writing > 0) {
                event.getToolTip().add(Component.translatable("tooltip.ars_thaumaturgia.spellbound.writing", writing).withStyle(ChatFormatting.GRAY));
            }
        }
        if (s == null) return;
        event.getToolTip().add(Component.translatable("tooltip.ars_thaumaturgia.gear_inscribed", s.getDisplayString())
                .withStyle(ChatFormatting.LIGHT_PURPLE));
    }

    /** Gear with the "land" trigger casts when the wearer lands from a fall of at least {@code land_min_fall}. */
    static void onFall(LivingFallEvent event) {
        if (!(event.getEntity() instanceof ServerPlayer player)) return;
        ItemStack boots = player.getItemBySlot(EquipmentSlot.FEET);
        if (!"land".equals(trigger(boots))) return;
        if (event.getDistance() < ATCrossoverTables.f(F, "land_min_fall", 4.0F)) return;
        castAtFeet(player, boots);
    }

    /** Casts the gear's spell on the block under the wearer. */
    public static boolean castAtFeet(ServerPlayer player, ItemStack gear) {
        if (onSelf(gear)) return cast(player, gear, new EntityHitResult(player));
        BlockPos below = player.blockPosition().below();
        return cast(player, gear, new BlockHitResult(Vec3.atCenterOf(below), Direction.UP, below, false));
    }

    /** Casts the gear's spell on the nearest living thing in front of the wearer, else the block ahead. */
    public static boolean castAhead(ServerPlayer player, ItemStack gear) {
        if (onSelf(gear)) return cast(player, gear, new EntityHitResult(player));
        Vec3 look = player.getLookAngle();
        double reach = ATCrossoverTables.f(F, "ahead_reach", 4.0F);
        Vec3 at = player.position().add(look.x * reach, 0.5, look.z * reach);
        LivingEntity target = player.level().getEntitiesOfClass(LivingEntity.class, new AABB(at, at).inflate(reach * 0.75),
                e -> e != player && e.isAlive()).stream()
                .min((a, b) -> Double.compare(a.distanceToSqr(player), b.distanceToSqr(player))).orElse(null);
        HitResult hit = target != null ? new EntityHitResult(target)
                : new BlockHitResult(at, Direction.UP, BlockPos.containing(at), false);
        return cast(player, gear, hit);
    }

    /** A Self spell belongs on the wearer, wherever the gear would aim it. */
    private static boolean onSelf(ItemStack gear) {
        Spell spell = spell(gear);
        return spell != null && spell.getCastMethod() instanceof MethodSelf;
    }

    public static boolean cast(ServerPlayer player, ItemStack gear, HitResult hit) {
        Spell spell = spell(gear);
        if (spell == null || player.getCooldowns().isOnCooldown(gear.getItem()) || !release(player, gear, spell, hit)) return false;
        player.getCooldowns().addCooldown(gear.getItem(), cooldown());
        return true;
    }

    /** Ticks between two casts from the same gear. */
    public static int cooldown() {
        return ATCrossoverTables.i(F, "cooldown", 20);
    }

    /** Pays for the gear's spell and casts it, whatever the item's cooldown. False when the aura is too thin. */
    public static boolean release(ServerPlayer player, ItemStack gear, Spell spell, HitResult hit) {
        ServerLevel level = player.serverLevel();
        float vis = Math.max(1.0F, spell.getCost() / ATCrossoverTables.f(F, "mana_per_vis", 25.0F));
        if (!player.getAbilities().instabuild) {
            if (AuraHelper.drainVis(level, player.blockPosition(), vis, true) < vis) return false;
            AuraHelper.drainVis(level, player.blockPosition(), vis, false);
        }
        SpellContext ctx = SpellContext.fromEntity(spell, player, gear);
        if (spell.getCastMethod() != null) ctx.setCurrentIndex(1);
        new VisBackedSpellResolver(ctx).onResolveEffect(level, hit);
        BlockPos to = hit instanceof EntityHitResult e ? e.getEntity().blockPosition() : BlockPos.containing(hit.getLocation());
        ATFx.spawnArcBeam(level, player.blockPosition().above(), to.above(), spell.color(), 6);
        return true;
    }

    /** Runs a spell on a creature the weapon has just hit, so that hit's hurt cooldown does not swallow the spell's damage. */
    public static void resolveOnStruck(LivingEntity target, Runnable spell) {
        HurtWindow window = HurtWindow.lift(target);
        spell.run();
        window.restore();
    }

    /** The hurt cooldown a hit left on a creature: how long it lasts and how much damage it still swallows. */
    public record HurtWindow(LivingEntity target, int ticks, float swallows) {
        /** Notes the cooldown and ends it, so that the next damage counts in full. */
        public static HurtWindow lift(LivingEntity target) {
            HurtWindow window = new HurtWindow(target, target.invulnerableTime,
                    target instanceof LastHurtAccessor last ? last.arsThaumaturgia$getLastHurt() : 0.0F);
            target.invulnerableTime = 0;
            return window;
        }

        /** Puts the cooldown back, with the larger of the two hits as what it swallows. */
        public void restore() {
            // Only the first half of the cooldown swallows damage.
            if (ticks > 10 && target instanceof LastHurtAccessor last) {
                last.arsThaumaturgia$setLastHurt(Math.max(swallows, last.arsThaumaturgia$getLastHurt()));
            }
            target.invulnerableTime = Math.max(ticks, target.invulnerableTime);
        }
    }

    /** True when the player wears boots holding a spell. */
    public static boolean wearing(Player player) {
        return spell(player.getItemBySlot(EquipmentSlot.FEET)) != null;
    }
}
