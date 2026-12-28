package com.arsthaumaturgia;

import com.arsthaumaturgia.item.SpellboundGear;
import com.arsthaumaturgia.registry.ATRegistry;
import com.arsthaumaturgia.weapon.golem.WeaponBurst;
import com.arsthaumaturgia.weapon.spell.WeaponSpells;
import com.arsthaumaturgia.weapon.thrown.LoomThrownContent;
import com.arsthaumaturgia.weapon.thrown.WeaversShuttle;
import com.arsthaumaturgia.weapon.whip.CordBlocks;
import com.arsthaumaturgia.weapon.whip.CordRest;
import com.hollingsworth.arsnouveau.api.spell.Spell;
import com.hollingsworth.arsnouveau.api.spell.SpellCaster;
import com.hollingsworth.arsnouveau.common.block.ScribesBlock;
import com.hollingsworth.arsnouveau.common.block.ThreePartBlock;
import com.hollingsworth.arsnouveau.common.block.tile.ScribesTile;
import com.hollingsworth.arsnouveau.common.block.tile.SourceJarTile;
import com.hollingsworth.arsnouveau.common.spell.effect.EffectHeal;
import com.hollingsworth.arsnouveau.common.spell.method.MethodSelf;
import com.hollingsworth.arsnouveau.setup.registry.BlockRegistry;
import com.hollingsworth.arsnouveau.setup.registry.DataComponentRegistry;
import com.hollingsworth.arsnouveau.setup.registry.ItemsRegistry;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.entity.player.ItemTooltipEvent;
import net.minecraft.world.phys.EntityHitResult;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.Item;
import net.minecraft.network.chat.Component;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.LightLayer;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;

import java.util.ArrayList;
import java.util.List;
import java.util.stream.Stream;

/** The Weaver's Shuttle thrown and called back by a real player, and the spell a boss weapon holds. */
final class LoomThrownSelfTest extends StageSelfTest {
    private static final List<String> WEAPONS = List.of("prism_flail", "threadbinder", "weavers_shuttle", "golem_lance", "source_maul",
            "fourfold_glaive", "hierophants_quill", "manuscript_fan", "inkwell_blade", "spell_whip", "oathbound_spear", "chakram_a", "lance_b");
    /** Weapons that take Source each time a spell is written on them. */
    private static final List<String> WRITTEN = Stream.concat(WEAPONS.stream(), Stream.of("spellguard_blade", "wildroot_bow")).toList();

    private LoomThrownSelfTest(ServerLevel level, List<String> failures) throws ReflectiveOperationException {
        super(level, failures, "loom thrown");
    }

    static void run(ServerLevel level, List<String> failures) throws ReflectiveOperationException {
        PiecesSelfTest.held(failures, "weavers_shuttle");
        ShuttleThreadPhysics.run(failures);
        if (LoomThrownContent.REGISTER.on()) new LoomThrownSelfTest(level, failures).play();
    }

    @Override
    void scenes() {
        scene("shuttle sticks and comes back", this::roundTrip);
        scene("shuttle spell on a block", this::spellOnBlock);
        scene("shuttle spell on a creature", this::spellOnCreature);
        scene("shuttle saved in a wall", this::saved);
        scene("blocks the shuttle thread lies on", this::threadBlocks);
        scene("light on a cord in a block", this::cordLight);
        scene("spells held by boss weapons", this::held);
        scene("self spell in a weapon", this::self);
        scene("one move over two creatures", this::burst);
        scene("source to write a spell", this::writing);
    }

    private static ItemStack shuttle(boolean spell) {
        ItemStack stack = new ItemStack(LoomThrownContent.WEAVERS_SHUTTLE.get());
        if (spell) stack.set(ATRegistry.BOUND_ARS_SPELL.get(), WeaponSelfTest.harm());
        return stack;
    }

    private void wall() {
        for (BlockPos pos : BlockPos.betweenClosed(base.north(10).west(2), base.north(10).east(2).above(4))) {
            put(pos.immutable(), Blocks.STONE.defaultBlockState());
        }
    }

