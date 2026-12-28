package com.arsthaumaturgia;

import com.arsthaumaturgia.registry.ATRegistry;
import com.arsthaumaturgia.piece.PieceData;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

import java.util.List;

/** The Feather Pen's lines, the Page Fan's pages and the Inkwell Blade's pools. */
final class GiantWeaponSelfTest extends StageSelfTest {
    private GiantWeaponSelfTest(ServerLevel level, List<String> failures) throws ReflectiveOperationException {
        super(level, failures, "Giant weapons");
    }

    static void run(ServerLevel level, List<String> failures) throws ReflectiveOperationException {
        PiecesSelfTest.held(failures, "hierophants_quill");
        PiecesSelfTest.held(failures, "manuscript_fan");
        PiecesSelfTest.held(failures, "inkwell_blade");
        new GiantWeaponSelfTest(level, failures).play();
    }

    @Override
    void scenes() {
        scene("Hierophant's Quill", this::featherPen);
        scene("Manuscript Fan", this::pageFan);
        scene("Inkwell Blade", this::inkwellBlade);
    }

    private List<Entity> out(String id) {
        EntityType<?> type = BuiltInRegistries.ENTITY_TYPE.get(ResourceLocation.fromNamespaceAndPath("ars_thaumaturgia", id));
        return level.getEntities((Entity) null, new AABB(base).inflate(24), e -> e.isAlive() && e.getType() == type);
    }

    private void featherPen() throws Exception {
        ServerPlayer player = login("at_pen");
        player.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(item("ars_thaumaturgia:hierophants_quill")));
        advance(30);
        player.swing(InteractionHand.MAIN_HAND);
        player.swing(InteractionHand.MAIN_HAND);
        check(out("hierophants_quill_line").size() == 1, "one swing drew " + out("hierophants_quill_line").size() + " lines");

        double touch = PieceData.number("hierophants_quill.touch_damage");
        Mob golem = mob(EntityType.IRON_GOLEM, base.north(2), true);
        advance(20);
        check(near(lost(golem), touch, 0.1), "the line did " + lost(golem) + " damage, wanted " + touch + " once");
        check(lost(player) == 0, "the line hurt its owner");
        advance(PieceData.whole("hierophants_quill.line_ticks"));
        check(out("hierophants_quill_line").isEmpty(), "the line did not fade");
        golem.discard();

        player.getMainHandItem().set(ATRegistry.BOUND_ARS_SPELL.get(), WeaponSelfTest.harm());
        player.swing(InteractionHand.MAIN_HAND);
        Mob next = mob(EntityType.IRON_GOLEM, base.north(2), true);
        stillAura(level, player.blockPosition(), () -> {
            aura(player.blockPosition(), 100);
            advance(45);
            float paid = 100 - vis(player.blockPosition());
            saw("bare touch {}, with Harm {}, Vis {}", touch, lost(next), paid);
            check(lost(next) >= touch + 3, "the line with Harm did " + lost(next) + " damage");
            check(near(paid, WeaponSelfTest.price(), 0.3), "one creature in one line took " + paid + " Vis, the price is " + WeaponSelfTest.price());
        });
        next.discard();
        out("hierophants_quill_line").forEach(Entity::discard);

        player.swing(InteractionHand.MAIN_HAND);
        Mob left = mob(EntityType.IRON_GOLEM, base.north(2).west(), true), right = mob(EntityType.IRON_GOLEM, base.north(2).east(), true);
        stillAura(level, player.blockPosition(), () -> {
            aura(player.blockPosition(), 100);
            advance(4);
            float paid = 100 - vis(player.blockPosition());
            check(lost(left) >= touch + 3 && lost(right) >= touch + 3,
                    "two creatures that crossed a line with Harm together lost " + lost(left) + " and " + lost(right));
            check(near(paid, 2 * WeaponSelfTest.price(), 0.5), "two creatures in one line took " + paid + " Vis");
        });
        left.discard();
        right.discard();

