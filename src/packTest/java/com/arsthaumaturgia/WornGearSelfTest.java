package com.arsthaumaturgia;

import com.arsthaumaturgia.data.ATCrossoverTables;
import com.arsthaumaturgia.perk.ATPerks;
import com.arsthaumaturgia.registry.ATRegistry;
import com.google.gson.JsonObject;
import com.hollingsworth.arsnouveau.api.perk.IPerk;
import com.hollingsworth.arsnouveau.api.registry.PerkRegistry;
import com.hollingsworth.arsnouveau.api.spell.AbstractSpellPart;
import com.hollingsworth.arsnouveau.api.spell.Spell;
import com.hollingsworth.arsnouveau.api.spell.SpellCaster;
import com.hollingsworth.arsnouveau.common.block.tile.EnchantingApparatusTile;
import com.hollingsworth.arsnouveau.common.event.ManaCapEvents;
import com.hollingsworth.arsnouveau.common.items.data.ArmorPerkHolder;
import com.hollingsworth.arsnouveau.common.spell.augment.AugmentAmplify;
import com.hollingsworth.arsnouveau.common.spell.effect.EffectBreak;
import com.hollingsworth.arsnouveau.common.spell.effect.EffectHarm;
import com.hollingsworth.arsnouveau.common.spell.method.MethodTouch;
import com.hollingsworth.arsnouveau.setup.registry.BlockRegistry;
import com.hollingsworth.arsnouveau.setup.registry.DataComponentRegistry;
import com.hollingsworth.arsnouveau.setup.registry.ItemsRegistry;
import com.leclowndu93150.thaumaturge.api.aura.AuraHelper;
import com.leclowndu93150.thaumaturge.api.items.GogglesAccess;
import com.leclowndu93150.thaumaturge.api.warp.WarpHelper;
import com.leclowndu93150.thaumaturge.api.warp.WarpType;
import com.leclowndu93150.thaumaturge.content.wands.WandVisHelper;
import com.leclowndu93150.thaumaturge.registry.TTItems;
import com.leclowndu93150.thaumaturge.registry.TTWandParts;
import net.minecraft.core.BlockPos;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.neoforged.fml.ModList;
import top.theillusivec4.curios.api.CuriosApi;

import java.util.HashMap;
import java.util.List;
import java.util.Map;

/** Robes, Threads, the ring and spell boots, put on with a right click and worn while the player ticks. */
final class WornGearSelfTest extends StageSelfTest {
    private WornGearSelfTest(ServerLevel level, List<String> failures) throws ReflectiveOperationException {
        super(level, failures, "worn gear");
    }

    static void run(ServerLevel level, List<String> failures) throws ReflectiveOperationException {
        new WornGearSelfTest(level, failures).play();
    }

    @Override
    void scenes() {
        scene("mage robes stats", this::robes);
        scene("mage robes discount", this::robeDiscount);
        scene("armor upgrades on mage robes", this::robeUpgrade);
        scene("thread of revealing vis", this::revealingVis);
        scene("thread of revealing sight", this::revealingSight);
        scene("thread of runic warding", this::runicWarding);
        scene("thread of warp warding", this::warpWarding);
        scene("thread of aura siphoning", this::siphoning);
        scene("ring of dual resonance discounts", this::ring);
        scene("ring of dual resonance weaving", this::weaving);
        scene("traveller boots", this::traveller);
        if (ModList.get().isLoaded("thaumaturgicexploration")) {
            scene("meteor boots", this::meteor);
            scene("comet boots", this::comet);
            scene("threads in meteor and comet boots", this::bootThreads);
            scene("boot thread slots after a reload", this::bootSlots);
        }
    }

    // --- Brass Mage Robes ---

    /** Mana a player gains from nothing in 100 ticks. */
    private double gained(ServerPlayer player, float aura) {
        mana(player).setMana(0);
        double sum = 0;
        for (int i = 0; i < 100; i++) {
            if (aura >= 0 && i % 10 == 0) aura(player.blockPosition(), aura);
            double before = mana(player).getCurrentMana();
            // Ars Nouveau gives more mana a tick when the server runs slow, so a busy PC would change the sums.
            ManaCapEvents.MEAN_TPS = 20;
            tick();
            sum += mana(player).getCurrentMana() - before;
        }
        return sum;
    }

