package com.arsthaumaturgia;

import com.arsthaumaturgia.critter.BuddingVisCrystalBlock;
import com.arsthaumaturgia.critter.CritterJarBehaviors;
import com.arsthaumaturgia.critter.EssentiaCourierBehavior;
import com.arsthaumaturgia.critter.SourcestoneBulwark;
import com.arsthaumaturgia.critter.WixieCrucibleCapBlockEntity;
import com.arsthaumaturgia.registry.ATCritters;
import com.arsthaumaturgia.registry.ATRegistry;
import com.hollingsworth.arsnouveau.api.registry.RitualRegistry;
import com.hollingsworth.arsnouveau.api.source.ISourceCap;
import com.hollingsworth.arsnouveau.common.block.tile.MobJarTile;
import com.hollingsworth.arsnouveau.common.block.tile.RitualBrazierTile;
import com.hollingsworth.arsnouveau.common.block.tile.WixieCauldronTile;
import com.hollingsworth.arsnouveau.common.entity.EntityWixie;
import com.hollingsworth.arsnouveau.common.entity.Starbuncle;
import com.hollingsworth.arsnouveau.common.network.PacketDispelFamiliars;
import com.hollingsworth.arsnouveau.common.network.PacketSummonFamiliar;
import com.hollingsworth.arsnouveau.setup.registry.BlockRegistry;
import com.hollingsworth.arsnouveau.setup.registry.ItemsRegistry;
import com.leclowndu93150.thaumaturge.api.aspect.AspectInstance;
import com.leclowndu93150.thaumaturge.api.aspect.IAspect;
import com.leclowndu93150.thaumaturge.api.aura.AuraHelper;
import com.leclowndu93150.thaumaturge.api.essentia.EssentiaCrystalAccess;
import com.leclowndu93150.thaumaturge.api.golems.parts.GolemMaterial;
import com.leclowndu93150.thaumaturge.api.golems.seals.SealPos;
import com.leclowndu93150.thaumaturge.api.golems.seals.SealType;
import com.leclowndu93150.thaumaturge.api.spell.CastStyle;
import com.leclowndu93150.thaumaturge.api.spell.Spell;
import com.leclowndu93150.thaumaturge.api.spell.SpellNode;
import com.leclowndu93150.thaumaturge.api.spell.Spells;
import com.leclowndu93150.thaumaturge.api.warp.WarpHelper;
import com.leclowndu93150.thaumaturge.api.warp.WarpType;
import com.leclowndu93150.thaumaturge.content.crucible.BlockEntityCrucible;
import com.leclowndu93150.thaumaturge.content.golem.EntityThaumaturgeGolem;
import com.leclowndu93150.thaumaturge.content.golem.GolemProperties;
import com.leclowndu93150.thaumaturge.content.golem.seals.SealEntity;
import com.leclowndu93150.thaumaturge.content.golem.seals.SealHandler;
import com.leclowndu93150.thaumaturge.registry.TTBlocks;
import com.leclowndu93150.thaumaturge.registry.TTDataComponents;
import com.leclowndu93150.thaumaturge.registry.TTEntities;
import com.leclowndu93150.thaumaturge.registry.TTGolemParts;
import com.leclowndu93150.thaumaturge.registry.TTItems;
import com.leclowndu93150.thaumaturge.registry.TTRecipeTypes;
import com.leclowndu93150.thaumaturge.registry.TTSeals;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.Holder;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.Container;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.MobSpawnType;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.CocoaBlock;
import net.minecraft.world.level.block.CropBlock;
import net.minecraft.world.level.block.FarmBlock;
import net.minecraft.world.level.block.LeverBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.AttachFace;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.neoforged.fml.ModList;
import net.neoforged.neoforge.event.EventHooks;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.function.Predicate;

/** Familiars, jarred mobs, golems, seals and the Bulwark left to do their work, counted against what they promise. */
final class CreatureSelfTest extends StageSelfTest {
    private CreatureSelfTest(ServerLevel level, List<String> failures) throws ReflectiveOperationException {
        super(level, failures, "creatures");
    }

    static void run(ServerLevel level, List<String> failures) throws ReflectiveOperationException {
        new CreatureSelfTest(level, failures).play();
    }

    @Override
    void scenes() {
        level.setWeatherParameters(100000, 0, false, false);
        scene("wisp familiar", this::wisp);
        scene("pech familiar", this::pech);
        scene("jarred mobs", this::jars);
        scene("sourcewood golem", this::sourcewood);
        scene("blazing golem", this::blazing);
        scene("cascading golem", this::cascading);
        scene("flourishing golem", this::flourishing);
        scene("flourishing golem mends", this::flourishingHeals);
        scene("vexing golem", this::vexing);
        scene("sourcestone golem", this::sourcestone);
        scene("sourcestone bulwark", this::bulwark);
        scene("mage hat and drygmy mask", this::accessories);
        scene("ritual seal filter", this::filter);
        scene("courier trips", this::courier);
        scene("wixie cap by hand", this::wixie);
        scene("budding crystals", this::budding);
        clear();
    }

    @Override
    void clear() {
        for (SealEntity s : SealHandler.getSealsInRange(level, base, 40)) SealHandler.removeSealEntity(level, s.pos(), true);
        super.clear();
    }

    // --- familiars ---

    /** Binds a wild creature with a Ritual of Binding lit by hand, reads the script and summons the familiar. */
    private void bind(ServerPlayer player, EntityType<? extends Mob> wild, String name) {
        var id = ArsThaumaturgia.id(name);
        BlockPos pit = base.offset(6, 0, 0);
        put(pit, BlockRegistry.RITUAL_BLOCK.get().defaultBlockState());
        Mob mob = mob(wild, pit.north(3), true);
        useOn(player, pit, new ItemStack(RitualRegistry.getRitualItemMap().get(ResourceLocation.parse("ars_nouveau:ritual_binding"))));
        advance(60);
        check(mob.isAlive(), "the creature was bound before the ritual was lit");
        useOn(player, pit, ItemStack.EMPTY);
        until(120, mob::isRemoved);
        advance(2);
        Predicate<ItemStack> script = s -> BuiltInRegistries.ITEM.getKey(s.getItem()).equals(id);
        int scripts = lying(script) + held(player, script);
        if (!check(mob.isRemoved() && scripts == 1, "the Ritual of Binding gave " + scripts + " scripts, creature gone " + mob.isRemoved())) {
            throw new IllegalStateException(name + " was not bound");
        }
        for (ItemEntity e : level.getEntitiesOfClass(ItemEntity.class, new AABB(base).inflate(24))) e.discard();
        player.getInventory().clearContent();
        use(player, new ItemStack(item(id.toString())));
        check(player.getMainHandItem().isEmpty(), "the script was not used up");
        summon(player, name);
    }

