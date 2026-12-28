package com.arsthaumaturgia;

import com.arsthaumaturgia.registry.ATRegistry;
import com.leclowndu93150.thaumaturge.api.aspect.IAspect;
import com.leclowndu93150.thaumaturge.api.aspect.TTAspects;
import com.leclowndu93150.thaumaturge.api.wands.WandCap;
import com.leclowndu93150.thaumaturge.api.wands.WandRod;
import com.leclowndu93150.thaumaturge.content.wands.WandVisHelper;
import com.leclowndu93150.thaumaturge.registry.TTItems;
import com.leclowndu93150.thaumaturge.registry.TTWandParts;
import net.minecraft.core.Holder;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.inventory.ClickType;
import net.minecraft.world.inventory.SmithingMenu;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.Vec3;
import net.neoforged.fml.ModList;

import java.util.HashMap;
import java.util.List;
import java.util.Map;

/** Wand parts, the bracelet, revolver frames and spell book enchantments, used by a real player. */
final class AddonGearSelfTest extends StageSelfTest {
    private AddonGearSelfTest(ServerLevel level, List<String> failures) throws ReflectiveOperationException {
        super(level, failures, "wand and addon gear");
    }

    static void run(ServerLevel level, List<String> failures) throws ReflectiveOperationException {
        new AddonGearSelfTest(level, failures).play();
    }

    @Override
    void scenes() {
        scene("archwood wand cores", this::cores);
        scene("sourcewood wand", () -> sourcewood(ATRegistry.ROD_SOURCEWOOD, 40, 125));
        scene("sourcewood staff", () -> sourcewood(ATRegistry.STAFF_SOURCEWOOD, 25, 250));
        scene("source gem cap", this::gemCap);
        if (ModList.get().isLoaded("thaumaturgicbases")) {
            scene("source gem casting bracelet", () -> Bases.bracelet(this));
            scene("framed muskets", () -> Bases.muskets(this));
            // Bases lets each player fire with either mouse button.
            for (boolean left : new boolean[] {false, true}) {
                String button = left ? ", left button" : ", right button";
                scene("sigil frame" + button, () -> Bases.sigil(this, left));
                scene("glyph frame" + button, () -> Bases.glyph(this, left));
                scene("overcharge frame" + button, () -> Bases.overcharge(this, left));
            }
        }
        if (ModList.get().isLoaded("thaumaturgictinkerer")) {
            scene("deep reserve and wellspring", this::books);
        }
    }

    // --- wand cores and caps ---

    /** Keeps the Mana bar full and returns what the wand in the hotbar gained and the Mana it took over {@code ticks}. */
    private double[] charge(ServerPlayer player, int ticks) {
        ItemStack wand = player.getInventory().getItem(3);
        int before = stored(wand);
        double paid = 0;
        for (int i = 0; i < ticks; i++) {
            mana(player).setMana(mana(player).getMaxMana());
            double had = mana(player).getCurrentMana();
            tick();
            paid += had - mana(player).getCurrentMana();
        }
        return new double[] {stored(wand) - before, paid};
    }

    private void carry(ServerPlayer player, ItemStack wand) {
        player.getInventory().clearContent();
        player.getInventory().setItem(3, wand);
    }