    private void robes() {
        var player = login("ATRobes");
        bigMana(player);
        int max = mana(player).getMaxMana();
        double gain = gained(player, -1);
        int armour = 0;
        int[] want = {2, 5, 4, 1};
        var pieces = List.of(ATRegistry.BRASS_MAGE_CIRCLET.get(), ATRegistry.BRASS_MAGE_ROBE.get(), ATRegistry.BRASS_MAGE_LEGGINGS.get(), ATRegistry.BRASS_MAGE_BOOTS.get());
        for (int i = 0; i < 4; i++) {
            wear(player, new ItemStack(pieces.get(i)));
            check(player.getArmorValue() - armour == want[i], pieces.get(i) + " gave " + (player.getArmorValue() - armour) + " armour, wanted " + want[i]);
            armour = player.getArmorValue();
            advance(65);
            check(mana(player).getMaxMana() - max == 30 * (i + 1), (i + 1) + " pieces gave " + (mana(player).getMaxMana() - max) + " max mana");
        }
        double worn = gained(player, -1);
        saw("max mana {} to {}, mana in 5 s {} to {}, armour {}", max, mana(player).getMaxMana(), gain, worn, armour);
        check(near(worn - gain, 20, 1), "the set added " + (worn - gain) + " mana in 5 seconds, wanted 20 (4 a second)");
        for (var slot : new EquipmentSlot[] {EquipmentSlot.HEAD, EquipmentSlot.CHEST, EquipmentSlot.LEGS, EquipmentSlot.FEET}) takeOff(player, slot);
        advance(65);
        check(player.getArmorValue() == 0 && mana(player).getMaxMana() == max, "without the set armour is " + player.getArmorValue() + " and max mana " + mana(player).getMaxMana());
        check(near(gained(player, -1), gain, 1), "without the set the mana regeneration did not go back");
    }

    private static final AbstractSpellPart[] COSTLY = {MethodTouch.INSTANCE, EffectHarm.INSTANCE, AugmentAmplify.INSTANCE, AugmentAmplify.INSTANCE};

    private double cast(ServerPlayer player) {
        mana(player).setMana(mana(player).getMaxMana());
        double paid = book(player, Vec3.atCenterOf(base.north(2).below()), COSTLY);
        advance(10);
        return paid;
    }

    private void robeDiscount() {
        var player = login("ATRobeCost");
        bigMana(player);
        double bare = cast(player);
        var pieces = List.of(ATRegistry.BRASS_MAGE_CIRCLET.get(), ATRegistry.BRASS_MAGE_ROBE.get(), ATRegistry.BRASS_MAGE_LEGGINGS.get(), ATRegistry.BRASS_MAGE_BOOTS.get());
        wear(player, new ItemStack(pieces.getFirst()));
        double one = cast(player);
        for (int i = 1; i < 4; i++) wear(player, new ItemStack(pieces.get(i)));
        double full = cast(player);
        for (ItemStack piece : List.copyOf(player.getInventory().armor)) takeOff(player, player.getEquipmentSlotForItem(piece));
        double after = cast(player);
        saw("a {} mana spell cost {} with one piece, {} with four, {} after", bare, one, full, after);
        check(near(bare - one, 3, 0.1), "one piece saved " + (bare - one) + " mana, wanted 3");
        check(near(bare - full, 12, 0.1), "the full set saved " + (bare - full) + " mana, wanted 12");
        check(near(after, bare, 0.1), "without the set the spell cost " + after + ", before it cost " + bare);
    }