    private void summon(ServerPlayer player, String name) {
        new PacketSummonFamiliar(ArsThaumaturgia.id(name)).onServerReceived(server, player);
        advance(5);
        check(familiars(name) == 1, "summoning gave " + familiars(name) + " familiars");
    }

    private int familiars(String name) {
        var type = BuiltInRegistries.ENTITY_TYPE.get(ArsThaumaturgia.id(name));
        return level.getEntities((Entity) null, new AABB(base).inflate(24), e -> e.getType() == type && e.isAlive()).size();
    }

    /** Centivis a wand really loses for one Touch cast of a Thaumaturge effect at the floor. */
    private int cast(ServerPlayer player, String effect) {
        advance(60);
        var focus = new ItemStack(ATRegistry.SOURCE_FOCUS_ARCHMAGE.get());
        Spells.setSpell(focus, new Spell(CastStyle.INSTANT, SpellNode.of(Spell.ORIGIN)
                .then(RealPathSelfTest.node("touch", Map.of(), RealPathSelfTest.node(effect, Map.of())))));
        ItemStack wand = RealPathSelfTest.wand(focus);
        look(player, Vec3.atCenterOf(base.north(2).below()));
        int before = stored(wand);
        use(player, wand);
        int paid = before - stored(player.getMainHandItem());
        player.setItemInHand(InteractionHand.MAIN_HAND, ItemStack.EMPTY);
        return paid;
    }

    /** Mana a player gains from nothing in 100 ticks. */
    private double gained(ServerPlayer player) {
        mana(player).setMana(0);
        advance(100);
        return mana(player).getCurrentMana();
    }

    private void wisp() {
        var player = login("ATWisp");
        bigMana(player);
        int cost = cast(player, "frost");
        double gain = gained(player);
        bind(player, TTEntities.WISP.get(), "familiar_wisp");
        int less = cast(player, "frost");
        double more = gained(player);
        new PacketDispelFamiliars().onServerReceived(server, player);
        advance(5);
        check(familiars("familiar_wisp") == 0, "the Wisp did not leave when dismissed");
        int after = cast(player, "frost");
        double back = gained(player);
        saw("cast {} to {} and {} centivis, mana in 5 s {} to {} and {}", cost, less, after, gain, more, back);
        // WandVisHelper truncates each primal share separately after the discount.
        check(cost == 64 && less == 56, "with the Wisp a cast cost " + less + " centivis, without " + cost);
        check(near(more / gain, 1.15, 0.02), "the Wisp multiplied Mana regeneration by " + more / gain);
        check(after == cost && near(back / gain, 1, 0.02), "with the Wisp gone a cast cost " + after + " and regeneration was " + back + ", before " + cost + " and " + gain);
    }

    private void pech() {
        var player = login("ATPech");
        int entropy = cast(player, "break"), frost = cast(player, "frost");
        bind(player, TTEntities.PECH.get(), "familiar_pech");
        int less = cast(player, "break"), same = cast(player, "frost");
        new PacketDispelFamiliars().onServerReceived(server, player);
        advance(5);
        int after = cast(player, "break");
        saw("Perditio cast {} to {} and {} centivis, frost {} to {}", entropy, less, after, frost, same);
        check(entropy > 0 && near((double) less / entropy, 0.85, 0.02), "with the Pech a Perditio cast cost " + less + " centivis, without " + entropy);
        check(frost > 0 && same == frost, "the Pech changed a Gelum cast from " + frost + " to " + same + " centivis");
        check(after == entropy, "with the Pech gone a Perditio cast cost " + after + ", before " + entropy);
    }

    // --- jarred mobs ---

    private MobJarTile jar(BlockPos pos, EntityType<?> type) {
        put(pos, BlockRegistry.MOB_JAR.get().defaultBlockState());
        var tile = (MobJarTile) level.getBlockEntity(pos);
        if (!tile.setEntityData(type.create(level))) throw new IllegalStateException(type + " did not go in the jar");
        return tile;
    }

    private Container chest(BlockPos pos) {
        put(pos, Blocks.CHEST.defaultBlockState());
        return (Container) level.getBlockEntity(pos);
    }

    private static int count(Container box, Predicate<ItemStack> want) {
        int n = 0;
        for (int i = 0; i < box.getContainerSize(); i++) if (!box.getItem(i).isEmpty() && want.test(box.getItem(i))) n += box.getItem(i).getCount();
        return n;
    }

    private int crystals(Container box, String name) {
        Holder<IAspect> want = aspect(name);
        Predicate<ItemStack> match = s -> EssentiaCrystalAccess.isConfigured(s) && want.equals(EssentiaCrystalAccess.aspect(s));
        return count(box, match) + lying(match);
    }