    private void cores() {
        var player = login("ATCores");
        bigMana(player);
        Map<Holder<WandRod>, ResourceKey<IAspect>> rods = Map.of(ATRegistry.ROD_BLAZING_ARCHWOOD, TTAspects.IGNIS,
                ATRegistry.ROD_CASCADING_ARCHWOOD, TTAspects.AQUA, ATRegistry.ROD_FLOURISHING_ARCHWOOD, TTAspects.TERRA,
                ATRegistry.ROD_VEXING_ARCHWOOD, TTAspects.AER);
        rods.forEach((rod, primal) -> {
            String name = rod.value().texture().getPath();
            ItemStack wand = wand(rod, TTWandParts.CAP_VOID);
            carry(player, wand);
            double[] got = charge(player, 400);
            saw("{}: {} centivis for {} mana in 400 ticks, max {}", name, got[0], got[1], WandVisHelper.getMaxVis(wand));
            check(got[0] == 1000 && WandVisHelper.getVis(wand, primal) == 1000, name + " gained " + got[0] + " centivis in 400 ticks, " + WandVisHelper.getVis(wand, primal) + " of its own primal, wanted 1000");
            check(near(got[1], 1100, 5), name + " took " + got[1] + " mana for 10 Vis, wanted 1100");
            WandVisHelper.storeVis(wand, primal, 7450);
            double[] top = charge(player, 200);
            check(top[0] == 50 && near(top[1], 55, 2), name + " near full gained " + top[0] + " centivis for " + top[1] + " mana, wanted 50 for 55");
            WandVisHelper.storeVis(wand, primal, 0);
            int none = 0;
            for (int i = 0; i < 100; i++) {
                mana(player).setMana(20);
                tick();
                none = Math.max(none, WandVisHelper.getVis(wand, primal));
            }
            check(none == 0, name + " charged with 20 mana");
        });
        ItemStack put = wand(ATRegistry.ROD_BLAZING_ARCHWOOD, TTWandParts.CAP_VOID);
        player.getInventory().clearContent();
        check(charge(player, 100)[1] < 1 && stored(put) == 0, "with the wand put away mana still drained");
    }

    private void sourcewood(Holder<WandRod> rod, int every, int cap) {
        var player = login("ATSourcewood");
        bigMana(player);
        ItemStack wand = wand(rod, TTWandParts.CAP_VOID);
        carry(player, wand);
        double[] got = charge(player, every * 6);
        Map<String, Integer> each = new HashMap<>();
        for (var p : primals()) each.put(p.location().getPath(), WandVisHelper.getVis(wand, p));
        saw("{} centivis for {} mana after six steps: {}, max {}", got[0], got[1], each, WandVisHelper.getMaxVis(wand));
        check(got[0] == 600, "six steps gave " + got[0] + " centivis, wanted 600");
        check(near(got[1], 720, 5), "6 Vis took " + got[1] + " mana, wanted 720");
        check(WandVisHelper.getMaxVis(wand) == cap * 100, "it holds " + WandVisHelper.getMaxVis(wand) + " centivis, wanted " + cap * 100);
        check(each.values().stream().allMatch(v -> v == 100), "six steps did not fill all six primals alike: " + each);
    }

    private Map<ResourceKey<IAspect>, Integer> zap(ServerPlayer player, Holder<WandCap> cap) {
        advance(60);
        ItemStack wand = wand(TTWandParts.ROD_SILVERWOOD, cap);
        TTItems.WAND.get().socketFocus(wand, WeaponSelfTest.harmFocus());
        WandVisHelper.fill(wand);
        look(player, Vec3.atCenterOf(base.north(2).below()));
        var before = WandVisHelper.getAllVis(wand);
        use(player, wand);
        var after = WandVisHelper.getAllVis(player.getMainHandItem());
        Map<ResourceKey<IAspect>, Integer> paid = new HashMap<>();
        for (var p : primals()) if (before.amount(p) != after.amount(p)) paid.put(p, before.amount(p) - after.amount(p));
        return paid;
    }