    /** Lays out an Enchanting Apparatus for Ars's first armor upgrade and offers the armour with a right click. */
    private void robeUpgrade() {
        var player = login("ATRobeUpgrade");
        BlockPos core = base.north(4), apparatus = core.above();
        put(core, BlockRegistry.ARCANE_CORE_BLOCK.get().defaultBlockState());
        put(apparatus, BlockRegistry.ENCHANTING_APP_BLOCK.get().defaultBlockState());
        List<BlockPos> pedestals = List.of(apparatus.east(2), apparatus.west(2));
        for (BlockPos p : pedestals) {
            put(p, BlockRegistry.ARCANE_PEDESTAL.get().defaultBlockState());
            useOn(player, p, new ItemStack(Items.BLAZE_ROD));
        }
        var jar = sourceJar(core.north(3), 10000);
        var tile = (EnchantingApparatusTile) level.getBlockEntity(apparatus);
        for (var piece : List.of(ATRegistry.BRASS_MAGE_CIRCLET.get(), ATRegistry.BRASS_MAGE_ROBE.get(), ATRegistry.BRASS_MAGE_LEGGINGS.get(), ATRegistry.BRASS_MAGE_BOOTS.get())) {
            useOn(player, apparatus, new ItemStack(piece));
            advance(5);
            check(!tile.isCrafting && jar.getSource() == 10000, piece + " began an armor upgrade, " + jar.getSource() + " of 10000 Source left");
            check(player.getMainHandItem().is(piece), "the apparatus kept " + piece);
            player.getInventory().clearContent();
            if (tile.isCrafting) return;
            tile.setStack(ItemStack.EMPTY);
        }
        // Ars's own armour on the same altar shows the altar itself is right.
        useOn(player, apparatus, new ItemStack(ItemsRegistry.ARCANIST_BOOTS.get()));
        check(tile.isCrafting && jar.getSource() == 7500, "Arcanist Boots did not begin their upgrade, " + jar.getSource() + " of 10000 Source left");
        check(until(500, () -> !tile.isCrafting), "Arcanist Boots did not finish within 500 ticks");
        var holder = tile.getStack().get(DataComponentRegistry.ARMOR_PERKS);
        check(holder != null && holder.getTier() == 1, "Arcanist Boots came out as " + tile.getStack()
                + " with tier " + (holder == null ? "missing" : holder.getTier()) + ", expected tier 1");
    }

    // --- Threads ---

    /** Puts Threads in armour at a real Alteration Table and hands the armour back. */
    private ItemStack thread(ServerPlayer player, ItemStack armour, int tier, IPerk... perks) {
        BlockPos foot = base.east(6), head = foot.north();
        stand(player, base.east(6).south(2));
        if (!level.getBlockState(foot).is(BlockRegistry.ALTERATION_TABLE.get())) {
            useOn(player, foot.below(), new ItemStack(BlockRegistry.ALTERATION_TABLE.get()));
            if (!level.getBlockState(head).is(BlockRegistry.ALTERATION_TABLE.get())) throw new IllegalStateException("the Alteration Table was not placed");
        }
        player.getInventory().clearContent();
        armour.set(DataComponentRegistry.ARMOR_PERKS, new ArmorPerkHolder(null, List.of(), tier, new HashMap<>()));
        useOn(player, head, armour.copy());
        for (IPerk perk : perks) {
            useOn(player, foot, new ItemStack(PerkRegistry.getPerkItemMap().get(perk.getRegistryName())));
            if (!player.getMainHandItem().isEmpty()) throw new IllegalStateException(armour + " did not take " + perk.getRegistryName());
        }
        useOn(player, head, ItemStack.EMPTY);
        ItemStack back = ItemStack.EMPTY;
        for (int i = 0; i < 36; i++) if (player.getInventory().getItem(i).is(armour.getItem())) back = player.getInventory().removeItemNoUpdate(i);
        if (back.isEmpty()) throw new IllegalStateException("the Alteration Table kept the armour");
        stand(player, base);
        return back;
    }

    /** Armour whose first Thread sits in slot {@code grade}. */
    private ItemStack graded(ServerPlayer player, int grade, IPerk... perks) {
        ItemStack armour = new ItemStack(grade == 3 ? ItemsRegistry.ARCANIST_ROBES.get() : ItemsRegistry.ARCANIST_BOOTS.get());
        return thread(player, armour, grade - 1, perks);
    }