    /** Six jars far enough apart to use only their own Source, left for 1,200 ticks: every interval fits a whole number of times. */
    private void jars() {
        var player = login("ATJars");
        BlockPos pechAt = base.offset(-11, 1, -11), fire = base.offset(11, 0, -11), brain = base.offset(-11, 0, 11),
                cleric = base.offset(11, 0, 11), slime = base.offset(0, 1, 5), soul = base.offset(0, 0, -11);

        Container shop = chest(pechAt.below());
        shop.setItem(0, new ItemStack(Items.GOLD_NUGGET, 64));
        jar(pechAt, TTEntities.PECH.get());
        ISourceCap pechSource = sourceJar(base.offset(-9, 0, -11), 3550);

        BlockPos pot = fire.east();
        put(pot, TTBlocks.CRUCIBLE.get().defaultBlockState());
        useOn(player, pot, new ItemStack(Items.WATER_BUCKET));
        var crucible = (BlockEntityCrucible) level.getBlockEntity(pot);
        check(crucible.getTank().getFluidAmount() == 1000, "the crucible holds " + crucible.getTank().getFluidAmount() + " water");
        MobJarTile bat = jar(fire, TTEntities.FIRE_BAT.get());
        Container fireBox = chest(fire.south());
        ISourceCap fireSource = sourceJar(base.offset(9, 0, -11), 1000);

        jar(brain, TTEntities.BRAINY_ZOMBIE.get());
        Container brainBox = chest(brain.north());
        ISourceCap brainSource = sourceJar(base.offset(-9, 0, 11), 1000);

        jar(cleric, TTEntities.CULTIST_CLERIC.get());
        Container clericBox = chest(cleric.north());
        ItemStack sword = new ItemStack(item("thaumaturge:void_sword")), iron = new ItemStack(Items.IRON_SWORD);
        sword.setDamageValue(5);
        iron.setDamageValue(5);
        clericBox.setItem(0, iron);
        clericBox.setItem(1, sword);
        ISourceCap clericSource = sourceJar(base.offset(9, 0, 11), 1000);

        put(slime.below(), Blocks.STONE.defaultBlockState());
        MobJarTile scrubber = jar(slime, TTEntities.THAUMIC_SLIME.get());
        put(slime.east().below(), TTBlocks.JAR_NORMAL.get().defaultBlockState());
        put(slime.east(), TTBlocks.TUBE.get().defaultBlockState());
        AuraHelper.addFlux(level, slime, 40);

        boolean tinkerer = ModList.get().isLoaded("thaumaturgictinkerer");
        jar(soul, EntityType.ZOMBIE);
        Container soulBox = chest(soul.below());
        ISourceCap soulSource = sourceJar(base.offset(2, 0, -11), 1000);

        advance(1200);
        // The Pech is paid for ten of its twelve trades, then its Source is too low.
        int loot = count(shop, s -> !s.is(Items.GOLD_NUGGET));
        saw("pech {} Source left, {} nuggets, {} loot", pechSource.getSource(), count(shop, s -> s.is(Items.GOLD_NUGGET)), loot);
        check(pechSource.getSource() == 50, "ten Pech trades at 350 Source left " + pechSource.getSource() + " of 3550");
        check(count(shop, s -> s.is(Items.GOLD_NUGGET)) >= 54, "ten trades took more than ten of 64 nuggets, " + count(shop, s -> s.is(Items.GOLD_NUGGET)) + " left");
        check(loot > 0, "ten Pech trades gave no loot");

        check(crucible.getHeat() > 180 && crucible.getHeat() <= 200, "the Firebat holds the crucible at " + crucible.getHeat() + " heat, wanted 200");
        // Tinkerer's data map gives both the Firebat and Angry Zombie a Soul Aspect every 600 ticks.
        int soulCost = tinkerer ? 2 * 200 : 0;
        check(crystals(fireBox, "ignis") == 2 && crystals(fireBox, "potentia") == 2 && fireSource.getSource() == 600 - soulCost,
                "the Firebat made " + crystals(fireBox, "ignis") + " Ignis and " + crystals(fireBox, "potentia") + " Potentia crystals, wanted 2 and 2, Source 1000 to " + fireSource.getSource());

        // With no container the crystals must lie still on the lid, or they roll into the crucible the jar keeps boiling.
        level.removeBlock(fire.south(), false);
        var batJar = new com.arsthaumaturgia.critter.CritterJarBehaviors.FirebatJar();
        // Tinkerer's Soul Siphon can already have left items here during the 1,200 ticks above.
        var top = new net.minecraft.world.phys.AABB(fire.above());
        var existing = level.getEntitiesOfClass(ItemEntity.class, top);
        check(batJar.produceCrystals(level, fire, bat, batJar.config(bat)), "the Firebat made no crystals without a chest");
        var lid = level.getEntitiesOfClass(ItemEntity.class, top, drop -> !existing.contains(drop));
        saw("Firebat lid had {} items and received {} new stacks", existing.size(), lid.size());
        check(lid.size() == 2, "the Firebat left " + lid.size() + " new stacks on its lid, wanted 2");
        var expected = new ArrayList<>(List.of(aspect("ignis"), aspect("potentia")));
        for (var drop : lid) {
            ItemStack stack = drop.getItem();
            check(stack.getCount() == 1 && EssentiaCrystalAccess.isConfigured(stack)
                    && expected.remove(EssentiaCrystalAccess.aspect(stack)), "unexpected Firebat crystal on the lid: " + stack);
            check(drop.getDeltaMovement().horizontalDistanceSqr() == 0, "a Firebat crystal was thrown sideways by " + drop.getDeltaMovement());
            drop.discard();
        }

        check(crystals(brainBox, "cognitio") == 1 && brainSource.getSource() == 700 - soulCost,
                "the Angry Zombie made " + crystals(brainBox, "cognitio") + " Cognitio crystals, wanted 1, Source 1000 to " + brainSource.getSource());

        check(clericBox.getItem(1).getDamageValue() == 0 && clericBox.getItem(0).getDamageValue() == 5,
                "the Cleric left the void sword at " + clericBox.getItem(1).getDamageValue() + " wear and the iron sword at " + clericBox.getItem(0).getDamageValue());
        check(crystals(clericBox, "alienis") == 1 && clericSource.getSource() == 650,
                "the Cleric made " + crystals(clericBox, "alienis") + " Alienis crystals, wanted 1, Source 1000 to " + clericSource.getSource() + ", wanted 650");
        check(level.getBlockState(cleric).getAnalogOutputSignal(level, cleric) == 0, "the Cleric signals warp with nobody near");
        WarpHelper.addWarp(player, 20, WarpType.NORMAL);
        stand(player, cleric.west(3));
        int signal = level.getBlockState(cleric).getAnalogOutputSignal(level, cleric), want = Math.min(15, (WarpHelper.getActualWarp(player) + 3) / 4);
        check(want > 0 && signal == want, "the Cleric signals " + signal + " for " + WarpHelper.getActualWarp(player) + " warp, wanted " + want);
        stand(player, base);

        float kept = scrubber.getExtraDataTag().getFloat(CritterJarBehaviors.VITIUM_KEY);
        int drawn = essentia(slime.east().below());
        saw("slime kept {} and a tube drew {}", kept, drawn);
        check(near(kept + drawn, 1.5, 0.02), "6 Flux made " + (kept + drawn) + " Vitium, wanted 1.5");
        check(drawn == 1, "the tube drew " + drawn + " Vitium from the slime jar, wanted 1");
        put(slime.east(), Blocks.AIR.defaultBlockState());
        var tag = scrubber.getExtraDataTag();
        tag.putFloat(CritterJarBehaviors.VITIUM_KEY, 63.9F);
        scrubber.setExtraDataTag(tag);
        advance(200);
        kept = scrubber.getExtraDataTag().getFloat(CritterJarBehaviors.VITIUM_KEY);
        check(near(kept, 64, 0.001), "a slime jar near its limit holds " + kept + " Vitium, wanted 64");

        if (tinkerer) {
            // 200 more ticks have passed, which may hold a third yield.
            int souls = count(soulBox, s -> BuiltInRegistries.ITEM.getKey(s.getItem()).getNamespace().equals("thaumaturgictinkerer"));
            check((souls == 2 || souls == 3) && soulSource.getSource() == 1000 - 200 * souls,
                    "in 1400 ticks the zombie jar gave " + souls + " Soul Aspects, wanted 2 or 3, Source 1000 to " + soulSource.getSource());
        } else {
            check(soulSource.getSource() == 1000 && count(soulBox, s -> true) == 0, "without Thaumic Tinkerer a zombie jar used Source");
        }
    }

