package com.arsthaumaturgia.boss.giant;

import com.arsthaumaturgia.ArsThaumaturgia;
import com.fundamentum.data.DataTable;
import com.fundamentum.data.DataTables;
import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import net.minecraft.resources.ResourceLocation;

import java.util.List;

/** The numbers of the Ink Giant fight, read from {@code data/ars_thaumaturgia/unwritten_hierophant/defaults.json}. */
public record InkGiantRules(Call call, Quill quill, Pool pool, Copy copy, Pages pages) {
    /** What a player burns, the research they need first, and how far from the brazier the giant rises. */
    public record Call(ResourceLocation item, ResourceLocation research, int distance) {
        static final Call DEFAULT = new Call(ResourceLocation.fromNamespaceAndPath("ars_nouveau", "archmage_spell_book"), ArsThaumaturgia.id("unwritten_hierophant"), 4);
        static final Codec<Call> CODEC = RecordCodecBuilder.create(i -> i.group(
                ResourceLocation.CODEC.optionalFieldOf("item", DEFAULT.item).forGetter(Call::item),
                ResourceLocation.CODEC.optionalFieldOf("research", DEFAULT.research).forGetter(Call::research),
                Codec.intRange(2, 12).optionalFieldOf("distance", DEFAULT.distance).forGetter(Call::distance)).apply(i, Call::new));
    }

    /** The damage values are shares of the giant's attack damage. Every third blow is a sweep. */
    public record Quill(double reach, float stab, float sweep, int windup, int cooldown) {
        static final Quill DEFAULT = new Quill(5, 1, 0.7F, 12, 30);
        static final Codec<Quill> CODEC = RecordCodecBuilder.create(i -> i.group(
                Codec.doubleRange(1, 16).optionalFieldOf("reach", DEFAULT.reach).forGetter(Quill::reach),
                Codec.floatRange(0, 100).optionalFieldOf("stab_damage", DEFAULT.stab).forGetter(Quill::stab),
                Codec.floatRange(0, 100).optionalFieldOf("sweep_damage", DEFAULT.sweep).forGetter(Quill::sweep),
                Codec.intRange(1, 200).optionalFieldOf("windup", DEFAULT.windup).forGetter(Quill::windup),
                Codec.intRange(0, 1200).optionalFieldOf("cooldown", DEFAULT.cooldown).forGetter(Quill::cooldown)).apply(i, Quill::new));
    }

    public record Pool(float radius, int duration, int slowness, int slowTicks, int cooldown) {
        static final Pool DEFAULT = new Pool(2.5F, 160, 1, 40, 120);
        static final Codec<Pool> CODEC = RecordCodecBuilder.create(i -> i.group(
                Codec.floatRange(0.5F, 16).optionalFieldOf("radius", DEFAULT.radius).forGetter(Pool::radius),
                Codec.intRange(1, 6000).optionalFieldOf("duration", DEFAULT.duration).forGetter(Pool::duration),
                Codec.intRange(0, 9).optionalFieldOf("slowness", DEFAULT.slowness).forGetter(Pool::slowness),
                Codec.intRange(1, 1200).optionalFieldOf("slow_ticks", DEFAULT.slowTicks).forGetter(Pool::slowTicks),
                Codec.intRange(20, 6000).optionalFieldOf("cooldown", DEFAULT.cooldown).forGetter(Pool::cooldown)).apply(i, Pool::new));
    }

    /**
     * How the giant copies spells. {@code casts} is how often in a row a player casts the same spell before the giant knows it.
     * Only the glyphs in {@code effects} are copied, with their augments, and at most {@code maxEffects} of them.
     */
    public record Copy(int casts, double range, int writeTicks, int cooldown, float damage, float speed, int maxEffects, List<ResourceLocation> effects) {
        static final Copy DEFAULT = new Copy(2, 32, 40, 160, 0.5F, 1, 3, List.of());
        static final Codec<Copy> CODEC = RecordCodecBuilder.create(i -> i.group(
                Codec.intRange(1, 100).optionalFieldOf("casts", DEFAULT.casts).forGetter(Copy::casts),
                Codec.doubleRange(1, 64).optionalFieldOf("range", DEFAULT.range).forGetter(Copy::range),
                Codec.intRange(1, 600).optionalFieldOf("write_ticks", DEFAULT.writeTicks).forGetter(Copy::writeTicks),
                Codec.intRange(0, 6000).optionalFieldOf("cooldown", DEFAULT.cooldown).forGetter(Copy::cooldown),
                Codec.floatRange(0, 100).optionalFieldOf("damage", DEFAULT.damage).forGetter(Copy::damage),
                Codec.floatRange(0.1F, 4).optionalFieldOf("speed", DEFAULT.speed).forGetter(Copy::speed),
                Codec.intRange(1, 10).optionalFieldOf("max_effects", DEFAULT.maxEffects).forGetter(Copy::maxEffects),
                ResourceLocation.CODEC.listOf().optionalFieldOf("effects", DEFAULT.effects).forGetter(Copy::effects)).apply(i, Copy::new));
    }

    public record Pages(int count, int cooldown, int life, float damage, float flux, float fluxLimit) {
        static final Pages DEFAULT = new Pages(4, 80, 100, 4, 1, 30);
        static final Codec<Pages> CODEC = RecordCodecBuilder.create(i -> i.group(
                Codec.intRange(0, 32).optionalFieldOf("count", DEFAULT.count).forGetter(Pages::count),
                Codec.intRange(10, 6000).optionalFieldOf("cooldown", DEFAULT.cooldown).forGetter(Pages::cooldown),
                Codec.intRange(1, 1200).optionalFieldOf("life", DEFAULT.life).forGetter(Pages::life),
                Codec.floatRange(0, 1000).optionalFieldOf("damage", DEFAULT.damage).forGetter(Pages::damage),
                Codec.floatRange(0, 100).optionalFieldOf("flux", DEFAULT.flux).forGetter(Pages::flux),
                Codec.floatRange(0, 1000).optionalFieldOf("flux_limit", DEFAULT.fluxLimit).forGetter(Pages::fluxLimit)).apply(i, Pages::new));
    }

    private static final InkGiantRules DEFAULT = new InkGiantRules(Call.DEFAULT, Quill.DEFAULT, Pool.DEFAULT, Copy.DEFAULT, Pages.DEFAULT);
    static final Codec<InkGiantRules> CODEC = RecordCodecBuilder.create(i -> i.group(
            Call.CODEC.optionalFieldOf("call", Call.DEFAULT).forGetter(InkGiantRules::call),
            Quill.CODEC.optionalFieldOf("quill", Quill.DEFAULT).forGetter(InkGiantRules::quill),
            Pool.CODEC.optionalFieldOf("pool", Pool.DEFAULT).forGetter(InkGiantRules::pool),
            Copy.CODEC.optionalFieldOf("copy", Copy.DEFAULT).forGetter(InkGiantRules::copy),
            Pages.CODEC.optionalFieldOf("pages", Pages.DEFAULT).forGetter(InkGiantRules::pages)).apply(i, InkGiantRules::new));

    private static DataTable<InkGiantRules> table;

    /** The client needs the table too, to know which item calls the giant. */
    static void init() {
        table = DataTables.register(ArsThaumaturgia.id("unwritten_hierophant"), "unwritten_hierophant", CODEC).synced();
    }

    public static InkGiantRules get() {
        return table.getOrDefault(ArsThaumaturgia.id("defaults"), DEFAULT);
    }
}