    private ItemStack casting() {
        var wand = wand(TTWandParts.ROD_SILVERWOOD, TTWandParts.CAP_VOID);
        TTItems.WAND.get().socketFocus(wand, WeaponSelfTest.harmFocus());
        WandVisHelper.fill(wand);
        return wand;
    }

    /** Centivis a wand really loses for one Source Focus cast. */
    private int zap(ServerPlayer player) {
        advance(60);
        ItemStack wand = casting();
        look(player, Vec3.atCenterOf(base.north(2).below()));
        int before = stored(wand);
        use(player, wand);
        int paid = before - stored(player.getMainHandItem());
        player.setItemInHand(net.minecraft.world.InteractionHand.MAIN_HAND, ItemStack.EMPTY);
        return paid;
    }

    private void revealingVis() {
        var player = login("ATReveal");
        int bare = zap(player);
        int[] want = {5, 8, 12};
        for (int grade = 1; grade <= 3; grade++) {
            ItemStack armour = graded(player, grade, ATPerks.THREAD_REVEALING);
            EquipmentSlot slot = player.getEquipmentSlotForItem(armour);
            wear(player, armour);
            int paid = zap(player);
            saw("slot {}: {} centivis, bare {}", grade, paid, bare);
            check(near(paid, bare * (1 - want[grade - 1] / 100.0), 4), "slot " + grade + " cast for " + paid + " centivis, bare " + bare + ", wanted " + want[grade - 1] + "% off");
            takeOff(player, slot);
        }
        check(zap(player) == bare, "with the armour off the discount stayed");
        check(bare > 60, "the cast is too cheap to see 5%: " + bare);
    }

    private void revealingSight() {
        var player = login("ATSight");
        check(!GogglesAccess.wearsRevealingGear(player), "a bare player already sees like goggles");
        for (int grade = 1; grade <= 3; grade++) {
            ItemStack armour = graded(player, grade, ATPerks.THREAD_REVEALING);
            EquipmentSlot slot = player.getEquipmentSlotForItem(armour);
            wear(player, armour);
            check(GogglesAccess.wearsRevealingGear(player), "a Thread of Revealing in slot " + grade + " does not show what goggles show");
            takeOff(player, slot);
            check(!GogglesAccess.wearsRevealingGear(player), "goggle sight stayed after the armour came off");
        }
    }

    private void runicWarding() {
        var player = login("ATWarding");
        bigMana(player);
        for (int grade = 1; grade <= 3; grade++) {
            ItemStack armour = graded(player, grade, ATPerks.THREAD_RUNIC_WARDING);
            EquipmentSlot slot = player.getEquipmentSlotForItem(armour);
            mana(player).setMana(mana(player).getMaxMana());
            wear(player, armour);
            double paid = 0;
            int gaps = 0;
            float most = 0;
            boolean up = false;
            for (int i = 0; i < 1000; i++) {
                double before = mana(player).getCurrentMana();
                tick();
                paid = Math.max(paid, before - mana(player).getCurrentMana());
                float shield = player.getAbsorptionAmount();
                up |= shield > 0;
                if (up && shield <= 0) gaps++;
                most = Math.max(most, shield);
            }
            saw("slot {}: shield {}, {} mana a charge, {} ticks without a shield in 50 s", grade, most, paid, gaps);
            float full = 4 * grade;
            check(near(most, 4 * grade, 0.01), "slot " + grade + " gave a shield of " + most + ", wanted " + 4 * grade);
            check(near(paid, 40, 5), "slot " + grade + " charged " + paid + " mana, wanted 40");
            check(gaps == 0, "slot " + grade + " left the wearer without a shield for " + gaps + " ticks");
            player.hurt(player.damageSources().generic(), 3);
            check(lost(player) == 0, "the shield let " + lost(player) + " damage through");
            check(until(320, () -> player.getAbsorptionAmount() >= full), "a struck shield did not fill up again");
            takeOff(player, slot);
            // The last charge was just paid and lasts 395 ticks.
            check(until(400, () -> player.getAbsorptionAmount() <= 0), "the shield stayed after the armour came off");
            player.setHealth(player.getMaxHealth());
        }
        wear(player, graded(player, 1, ATPerks.THREAD_RUNIC_WARDING));
        player.removeAllEffects();
        boolean free = false;
        for (int i = 0; i < 320; i++) {
            mana(player).setMana(10);
            tick();
            free |= i > 20 && player.getAbsorptionAmount() > 0;
        }
        check(!free, "a wearer with no mana still got a shield");
    }