    private int essentia(BlockPos pos) {
        return EssentiaCourierBehavior.storage(level, pos).contents().entries().stream().mapToInt(AspectInstance::amount).sum();
    }

    // --- golems ---

    private EntityThaumaturgeGolem golem(ServerPlayer player, BlockPos pos, String material, boolean fighter) {
        GolemMaterial mat = ATCritters.GOLEM_MATERIALS.getEntries().stream().filter(h -> h.getId().getPath().equals(material)).findFirst().orElseThrow().get();
        GolemProperties props = GolemProperties.createDefault().withMaterial(mat);
        if (fighter) props = props.withAddon(TTGolemParts.ADDON_FIGHTER.get());
        ItemStack placer = new ItemStack(TTItems.GOLEM_PLACER.get());
        placer.set(TTDataComponents.GOLEM_PROPERTIES.get(), props);
        useOn(player, pos.below(), placer);
        return level.getEntitiesOfClass(EntityThaumaturgeGolem.class, new AABB(pos), Entity::isAlive).stream().findFirst()
                .orElseThrow(() -> new IllegalStateException("no " + material + " golem was placed"));
    }

    private void wound(LivingEntity e, float health) {
        e.hurt(level.damageSources().magic(), e.getHealth() - health);
        if (!near(e.getHealth(), health, 0.01)) throw new IllegalStateException(e + " has " + e.getHealth() + " health, wanted " + health);
    }

    /** Lets {@code ticks} pass from a point half way between two pulses of 100 ticks. */
    private void between(Entity e) {
        until(101, () -> e.tickCount % 100 == 50);
    }

    /** A husk that stands where it is and hits the golem once, so the golem fights back. Returns when the first blow lands. */
    private Mob provoke(EntityThaumaturgeGolem golem, BlockPos pos) {
        Mob foe = mob(EntityType.HUSK, pos, false);
        foe.removeAllGoals(g -> true);
        foe.targetSelector.removeAllGoals(g -> true);
        foe.getAttribute(Attributes.MOVEMENT_SPEED).setBaseValue(0);
        advance(5);
        foe.doHurtTarget(golem);
        if (!check(until(200, () -> lost(foe) > 0), "the golem never struck back")) throw new IllegalStateException("no blow to look at");
        return foe;
    }

    private void sourcewood() {
        var player = login("ATSourcewood");
        stand(player, base.offset(10, 0, 10));
        BlockPos spot = base.offset(-4, 0, 0);
        ISourceCap jar = sourceJar(spot.west(2), 100);
        var golem = golem(player, spot, "sourcewood", false);
        between(golem);
        wound(golem, 6);
        advance(300);
        // Every golem mends 1 health in 100 ticks by itself. The jar pays for two pulses of 2 more.
        check(near(golem.getHealth(), 6 + 3 + 4, 0.01) && jar.getSource() == 0, "with Source for two pulses it went from 6 to " + golem.getHealth() + " health, wanted 13, Source left " + jar.getSource());
        golem.heal(100);
        jar.receiveSource(200, false);
        advance(200);
        check(jar.getSource() == 200, "a healthy golem used " + (200 - jar.getSource()) + " Source");
    }

    private void blazing() {
        var player = login("ATBlazing");
        stand(player, base.offset(10, 0, 10));
        BlockPos spot = base.offset(-4, 0, 0), other = base.offset(8, 0, -8);
        var golem = golem(player, spot, "blazing_archwood", true);
        var plain = golem(player, other, "sourcewood", false);
        // Applying a material raises max health without healing to the new maximum.
        float fireproofBefore = golem.getHealth(), plainBefore = plain.getHealth();
        for (BlockPos p : List.of(spot, other)) {
            put(p.below(), Blocks.NETHERRACK.defaultBlockState());
            put(p, Blocks.FIRE.defaultBlockState());
        }
        advance(60);
        check(plain.getHealth() < plainBefore, "the fire did not burn a Sourcewood golem");
        check(golem.getHealth() == fireproofBefore, "fire took " + (fireproofBefore - golem.getHealth()) + " health from the Blazing golem");
        put(spot, Blocks.AIR.defaultBlockState());
        put(other, Blocks.AIR.defaultBlockState());
        plain.discard();

        Container store = chest(spot.offset(0, 0, 4));
        store.setItem(0, new ItemStack(Items.OAK_PLANKS, 16));
        store.setItem(1, new ItemStack(Items.COAL, 64));
        put(spot.offset(3, 0, 3), Blocks.FURNACE.defaultBlockState());
        Container furnace = (Container) level.getBlockEntity(spot.offset(3, 0, 3));
        advance(100);
        check(furnace.getItem(1).is(Items.COAL) && furnace.getItem(1).getCount() == 8 && store.getItem(1).getCount() == 56 && store.getItem(0).getCount() == 16,
                "the furnace holds " + furnace.getItem(1) + ", the chest " + store.getItem(0) + " and " + store.getItem(1) + ", wanted 8 coal moved");
        furnace.getItem(1).shrink(5);
        advance(45);
        check(furnace.getItem(1).getCount() == 8 && store.getItem(1).getCount() == 51, "after 5 coal burned the furnace holds " + furnace.getItem(1) + ", the chest " + store.getItem(1));

        Mob foe = provoke(golem, spot.north(3));
        check(foe.getRemainingFireTicks() >= 55 && foe.getRemainingFireTicks() <= 60, "a blow set the husk alight for " + foe.getRemainingFireTicks() + " ticks, wanted 60");
    }