    private void gemCap() {
        var player = login("ATGemCap");
        bigMana(player);
        var plain = zap(player, TTWandParts.CAP_VOID);
        var gem = zap(player, ATRegistry.CAP_SOURCE_GEM);
        saw("one cast: void cap {}, Source Gem cap {}", plain, gem);
        check(!plain.isEmpty() && plain.keySet().equals(gem.keySet()), "the two caps paid in different primals: " + plain + " and " + gem);
        for (var p : plain.keySet()) {
            double raw = plain.get(p) / (double) TTWandParts.CAP_VOID.get().costModifier(p);
            double want = p == TTAspects.ORDO || p == TTAspects.PERDITIO ? 1.2 : 0.8;
            check(near(gem.get(p), raw * want, 3), "the Source Gem cap paid " + gem.get(p) + " " + p.location().getPath() + " of " + raw + ", wanted " + want + " times");
        }
        carry(player, wand(ATRegistry.ROD_BLAZING_ARCHWOOD, ATRegistry.CAP_SOURCE_GEM));
        double[] got = charge(player, 400);
        saw("charging a Blazing core under a Source Gem cap: {} centivis for {} mana", got[0], got[1]);
        check(got[0] == 1000 && near(got[1], 687.5, 5), "10 Vis under the cap took " + got[1] + " mana, wanted 687.5");
    }

    // --- spell book enchantments ---

    private ItemStack tome(String enchantment, int grade) {
        var book = new ItemStack(item("ars_nouveau:archmage_spell_book"));
        if (grade > 0) {
            book.enchant(level.registryAccess().registryOrThrow(Registries.ENCHANTMENT)
                    .getHolderOrThrow(ResourceKey.create(Registries.ENCHANTMENT, ArsThaumaturgia.id(enchantment))), grade);
        }
        return book;
    }

    private double regen(ServerPlayer player) {
        mana(player).setMana(0);
        advance(100);
        return mana(player).getCurrentMana();
    }

    private void books() {
        var player = login("ATBooks");
        bigMana(player);
        player.setItemInHand(InteractionHand.MAIN_HAND, tome("", 0));
        advance(65);
        int max = mana(player).getMaxMana();
        double gain = regen(player);
        for (int grade = 1; grade <= 3; grade++) {
            player.setItemInHand(InteractionHand.MAIN_HAND, tome("deep_reserve", grade));
            advance(65);
            int more = mana(player).getMaxMana() - max;
            player.setItemInHand(InteractionHand.MAIN_HAND, tome("wellspring", grade));
            advance(65);
            double faster = regen(player) - gain;
            saw("level {}: {} max mana, {} mana in 5 s over {}", grade, more, faster, gain);
            check(more == 50 * grade, "Deep Reserve " + grade + " gave " + more + " max mana, wanted " + 50 * grade);
            check(near(faster, 10 * grade, 1), "Wellspring " + grade + " gave " + faster + " mana in 5 seconds, wanted " + 10 * grade);
        }
        player.setItemInHand(InteractionHand.MAIN_HAND, ItemStack.EMPTY);
        player.getInventory().setItem(9, tome("deep_reserve", 3));
        player.getInventory().setItem(10, tome("wellspring", 3));
        advance(65);
        check(mana(player).getMaxMana() == max && near(regen(player), gain, 1), "books put away still gave " + (mana(player).getMaxMana() - max) + " max mana");
    }

    // --- Thaumic Bases ---

    static final class Bases {
        static void bracelet(AddonGearSelfTest t) {
            var player = t.login("ATBracelet");
            t.bigMana(player);
            ItemStack bracelet = com.arsthaumaturgia.compat.bases.BasesCompat.braceletStack();
            t.carry(player, bracelet);
            double[] got = t.charge(player, 400);
            t.saw("{} centivis for {} mana in 400 ticks, max {}", got[0], got[1], WandVisHelper.getMaxVis(bracelet));
            t.check(got[0] == 1000 && near(got[1], 750, 5), "400 ticks gave " + got[0] + " centivis for " + got[1] + " mana, wanted 1000 for 750");
            t.check(WandVisHelper.getMaxVis(bracelet) == 2500, "it holds " + WandVisHelper.getMaxVis(bracelet) + " centivis, wanted 2500");
            WandVisHelper.fill(bracelet);
            double[] full = t.charge(player, 100);
            t.check(full[0] == 0 && full[1] < 1, "a full bracelet still took " + full[1] + " mana");
            var plain = t.zap(player, ATRegistry.CAP_SOURCE_GEM);
            t.advance(60);
            TTItems.WAND.get().socketFocus(bracelet, WeaponSelfTest.harmFocus());
            int before = stored(bracelet);
            use(player, bracelet);
            int paid = before - stored(player.getMainHandItem());
            int whole = plain.values().stream().mapToInt(Integer::intValue).sum();
            t.saw("a cast took {} centivis, a Source Gem wand {}", paid, whole);
            t.check(paid > 0 && near(paid, whole / 1.5, 4), "the bracelet cast for " + paid + " centivis, wanted " + whole / 1.5);
        }