    /** Thaumaturge itself takes a point of Temporary Warp each time a player has been online for another 2,000 ticks. */
    private static int decay(ServerPlayer player) {
        return player.tickCount % 2000 == 0 ? 1 : 0;
    }

    private void warpWarding() {
        var player = login("ATWarp");
        bigMana(player);
        var warp = WarpHelper.getWarp(player);
        for (int grade = 1; grade <= 3; grade++) {
            ItemStack armour = graded(player, grade, ATPerks.THREAD_WARP_WARDING);
            EquipmentSlot slot = player.getEquipmentSlotForItem(armour);
            wear(player, armour);
            WarpHelper.addWarp(player, 20 - warp.get(WarpType.TEMPORARY), WarpType.TEMPORARY);
            int every = grade == 3 ? 160 : 260;
            double surge = 0;
            int before = warp.get(WarpType.TEMPORARY), own = 0;
            for (int i = 0; i < every * 3; i++) {
                if (i % 40 == 0) mana(player).setMana(20);
                double had = mana(player).getCurrentMana();
                tick();
                own += decay(player);
                if (i % 40 != 39) surge = Math.max(surge, mana(player).getCurrentMana() - had);
            }
            int calmed = before - own - warp.get(WarpType.TEMPORARY);
            saw("slot {}: {} Warp in {} ticks and {} by itself, best mana tick {}", grade, calmed, every * 3, own, surge);
            check(calmed == 3, "slot " + grade + " calmed " + calmed + " Warp in " + every * 3 + " ticks, wanted 3");
            if (grade == 3) check(surge >= 25, "slot 3 gave " + surge + " mana for a point of Warp, wanted 25");
            else check(surge < 25, "slot " + grade + " gave " + surge + " mana");
            takeOff(player, slot);
        }
        int before = warp.get(WarpType.TEMPORARY);
        for (int i = 0; i < 540; i++) {
            tick();
            before -= decay(player);
        }
        check(warp.get(WarpType.TEMPORARY) == before, "with the armour off Warp fell from " + before + " to " + warp.get(WarpType.TEMPORARY));
    }

    private void siphoning() {
        var player = login("ATSiphon");
        bigMana(player);
        double[] want = {1.15, 1.25, 1.40};
        int full = Math.max(1, AuraHelper.getAuraBase(level, player.blockPosition()));
        for (int grade = 1; grade <= 3; grade++) {
            ItemStack armour = graded(player, grade, ATPerks.THREAD_AURA_SIPHONING);
            EquipmentSlot slot = player.getEquipmentSlotForItem(armour);
            wear(player, armour);
            advance(65);
            double thin = gained(player, full * 0.4F), rich = gained(player, full);
            saw("slot {}: {} mana in thin aura, {} in healthy", grade, thin, rich);
            check(near(rich / thin, want[grade - 1], 0.03), "slot " + grade + " multiplied regeneration by " + rich / thin + ", wanted " + want[grade - 1]);
            takeOff(player, slot);
        }
        double thin = gained(player, full * 0.4F), rich = gained(player, full);
        check(near(rich / thin, 1, 0.02), "with the armour off healthy aura still multiplied regeneration by " + rich / thin);
    }

    // --- Ring of Dual Resonance ---