    private void cascading() {
        var player = login("ATCascading");
        stand(player, base.offset(10, 0, 10));
        BlockPos near = base.offset(3, 0, 0), far = base.offset(7, 0, 0), field = base.offset(-3, -1, 0), away = base.offset(-7, -1, 0);
        for (BlockPos p : List.of(near, far)) {
            put(p.below(), Blocks.NETHERRACK.defaultBlockState());
            put(p, Blocks.FIRE.defaultBlockState());
        }
        for (BlockPos p : List.of(field, away)) {
            put(p, Blocks.FARMLAND.defaultBlockState());
            put(p.above(), Blocks.WHEAT.defaultBlockState());
        }
        var golem = golem(player, base, "cascading_archwood", true);
        // Fire suppression and irrigation happen in the same pulse. Inspect it immediately,
        // before a later vanilla random tick can dry the tilled soil from 7 to 6.
        until(45, () -> level.getBlockState(near).isAir());
        check(level.getBlockState(near).isAir(), "a fire 3 blocks away still burns");
        check(level.getBlockState(far).is(Blocks.FIRE), "a fire 7 blocks away was put out");
        check(level.getBlockState(field).is(Blocks.FARMLAND) && level.getBlockState(field).getValue(FarmBlock.MOISTURE) == 7, "farmland 3 blocks away is " + level.getBlockState(field));
        check(level.getBlockState(away).is(Blocks.FARMLAND) && level.getBlockState(away).getValue(FarmBlock.MOISTURE) == 0, "farmland 7 blocks away is " + level.getBlockState(away));
        var slow = provoke(golem, base.north(3)).getEffect(MobEffects.MOVEMENT_SLOWDOWN);
        check(slow != null && slow.getAmplifier() == 0 && slow.getDuration() >= 55 && slow.getDuration() <= 60, "a blow gave the husk " + slow + ", wanted Slowness for 60 ticks");
    }

    private void flourishing() {
        var player = login("ATFlourishing");
        stand(player, base.offset(10, 0, 10));
        BlockPos crop = base.offset(0, 0, -3), log = base.offset(-3, 0, 3), pod = log.north(), soil = base.offset(3, -1, 0);
        put(crop.below(), Blocks.FARMLAND.defaultBlockState().setValue(FarmBlock.MOISTURE, 7));
        put(crop, Blocks.WHEAT.defaultBlockState());
        put(log, BlockRegistry.VEXING_LOG.get().defaultBlockState());
        put(pod, BlockRegistry.BASTION_POD.get().defaultBlockState().setValue(CocoaBlock.FACING, Direction.SOUTH).setValue(CocoaBlock.AGE, 2));
        put(soil, Blocks.DIRT.defaultBlockState());
        var sapling = item("ars_nouveau:purple_archwood_sapling");
        drop(new ItemStack(sapling, 2), Vec3.atBottomCenterOf(base.offset(2, 0, 2)));
        ISourceCap jar = sourceJar(base.offset(0, 0, -6), 1000);
        golem(player, base, "flourishing_archwood", false);
        // Look right after the harvest: a picked pod can grow again on its next random tick.
        until(45, () -> level.getBlockState(pod).getValue(CocoaBlock.AGE) < 2);
        check(level.getBlockState(pod).getValue(CocoaBlock.AGE) == 0 && lying(s -> s.is(BlockRegistry.BASTION_POD.asItem())) == 3,
                "the ripe pod is " + level.getBlockState(pod) + " with " + lying(s -> s.is(BlockRegistry.BASTION_POD.asItem())) + " Bastion Pods picked, wanted 3");
        until(45, () -> level.getBlockState(soil.above()).is(Block.byItem(sapling)));
        check(level.getBlockState(soil.above()).is(Block.byItem(sapling)) && lying(s -> s.is(sapling)) == 1,
                "on the dirt stands " + level.getBlockState(soil.above()) + " and " + lying(s -> s.is(sapling)) + " of 2 saplings are left");
        until(300, () -> age(crop) == 7);
        int spent = 1000 - jar.getSource();
        saw("wheat grown for {} Source", spent);
        check(age(crop) == 7, "with Source the wheat stopped at age " + age(crop));
        check(spent >= 200 && spent <= 800 && spent % 200 == 0, "the wheat took " + spent + " Source, wanted 200 for each bone meal");
        jar.extractSource(10000, false);
        jar.receiveSource(199, false);
        put(crop, Blocks.WHEAT.defaultBlockState());
        advance(90);
        check(age(crop) < 2 && jar.getSource() == 199, "with 199 Source the wheat grew to age " + age(crop) + ", Source left " + jar.getSource());
    }

    private int age(BlockPos crop) {
        BlockState state = level.getBlockState(crop);
        return state.is(Blocks.WHEAT) ? state.getValue(CropBlock.AGE) : -1;
    }

    private void flourishingHeals() {
        var player = login("ATMended");
        stand(player, base.offset(0, 0, 4));
        golem(player, base, "flourishing_archwood", false);
        var close = golem(player, base.offset(4, 0, 0), "vexing_archwood", false);
        var distant = golem(player, base.offset(12, 0, 0), "vexing_archwood", false);
        player.getFoodData().setFoodLevel(10);
        wound(close, 8);
        wound(distant, 8);
        player.setHealth(8);
        advance(400);
        saw("golem near {}, golem far {}, player {}", close.getHealth(), distant.getHealth(), player.getHealth());
        check(near(close.getHealth() - distant.getHealth(), 5, 0.01), "in 400 ticks a golem 4 blocks away mended " + (close.getHealth() - distant.getHealth()) + " more than one 12 away, wanted 5");
        check(near(player.getHealth(), 13, 0.01), "in 400 ticks the player went from 8 to " + player.getHealth() + " health, wanted 13");
    }

    private void vexing() {
        var player = login("ATVexing");
        stand(player, base.offset(10, 0, 10));
        double[] flew = new double[2];
        int[] left = new int[2];
        String[] kinds = {"vexing_archwood", "sourcewood"};
        for (int i = 0; i < 2; i++) {
            clear();
            stand(player, base.offset(10, 0, 10));
            Mob foe = provoke(golem(player, base, kinds[i], true), base.north(3));
            Vec3 from = foe.position();
            advance(10);
            flew[i] = foe.position().subtract(from).horizontalDistance();

            clear();
            stand(player, base.offset(10, 0, 10));
            var golem = golem(player, base, kinds[i], false);
            BlockPos mark = base.offset(-8, -1, 0);
            seal(player, mark, "thaumaturge:pickup", TTSeals.PICKUP.get());
            drop(new ItemStack(Items.COBBLESTONE, 4), Vec3.atBottomCenterOf(base.offset(-4, 0, 0)));
            drop(new ItemStack(Items.EMERALD, 4), Vec3.atBottomCenterOf(base.offset(-4, 0, 1)));
            drop(new ItemStack(Items.COBBLESTONE, 4), Vec3.atBottomCenterOf(mark.above()));
            until(300, () -> golem.getMainHandItem().is(Items.COBBLESTONE) && level.getEntitiesOfClass(ItemEntity.class, new AABB(mark.above()).inflate(2), Entity::isAlive).isEmpty());
            left[i] = lying(s -> s.is(Items.COBBLESTONE));
            check(golem.getMainHandItem().getCount() + left[i] == 8 && golem.getMainHandItem().getCount() >= 4, kinds[i] + " holds " + golem.getMainHandItem() + ", " + left[i] + " cobblestone lies there");
            check(lying(s -> s.is(Items.EMERALD)) == 4, kinds[i] + " took emeralds outside the seal");
        }
        saw("husk flew {} from Vexing, {} from Sourcewood", flew[0], flew[1]);
        check(flew[0] > flew[1] * 1.3 && flew[0] > flew[1] + 0.3, "a Vexing blow threw the husk " + flew[0] + " blocks, a Sourcewood blow " + flew[1]);
        check(left[0] == 0, "the Vexing golem left " + left[0] + " matching cobblestone 4 blocks from the marked one");
        check(left[1] == 4, "the Sourcewood golem took cobblestone outside the seal, " + left[1] + " of 4 left");
    }