        for (int i = 0; i < PieceData.whole("hierophants_quill.lines") + 2; i++) {
            player.swing(InteractionHand.MAIN_HAND);
            advance(12);
        }
        check(out("hierophants_quill_line").size() == PieceData.whole("hierophants_quill.lines"), "many swings left " + out("hierophants_quill_line").size() + " lines");
    }

    private void pageFan() throws Exception {
        ServerPlayer player = login("at_fan");
        ItemStack fan = new ItemStack(item("ars_thaumaturgia:manuscript_fan"));
        Mob golem = mob(EntityType.IRON_GOLEM, base.north(2), true);
        player.setItemInHand(InteractionHand.MAIN_HAND, fan);
        advance(30);
        for (int i = 0; i < 3; i++) {
            player.attack(golem);
            advance(20);
        }
        check(out("manuscript_fan_page").size() == 3, "three hits left " + out("manuscript_fan_page").size() + " pages");
        for (Entity page : out("manuscript_fan_page")) {
            check(golem.getBoundingBox().inflate(0.5).contains(page.position()), "a page is " + page.distanceTo(golem) + " blocks from its target");
        }
        double each = PieceData.number("manuscript_fan.pull_damage");
        golem.setHealth(golem.getMaxHealth());
        use(player, fan);
        check(near(lost(golem), 3 * each, 0.1), "pulling three pages did " + lost(golem) + " damage, wanted " + 3 * each);
        advance(30);
        check(out("manuscript_fan_page").isEmpty(), "pages did not come back to the fan");

        fan.set(ATRegistry.BOUND_ARS_SPELL.get(), WeaponSelfTest.harm());
        for (int i = 0; i < 2; i++) {
            // An empty aura keeps these hits from casting anything.
            aura(player.blockPosition(), 0);
            player.attack(golem);
            advance(20);
        }
        advance(20);
        stillAura(level, player.blockPosition(), () -> {
            golem.setHealth(golem.getMaxHealth());
            aura(player.blockPosition(), 100);
            use(player, fan);
            float paid = 100 - vis(player.blockPosition());
            saw("two pages with Harm {}, Vis {}", lost(golem), paid);
            check(lost(golem) >= 2 * each + 3, "closing the fan with Harm did " + lost(golem) + " damage");
            check(near(paid, WeaponSelfTest.price(), 0.3), "two pages on one creature took " + paid + " Vis, the price is " + WeaponSelfTest.price());
        });
    }

    private void inkwellBlade() {
        ServerPlayer player = login("at_blade");
        ItemStack blade = new ItemStack(item("ars_thaumaturgia:inkwell_blade"));
        player.setItemInHand(InteractionHand.MAIN_HAND, blade);
        advance(30);
        player.swing(InteractionHand.MAIN_HAND);
        check(out("inkwell_blade_pool").size() == 1, "one swing left " + out("inkwell_blade_pool").size() + " pools");
        stand(player, base.north(2));
        use(player, blade);
        check(player.position().distanceTo(Vec3.atBottomCenterOf(base.north(2))) < 0.1, "one pool alone moved the player");

        advance(20);
        stand(player, base);
        player.setYRot(0);
        player.setYHeadRot(0);
        player.swing(InteractionHand.MAIN_HAND);
        List<Entity> pools = out("inkwell_blade_pool");
        if (!check(pools.size() == 2, "two swings left " + pools.size() + " pools")) return;
        Entity south = pools.get(0).getZ() > pools.get(1).getZ() ? pools.get(0) : pools.get(1);

        Mob golem = mob(EntityType.IRON_GOLEM, base.south(3).east(2), true);
        blade.set(ATRegistry.BOUND_ARS_SPELL.get(), WeaponSelfTest.harm());
        advance(20);
        stand(player, base.north(2));
        look(player, south.position());
        aura(player.blockPosition(), 100);
        aura(south.blockPosition(), 100);
        use(player, blade);
        check(player.position().distanceTo(south.position()) < 0.3, "the player came out at " + player.position() + ", the other pool is at " + south.position());
        check(lost(golem) >= 3, "Harm did " + lost(golem) + " damage beside the pool");
        check(player.getCooldowns().isOnCooldown(blade.getItem()), "travelling left no cooldown");

        advance(PieceData.whole("inkwell_blade.pool_ticks") + 5);
        check(out("inkwell_blade_pool").isEmpty(), "pools did not dry up");
    }
}