    private void putRing(ServerPlayer player) {
        use(player, new ItemStack(ATRegistry.RING_DUAL_RESONANCE.get()));
        if (CuriosApi.getCuriosInventory(player).orElseThrow().findFirstCurio(ATRegistry.RING_DUAL_RESONANCE.get()).isEmpty()) {
            throw new IllegalStateException("the ring did not go on with a right click");
        }
        advance(5);
    }

    private void dropRing(ServerPlayer player) {
        CuriosApi.getCuriosInventory(player).orElseThrow().findFirstCurio(ATRegistry.RING_DUAL_RESONANCE.get())
                .ifPresent(at -> CuriosApi.getCuriosInventory(player).orElseThrow().setEquippedCurio(at.slotContext().identifier(), at.slotContext().index(), ItemStack.EMPTY));
        advance(5);
    }

    private void ring() {
        var player = login("ATRing");
        bigMana(player);
        double mana = cast(player);
        advance(110);
        int vis = zap(player);
        advance(110);
        putRing(player);
        double ringMana = cast(player);
        advance(110);
        int ringVis = zap(player);
        advance(110);
        double small = book(player, Vec3.atCenterOf(base.north(2).below()), MethodTouch.INSTANCE, EffectHarm.INSTANCE);
        dropRing(player);
        double afterMana = cast(player);
        int afterVis = zap(player);
        saw("mana {} with the ring {}, small spell {}, centivis {} with the ring {}", mana, ringMana, small, vis, ringVis);
        double save = Math.max(4, Math.round(mana * 0.08));
        check(near(mana - ringMana, save, 0.6), "the ring saved " + (mana - ringMana) + " of " + mana + " mana, wanted " + save);
        check(near(small, 16, 0.6), "a 20 mana spell cost " + small + " with the ring, wanted 16");
        // The void cap asks 80% and the ring takes 8 points off that.
        double cap = TTWandParts.CAP_VOID.get().costModifier(primals().getFirst());
        check(near(ringVis / (double) vis, (cap - 0.08) / cap, 0.02), "the ring cut " + vis + " centivis to " + ringVis + ", cap " + cap);
        check(near(afterMana, mana, 0.1) && afterVis == vis, "after taking the ring off a cast cost " + afterMana + " mana and " + afterVis + " centivis");
    }

    private void weaving() {
        var player = login("ATWeave");
        bigMana(player);
        putRing(player);
        advance(110);
        int plain = zap(player);
        double woven = cast(player);
        advance(110);
        double cost = cast(player);
        int wovenVis = zap(player);
        int second = zap(player);
        cast(player);
        advance(110);
        int late = zap(player);
        cast(player);
        dropRing(player);
        int off = zap(player);
        saw("vis: plain {}, after a spell {}, again {}, too late {}, ring off {}; mana: plain {}, after a focus {}", plain, wovenVis, second, late, off, cost, woven);
        check(near(wovenVis, plain * 0.8, 3), "a focus after an Ars spell cost " + wovenVis + " centivis, plain " + plain + ", wanted 20% off");
        check(near(second, plain, 2), "the second focus cast was still cheap: " + second);
        check(near(late, plain, 2), "the bonus outlived its 5 seconds: " + late);
        check(near(woven, cost * 0.8, 1), "an Ars spell after a focus cost " + woven + " mana, plain " + cost + ", wanted 20% off");
        check(off > plain, "with the ring off a focus after an Ars spell cost " + off + ", with it " + plain);
    }

    // --- spell boots ---