        /** Fits a frame at a real smithing table, the way a player drags the items in. */
        private static ItemStack fit(AddonGearSelfTest t, ServerPlayer player, ItemStack gun, String frame) {
            var table = t.base.east(3);
            t.put(table, Blocks.SMITHING_TABLE.defaultBlockState());
            stand(player, t.base.east(2));
            t.useOn(player, table, ItemStack.EMPTY);
            if (!(player.containerMenu instanceof SmithingMenu menu)) throw new IllegalStateException("the smithing table did not open");
            menu.getSlot(0).set(new ItemStack(item("ars_thaumaturgia:revolver_frame_" + frame)));
            menu.getSlot(1).set(gun);
            menu.getSlot(2).set(new ItemStack(item("thaumaturge:salis_mundus")));
            menu.clicked(3, 0, ClickType.PICKUP, player);
            ItemStack made = menu.getCarried().copy();
            menu.setCarried(ItemStack.EMPTY);
            player.closeContainer();
            stand(player, t.base);
            if (made.isEmpty()) throw new IllegalStateException("the smithing table did not fit the " + frame + " frame");
            return made;
        }

        private static ItemStack gun() {
            return new ItemStack(com.thaumaturgicbases.revolver.TBRevolver.REVOLVER.get());
        }

        private static int shots(ItemStack gun) {
            return gun.getOrDefault(com.thaumaturgicbases.revolver.TBRevolver.SHOTS.get(), 0);
        }

        private static void load(ItemStack gun, int shots) {
            gun.set(com.thaumaturgicbases.revolver.TBRevolver.SHOTS.get(), shots);
        }

        private static Mob target(AddonGearSelfTest t) {
            var cow = t.mob(EntityType.COW, t.base.north(5), true);
            cow.getAttribute(Attributes.MAX_HEALTH).setBaseValue(500);
            cow.setHealth(500);
            return cow;
        }

        /** One pull of the trigger, with the button this player fires with. */
        private static void pull(AddonGearSelfTest t, ServerPlayer player) {
            if (com.thaumaturgicbases.revolver.GunButtons.left(player)) {
                com.thaumaturgicbases.revolver.GunButtons.attackFire(player, InteractionHand.MAIN_HAND);
            } else {
                player.gameMode.useItem(player, t.level, player.getMainHandItem(), InteractionHand.MAIN_HAND);
            }
        }

        /** The other button never fires, loads or charges anything. */
        private static void wrongButton(AddonGearSelfTest t, ServerPlayer player) {
            if (!com.thaumaturgicbases.revolver.GunButtons.left(player)) return;
            t.advance(40);
            int had = shots(player.getMainHandItem());
            double mana = mana(player).getCurrentMana();
            player.gameMode.useItem(player, t.level, player.getMainHandItem(), InteractionHand.MAIN_HAND);
            t.check(shots(player.getMainHandItem()) == had && mana(player).getCurrentMana() == mana,
                    "the use key moved the shots from " + had + " to " + shots(player.getMainHandItem()) + " and took " + (mana - mana(player).getCurrentMana()) + " mana");
        }