    private SealPos seal(ServerPlayer player, BlockPos pos, String id, SealType type) {
        SealPos seal = new SealPos(pos, Direction.UP);
        if (!SealHandler.place(level, seal, ResourceLocation.parse(id), type, player)) throw new IllegalStateException("Seal " + id + " was not placed");
        return seal;
    }

    // --- the ward ---

    private void sourcestone() {
        var player = login("ATSourcestone");
        stand(player, base.offset(0, 0, 13));
        ward(golem(player, base, "sourcestone", false));
    }

    private void bulwark() {
        var player = login("ATBulwark");
        stand(player, base.offset(0, 0, 13));
        useOn(player, base.below(), new ItemStack(ATCritters.SOURCESTONE_BULWARK_ITEM.get()));
        check(player.getMainHandItem().isEmpty(), "placing the Bulwark did not use its item up");
        var body = level.getEntitiesOfClass(SourcestoneBulwark.class, new AABB(base).inflate(2)).getFirst();
        body.getAttribute(Attributes.MOVEMENT_SPEED).setBaseValue(0);
        ward(body);
        check(!body.isFed(), "the Bulwark still shows as fed with an empty jar");

        wound(body, 300);
        var stone = item("ars_nouveau:sourcestone");
        click(player, body, new ItemStack(stone, 2));
        check(near(body.getHealth(), 325, 0.01) && player.getMainHandItem().getCount() == 1, "Sourcestone mended 300 health to " + body.getHealth() + ", " + player.getMainHandItem() + " left");
        player.setItemInHand(InteractionHand.MAIN_HAND, ItemStack.EMPTY);
        click(player, body, ItemStack.EMPTY);
        check(body.isAlive(), "an empty hand without sneaking folded the Bulwark");
        player.setShiftKeyDown(true);
        click(player, body, ItemStack.EMPTY);
        player.setShiftKeyDown(false);
        int back = held(player, s -> s.is(ATCritters.SOURCESTONE_BULWARK_ITEM.get()));
        check(body.isRemoved() && back == 1, "sneaking with an empty hand gave " + back + " Bulwark items, gone " + body.isRemoved());

        // Folding and placing it again keeps its wounds and its name.
        ItemStack whole = fold(player, null, 0);
        check(whole.getComponentsPatch().isEmpty(), "an unhurt, unnamed Bulwark folded into an item with " + whole.getComponentsPatch());
        ItemStack hurt = fold(player, "Rampart", 123);
        useOn(player, base.below(), hurt);
        var again = level.getEntitiesOfClass(SourcestoneBulwark.class, new AABB(base).inflate(2)).getFirst();
        saw("a Bulwark with 123 Health folded and came back with {} and the name {}", again.getHealth(), again.getCustomName());
        check(near(again.getHealth(), 123, 0.01), "a folded Bulwark with 123 health came back with " + again.getHealth());
        check(again.hasCustomName() && again.getCustomName().getString().equals("Rampart"), "a folded Bulwark came back named " + again.getCustomName());
    }

    /** Places a Bulwark, names it and cuts its health when asked, and folds it up again. */
    private ItemStack fold(ServerPlayer player, String name, float health) {
        player.getInventory().clearContent();
        useOn(player, base.below(), new ItemStack(ATCritters.SOURCESTONE_BULWARK_ITEM.get()));
        var body = level.getEntitiesOfClass(SourcestoneBulwark.class, new AABB(base).inflate(2)).getFirst();
        if (name != null) body.setCustomName(net.minecraft.network.chat.Component.literal(name));
        if (health > 0) body.setHealth(health);
        player.setShiftKeyDown(true);
        click(player, body, ItemStack.EMPTY);
        player.setShiftKeyDown(false);
        for (int i = 0; i < player.getInventory().getContainerSize(); i++) {
            ItemStack stack = player.getInventory().getItem(i);
            if (stack.is(ATCritters.SOURCESTONE_BULWARK_ITEM.get())) return player.getInventory().removeItemNoUpdate(i);
        }
        throw new IllegalStateException("the Bulwark did not fold");
    }

    /** Three paid pulses, then an empty jar. */
    private void ward(LivingEntity body) {
        between(body);
        ISourceCap jar = sourceJar(base.offset(0, 0, 3), 300);
        Mob close = mob(EntityType.HUSK, base.offset(12, 0, 0), true), far = mob(EntityType.HUSK, base.offset(19, 0, 0), true);
        Mob cow = mob(EntityType.COW, base.offset(-5, 0, 0), true);
        advance(100);
        check(jar.getSource() == 200, "100 ticks took " + (300 - jar.getSource()) + " Source, wanted 100");
        check(close.getTarget() == body, "a husk 12 blocks away turned on " + close.getTarget());
        check(far.getTarget() == null, "a husk 19 blocks away was called too");
        check(cow.getTarget() == null, "a cow was called too");
        check(!spawns(EntityType.HUSK, 20), "a husk spawned 20 blocks away inside the ward");
        check(spawns(EntityType.HUSK, 27), "a husk could not spawn 27 blocks away, outside the ward");
        check(spawns(EntityType.COW, 10), "the ward stopped a cow");
        advance(200);
        check(jar.getSource() == 0, "three pulses left " + jar.getSource() + " of 300 Source");
        check(!spawns(EntityType.HUSK, 20), "the ward fell while its last pulse was still paid");
        close.setTarget(null);
        advance(100);
        check(spawns(EntityType.HUSK, 20), "the ward held with an empty jar");
        check(close.getTarget() == null, "with an empty jar the husk was still called");
    }