    /** Writes a spell into gear at a real Scribe's Table with a Spell Parchment. */
    private ItemStack inscribe(ServerPlayer player, ItemStack gear, AbstractSpellPart... parts) {
        BlockPos foot = base.west(6), head = foot.north();
        stand(player, foot.south(2));
        useOn(player, foot.below(), new ItemStack(BlockRegistry.SCRIBES_BLOCK.get()));
        if (!level.getBlockState(head).is(BlockRegistry.SCRIBES_BLOCK.get())) throw new IllegalStateException("the Scribe's Table was not placed");
        useOn(player, head, gear.copy());
        var parchment = new ItemStack(ItemsRegistry.SPELL_PARCHMENT.get());
        parchment.set(DataComponentRegistry.SPELL_CASTER.get(), new SpellCaster().setSpell(new Spell(parts)));
        useOn(player, head, parchment);
        useOn(player, head, ItemStack.EMPTY);
        ItemStack back = ItemStack.EMPTY;
        for (ItemEntity lying : level.getEntitiesOfClass(ItemEntity.class, new AABB(foot).inflate(5), e -> e.getItem().is(gear.getItem()))) {
            back = lying.getItem().copy();
            lying.discard();
        }
        if (back.isEmpty()) throw new IllegalStateException("the Scribe's Table did not give the gear back");
        player.getInventory().clearContent();
        stand(player, base);
        return back;
    }

    private boolean dug() {
        return level.getBlockState(base.below()).isAir();
    }

    /** One fall on whole ground: whether the block under the feet broke, and the Vis it took. */
    private record Drop(boolean broke, float vis) {}

    private Drop land(ServerPlayer player, double height, boolean dive, float aura) throws Exception {
        advance(30);
        put(base.below(), Blocks.STONE.defaultBlockState());
        player.setHealth(player.getMaxHealth());
        // A dive can trigger before the final movement packet. Hold natural regen for the complete fall.
        aura(base, aura);
        float before = vis(base);
        stillAura(level, base, () -> fall(player, base, height, dive));
        Drop drop = new Drop(dug(), before - vis(base));
        put(base.below(), Blocks.STONE.defaultBlockState());
        stand(player, base);
        return drop;
    }

    private void falling(String name, ItemStack boots, boolean dive) throws Exception {
        var player = login(name);
        wear(player, inscribe(player, boots, MethodTouch.INSTANCE, EffectBreak.INSTANCE));
        Drop high = land(player, 6, dive, 100), other = land(player, dive ? 6 : 2, false, 100), thin = land(player, 6, dive, 0);
        ItemStack worn = player.getItemBySlot(EquipmentSlot.FEET).copy();
        takeOff(player, EquipmentSlot.FEET);
        Drop bare = land(player, 6, dive, 100);
        saw("landing {}, {} {}, no aura {}, boots off {}", high, dive ? "no dive" : "short fall", other, thin, bare);
        check(!worn.isEmpty() && high.broke, "landing did not cast the Break written in the boots");
        check(near(high.vis, 1, 0.3), "the landing spell took " + high.vis + " Vis, wanted 1");
        check(!other.broke, (dive ? "landing without a dive" : "a 2 block fall") + " cast the spell");
        check(!thin.broke, "the boots cast with no Vis in the aura");
        check(!bare.broke, "the spell still cast with the boots off");
    }

    private void traveller() throws Exception {
        falling("ATTraveller", new ItemStack(TTItems.TRAVELLER_BOOTS.get()), false);
    }

    private void meteor() throws Exception {
        falling("ATMeteor", new ItemStack(item("thaumaturgicexploration:meteor_boots")), true);
    }

    private void comet() {
        var player = login("ATComet");
        wear(player, inscribe(player, new ItemStack(item("thaumaturgicexploration:comet_boots")), MethodTouch.INSTANCE, EffectHarm.INSTANCE));
        var golem = mob(EntityType.IRON_GOLEM, base.north(4), true);
        // Keep the 100th sprint tick away from the aura's 20-tick refresh.
        advance((int) Math.floorMod(8 - level.getGameTime(), 20));
        aura(base, 100);
        player.setSprinting(true);
        int ticks = 0;
        float low = vis(base), paid = 0;
        while (lost(golem) == 0 && ticks < 300) {
            low = vis(base);
            tick();
            paid = low - vis(base);
            ticks++;
        }
        float hit = lost(golem);
        advance(120);
        float held = lost(golem);
        player.setSprinting(false);
        advance(5);
        golem.setHealth(golem.getMaxHealth());
        player.setSprinting(true);
        advance(60);
        float early = lost(golem);
        advance(60);
        float again = lost(golem);
        player.setSprinting(false);
        saw("cast after {} ticks for {} damage and {} Vis, held {}, new run {} early {} late", ticks, hit, paid, held, early, again);
        check(hit > 0 && ticks >= 95 && ticks <= 106, "the full sprint cast came after " + ticks + " ticks with " + hit + " damage, full speed takes 100");
        check(near(paid, 1, 0.3), "the sprint spell took " + paid + " Vis, wanted 1");
        check(held == hit, "one long sprint cast more than once: " + hit + " then " + held);
        check(early == 0 && again > 0, "a new run did " + early + " before full speed and " + again + " after");
        takeOff(player, EquipmentSlot.FEET);
        golem.setHealth(golem.getMaxHealth());
        player.setSprinting(true);
        advance(130);
        check(lost(golem) == 0, "the spell still cast with the boots off");
        check(near(player.getAttribute(Attributes.MOVEMENT_SPEED).getBaseValue(), 0.1, 0.001), "base speed changed");
    }