        /** Pulls again and again during the delay between shots. None of it may cost or load anything. */
        private static void spam(AddonGearSelfTest t, ServerPlayer player) {
            int had = shots(player.getMainHandItem());
            double mana = mana(player).getCurrentMana();
            for (int i = 0; i < 3; i++) pull(t, player);
            t.check(shots(player.getMainHandItem()) == had && mana(player).getCurrentMana() == mana,
                    "pulls during the delay moved the shots from " + had + " to " + shots(player.getMainHandItem()) + " and took " + (mana - mana(player).getCurrentMana()) + " mana");
        }

        /** One shot, with more pulls right behind it; returns the damage it did. */
        private static float shoot(AddonGearSelfTest t, ServerPlayer player, Mob target) {
            target.setHealth(target.getMaxHealth());
            target.setPos(Vec3.atBottomCenterOf(t.base.north(5)));
            target.setDeltaMovement(Vec3.ZERO);
            look(player, target.getBoundingBox().getCenter());
            pull(t, player);
            spam(t, player);
            t.until(12, () -> lost(target) > 0);
            return lost(target);
        }

        /** An empty gun with no jars stays empty, and takes no Mana however full the bar is. */
        private static void emptyGun(AddonGearSelfTest t, ServerPlayer player, Mob target) {
            t.advance(40);
            load(player.getMainHandItem(), 0);
            mana(player).setMana(mana(player).getMaxMana());
            double before = mana(player).getCurrentMana();
            pull(t, player);
            double paid = before - mana(player).getCurrentMana();
            t.check(shots(player.getMainHandItem()) == 0, "an empty gun with no jars loaded " + shots(player.getMainHandItem()) + " shots");
            t.check(near(paid, 0, 0.01), "an empty gun with no jars took " + paid + " mana");
            t.advance(40);
            float dry = shoot(t, player, target);
            t.check(dry == 0 && shots(player.getMainHandItem()) == 0, "an empty gun did " + dry + " damage and holds " + shots(player.getMainHandItem()));
            t.saw("the empty gun took {} Mana and loaded {}", paid, shots(player.getMainHandItem()));
            load(player.getMainHandItem(), 1);
            wrongButton(t, player);
            load(player.getMainHandItem(), 0);
            wrongButton(t, player);
            t.advance(40);
        }

        /** Each frame fits a musket, the book shows how, and an empty one takes no Mana either. */
        static void muskets(AddonGearSelfTest t) {
            var player = t.login("ATMusket");
            t.bigMana(player);
            var cow = target(t);
            var musket = com.thaumaturgicbases.revolver.TBRevolver.MUSKET.get();
            var chapters = t.level.registryAccess().registryOrThrow(com.leclowndu93150.thaumaturge.api.research.IResearchEntry.REGISTRY_KEY);
            for (String frame : List.of("sigil", "glyph", "overcharge")) {
                ItemStack gun = fit(t, player, new ItemStack(musket), frame);
                ItemStack fitted = com.thaumaturgicbases.revolver.RevolverItem.frameItem(gun, t.level.registryAccess());
                t.check(gun.is(musket) && fitted.is(item("ars_thaumaturgia:revolver_frame_" + frame)), "the table made " + gun + " with " + fitted + " for the " + frame + " frame");
                var chapter = chapters.get(ArsThaumaturgia.id(frame.equals("overcharge") ? "overcharge_frame" : "glyph_frames"));
                t.check(chapter != null && chapter.stages().stream().anyMatch(s -> s.recipes().contains(ArsThaumaturgia.id("smithing/musket_frame_" + frame))),
                        "no chapter shows the " + frame + " frame on a musket");
                player.setItemInHand(InteractionHand.MAIN_HAND, gun);
                emptyGun(t, player, cow);
            }
        }

