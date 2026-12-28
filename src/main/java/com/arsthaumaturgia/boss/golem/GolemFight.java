package com.arsthaumaturgia.boss.golem;

import com.arsthaumaturgia.ArsThaumaturgia;
import com.fundamentum.data.DataTable;
import com.fundamentum.data.DataTables;
import com.mojang.serialization.Codec;
import com.mojang.serialization.JsonOps;
import com.mojang.serialization.MapCodec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import net.minecraft.resources.ResourceLocation;

import java.util.Map;

/**
 * The numbers of the Runebound Golem fight, from {@code ars_thaumaturgia/runebound_golem/fight.json}. Times are in ticks.
 *
 * @param drawTicks       how long a circle takes to close
 * @param aimTicks        how long before it closes the fire line and the spikes stop following their targets
 * @param restTicks       the wait between two spells
 * @param kneelTicks      how long the golem kneels after its last circle breaks
 * @param jarMultiplier   what a hit on the chest jar counts for while it kneels
 * @param handsPerCircle  how many different hands break one circle
 * @param secondCircle    below this part of its health it draws two circles
 * @param spellDamage     what fire and earth do, water and air do half
 * @param burnSeconds     how long the fire line burns a target
 * @param push            how hard water pushes
 * @param lift            how hard air throws up
 */
public record GolemFight(int drawTicks, int aimTicks, int restTicks, int kneelTicks, float jarMultiplier, int handsPerCircle,
                         float secondCircle, float spellDamage, float spellRange, float burnSeconds, float push, float lift,
                         int punchTicks, float punchReach) {
    public static final GolemFight DEFAULT = new GolemFight(60, 20, 100, 100, 2, 2, 0.5F, 8, 16, 4, 1.6F, 1, 25, 2.2F);

    private static final Codec<GolemFight> CODEC = RecordCodecBuilder.create(i -> i.group(
            ticks("draw_ticks", DEFAULT.drawTicks).forGetter(GolemFight::drawTicks),
            ticks("aim_ticks", DEFAULT.aimTicks).forGetter(GolemFight::aimTicks),
            ticks("rest_ticks", DEFAULT.restTicks).forGetter(GolemFight::restTicks),
            ticks("kneel_ticks", DEFAULT.kneelTicks).forGetter(GolemFight::kneelTicks),
            number("jar_multiplier", 1, 100, DEFAULT.jarMultiplier).forGetter(GolemFight::jarMultiplier),
            // Two circles need twice this many of its four hands.
            Codec.intRange(1, 2).optionalFieldOf("hands_per_circle", DEFAULT.handsPerCircle).forGetter(GolemFight::handsPerCircle),
            number("second_circle_below", 0, 1, DEFAULT.secondCircle).forGetter(GolemFight::secondCircle),
            number("spell_damage", 0, 1000, DEFAULT.spellDamage).forGetter(GolemFight::spellDamage),
            number("spell_range", 1, 48, DEFAULT.spellRange).forGetter(GolemFight::spellRange),
            number("burn_seconds", 0, 60, DEFAULT.burnSeconds).forGetter(GolemFight::burnSeconds),
            number("push", 0, 10, DEFAULT.push).forGetter(GolemFight::push),
            number("lift", 0, 10, DEFAULT.lift).forGetter(GolemFight::lift),
            ticks("punch_ticks", DEFAULT.punchTicks).forGetter(GolemFight::punchTicks),
            number("punch_reach", 0, 16, DEFAULT.punchReach).forGetter(GolemFight::punchReach)
    ).apply(i, GolemFight::new));

    private static final ResourceLocation KEY = ArsThaumaturgia.id("fight");
    private static final DataTable<GolemFight> TABLE =
            DataTables.register(ArsThaumaturgia.id("runebound_golem"), "ars_thaumaturgia/runebound_golem", DataTable.codec(CODEC))
                    .builtins(() -> Map.of(KEY, CODEC.encodeStart(JsonOps.INSTANCE, DEFAULT).getOrThrow().getAsJsonObject()));

    private static MapCodec<Integer> ticks(String name, int fallback) {
        return Codec.intRange(1, 12000).optionalFieldOf(name, fallback);
    }

    private static MapCodec<Float> number(String name, float min, float max, float fallback) {
        return Codec.floatRange(min, max).optionalFieldOf(name, fallback);
    }

    /** Loading the class puts the table in place before the first datapack load. */
    static void init() {}

    public static GolemFight get() {
        return TABLE.getOrDefault(KEY, DEFAULT);
    }
}
