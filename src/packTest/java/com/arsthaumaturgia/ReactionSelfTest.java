package com.arsthaumaturgia;

import com.fundamentum.damage.SharedDamage;
import com.fundamentum.element.ElementAuras;
import com.fundamentum.element.ElementRef;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Holder;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.MinecraftServer;
import net.minecraft.world.damagesource.DamageType;
import net.minecraft.world.effect.MobEffect;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.animal.IronGolem;
import net.minecraft.world.phys.Vec3;

import java.util.List;

/** The marks Source and Flux leave on a mob, and the exact numbers of every reaction set off on them. */
final class ReactionSelfTest extends WorkshopStage {
    private static final ElementRef SOURCE = ElementRef.parse("#ars_thaumaturgia:element/source");
    private static final ElementRef FLUX = ElementRef.parse("#ars_thaumaturgia:element/flux");
    private static final ResourceKey<DamageType> SPELL = type("ars_nouveau:spell"), TAINT = type("thaumaturge:taint");
    private static final int MARK_TICKS = 140;

    private ReactionSelfTest(MinecraftServer server, List<String> failures) throws Exception {
        super(server, failures);
    }

    static void run(MinecraftServer server, List<String> failures) {
        try {
            new ReactionSelfTest(server, failures).all();
        } catch (Exception e) {
            failures.add("ReactionSelfTest: " + e);
        }
    }

    @Override
    protected void scenes() {
        scene("a Source mark stacks and runs out", () -> marks(SPELL, SOURCE, FLUX));
        scene("a Flux mark stacks and runs out", () -> marks(TAINT, FLUX, SOURCE));
        scene("Alchemical Flash", this::alchemicalFlash);
        scene("Crystalline Shatter", this::crystallineShatter);
        scene("Grounding Discharge", this::groundingDischarge);
        scene("Resonant Detonation, Source on Flux", () -> resonantDetonation(TAINT, FLUX, SPELL, SOURCE));
        scene("Resonant Detonation, Flux on Source", () -> resonantDetonation(SPELL, SOURCE, TAINT, FLUX));
        scene("Verdant Purge", this::verdantPurge);
    }

    // --- targets and hits ---

    private static ResourceKey<DamageType> type(String id) {
        return ResourceKey.create(Registries.DAMAGE_TYPE, ResourceLocation.parse(id));
    }

    /** A golem that stands still, has 100 health and no armor. */
    private IronGolem golem(BlockPos pos) {
        IronGolem golem = EntityType.IRON_GOLEM.create(level);
        golem.moveTo(Vec3.atBottomCenterOf(pos));
        golem.setNoAi(true);
        level.addFreshEntity(golem);
        return golem;
    }

    /** One hit from the player on a target that is ready to be hit again. Returns the health it cost. */
    private float hit(LivingEntity target, ResourceKey<DamageType> type, float amount) {
        // A reaction runs once per target and tick.
        tick(1);
        target.invulnerableTime = 0;
        float before = target.getHealth();
        target.hurt(SharedDamage.source(level, type, player), amount);
        return before - target.getHealth();
    }

    /** What one point of this damage costs an unmarked target. */
    private float worth(LivingEntity target, ResourceKey<DamageType> type) {
        ElementAuras.clear(target);
        float worth = hit(target, type, 10) / 10;
        check(worth > 0, type.location() + " did nothing to an unmarked golem");
        rest(target);
        return worth;
    }

    private void rest(LivingEntity target) {
        ElementAuras.clear(target);
        target.removeAllEffects();
        target.clearFire();
        target.setHealth(target.getMaxHealth());
    }

    /** Leaves {@code stacks} marks with real hits. */
    private void mark(LivingEntity target, ResourceKey<DamageType> type, ElementRef element, int stacks) {
        for (int i = 0; i < stacks; i++) hit(target, type, 2);
        check(stacks(target, element) == stacks, stacks + " hits left " + stacks(target, element) + " " + element + " marks");
        target.setHealth(target.getMaxHealth());
    }

    private static int stacks(LivingEntity target, ElementRef element) {
        ElementAuras.Aura aura = ElementAuras.find(target, element);
        return aura == null ? 0 : aura.stacks();
    }

    private void near(float got, float wanted, String what) {
        log("{}: {}, wanted {}", what, got, wanted);
        check(Math.abs(got - wanted) < 0.05f, what + " was " + got + ", wanted " + wanted);
    }

    private void effect(LivingEntity on, Holder<MobEffect> effect, int ticks, int amplifier) {
        MobEffectInstance got = on.getEffect(effect);
        check(got != null && got.getAmplifier() == amplifier && got.getDuration() == ticks, "wanted " + ticks + " ticks of "
                + effect.getRegisteredName() + " " + (amplifier + 1) + ", got " + got);
    }

    // --- marks ---

    private void marks(ResourceKey<DamageType> type, ElementRef element, ElementRef other) {
        IronGolem golem = golem(at);
        hit(golem, type, 0.5f);
        check(stacks(golem, element) == 0, "half a point of damage left a mark");
        for (int i = 1; i <= 4; i++) {
            hit(golem, type, 2);
            check(stacks(golem, element) == Math.min(i, 3), "hit " + i + " left " + stacks(golem, element) + " marks");
        }
        check(stacks(golem, other) == 0, type.location() + " left a " + other + " mark too");
        ElementAuras.Aura aura = ElementAuras.find(golem, element);
        if (!check(aura != null, "no mark to time")) return;
        long left = aura.expires() - level.getGameTime();
        check(left == MARK_TICKS, "a fresh mark lasts " + left + " ticks, wanted " + MARK_TICKS);
        tick(MARK_TICKS - 5);
        check(stacks(golem, element) == 3, "five ticks before the end there were " + stacks(golem, element) + " marks");
        tick(10);
        check(stacks(golem, element) == 0, "five ticks after the end there were still " + stacks(golem, element) + " marks");
    }