    /** What the natural spawner does with a mob it has chosen a place for. */
    private boolean spawns(EntityType<? extends Mob> type, int east) {
        Mob mob = type.create(level);
        BlockPos pos = base.offset(east, 0, 0);
        mob.moveTo(pos.getX() + 0.5, pos.getY(), pos.getZ() + 0.5, 0, 0);
        EventHooks.finalizeMobSpawn(mob, level, level.getCurrentDifficultyAt(pos), MobSpawnType.NATURAL, null);
        boolean joined = level.addFreshEntity(mob);
        mob.discard();
        return joined;
    }

    // --- accessories and seals ---

    private void accessories() {
        var player = login("ATDressUp");
        stand(player, base.offset(0, 0, 3));
        var golem = golem(player, base, "sourcewood", true);
        advance(5);
        double range = golem.getAttributeValue(Attributes.FOLLOW_RANGE), home = golem.getRestrictRadius(), armour = golem.getArmorValue();
        click(player, golem, new ItemStack(ATCritters.GOLEM_MAGE_HAT.get(), 2));
        check(player.getMainHandItem().getCount() == 1, "putting the Mage Hat on left " + player.getMainHandItem());
        click(player, golem, player.getMainHandItem());
        check(player.getMainHandItem().getCount() == 1, "a second Mage Hat went on the same golem");
        check(near(golem.getAttributeValue(Attributes.FOLLOW_RANGE), range * 1.25, 0.01) && near(golem.getRestrictRadius(), home * 1.25, 0.01),
                "with the Mage Hat the range went from " + range + " and " + home + " to " + golem.getAttributeValue(Attributes.FOLLOW_RANGE) + " and " + golem.getRestrictRadius());
        click(player, golem, new ItemStack(ATCritters.GOLEM_DRYGMY_MASK.get()));
        check(player.getMainHandItem().isEmpty() && golem.getAccessories().size() == 2, "the Drygmy Mask did not go on beside the hat");
        check(golem.getArmorValue() == armour + 2, "with the Drygmy Mask armour went from " + armour + " to " + golem.getArmorValue());
        check(provoke(golem, base.north(4)).getKillCredit() == player, "a blow of the masked golem is not credited to its owner");

        player.setItemInHand(InteractionHand.MAIN_HAND, ItemStack.EMPTY);
        player.getInventory().clearContent();
        player.setShiftKeyDown(true);
        click(player, golem, ItemStack.EMPTY);
        player.setShiftKeyDown(false);
        advance(2);
        for (var gear : List.of(ATCritters.GOLEM_MAGE_HAT.get(), ATCritters.GOLEM_DRYGMY_MASK.get())) {
            int back = lying(s -> s.is(gear)) + held(player, s -> s.is(gear));
            check(back == 1, "picking the golem up gave " + back + " " + gear + " back");
        }
        ItemStack placer = level.getEntitiesOfClass(ItemEntity.class, new AABB(base).inflate(8)).stream().map(ItemEntity::getItem)
                .filter(s -> s.is(TTItems.GOLEM_PLACER.get())).findFirst().map(ItemStack::copy)
                .orElseGet(() -> player.getInventory().items.stream().filter(s -> s.is(TTItems.GOLEM_PLACER.get())).findFirst().orElseThrow().copy());
        BlockPos next = base.offset(-6, 0, 0);
        useOn(player, next.below(), placer);
        var bare = level.getEntitiesOfClass(EntityThaumaturgeGolem.class, new AABB(next)).getFirst();
        check(bare.getAccessories().isEmpty() && bare.getArmorValue() == armour && near(bare.getAttributeValue(Attributes.FOLLOW_RANGE), range, 0.01),
                "set down again it wears " + bare.getAccessories().size() + " accessories, armour " + bare.getArmorValue() + ", range " + bare.getAttributeValue(Attributes.FOLLOW_RANGE));
    }

    private void filter() {
        var player = login("ATFilter");
        BlockPos brazier = base.offset(-8, 0, 0), lever = brazier.north();
        var wanted = ResourceLocation.parse("ars_nouveau:ritual_restoration");
        ItemStack tablet = new ItemStack(RitualRegistry.getRitualItemMap().get(wanted));
        ItemStack other = new ItemStack(RitualRegistry.getRitualItemMap().get(ResourceLocation.parse("ars_nouveau:ritual_overgrowth")));
        put(brazier, BlockRegistry.RITUAL_BLOCK.get().defaultBlockState());
        put(lever, Blocks.LEVER.defaultBlockState().setValue(LeverBlock.FACE, AttachFace.FLOOR));
        Container store = chest(brazier.offset(4, 0, 4));
        store.setItem(0, other.copy());
        SealPos pos = seal(player, brazier, ArsThaumaturgia.id("ritual").toString(), ATCritters.RITUAL.get());
        SealHandler.getSealEntity(level, pos).filter().orElseThrow().setStack(0, tablet);
        golem(player, base.offset(-4, 0, 2), "sourcewood", false);
        var tile = (RitualBrazierTile) level.getBlockEntity(brazier);
        advance(20);
        useOn(player, lever, ItemStack.EMPTY);
        check(!until(200, () -> tile.ritual != null) && count(store, s -> true) == 1, "with only another tablet in the chest the golem set " + tile.ritual);
        store.setItem(1, tablet.copy());
        useOn(player, lever, ItemStack.EMPTY);
        advance(20);
        useOn(player, lever, ItemStack.EMPTY);
        check(until(2400, () -> tile.ritual != null && tile.ritual.isRunning()), "the golem never started the filtered ritual");
        check(tile.ritual != null && wanted.equals(tile.ritual.getRegistryName()), "the golem set " + (tile.ritual == null ? null : tile.ritual.getRegistryName()));
        check(store.getItem(0).is(other.getItem()) && store.getItem(1).isEmpty(), "the chest holds " + store.getItem(0) + " and " + store.getItem(1));
    }

    // --- helpers of the workshop ---