    private void bootThreads() {
        for (String id : new String[] {"meteor_boots", "comet_boots"}) {
            var player = login("ATThread" + id.charAt(0));
            bigMana(player);
            ItemStack boots = thread(player, new ItemStack(item("thaumaturgicexploration:" + id)), 2,
                    ATPerks.THREAD_WARP_WARDING, ATPerks.THREAD_RUNIC_WARDING, ATPerks.THREAD_REVEALING);
            int bare = zap(player);
            wear(player, boots);
            var warp = WarpHelper.getWarp(player);
            WarpHelper.addWarp(player, 5, WarpType.TEMPORARY);
            int before = warp.get(WarpType.TEMPORARY);
            float shield = 0;
            for (int i = 0; i < 340; i++) {
                tick();
                shield = Math.max(shield, player.getAbsorptionAmount());
            }
            int paid = zap(player);
            saw("{}: Warp {} to {}, shield {}, centivis {} to {}", id, before, warp.get(WarpType.TEMPORARY), shield, bare, paid);
            check(near(paid, bare * 0.95, 4), id + " with Revealing in slot 1 cast for " + paid + " centivis, bare " + bare);
            check(warp.get(WarpType.TEMPORARY) < before, "Warp Warding does nothing in " + id);
            check(shield >= 8, "Runic Warding in " + id + " gave a shield of " + shield + ", wanted 8");
            takeOff(player, EquipmentSlot.FEET);
            check(until(400, () -> player.getAbsorptionAmount() <= 0), "Runic Warding of " + id + " stayed after they came off");
            int off = zap(player);
            check(off == bare, "without " + id + " a cast cost " + off + " centivis, before " + bare);
            logout(player);
        }
    }

    /** Loads the crossover table with another {@code thread_tiers}, as a data pack and /reload do. */
    private void bootSlots() throws ReflectiveOperationException {
        var table = ATCrossoverTables.TABLE;
        var install = table.getClass().getDeclaredMethod("install", Map.class);
        install.setAccessible(true);
        Map<ResourceLocation, JsonObject> was = new HashMap<>(table.rawEntries()), pack = new HashMap<>(was);
        ItemStack boots = new ItemStack(item("thaumaturgicexploration:meteor_boots"));
        var threads = new ArmorPerkHolder(null, List.of(), 2, new HashMap<>());
        check(threads.getSlotsForTier(boots).size() == 3, "fully upgraded boots have " + threads.getSlotsForTier(boots).size() + " slots, wanted 3");
        try {
            for (int tiers = 1; tiers <= 2; tiers++) {
                JsonObject file = new JsonObject();
                file.addProperty("thread_tiers", tiers);
                pack.put(ATCrossoverTables.id("exploration"), file);
                install.invoke(table, pack);
                check(threads.getSlotsForTier(boots).size() == tiers, "thread_tiers " + tiers + " gave " + threads.getSlotsForTier(boots).size() + " slots");
            }
        } finally {
            install.invoke(table, was);
        }
        check(threads.getSlotsForTier(boots).size() == 3, "the slots did not come back with the table");
    }
}