        static void sigil(AddonGearSelfTest t, boolean left) {
            var player = t.login("ATSigil" + (left ? "L" : "R"));
            com.thaumaturgicbases.revolver.GunButtons.setLeft(player, left);
            t.bigMana(player);
            var cow = target(t);
            ItemStack gun = fit(t, player, gun(), "sigil");
            player.setItemInHand(InteractionHand.MAIN_HAND, gun);
            load(gun, 3);
            float first = shoot(t, player, cow);
            boolean glow = cow.hasEffect(MobEffects.GLOWING);
            t.advance(30);
            float second = shoot(t, player, cow);
            boolean cleared = !cow.hasEffect(MobEffects.GLOWING);
            t.advance(30);
            float third = shoot(t, player, cow);
            t.advance(230);
            load(player.getMainHandItem(), 3);
            float late = shoot(t, player, cow);
            t.saw("shots {} (glows {}), {} , {}, after the mark ran out {}, {} left", first, glow, second, third, late, shots(player.getMainHandItem()));
            t.check(near(first, 15, 0.05) && glow, "the first shot did " + first + ", wanted 15 and a glowing mark");
            t.check(near(second, 22.5, 0.05) && cleared, "the marked shot did " + second + ", wanted 22.5 and the mark gone");
            t.check(near(third, 15, 0.05), "the shot after it did " + third + ", wanted 15");
            t.check(near(late, 15, 0.05), "a mark older than 10 seconds still gave " + late);
            emptyGun(t, player, cow);
            ItemStack swapped = fit(t, player, player.getMainHandItem().copy(), "glyph");
            t.check(held(player, s -> s.is(item("ars_thaumaturgia:revolver_frame_sigil"))) == 1, "the replaced Sigil frame was not handed back");
            cow.removeAllEffects();
            load(swapped, 1);
            player.setItemInHand(InteractionHand.MAIN_HAND, swapped);
            shoot(t, player, cow);
            t.check(!cow.hasEffect(MobEffects.GLOWING), "a gun without its Sigil frame still marks");
        }

        static void glyph(AddonGearSelfTest t, boolean left) {
            var player = t.login("ATGlyph" + (left ? "L" : "R"));
            com.thaumaturgicbases.revolver.GunButtons.setLeft(player, left);
            t.bigMana(player);
            var cow = target(t);
            player.setItemInHand(InteractionHand.MAIN_HAND, fit(t, player, gun(), "glyph"));
            StringBuilder seen = new StringBuilder();
            int odd = 0, even = 0;
            for (int i = 1; i <= 16; i++) {
                load(player.getMainHandItem(), 4);
                cow.removeAllEffects();
                cow.clearFire();
                cow.setTicksFrozen(0);
                // Freeze and burning can leave a hurt cooldown that subtracts the previous hit.
                cow.invulnerableTime = 0;
                float damage = shoot(t, player, cow);
                var slow = cow.getEffect(MobEffects.MOVEMENT_SLOWDOWN);
                t.check(slow == null || cow.getTicksFrozen() > 0, "shot " + i + " slowed the cow without Freeze, where Snare gives its own effect");
                boolean pushed = cow.getDeltaMovement().horizontalDistance() > 0.8;
                boolean worked = damage > 13.5 || !cow.getActiveEffects().isEmpty() || cow.getRemainingFireTicks() > 0 || cow.getTicksFrozen() > 0 || pushed;
                seen.append(i).append(':').append(damage).append(damage > 13.5 ? " harm" : pushed ? " push" : cow.getRemainingFireTicks() > 0 ? " fire"
                        : cow.getTicksFrozen() > 0 ? " freeze" : cow.getActiveEffects().isEmpty() ? " none" : " " + cow.getActiveEffects().iterator().next().getDescriptionId()).append(", ");
                t.check(damage >= 12.9 && damage <= 17.1, "shot " + i + " did " + damage + ", wanted 13 or 17");
                if (worked) {
                    if (i % 2 == 0) even++;
                    else odd++;
                }
                t.advance(30);
            }
            t.saw("{}", seen);
            t.check(even == 8, even + " of 8 second shots carried a glyph");
            t.check(odd == 0, odd + " of 8 first shots carried a glyph");
            emptyGun(t, player, cow);
        }

