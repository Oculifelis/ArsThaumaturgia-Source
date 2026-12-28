package com.arsthaumaturgia.spell;

import com.arsthaumaturgia.ArsThaumaturgia;
import com.arsthaumaturgia.registry.ATRegistry;
import com.hollingsworth.arsnouveau.api.event.SpellModifierEvent;
import com.hollingsworth.arsnouveau.api.spell.SpellContext;
import com.leclowndu93150.thaumaturge.api.spell.Spell;
import com.leclowndu93150.thaumaturge.api.spell.SpellNode;
import com.leclowndu93150.thaumaturge.api.spell.behavior.AbstractModifierBehavior;
import com.leclowndu93150.thaumaturge.api.spell.behavior.SpellBehaviorType;
import com.mojang.serialization.MapCodec;
import it.unimi.dsi.fastutil.booleans.BooleanConsumer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.LivingEntity;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;
import net.neoforged.neoforge.event.server.ServerStoppedEvent;
import net.neoforged.neoforge.event.server.ServerStoppingEvent;
import net.neoforged.neoforge.event.tick.ServerTickEvent;

import java.util.ArrayList;
import java.util.List;
import java.util.function.Predicate;

/**
 * Thaumaturge Focus Modifier "Glyph Echo": the bound Ars spell of a Source Focus resolves a second time
 * {@link #DELAY_TICKS} later, one amplification step weaker. The extra Vis is charged in ATEvents.
 */
public final class GlyphEchoBehavior extends AbstractModifierBehavior {
    public static final GlyphEchoBehavior INSTANCE = new GlyphEchoBehavior();
    public static final MapCodec<GlyphEchoBehavior> CODEC = MapCodec.unit(INSTANCE);
    public static final String ECHO_TAG = "ars_thaumaturgia_echo";
    public static final int DELAY_TICKS = 10;
    public static final float VIS_MULTIPLIER = 1.5F;

    private static final List<Pending> PENDING = new ArrayList<>();

    private record Pending(ServerLevel level, LivingEntity caster, long due, BooleanConsumer task) {}

    private GlyphEchoBehavior() {}

    @Override
    public SpellBehaviorType<?> type() {
        return ATRegistry.BEHAVIOR_GLYPH_ECHO.get();
    }

    public static boolean has(Spell spell) {
        for (SpellNode node : spell.nodes()) {
            if (node.part().location().equals(ArsThaumaturgia.id("glyph_echo"))) return true;
        }
        return false;
    }

    /** Marks an Ars context as the echo so its stats are weakened. */
    public static SpellContext mark(SpellContext ctx) {
        ctx.tag.putBoolean(ECHO_TAG, true);
        return ctx;
    }

    /** Runs the task after the delay. When the caster or the world leaves first it runs right then, and is told so. */
    public static void schedule(ServerLevel level, LivingEntity caster, BooleanConsumer task) {
        PENDING.add(new Pending(level, caster, level.getGameTime() + DELAY_TICKS, task));
    }

    public static void init(IEventBus gameBus) {
        gameBus.addListener(GlyphEchoBehavior::onModifier);
        gameBus.addListener(GlyphEchoBehavior::onServerTick);
        // An echo is paid for and is not saved.
        gameBus.addListener((PlayerEvent.PlayerLoggedOutEvent event) -> play(p -> p.caster() == event.getEntity(), true));
        gameBus.addListener((ServerStoppingEvent event) -> play(p -> true, true));
        // Held casts point at the old world, so a single-player game must not carry them into the next one.
        gameBus.addListener((ServerStoppedEvent event) -> PENDING.clear());
    }

    private static void onModifier(SpellModifierEvent event) {
        if (event.spellContext != null && event.spellContext.tag != null && event.spellContext.tag.getBoolean(ECHO_TAG)) {
            event.builder.addAmplification(-1.0);
        }
    }

    private static void onServerTick(ServerTickEvent.Post event) {
        play(p -> p.level().getGameTime() >= p.due(), false);
    }

    private static void play(Predicate<Pending> which, boolean early) {
        if (PENDING.isEmpty()) return;
        List<Pending> due = new ArrayList<>();
        PENDING.removeIf(p -> {
            if (which.test(p)) {
                due.add(p);
                return true;
            }
            return false;
        });
        for (Pending p : due) {
            try {
                p.task().accept(early);
            } catch (RuntimeException e) {
                ArsThaumaturgia.LOGGER.warn("Glyph Echo recast failed", e);
            }
        }
    }
}