    private WeaversShuttle toss(ServerPlayer player, ItemStack stack) {
        player.setItemInHand(InteractionHand.MAIN_HAND, stack);
        look(player, Vec3.atCenterOf(base.north(10).above()));
        player.gameMode.useItem(player, level, player.getMainHandItem(), InteractionHand.MAIN_HAND);
        check(player.getMainHandItem().isEmpty(), "the thrown shuttle stayed in the hand");
        var out = level.getEntitiesOfClass(WeaversShuttle.class, new AABB(base).inflate(20));
        if (out.size() != 1) throw new IllegalStateException(out.size() + " shuttles in the air, wanted 1");
        return out.getFirst();
    }

    /** Uses an empty hand and waits until the shuttle is back in it. */
    private void call(ServerPlayer player) {
        check(player.getMainHandItem().isEmpty(), "the hand was not empty for the call");
        WeaversShuttle.call(player);
        check(until(80, () -> player.getMainHandItem().is(LoomThrownContent.WEAVERS_SHUTTLE.get())), "the shuttle did not come back when called");
    }

    private void roundTrip() {
        var player = login("ATShuttle");
        wall();
        var thrown = toss(player, shuttle(false));
        check(until(40, thrown::isStuck), "the shuttle did not stick in the wall");
        player.setShiftKeyDown(true);
        advance(20);
        player.setShiftKeyDown(false);
        advance(5);
        check(thrown.isAlive() && thrown.isStuck(), "sneaking called the shuttle");
        player.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(Blocks.STONE));
        WeaversShuttle.call(player);
        advance(5);
        check(thrown.isStuck(), "the shuttle answered a call from a full hand");
        player.setItemInHand(InteractionHand.MAIN_HAND, ItemStack.EMPTY);
        WeaversShuttle.call(login("ATShuttleOther"));
        advance(5);
        check(thrown.isStuck(), "the shuttle answered another player");
        List<Mob> golems = new ArrayList<>();
        for (int i : new int[] {3, 5, 7}) golems.add(mob(EntityType.IRON_GOLEM, base.north(i), true));
        call(player);
        for (Mob golem : golems) check(near(lost(golem), 8, 0.01F), "a golem on the way home lost " + lost(golem) + " health, wanted 8");
        check(player.getMainHandItem().getDamageValue() == 1, "a throw cost " + player.getMainHandItem().getDamageValue() + " wear, wanted 1");
    }

    private void spellOnBlock() throws Exception {
        var player = login("ATShuttleBlock");
        wall();
        stillAura(level, player.blockPosition(), () -> {
            aura(player.blockPosition(), 100);
            float before = vis(player.blockPosition());
            var thrown = toss(player, shuttle(true));
            check(until(40, thrown::isStuck), "the shuttle did not stick in the wall");
            advance(30);
            float paid = before - vis(player.blockPosition());
            check(near(paid, WeaponSelfTest.price(), 0.3F), "landing took " + paid + " Vis, the spell costs " + WeaponSelfTest.price());
            call(player);
            paid = before - vis(player.blockPosition());
            check(near(paid, WeaponSelfTest.price(), 0.3F), "after coming home the throw had taken " + paid + " Vis");
            check(SpellboundGear.spell(player.getMainHandItem()) != null, "the shuttle came back without its spell");
        });
    }

    private void spellOnCreature() throws Exception {
        var player = login("ATShuttleMob");
        wall();
        var golem = mob(EntityType.IRON_GOLEM, base.north(6), true);
        stillAura(level, player.blockPosition(), () -> {
            aura(player.blockPosition(), 100);
            float before = vis(player.blockPosition());
            var thrown = toss(player, shuttle(true));
            check(until(60, thrown::isStuck), "the shuttle did not land after it struck the golem");
            float first = lost(golem);
            check(first >= 11, "the shuttle with Harm did " + first + " damage, wanted 8 and the spell");
            advance(30);
            call(player);
            float paid = before - vis(player.blockPosition());
            saw("{} damage out, {} in all, {} Vis", first, lost(golem), paid);
            check(near(paid, WeaponSelfTest.price(), 0.3F), "one throw took " + paid + " Vis, the spell costs " + WeaponSelfTest.price());
            check(lost(golem) <= first + 8.01F, "the way home did " + (lost(golem) - first) + " damage, at most 8 wanted");
        });
    }

    private void threadBlocks() {
        BlockPos at = base.north(3).above();
        lies(at, Blocks.STONE, 1, 1);
        lies(at, Blocks.STONE_SLAB, 1, 0.5);
        lies(at, Blocks.OAK_STAIRS, 2, 1);
        lies(at, Blocks.GLASS, 1, 1);
        lies(at, Blocks.SOUL_SAND, 1, 1);
        lies(at, Blocks.SNOW, 1, 0.125);
        lies(at, Blocks.OAK_FENCE, 1, 1);
        lies(at, Blocks.WATER, 0, 0);
        lies(at, Blocks.SHORT_GRASS, 0, 0);
        lies(at, Blocks.AIR, 0, 0);
    }

    private void lies(BlockPos at, Block block, int boxes, double top) {
        put(at, block.defaultBlockState());
        double[][] found = new CordBlocks(level).boxes(at.getX(), at.getY(), at.getZ());
        double most = 0;
        for (double[] box : found) most = Math.max(most, box[4] - at.getY());
        check(found.length == boxes && Math.abs(most - top) < 1.0E-6, block + " holds the thread up at " + most + " with " + found.length + " boxes, wanted " + top + " with " + boxes);
    }

    /** A link that dips into the ground has the light above it and is not black. */
    private void cordLight() {
        BlockPos ground = base.north(3).above(2), over = ground.above();
        put(ground, Blocks.STONE.defaultBlockState());
        put(over, Blocks.TORCH.defaultBlockState());
        check(until(40, () -> level.getBrightness(LightLayer.BLOCK, over) == 14), "the torch gives no light");
        int inside = CordRest.light(level, ground), above = CordRest.light(level, over);
        check((inside >> 4 & 15) == 14 && (above >> 4 & 15) == 14, "a cord in the ground under a torch has light " + (inside >> 4 & 15) + ", above it " + (above >> 4 & 15));
        check(inside >> 20 == above >> 20, "a cord in the ground has sky light " + (inside >> 20) + ", above it " + (above >> 20));
    }

    private void saved() {
        var player = login("ATShuttleSave");
        wall();
        var thrown = toss(player, shuttle(true));
        check(until(40, thrown::isStuck), "the shuttle did not stick in the wall");
        CompoundTag tag = new CompoundTag();
        check(thrown.saveAsPassenger(tag), "the shuttle is not saved");
        thrown.discard();
        if (!(EntityType.create(tag, level).orElse(null) instanceof WeaversShuttle loaded)) {
            check(false, "a saved shuttle did not load as a shuttle");
            return;
        }
        level.addFreshEntity(loaded);
        advance(5);
        check(loaded.isStuck(), "a loaded shuttle was no longer in the wall");
        call(player);
    }

    private void held() throws Exception {
        var player = login("ATHeldSpell");
        var golem = mob(EntityType.IRON_GOLEM, base.north(3), true);
        var focus = WeaponSelfTest.harmFocus();
        String written = Component.translatable("tooltip.ars_thaumaturgia.gear_inscribed", WeaponSelfTest.harm().getDisplayString()).getString();
        player.setItemInHand(InteractionHand.OFF_HAND, focus);
        stillAura(level, player.blockPosition(), () -> {
            for (String id : WEAPONS) {
                ItemStack weapon = new ItemStack(BuiltInRegistries.ITEM.get(ArsThaumaturgia.id(id)));
                if (weapon.isEmpty()) continue;
                check(weapon.is(SpellboundGear.TAG), id + " can't take a spell at the Scribe's Table");
                golem.setHealth(golem.getMaxHealth());
                aura(player.blockPosition(), 100);
                float full = vis(player.blockPosition());
                check(!WeaponSpells.struck(player, weapon, golem) && !WeaponSpells.cast(player, weapon, new EntityHitResult(golem)) && lost(golem) == 0
                        && vis(player.blockPosition()) == full, id + " without a spell cast the focus in the other hand");
                check(!player.getCooldowns().isOnCooldown(focus.getItem()), id + " put the focus in the other hand on cooldown");
                check(!tooltip(player, weapon).contains(written), id + " shows a spell it does not hold");
                weapon.set(ATRegistry.BOUND_ARS_SPELL.get(), WeaponSelfTest.harm());
                List<String> lines = tooltip(player, weapon);
                check(lines.contains(written), id + " does not show its spell: " + lines);
                String when = Component.translatable("tooltip.ars_thaumaturgia.spellbound." + SpellboundGear.trigger(weapon)).getString();
                check(lines.contains(when) && !when.contains("spellbound."), id + " does not say when it casts: " + lines);
                aura(player.blockPosition(), 0);
                check(!WeaponSpells.struck(player, weapon, golem) && lost(golem) == 0, id + " cast with no Vis in the aura");
                aura(player.blockPosition(), 100);
                float before = vis(player.blockPosition());
                check(WeaponSpells.struck(player, weapon, golem), id + " did not cast its spell");
                check(lost(golem) >= 3, id + " did " + lost(golem) + " damage with Harm");
                check(!WeaponSpells.struck(player, weapon, golem), id + " cast twice in one tick");
                check(!player.getCooldowns().isOnCooldown(weapon.getItem()), id + " can't be used after it cast");
                float paid = before - vis(player.blockPosition());
                check(near(paid, WeaponSelfTest.price(), 0.3F), id + " took " + paid + " Vis, the spell costs " + WeaponSelfTest.price());
            }
        });
    }

    private static List<String> tooltip(ServerPlayer player, ItemStack stack) {
        var event = new ItemTooltipEvent(stack, player, new ArrayList<>(), TooltipFlag.NORMAL, Item.TooltipContext.of(player.level()));
        NeoForge.EVENT_BUS.post(event);
        return event.getToolTip().stream().map(Component::getString).toList();
    }

    private void self() {
        var player = login("ATSelfSpell");
        var golem = mob(EntityType.IRON_GOLEM, base.north(3), true);
        ItemStack weapon = shuttle(false);
        weapon.set(ATRegistry.BOUND_ARS_SPELL.get(), new Spell(MethodSelf.INSTANCE, EffectHeal.INSTANCE));
        aura(player.blockPosition(), 100);
        player.setHealth(4);
        golem.setHealth(50);
        check(WeaponSpells.struck(player, weapon, golem), "the Self spell was not cast");
        check(player.getHealth() > 4 && golem.getHealth() == 50,
                "a Self heal left the holder at " + player.getHealth() + " health and the golem at " + golem.getHealth());
        var focus = new ItemStack(ATRegistry.SOURCE_FOCUS_ARCHMAGE.get());
        check(ATRegistry.SOURCE_FOCUS_ARCHMAGE.get().bindSpell(focus, SpellboundGear.spell(weapon), null), "a focus did not take a Self spell");
        player.setItemInHand(InteractionHand.OFF_HAND, focus);
        player.setHealth(4);
        check(!WeaponSpells.struck(player, shuttle(false), golem) && player.getHealth() == 4 && golem.getHealth() == 50,
                "a weapon without a spell cast the Self spell of a focus in the other hand");
    }

    /** One move over two creatures casts on both, and leaves the cooldowns it found alone. */
    private void burst() throws Exception {
        var player = login("ATBurstSpell");
        var one = mob(EntityType.IRON_GOLEM, base.north(3), true);
        var two = mob(EntityType.IRON_GOLEM, base.north(3).east(3), true);
        ItemStack weapon = shuttle(false);
        stillAura(level, player.blockPosition(), () -> {
            aura(player.blockPosition(), 200);
            weapon.set(ATRegistry.BOUND_ARS_SPELL.get(), WeaponSelfTest.harm());
            player.setItemInHand(InteractionHand.OFF_HAND, WeaponSelfTest.harmFocus());
            player.getCooldowns().addCooldown(weapon.getItem(), 200);
            float before = vis(player.blockPosition());
            int cast = WeaponBurst.cast(player, weapon, List.of(one, two));
            float paid = before - vis(player.blockPosition());
            check(cast == 2 && lost(one) >= 3 && lost(two) >= 3, "a move over two creatures cast " + cast + " times");
            check(near(paid, 2 * WeaponSelfTest.price(), 0.5F), "two casts took " + paid + " Vis");
            check(player.getCooldowns().isOnCooldown(weapon.getItem()),
                    "a move took away a cooldown that was not its own");
            check(WeaponBurst.cast(player, weapon, List.of(one, two)) == 0, "a second move cast during the cooldown");
            check(WeaponBurst.cast(player, shuttle(false), List.of(one, two)) == 0, "a move cast the focus in the other hand");

            ItemStack heal = new ItemStack(BuiltInRegistries.ITEM.get(ArsThaumaturgia.id("golem_lance")));
            heal.set(ATRegistry.BOUND_ARS_SPELL.get(), new Spell(MethodSelf.INSTANCE, EffectHeal.INSTANCE));
            check(WeaponBurst.cast(player, heal, List.of(one, two)) == 1, "a move over two creatures did not cast its Self spell once");
        });
    }

    /** Uses a parchment with this spell on the table and returns the item that lies on it. */
    private ItemStack write(ServerPlayer player, BlockPos desk, Spell spell) {
        var paper = new ItemStack(ItemsRegistry.SPELL_PARCHMENT.get());
        paper.set(DataComponentRegistry.SPELL_CASTER.get(), new SpellCaster().setSpell(spell));
        player.setItemInHand(InteractionHand.MAIN_HAND, paper);
        player.gameMode.useItemOn(player, level, paper, InteractionHand.MAIN_HAND,
                new BlockHitResult(Vec3.atCenterOf(desk), Direction.UP, desk, false));
        return ((ScribesTile) level.getBlockEntity(desk)).getStack();
    }

    private void writing() {
        var player = login("ATSpellWrite");
        BlockPos desk = base.north(2), at = desk.east(3);
        put(desk, BlockRegistry.SCRIBES_BLOCK.get().defaultBlockState().setValue(ScribesBlock.PART, ThreePartBlock.HEAD));
        put(at, BlockRegistry.SOURCE_JAR.get().defaultBlockState());
        var table = (ScribesTile) level.getBlockEntity(desk);
        var jar = (SourceJarTile) level.getBlockEntity(at);
        Spell harm = WeaponSelfTest.harm(), heal = new Spell(MethodSelf.INSTANCE, EffectHeal.INSTANCE);
        for (String id : WRITTEN) {
            ItemStack weapon = new ItemStack(BuiltInRegistries.ITEM.get(ArsThaumaturgia.id(id)));
            if (weapon.isEmpty()) continue;
            table.setStack(weapon);
            jar.setSource(999);
            check(SpellboundGear.spell(write(player, desk, harm)) == null && jar.getSource() == 999, id + " took a spell with 999 Source in the jar");
            jar.setSource(2500);
            check(harm.equals(SpellboundGear.spell(write(player, desk, harm))), id + " did not take a spell for 1,000 Source");
            check(jar.getSource() == 1500, id + ": the jar held " + jar.getSource() + " Source after one spell, wanted 1500");
            write(player, desk, harm);
            check(jar.getSource() == 1500, id + ": writing the same spell again took Source");
            check(heal.equals(SpellboundGear.spell(write(player, desk, heal))) && jar.getSource() == 500, id + ": a new spell left " + jar.getSource() + " Source, wanted 500");
        }
        table.setStack(new ItemStack(BuiltInRegistries.ITEM.get(ResourceLocation.parse("thaumaturge:traveller_boots"))));
        jar.setSource(0);
        check(harm.equals(SpellboundGear.spell(write(player, desk, harm))), "boots asked for Source");
        player.setGameMode(GameType.CREATIVE);
        table.setStack(shuttle(false));
        check(harm.equals(SpellboundGear.spell(write(player, desk, harm))), "a creative player had to pay Source");
        table.setStack(ItemStack.EMPTY);
    }
}
