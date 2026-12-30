package com.arsthaumaturgia;

import com.arsthaumaturgia.item.SpellboundGear;
import com.arsthaumaturgia.registry.ATRegistry;
import com.fundamentum.spear.ThrownSpear;
import com.fundamentum.whip.Whips;
import com.hollingsworth.arsnouveau.api.spell.Spell;
import com.hollingsworth.arsnouveau.common.block.SpellPrismBlock;
import com.hollingsworth.arsnouveau.common.spell.effect.EffectHarm;
import com.hollingsworth.arsnouveau.common.spell.method.MethodTouch;
import com.hollingsworth.arsnouveau.setup.registry.BlockRegistry;
import com.leclowndu93150.thaumaturge.api.aura.AuraHelper;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.neoforged.fml.ModList;

import java.util.List;

/** The weapons swung, drawn and thrown by a real player: damage, price, wear and what stops them. */
final class WeaponSelfTest extends StageSelfTest {
    private WeaponSelfTest(ServerLevel level, List<String> failures) throws ReflectiveOperationException {
        super(level, failures, "weapons");
    }

    static void run(ServerLevel level, List<String> failures) throws ReflectiveOperationException {
        new WeaponSelfTest(level, failures).play();
    }

    @Override
    void scenes() {
        scene("spell whip price", this::whip);
        scene("lance thrust", this::lanceThrust);
        scene("lance through a prism", this::lancePrism);
        scene("lance thrown", this::lanceThrown);
        scene("hurt cooldown after a spell on hit", this::hurtCooldown);
        if (ModList.get().isLoaded("taintedmagic")) scene("spell katana price", () -> Tainted.katana(this));
    }

    static ItemStack harmFocus() {
        var focus = new ItemStack(ATRegistry.SOURCE_FOCUS_ARCHMAGE.get());
        if (!ATRegistry.SOURCE_FOCUS_ARCHMAGE.get().bindSpell(focus, harm(), null)) throw new IllegalStateException("Unable to bind Harm");
        return focus;
    }

    static Spell harm() {
        return new Spell(MethodTouch.INSTANCE, EffectHarm.INSTANCE);
    }

    static float price() {
        return Math.max(1, harm().getCost() / 25F);
    }

    private record Lash(float damage, float vis) {}

    /** The best of eight real swings from near to the tip, with the most Vis one tick took. */
    private Lash lash(ServerPlayer player, Mob golem, float aura) throws Exception {
        // Natural recharge and diffusion affect the controls as well as the paid swing.
        Lash[] result = new Lash[1];
        stillAura(level, player.blockPosition(), () -> result[0] = swingSeries(player, golem, aura));
        return result[0];
    }

    private Lash swingSeries(ServerPlayer player, Mob golem, float aura) {
        float best = 0, paid = 0;
        for (int i = 0; i < 8; i++) {
            golem.setPos(Vec3.atBottomCenterOf(base.north(3)).add(0, 0, -0.5 * i));
            golem.setHealth(golem.getMaxHealth());
            look(player, golem.getBoundingBox().getCenter());
            aura(player.blockPosition(), aura);
            if (!Whips.swing(player)) throw new IllegalStateException("the whip would not swing");
            for (int t = 0; t < 45; t++) {
                // Aura diffuses from adjoining chunks during the swing. Keep the empty fixture empty.
                if (aura == 0) aura(player.blockPosition(), 0);
                float before = vis(player.blockPosition());
                tick();
                paid = Math.max(paid, before - vis(player.blockPosition()));
            }
            best = Math.max(best, lost(golem));
        }
        return new Lash(best, paid);
    }

