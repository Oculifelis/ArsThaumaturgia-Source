package com.arsthaumaturgia.boss.serpent;

import com.arsthaumaturgia.ArsThaumaturgia;
import com.fundamentum.data.DataTable;
import com.fundamentum.data.DataTables;
import com.leclowndu93150.thaumaturge.api.aspect.IAspect;
import com.leclowndu93150.thaumaturge.api.aspect.TTAspects;
import com.mojang.serialization.Codec;
import com.mojang.serialization.JsonOps;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import net.minecraft.resources.ResourceKey;
import net.minecraft.util.StringRepresentable;
import net.minecraft.world.phys.Vec3;

import java.util.EnumMap;
import java.util.Map;

/**
 * The numbers of the fight, from data/(any)/ars_thaumaturgia/archwood_serpent/fight.json. A pack may give only the fields it changes.
 *
 * @param range         players this close are attacked, and hits from farther away do nothing. While the jaws are shut, neither do hits
 *                      from beyond the longest reach of the crystals that are left
 * @param closedShare   share of a hit that gets through while the jaws are shut
 * @param crystalHealth health of each crystal
 * @param regrowTicks   how long the jaws stay open before all four crystals grow back
 * @param slither       when and where it crawls to a new spot
 */
public record SerpentFight(double range, float closedShare, float crystalHealth, int regrowTicks, Map<Element, Attack> attacks, Slither slither) {
    /** The four crystals. Each grows at its own place on the coil. */
    public enum Element implements StringRepresentable {
        IGNIS("ignis", TTAspects.IGNIS, 0xFF5A01, new Vec3(-1.31, 1.35, 2.19)),
        AQUA("aqua", TTAspects.AQUA, 0x3CD4FC, new Vec3(2.31, 1.4, -0.62)),
        TERRA("terra", TTAspects.TERRA, 0x56C000, new Vec3(0.43, 1.4, -2.5)),
        AER("aer", TTAspects.AER, 0xFFFF7E, new Vec3(-2.38, 1.4, -1.06));

        static final Codec<Element> CODEC = StringRepresentable.fromEnum(Element::values);
        static final Element[] ALL = values();

        final ResourceKey<IAspect> aspect;
        final int color;
        /** The middle of the crystal, from the serpent's feet. */
        final Vec3 place;
        private final String name;

        Element(String name, ResourceKey<IAspect> aspect, int color, Vec3 place) {
            this.name = name;
            this.aspect = aspect;
            this.color = color;
            this.place = place;
        }

        @Override
        public String getSerializedName() {
            return name;
        }

        int bit() {
            return 1 << ordinal();
        }
    }

    public enum Kind implements StringRepresentable {
        BITE("bite"), SWEEP("sweep"), ROOTS("roots");

        static final Codec<Kind> CODEC = StringRepresentable.fromEnum(Kind::values);
        private final String name;

        Kind(String name) {
            this.name = name;
        }

        @Override
        public String getSerializedName() {
            return name;
        }
    }

    /** One attack: its damage is a share of the serpent's attack damage, and the crystal is lit for the windup. */
    public record Attack(Kind kind, float damage, double reach, int windup, int rest) {
        static final Codec<Attack> CODEC = RecordCodecBuilder.create(i -> i.group(
                Kind.CODEC.fieldOf("kind").forGetter(Attack::kind),
                Codec.floatRange(0, 100).fieldOf("damage").forGetter(Attack::damage),
                Codec.doubleRange(1, 64).fieldOf("reach").forGetter(Attack::reach),
                Codec.intRange(1, 1200).fieldOf("windup").forGetter(Attack::windup),
                Codec.intRange(1, 1200).fieldOf("rest").forGetter(Attack::rest)
        ).apply(i, Attack::new));
    }

    /**
     * How it moves about.
     *
     * @param attacks  it crawls to a new spot after this many attacks, or sooner when nothing it has left reaches a player. 0 keeps it
     *                 where it came up
     * @param nearest  the shortest way in blocks
     * @param farthest the longest way in blocks
     * @param speed    blocks a tick
     * @param leash    it never coils up farther than this from where it came up
     */
    public record Slither(int attacks, double nearest, double farthest, double speed, double leash) {
        static final Slither DEFAULT = new Slither(3, 8, 12, 0.35, 16);
        static final Codec<Slither> CODEC = RecordCodecBuilder.create(i -> i.group(
                Codec.intRange(0, 1000).optionalFieldOf("attacks", DEFAULT.attacks).forGetter(Slither::attacks),
                Codec.doubleRange(7, 32).optionalFieldOf("nearest", DEFAULT.nearest).forGetter(Slither::nearest),
                Codec.doubleRange(7, 32).optionalFieldOf("farthest", DEFAULT.farthest).forGetter(Slither::farthest),
                Codec.doubleRange(0.05, 2).optionalFieldOf("speed", DEFAULT.speed).forGetter(Slither::speed),
                Codec.doubleRange(0, 64).optionalFieldOf("leash", DEFAULT.leash).forGetter(Slither::leash)
        ).apply(i, Slither::new));
    }

    static final Codec<SerpentFight> CODEC = RecordCodecBuilder.create(i -> i.group(
            Codec.doubleRange(4, 64).fieldOf("range").forGetter(SerpentFight::range),
            Codec.floatRange(0, 1).fieldOf("closed_share").forGetter(SerpentFight::closedShare),
            Codec.floatRange(1, 10000).fieldOf("crystal_health").forGetter(SerpentFight::crystalHealth),
            Codec.intRange(1, 72000).fieldOf("regrow_ticks").forGetter(SerpentFight::regrowTicks),
            Codec.unboundedMap(Element.CODEC, Attack.CODEC).fieldOf("attacks").forGetter(SerpentFight::attacks),
            Slither.CODEC.optionalFieldOf("slither", Slither.DEFAULT).forGetter(SerpentFight::slither)
    ).apply(i, SerpentFight::new));

    static final SerpentFight DEFAULT = new SerpentFight(32, 0.25F, 20, 300, new EnumMap<>(Map.of(
            Element.IGNIS, new Attack(Kind.BITE, 1.0F, 14, 40, 40),
            Element.AQUA, new Attack(Kind.BITE, 0.8F, 14, 40, 40),
            Element.TERRA, new Attack(Kind.ROOTS, 0.8F, 32, 40, 50),
            Element.AER, new Attack(Kind.SWEEP, 0.8F, 6, 30, 40))), Slither.DEFAULT);

    private static final DataTable<SerpentFight> TABLE = DataTables
            .register(ArsThaumaturgia.id("archwood_serpent"), "ars_thaumaturgia/archwood_serpent", CODEC)
            .builtins(() -> Map.of(ArsThaumaturgia.id("fight"), CODEC.encodeStart(JsonOps.INSTANCE, DEFAULT).getOrThrow().getAsJsonObject()));

    /** Loads the class, so the table is there before the first datapack is read. */
    static void init() {}

    static SerpentFight get() {
        return TABLE.getOrDefault(ArsThaumaturgia.id("fight"), DEFAULT);
    }

    Attack attack(Element element) {
        Attack attack = attacks.get(element);
        return attack != null ? attack : DEFAULT.attacks.get(element);
    }
}