    // --- reactions ---

    private void alchemicalFlash() {
        IronGolem golem = golem(at);
        float worth = worth(golem, SharedDamage.FIRE);
        mark(golem, TAINT, FLUX, 2);
        near(hit(golem, SharedDamage.FIRE, 10), (10 * 1.45f + 1 + 2 * 0.5f) * worth, "fire on two Flux marks");
        check(stacks(golem, FLUX) == 0, "Alchemical Flash left " + stacks(golem, FLUX) + " Flux marks");
        check(golem.getRemainingFireTicks() == 80, "the golem burns for " + golem.getRemainingFireTicks() + " ticks, wanted 80");
        effect(golem, MobEffects.WEAKNESS, 80, 0);
        rest(golem);
        near(hit(golem, SharedDamage.FIRE, 10), 10 * worth, "fire on a golem with no mark");
        check(!golem.hasEffect(MobEffects.WEAKNESS), "fire alone weakened the golem");
    }

    private void crystallineShatter() {
        IronGolem golem = golem(at);
        float worth = worth(golem, SharedDamage.ICE);
        mark(golem, SPELL, SOURCE, 2);
        near(hit(golem, SharedDamage.ICE, 10), (10 * 1.35f + 1.5f + 2 * 0.5f) * worth, "ice on two Source marks");
        check(stacks(golem, SOURCE) == 0, "Crystalline Shatter left " + stacks(golem, SOURCE) + " Source marks");
        effect(golem, MobEffects.MOVEMENT_SLOWDOWN, 80, 1);
        rest(golem);
        near(hit(golem, SharedDamage.ICE, 10), 10 * worth, "ice on a golem with no mark");
        check(!golem.hasEffect(MobEffects.MOVEMENT_SLOWDOWN), "ice alone slowed the golem by a reaction");
    }

    private void groundingDischarge() {
        IronGolem golem = golem(at), close = golem(at.west(3)), far = golem(at.east(5));
        float worth = worth(golem, SharedDamage.ELECTRIC), arc = worth(close, type("minecraft:lightning_bolt"));
        startBurst();
        rest(far);
        mark(golem, SPELL, SOURCE, 3);
        float reacted = 10 * 1.25f + 1 + 3 * 0.5f;
        near(hit(golem, SharedDamage.ELECTRIC, 10), reacted * worth, "lightning on three Source marks");
        check(stacks(golem, SOURCE) == 2, "Grounding Discharge left " + stacks(golem, SOURCE) + " of 3 Source marks, wanted 2");
        burst(close, far, (2.5f + 0.35f * reacted) * arc);
    }

    private void resonantDetonation(ResourceKey<DamageType> first, ElementRef mark, ResourceKey<DamageType> second, ElementRef trigger) {
        IronGolem golem = golem(at), close = golem(at.west(2)), far = golem(at.east(4));
        float worth = worth(golem, second), magic = worth(close, type("minecraft:magic"));
        startBurst();
        rest(far);
        mark(golem, first, mark, 2);
        float reacted = 10 * 1.65f + 2 + 2;
        near(hit(golem, second, 10), reacted * worth, second.location() + " on two " + mark + " marks");
        check(stacks(golem, mark) == 0, "Resonant Detonation left " + stacks(golem, mark) + " marks");
        check(stacks(golem, trigger) == 0, "the hit that set it off left its own mark");
        burst(close, far, (3 + 0.45f * reacted) * magic);
    }

    /** Puts the attacker inside the burst, two blocks from the target, with nothing left to shield it. */
    private void startBurst() {
        stand(player, at.south(2));
        tick(80);
        player.setHealth(player.getMaxHealth());
        player.invulnerableTime = 0;
    }

    private void burst(IronGolem close, IronGolem far, float wanted) {
        near(close.getMaxHealth() - close.getHealth(), wanted, "the burst on the golem in reach");
        check(far.getHealth() == far.getMaxHealth(), "the burst took " + (far.getMaxHealth() - far.getHealth()) + " from a golem out of reach");
        check(player.getHealth() == player.getMaxHealth(), "the burst took " + (player.getMaxHealth() - player.getHealth()) + " from the attacker");
    }

    private void verdantPurge() {
        IronGolem golem = golem(at);
        float worth = worth(golem, SharedDamage.EARTH);
        player.removeAllEffects();
        mark(golem, TAINT, FLUX, 1);
        near(hit(golem, SharedDamage.EARTH, 10), (10 * 1.3f + 1 + 0.5f) * worth, "earth on one Flux mark");
        check(stacks(golem, FLUX) == 0, "Verdant Purge left " + stacks(golem, FLUX) + " Flux marks");
        effect(player, MobEffects.REGENERATION, 50, 0);
        check(!golem.hasEffect(MobEffects.REGENERATION), "Verdant Purge healed the target");
        player.removeAllEffects();
    }
}