    private void whip() throws Exception {
        var player = login("ATWhipPay");
        var golem = mob(EntityType.IRON_GOLEM, base.north(4), true);
        player.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(ATRegistry.SPELL_WHIP.get()));
        Lash bare = lash(player, golem, 100);
        ItemStack focus = harmFocus();
        player.setItemInHand(InteractionHand.OFF_HAND, focus);
        Lash other = lash(player, golem, 100);
        check(!player.getCooldowns().isOnCooldown(focus.getItem()), "the whip used the focus in the other hand");
        player.getMainHandItem().set(ATRegistry.BOUND_ARS_SPELL.get(), harm());
        player.setItemInHand(InteractionHand.OFF_HAND, ItemStack.EMPTY);
        Lash bound = lash(player, golem, 100);
        Lash thin = lash(player, golem, 0);
        saw("bare {}, focus in the other hand {}, own spell {}, no aura {}, price {}", bare, other, bound, thin, price());
        check(bare.damage > 0, "the whip did no damage");
        check(bound.damage >= bare.damage + 3, "Harm added " + (bound.damage - bare.damage) + " damage");
        check(near(bound.vis, price(), 0.3), "a crack took " + bound.vis + " Vis, its price is " + price());
        check(thin.damage <= bare.damage + 0.1, "with no Vis in the aura the crack still cast, " + thin.damage + " damage");
        check(near(other.damage, bare.damage, 0.1), "with a focus in the other hand the whip did " + other.damage + ", bare it did " + bare.damage);
        check(other.vis < 0.5, "with a focus in the other hand a crack took " + other.vis + " Vis");
    }

    // --- Sourcewood Lance ---

    private void draw(ServerPlayer player, Vec3 aim, int ticks) {
        look(player, aim);
        player.gameMode.useItem(player, level, player.getMainHandItem(), InteractionHand.MAIN_HAND);
        advance(ticks);
        player.releaseUsingItem();
    }

    private static Vec3 middle(LivingEntity e) {
        return e.getBoundingBox().getCenter();
    }

    private void lanceThrust() {
        var player = login("ATLance");
        var golem = mob(EntityType.IRON_GOLEM, base.north(10), true);
        var lance = ATRegistry.SOURCEWOOD_LANCE.get();
        player.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(lance));
        advance(40);
        draw(player, middle(golem), 5);
        check(lost(golem) == 0 && player.getMainHandItem().getDamageValue() == 0, "a lance drawn for 5 ticks took " + lost(golem) + " health");
        draw(player, middle(golem), 12);
        float hit = lost(golem);
        int wear = player.getMainHandItem().getDamageValue();
        check(player.getCooldowns().isOnCooldown(lance), "a thrust did not start the cooldown");
        int cool = 0;
        while (player.getCooldowns().isOnCooldown(lance) && cool < 100) {
            tick();
            cool++;
        }
        golem.setPos(Vec3.atBottomCenterOf(base.north(13)).add(0, 0, -5));
        golem.setHealth(golem.getMaxHealth());
        draw(player, middle(golem), 12);
        float far = lost(golem);
        advance(40);
        golem.setPos(Vec3.atBottomCenterOf(base.north(2)));
        golem.setHealth(golem.getMaxHealth());
        golem.invulnerableTime = 0;
        look(player, middle(golem));
        player.attack(golem);
        float melee = lost(golem);
        saw("thrust at 10 blocks {} damage, {} wear, {} ticks cooldown, at 18 blocks {}, melee {}", hit, wear, cool, far, melee);
        check(near(hit, 6, 0.01), "the Prism Ray thrust did " + hit + " damage, wanted 6");
        check(wear == 1, "a thrust wore the lance by " + wear);
        check(cool >= 28 && cool <= 31, "the lance was on cooldown for " + cool + " ticks, wanted 30");
        check(far == 0, "the thrust reached past 16 blocks and did " + far);
        check(near(melee, 9, 0.01), "a melee strike did " + melee + " damage, wanted 9");
    }

    private void lancePrism() {
        var player = login("ATLanceBend");
        BlockPos turn = base.north(6).above();
        put(turn, BlockRegistry.SPELL_PRISM.get().defaultBlockState().setValue(SpellPrismBlock.FACING, Direction.EAST));
        var golem = mob(EntityType.IRON_GOLEM, base.north(6).east(6), true);
        player.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(ATRegistry.SOURCEWOOD_LANCE.get()));
        draw(player, Vec3.atCenterOf(turn), 12);
        saw("round a Spell Prism {}", lost(golem));
        check(near(lost(golem), 6, 0.01), "the ray round a Spell Prism did " + lost(golem) + " damage, wanted 6");
    }

    private void lanceThrown() {
        var player = login("ATLanceThrow");
        var golem = mob(EntityType.IRON_GOLEM, base.north(6), true);
        player.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(ATRegistry.SOURCEWOOD_LANCE.get()));
        player.setShiftKeyDown(true);
        draw(player, middle(golem), 14);
        player.setShiftKeyDown(false);
        check(player.getMainHandItem().isEmpty(), "a thrown lance stayed in the hand");
        until(60, () -> lost(golem) > 0);
        float hit = lost(golem);
        advance(60);
        var lying = level.getEntitiesOfClass(ThrownSpear.class, new AABB(base).inflate(24));
        saw("thrown lance {} damage, {} lying", hit, lying.size());
        check(near(hit, 8, 0.01), "a thrown lance did " + hit + " damage, wanted 8");
        if (!check(lying.size() == 1, lying.size() + " lances lie on the ground after the throw")) return;
        golem.discard();
        advance(20);
        player.moveTo(lying.getFirst().position());
        advance(10);
        check(held(player, s -> s.is(ATRegistry.SOURCEWOOD_LANCE.get()) && s.getDamageValue() == 1) == 1,
                "the thrown lance could not be picked up with 1 wear");
    }

    /** A spell cast by a hit counts in full, and the cooldown of the big hit still swallows the next small one. */
    private void hurtCooldown() {
        var golem = mob(EntityType.IRON_GOLEM, base.north(4), true);
        var source = level.damageSources().generic();
        golem.hurt(source, 20);
        check(near(lost(golem), 20, 0.01), "the first hit did " + lost(golem) + " damage, wanted 20");
        SpellboundGear.resolveOnStruck(golem, () -> golem.hurt(source, 5));
        check(near(lost(golem), 25, 0.01), "with a 5 damage spell the golem lost " + lost(golem) + ", wanted 25");
        golem.hurt(source, 8);
        check(near(lost(golem), 25, 0.01), "a hit of 8 inside the cooldown of a hit of 20 did " + (lost(golem) - 25) + " damage");
        advance(25);
        golem.hurt(source, 8);
        check(near(lost(golem), 33, 0.01), "after the cooldown a hit of 8 did " + (lost(golem) - 25) + " damage");
    }

    static final class Tainted {
        static void katana(WeaponSelfTest t) {
            var player = t.login("ATKatanaPay");
            var level = t.level;
            var golem = t.mob(EntityType.IRON_GOLEM, t.base.north(2), true);
            var plain = new ItemStack(com.arsthaumaturgia.compat.tainted.TaintedCompat.SPELL_KATANA.get());
            var hits = com.taintedmagic.TMDataComponents.ON_HIT.get();
            t.check(plain.has(hits) && plain.get(hits).equals(new ItemStack(net.minecraft.core.registries.BuiltInRegistries.ITEM.get(net.minecraft.resources.ResourceLocation.fromNamespaceAndPath("taintedmagic", "shadowmetal_katana"))).get(hits)),
                    "the spell katana lost the hit effects of the Shadowmetal Katana");
            var bound = plain.copy();
            bound.set(ATRegistry.BOUND_ARS_SPELL.get(), harm());
            float[] bare = strike(t, player, golem, plain, 100);
            float[] cast = strike(t, player, golem, bound, 100);
            float[] thin = strike(t, player, golem, bound, 0);
            t.saw("damage, Vis, flux: plain {}, inscribed {}, no aura {}", bare, cast, thin);
            t.check(near(bare[0], 21.75, 0.05), "a strike did " + bare[0] + " damage, wanted 21.75");
            t.check(bare[1] < 0.1 && bare[2] < 0.1, "a blade with no spell took " + bare[1] + " Vis and left " + bare[2] + " flux");
            t.check(cast[0] >= bare[0] + 3, "Harm added " + (cast[0] - bare[0]));
            t.check(near(cast[1], price(), 0.1), "a strike took " + cast[1] + " Vis, its price is " + price());
            t.check(near(cast[2], 0.5, 0.05), "a strike left " + cast[2] + " flux, wanted 0.5");
            t.check(near(thin[0], bare[0], 0.05) && thin[2] < 0.1, "with no Vis in the aura a strike did " + thin[0] + " and left " + thin[2] + " flux");
        }

        private static float[] strike(WeaponSelfTest t, ServerPlayer player, Mob golem, ItemStack katana, float aura) {
            player.setItemInHand(InteractionHand.MAIN_HAND, katana);
            t.advance(60);
            stand(player, t.base);
            golem.setHealth(golem.getMaxHealth());
            look(player, middle(golem));
            t.aura(player.blockPosition(), aura);
            float vis = t.vis(player.blockPosition()), flux = AuraHelper.getFlux(t.level, golem.blockPosition());
            player.attack(golem);
            return new float[] {lost(golem), vis - t.vis(player.blockPosition()), AuraHelper.getFlux(t.level, golem.blockPosition()) - flux};
        }
    }
}