        static void overcharge(AddonGearSelfTest t, boolean leftButton) {
            var player = t.login("ATOvercharge" + (leftButton ? "L" : "R"));
            com.thaumaturgicbases.revolver.GunButtons.setLeft(player, leftButton);
            t.bigMana(player);
            var cow = target(t);
            ItemStack gun = fit(t, player, gun(), "overcharge");
            player.setItemInHand(InteractionHand.MAIN_HAND, gun);
            load(gun, 2);
            mana(player).setMana(mana(player).getMaxMana());
            double before = mana(player).getCurrentMana();
            look(player, cow.getBoundingBox().getCenter());
            pull(t, player);
            double paid = before - mana(player).getCurrentMana();
            spam(t, player);
            t.until(12, () -> lost(cow) > 0);
            float hit = lost(cow);
            t.advance(20);
            mana(player).setMana(mana(player).getMaxMana() * 0.49);
            int left = shots(player.getMainHandItem());
            float low = shoot(t, player, cow);
            t.saw("{} damage for {} mana, at 49% mana {} damage, shots {} to {}", hit, paid, low, left, shots(player.getMainHandItem()));
            t.check(near(hit, 22, 0.05), "a shot did " + hit + ", wanted 22");
            t.check(near(paid, 40, 0.1), "a shot took " + paid + " mana, wanted 40");
            t.check(low == 0 && shots(player.getMainHandItem()) == left && left == 1, "below half a bar it did " + low + " damage and kept " + shots(player.getMainHandItem()) + " of " + left);
            emptyGun(t, player, cow);
            sourceReload(t, player);
        }

        /** Source Jars pay half the Aversio of a reload, so two reloads use up one point, and none without Source. */
        private static void sourceReload(AddonGearSelfTest t, ServerPlayer player) {
            var at = t.base.west(2);
            t.put(at, com.hollingsworth.arsnouveau.setup.registry.BlockRegistry.SOURCE_JAR.get().defaultBlockState());
            var source = (com.hollingsworth.arsnouveau.common.block.tile.SourceJarTile) t.level.getBlockEntity(at);
            var aversio = com.leclowndu93150.thaumaturge.api.aspect.TTAspects.AVERSIO;
            var held = com.leclowndu93150.thaumaturge.api.aspect.AspectList.EMPTY.add(
                    com.leclowndu93150.thaumaturge.api.aspect.Aspects.resolve(t.level, aversio), 10);
            var jar = new ItemStack(item("thaumaturge:jar_normal"));
            jar.set(com.leclowndu93150.thaumaturge.registry.TTDataComponents.ESSENTIA_CONTENTS.get(),
                    new com.leclowndu93150.thaumaturge.api.essentia.EssentiaList(held));
            var gun = player.getMainHandItem();
            gun.set(com.thaumaturgicbases.revolver.TBRevolver.JAR_CONTENTS.get(),
                    net.minecraft.world.item.component.ItemContainerContents.fromItems(List.of(jar)));
            source.setSource(1000);
            int[] left = new int[3];
            for (int i = 0; i < 3; i++) {
                if (i == 2) source.setSource(50);
                t.advance(40);
                load(gun, 0);
                pull(t, player);
                t.check(shots(gun) > 0, "reload " + i + " with a filled jar loaded nothing");
                left[i] = com.thaumaturgicbases.revolver.RevolverItem.aversio(com.thaumaturgicbases.revolver.RevolverItem.jars(gun).getFirst(), t.level.registryAccess());
                if (i == 1) t.check(source.getSource() == 800, "two reloads left " + source.getSource() + " Source of 1000, wanted 800");
            }
            t.saw("Aversio after each reload: {} {} {}", left[0], left[1], left[2]);
            t.check(left[0] == left[1] && left[1] < 10, "two reloads with Source left " + left[0] + " and " + left[1] + " Aversio of 10");
            t.check(left[2] == left[1] - (10 - left[1]) && source.getSource() == 50, "a reload short on Source left " + left[2] + " Aversio and " + source.getSource() + " Source");
        }
    }
}