    private void courier() {
        var player = login("ATCourier");
        BlockPos from = base.offset(-8, 0, 0), to = base.offset(-3, 0, 0);
        put(from, TTBlocks.JAR_NORMAL.get().defaultBlockState());
        put(to, TTBlocks.JAR_NORMAL.get().defaultBlockState());
        EssentiaCourierBehavior.storage(level, from).insert(aspect("ordo"), 40, false);
        useOn(player, base.offset(-5, -1, 2), new ItemStack(ItemsRegistry.STARBUNCLE_CHARM.get()));
        Starbuncle starby = level.getEntitiesOfClass(Starbuncle.class, new AABB(base).inflate(12)).getFirst();
        click(player, starby, new ItemStack(TTItems.PHIAL.get()));
        ItemStack wand = new ItemStack(ItemsRegistry.DOMINION_ROD.get());
        useOn(player, from, wand);
        click(player, starby, wand);
        click(player, starby, wand);
        useOn(player, to, wand);
        var c = (EssentiaCourierBehavior) starby.dynamicBehavior;
        var trips = new ArrayList<Integer>();
        int[] last = {0};
        boolean done = until(3000, () -> {
            if (c.carried > last[0]) trips.add(c.carried);
            last[0] = c.carried;
            return essentia(to) == 40;
        });
        check(done, "the courier brought " + essentia(to) + " of 40 essentia");
        check(trips.equals(List.of(16, 16, 8)), "the courier carried " + trips + ", wanted 16, 16 and 8");
    }

    private void wixie() {
        var player = login("ATWixie");
        BlockPos pot = base.offset(-5, 1, 0), cap = pot.above(), home = pot.east();
        put(pot.below(), Blocks.MAGMA_BLOCK.defaultBlockState());
        put(pot, TTBlocks.CRUCIBLE.get().defaultBlockState());
        useOn(player, pot, new ItemStack(Items.WATER_BUCKET));
        var crucible = (BlockEntityCrucible) level.getBlockEntity(pot);
        check(until(400, () -> crucible.getHeat() >= WixieCrucibleCapBlockEntity.BOILING_HEAT + 20), "the crucible never boiled");
        put(cap, ATCritters.WIXIE_CRUCIBLE_CAP.get().defaultBlockState());
        var be = (WixieCrucibleCapBlockEntity) level.getBlockEntity(cap);
        var recipes = level.getRecipeManager().getAllRecipesFor(TTRecipeTypes.CRUCIBLE.get()).stream().map(h -> h.value()).toList();
        var recipe = recipes.stream()
                .filter(r -> recipes.stream().filter(o -> ItemStack.isSameItem(o.rawResult(), r.rawResult())).count() == 1)
                .filter(r -> r.catalyst().getItems().length > 0 && r.catalyst().getItems()[0].getMaxStackSize() > 1 && r.aspects().entries().size() == 1)
                .findFirst().orElseThrow();
        AspectInstance need = recipe.aspects().entries().getFirst();
        Container store = chest(cap.north());
        store.setItem(0, recipe.catalyst().getItems()[0].copyWithCount(2));
        BlockPos jar = cap.offset(-2, 0, 2);
        put(jar, TTBlocks.JAR_NORMAL.get().defaultBlockState());
        EssentiaCourierBehavior.storage(level, jar).insert(need.aspect(), need.amount(), false);
        ISourceCap source = sourceJar(cap.offset(2, 0, 1), 300);
        put(home, BlockRegistry.WIXIE_CAULDRON.get().defaultBlockState());
        var cauldron = (WixieCauldronTile) level.getBlockEntity(home);
        cauldron.hasSource = true;
        cauldron.converted = true;
        EntityWixie wixie = new EntityWixie(level, home);
        wixie.moveTo(cap.getX() + 1.5, cap.getY(), cap.getZ() + 0.5);
        level.addFreshEntity(wixie);
        cauldron.entityID = wixie.getId();
        advance(100);
        check(source.getSource() == 300 && store.getItem(0).getCount() == 2, "a cap with no recipe used something");

        AuraHelper.drainFlux(level, cap, 10000, false);
        ItemStack sample = recipe.rawResult().copy();
        int made = sample.getCount();
        useOn(player, cap, sample);
        check(ItemStack.isSameItem(be.getTarget(), recipe.rawResult()) && sample.getCount() == made, "a click with " + sample + " set the cap to " + be.getTarget());
        player.setItemInHand(InteractionHand.MAIN_HAND, ItemStack.EMPTY);
        until(200, () -> source.getSource() < 300);
        advance(100);
        int out = lying(s -> ItemStack.isSameItem(s, recipe.rawResult()));
        float flux = AuraHelper.getFlux(level, cap);
        saw("made {} of {} from {}, flux {}", out, recipe.rawResult(), need, flux);
        check(out == made, "the Wixie made " + out + " " + recipe.rawResult() + ", wanted " + made);
        check(source.getSource() == 200 && essentia(jar) == 0 && store.getItem(0).getCount() == 1, "it left " + source.getSource() + " of 300 Source, " + essentia(jar) + " essentia and "
                + store.getItem(0) + ", wanted 200, none and 1");
        check(flux < 0.05 && crucible.getAspects().isEmpty(), "the brew left " + flux + " Flux and " + crucible.getAspects());

        player.setShiftKeyDown(true);
        useOn(player, cap, ItemStack.EMPTY);
        player.setShiftKeyDown(false);
        check(be.getTarget().isEmpty(), "sneaking with an empty hand left the cap on " + be.getTarget());
        EssentiaCourierBehavior.storage(level, jar).insert(need.aspect(), need.amount(), false);
        advance(100);
        check(source.getSource() == 200, "a cleared cap went on brewing");
    }

    private void budding() {
        for (String name : List.of("aer", "praecantatio")) {
            BlockPos pos = base.above(3);
            var block = ATCritters.BUDDING.get(name).get();
            put(pos, block.defaultBlockState());
            int grown = 0;
            for (int i = 0; i < 100; i++) {
                int before = size(pos, block.cluster());
                level.getBlockState(pos).randomTick(level, pos, level.random);
                int now = size(pos, block.cluster());
                check(now - before == 0 || now - before == 1, "one random tick grew " + name + " clusters by " + (now - before));
                grown += now - before;
            }
            // One random tick in five grows something while there is room.
            check(grown >= 5 && grown <= 24, "100 random ticks grew " + name + " clusters " + grown + " times, wanted about 20");
            for (int i = 0; i < 4000; i++) level.getBlockState(pos).randomTick(level, pos, level.random);
            check(size(pos, block.cluster()) == 24, "after a long time the six " + name + " clusters add up to " + size(pos, block.cluster()) + " steps, wanted 24");
            for (Direction d : Direction.values()) put(pos.relative(d), Blocks.AIR.defaultBlockState());
        }
    }

    /** Growth steps on all six faces: 1 for a new cluster and 1 for every size after it, up to 4. */
    private int size(BlockPos pos, Block cluster) {
        int sum = 0;
        for (Direction d : Direction.values()) {
            BlockState there = level.getBlockState(pos.relative(d));
            if (there.is(cluster)) sum += 1 + there.getValue(BuddingVisCrystalBlock.sizeProperty(there));
        }
        return sum;
    }
}
