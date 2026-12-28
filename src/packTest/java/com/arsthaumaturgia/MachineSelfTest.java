package com.arsthaumaturgia;

import com.arsthaumaturgia.block.AurelianSourcelinkBlockEntity;
import com.arsthaumaturgia.block.EssentiaSourcelinkBlockEntity;
import com.arsthaumaturgia.block.PrismaticVisCondenserBlockEntity;
import com.arsthaumaturgia.block.SourceScribingPrismBlockEntity;
import com.arsthaumaturgia.block.ThaumicSpellPrismBlock;
import com.arsthaumaturgia.block.ThaumicSpellPrismBlockEntity;
import com.arsthaumaturgia.registry.ATRegistry;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import com.hollingsworth.arsnouveau.common.block.tile.SourceJarTile;
import com.hollingsworth.arsnouveau.common.spell.effect.EffectHarm;
import com.hollingsworth.arsnouveau.common.spell.method.MethodProjectile;
import com.hollingsworth.arsnouveau.setup.registry.BlockRegistry;
import com.leclowndu93150.thaumaturge.api.essentia.EssentiaCrystalAccess;
import com.leclowndu93150.thaumaturge.api.aspect.AspectInstance;
import com.leclowndu93150.thaumaturge.api.aspect.AspectList;
import com.leclowndu93150.thaumaturge.api.aspect.IAspect;
import com.leclowndu93150.thaumaturge.api.aspect.IAspectContainer;
import com.leclowndu93150.thaumaturge.api.nodes.NodeType;
import com.leclowndu93150.thaumaturge.content.aspect.AspectCombinations;
import com.leclowndu93150.thaumaturge.content.aura.AuraData;
import com.leclowndu93150.thaumaturge.content.aura.node.NodeGenerator;
import com.leclowndu93150.thaumaturge.content.research.pool.AspectPools;
import com.leclowndu93150.thaumaturge.content.research.table.BlockEntityResearchTable;
import com.leclowndu93150.thaumaturge.content.research.table.BlockResearchTable;
import com.leclowndu93150.thaumaturge.content.research.table.ResearchTablePart;
import com.leclowndu93150.thaumaturge.content.workbench.BlockEntityArcaneWorkbench;
import com.leclowndu93150.thaumaturge.registry.TTBlocks;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.Holder;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.MinecraftServer;
import net.minecraft.world.effect.MobEffect;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.animal.IronGolem;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.inventory.ClickType;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.Vec3;

import java.io.Reader;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/** The Source machines, each left to work in a running level and measured against its numbers. */
final class MachineSelfTest extends WorkshopStage {
    private static final String[] PRIMALS = {"aer", "ignis", "aqua", "terra", "ordo", "perditio"};

    private MachineSelfTest(MinecraftServer server, List<String> failures) throws Exception {
        super(server, failures);
    }

    static void run(MinecraftServer server, List<String> failures) {
        try {
            new MachineSelfTest(server, failures).all();
        } catch (Exception e) {
            failures.add("MachineSelfTest: " + e);
        }
    }

    @Override
    protected void scenes() {
        scene("Aurelian Sourcelink on the aura", this::aurelian);
        scene("Aurelian Sourcelink in a built grove", this::grove);
        scene("Aurelian Sourcelink filling a jar", this::aurelianPush);
        scene("Essentia Sourcelink on every listed aspect", this::essentiaValues);
        scene("Essentia Sourcelink pace, full buffer and reload", this::essentiaPace);
        scene("Vis Condenser at an Arcane Workbench", this::condenser);
        scene("Hex Prism Upgrade and Hex Condenser", this::hexCondenser);
        scene("Scribing Prism on a Research Table", this::scribing);
        scene("Spell Prism holds sixteen", this::prismFill);
        scene("Spell Prism, every aspect", this::prismEffects);
        scene("machines drop themselves", this::mined);
    }

    // --- Aurelian Sourcelink ---

    /** What a link makes in {@code seconds} when the air is kept at these values. */
    private int gain(AurelianSourcelinkBlockEntity link, float vis, float flux, int seconds) {
        int before = link.getSource();
        until(seconds * 20, () -> {
            setAura(vis, flux);
            return false;
        });
        return link.getSource() - before;
    }

    private AurelianSourcelinkBlockEntity link(BlockPos pos) {
        put(pos, ATRegistry.AURELIAN_SOURCELINK.get());
        return be(pos);
    }

    private void aurelian() {
        BlockPos pos = at.offset(-3, 0, 0);
        var link = link(pos);
        AuraData air = aura(0, 0);
        float floor = air.getBase() * 0.4f;
        if (!check(floor > 5, "the platform's chunk has an aura base of " + air.getBase())) return;
        int made = gain(link, floor + 50, 0, 5);
        check(made == 100, "five seconds of clean air made " + made + " Source, wanted 100");
        made = gain(link, floor - 2, 0, 3);
        check(made == 0, "made " + made + " Source below 40% of the aura base");
        made = gain(link, 0, 5, 4);
        check(made == 10, "two Flux made " + made + " Source, wanted 10");

        put(pos.above(), Blocks.REDSTONE_BLOCK);
        made = gain(link, floor - 2, 0, 3);
        check(made == 60, "a redstone signal made " + made + " Source below the floor, wanted 60");
        made = gain(link, 0.3f, 0, 3);
        check(made == 0, "a redstone signal still made " + made + " Source from an empty chunk");
        put(pos.above(), Blocks.AIR);

        int held = link.getSource();
        link = reload(pos);
        check(link.getSource() == held, "a reload turned " + held + " Source into " + link.getSource());
        link.getSourceStorage().setSource(990);
        setAura(floor + 50, 0);
        gain(link, floor + 50, 0, 3);
        check(link.getSource() == 1000, "a nearly full link stopped at " + link.getSource());
    }

    private void grove() {
        BlockPos pos = at.offset(-3, 0, 0);
        NodeGenerator.createNodeAt(level, pos.offset(2, 3, 0), NodeType.NORMAL, null, AspectList.of(new AspectInstance(aspect("aer"), 50)));
        for (int i = 0; i < 3; i++) put(pos.offset(-3, i, 0), id("ars_nouveau:blue_archwood_log").block());
        var link = link(pos);
        int made = gain(link, aura(0, 0).getBase(), 0, 2);
        check(made == 40, "a node with three logs counts as a grove, " + made + " Source in two seconds");
        put(pos, Blocks.AIR);
        put(pos.offset(-3, 3, 0), id("ars_nouveau:red_archwood_log").block());
        link = link(pos);
        made = gain(link, aura(0, 0).getBase(), 0, 2);
        check(made == 60, "a grove made " + made + " Source in two seconds, wanted 60");
    }

    private void aurelianPush() {
        BlockPos pos = at.offset(-3, 0, 0);
        SourceJarTile near = sourceJar(pos.offset(6, 0, 0), 0), far = sourceJar(pos.offset(-7, 0, 0), 0);
        var link = link(pos);
        link.getSourceStorage().setSource(1000);
        gain(link, 0, 0, 1);
        check(near.getSource() == 500 && link.getSource() == 500, "one second moved " + near.getSource() + " Source to the jar, wanted 500");
        gain(link, 0, 0, 1);
        check(near.getSource() == 1000 && link.getSource() == 0, "the jar holds " + near.getSource() + " and the link " + link.getSource());
        check(far.getSource() == 0, "a jar seven blocks away got " + far.getSource() + " Source");
    }

    // --- Essentia Sourcelink ---

    private void essentiaValues() throws Exception {
        record Pair(String aspect, int source, IAspectContainer jar, EssentiaSourcelinkBlockEntity link) {}
        List<Pair> pairs = new ArrayList<>();
        var files = server.getResourceManager().listResources("ars_thaumaturgia/aspect_source_values", p -> p.getPath().endsWith(".json"));
        for (var file : files.entrySet()) {
            JsonObject json;
            try (Reader in = file.getValue().openAsReader()) {
                json = JsonParser.parseReader(in).getAsJsonObject();
            }
            ResourceLocation id = ResourceLocation.parse(json.get("aspect").getAsString());
            if (!id.getNamespace().equals("thaumaturge")) continue;
            BlockPos jar = at.offset(-15 + pairs.size() % 11 * 3, 0, -15 + pairs.size() / 11 * 3);
            IAspectContainer essentia = essentiaJar(jar, id.getPath(), 2);
            put(jar.above(), ATRegistry.ESSENTIA_SOURCELINK.get());
            pairs.add(new Pair(id.getPath(), json.get("source").getAsInt(), essentia, be(jar.above())));
        }
        check(pairs.size() >= 30, "only " + pairs.size() + " aspects have a Source value");
        tick(15);
        for (Pair p : pairs) {
            check(p.link.getSource() == 2 * p.source && p.jar.amountOf(aspect(p.aspect)) == 0,
                    "two " + p.aspect + " made " + p.link.getSource() + " Source, wanted " + 2 * p.source);
        }

        roomyAura(this::essentiaFlux);
    }

    private void essentiaFlux() {
        BlockPos taint = at.offset(8, 0, 2);
        // Below 10 Vis the wild crystals nearby wither, and each one that dies puts a whole Flux in the air.
        setAura(60, 0);
        essentiaJar(taint, "vitium", 20);
        put(taint.above(), ATRegistry.ESSENTIA_SOURCELINK.get());
        tick(105);
        float flux = fluxInField();
        EssentiaSourcelinkBlockEntity link = be(taint.above());
        check(link.getSource() == 80, "twenty Vitium made " + link.getSource() + " Source, wanted 80");
        check(flux > 1.5f && flux < 2.5f, "twenty Vitium put " + flux + " Flux in the air, wanted 2");
    }

    private void essentiaPace() {
        BlockPos pos = at.offset(-3, 0, 0);
        Holder<IAspect> magic = aspect("praecantatio");
        IAspectContainer jar = essentiaJar(pos, "praecantatio", 100);
        put(pos.above(), ATRegistry.ESSENTIA_SOURCELINK.get());
        EssentiaSourcelinkBlockEntity link = be(pos.above());
        tick(50);
        check(jar.amountOf(magic) == 90 && link.getSource() == 260,
                "fifty ticks used " + (100 - jar.amountOf(magic)) + " Praecantatio for " + link.getSource() + " Source, wanted 10 for 260");
        link = reload(pos.above());
        check(link.getSource() == 260, "a reload left " + link.getSource() + " of 260 Source");
        tick(300);
        check(link.getSource() == 46 * 26 && jar.amountOf(magic) == 54,
                "a full link holds " + link.getSource() + " Source and the jar " + jar.amountOf(magic) + " essentia, wanted 1196 and 54");
        SourceJarTile store = sourceJar(pos.offset(4, 0, 0), 0);
        tick(1);
        until(10, () -> store.getSource() > 0);
        check(store.getSource() == 300, "one push moved " + store.getSource() + " Source, wanted 300");
        mine(pos.above(), id("minecraft:iron_pickaxe").stack());
        int left = jar.amountOf(magic), moved = store.getSource();
        tick(40);
        check(jar.amountOf(magic) == left && store.getSource() == moved, "a broken link went on working");
    }

    // --- Vis Condensers ---

    private ItemStack crystal(String aspect, int count) {
        return EssentiaCrystalAccess.create(aspect(aspect), count);
    }

    private BlockEntityArcaneWorkbench bench(BlockPos pos) {
        put(pos, TTBlocks.ARCANE_WORKBENCH.get());
        return be(pos);
    }

    /** Opens the workbench and waits for it to read the aura. */
    private void open(BlockPos bench) {
        stand(player, bench.south(2));
        use(bench, ItemStack.EMPTY);
        check(player.containerMenu != player.inventoryMenu, "the Arcane Workbench did not open");
        setAura(400, 0);
        tick(12);
    }

    private void nextSecond() {
        setAura(400, 0);
        tick(21);
    }

    /** Shift-clicks the result and returns how many came out. */
    private int craft(Item item) {
        int before = player.getInventory().countItem(item);
        player.containerMenu.clicked(0, 0, ClickType.QUICK_MOVE, player);
        return player.getInventory().countItem(item) - before;
    }

    private void condenser() {
        BlockPos pos = at.offset(-5, 0, 0), bench = at.offset(3, 0, 0);
        SourceJarTile jar = sourceJar(pos.offset(0, 0, -6), 10000);
        put(pos, ATRegistry.PRISMATIC_VIS_CONDENSER.get());
        PrismaticVisCondenserBlockEntity condenser = be(pos);
        tick(50);
        check(condenser.getSource() == 2000 && jar.getSource() == 8000, "fifty ticks drew " + condenser.getSource() + " Source, wanted 2000");
        tick(60);
        check(condenser.getSource() == 4000 && jar.getSource() == 6000, "a full condenser holds " + condenser.getSource() + ", the jar " + jar.getSource());
        put(jar.getBlockPos(), Blocks.AIR);

        ItemStack air = crystal("aer", 3), fire = crystal("ignis", 1);
        use(pos, air);
        check(air.getCount() == 2 && condenser.installedLensNames().equals(List.of("aer")), "the crystal lens did not go in: " + condenser.installedLensNames());
        use(pos, fire);
        check(fire.getCount() == 1, "a plain condenser took a second lens");

        // Two Aer crystals cost four Vis at the workbench.
        var grid = bench(bench).getInventory();
        grid.setItem(2, id("ars_nouveau:source_gem").stack(16));
        grid.setItem(4, id("ars_nouveau:purple_archwood_log").stack(16));
        grid.setItem(6, crystal("aer", 16));
        Item rod = id("ars_thaumaturgia:wand_rod_vexing_archwood").stack().getItem();
        open(bench);
        int made = craft(rod);
        check(made == 3, made + " rods in one second, wanted 3 for 1,200 centivis");
        check(condenser.getSource() == 4000 - 400 * made, made + " rods took " + (4000 - condenser.getSource()) + " Source, wanted 400 each");
        check(condenser.installedLensNames().equals(List.of("aer")), "crafting used up the lens");
        nextSecond();
        made = craft(rod);
        check(made == 3, made + " rods in the next second, wanted 3");

        condenser.getSourceStorage().setSource(399);
        nextSecond();
        made = craft(rod);
        check(made == 0 && condenser.getSource() == 399, "399 Source paid for " + made + " rods and left " + condenser.getSource());
        condenser.getSourceStorage().setSource(1234);
        condenser = reload(pos);
        check(condenser.getSource() == 1234 && condenser.installedLensNames().equals(List.of("aer")),
                "a reload left " + condenser.getSource() + " Source and lenses " + condenser.installedLensNames());
        nextSecond();
        made = craft(rod);
        check(made == 3 && condenser.getSource() == 34, "after a reload " + made + " rods left " + condenser.getSource() + " Source, wanted 3 and 34");
        player.closeContainer();

        mine(pos, id("minecraft:iron_pickaxe").stack());
        int back = 0;
        for (ItemStack s : dropsNear(pos, 2)) if (aspect("aer").equals(EssentiaCrystalAccess.aspect(s))) back += s.getCount();
        check(back == 1, "a broken condenser gave back " + back + " lenses");
    }

    private void hexCondenser() {
        BlockPos pos = at.offset(-5, 0, 0), bench = at.offset(3, 0, 0);
        put(pos, ATRegistry.PRISMATIC_VIS_CONDENSER.get());
        PrismaticVisCondenserBlockEntity condenser = be(pos);
        condenser.getSourceStorage().setSource(1234);
        use(pos, crystal("aer", 1));
        ItemStack upgrades = id("ars_thaumaturgia:hex_prism_upgrade").stack(2);
        use(pos, upgrades);
        condenser = be(pos);
        check(condenser.isHex() && upgrades.getCount() == 1, "the upgrade did not turn the condenser into a hex one");
        check(condenser.getSource() == 1234 && condenser.installedLensNames().equals(List.of("aer")),
                "the upgrade left " + condenser.getSource() + " Source and lenses " + condenser.installedLensNames());
        use(pos, upgrades);
        check(upgrades.getCount() == 1, "a hex condenser used up a second upgrade");
        for (String primal : PRIMALS) {
            ItemStack stack = crystal(primal, 1);
            use(pos, stack);
            check(stack.isEmpty() != primal.equals("aer"), primal + (stack.isEmpty() ? " went in twice" : " did not go in"));
        }
        check(condenser.installedLensNames().size() == 6, "a hex condenser holds " + condenser.installedLensNames());

        var grid = bench(bench).getInventory();
        grid.setItem(1, id("ars_nouveau:magebloom_fiber").stack(4));
        grid.setItem(4, id("ars_nouveau:source_gem").stack(4));
        for (int i = 6; i < 9; i++) grid.setItem(i, id("ars_nouveau:magebloom_fiber").stack(4));
        Item hat = level.getRecipeManager().byKey(ArsThaumaturgia.id("arcane_workbench/golem_mage_hat")).orElseThrow()
                .value().getResultItem(level.registryAccess()).getItem();
        open(bench);
        player.containerMenu.clicked(0, 0, ClickType.PICKUP, player);
        check(player.containerMenu.getCarried().is(hat), "the workbench gave " + player.containerMenu.getCarried());
        check(condenser.getSource() == 834, "one Aer and one Ordo took " + (1234 - condenser.getSource()) + " Source, wanted 400");
        player.containerMenu.setCarried(ItemStack.EMPTY);
        player.closeContainer();

        stand(player, pos.south(2));
        player.setShiftKeyDown(true);
        use(pos, ItemStack.EMPTY);
        player.setShiftKeyDown(false);
        check(condenser.installedLensNames().size() == 5, "a sneaking empty hand took no lens out");
    }

    // --- Scribing Prism ---

    private int pool(List<Holder<IAspect>> aspects) {
        return aspects.stream().mapToInt(a -> AspectPools.amount(player, a)).sum();
    }

    private void scribing() {
        BlockPos pos = at.offset(-3, 0, 0);
        var table = TTBlocks.RESEARCH_TABLE.get().defaultBlockState();
        put(pos, table.setValue(BlockResearchTable.FACING, Direction.EAST).setValue(BlockResearchTable.PART, ResearchTablePart.MAIN));
        put(pos.east(), table.setValue(BlockResearchTable.FACING, Direction.WEST).setValue(BlockResearchTable.PART, ResearchTablePart.EXT));
        put(pos.above(), ATRegistry.SOURCE_SCRIBING_PRISM.get());
        BlockEntityResearchTable desk = be(pos);
        SourceScribingPrismBlockEntity prism = be(pos.above());
        List<Holder<IAspect>> pair = null;
        for (String a : PRIMALS) for (String b : PRIMALS) {
            if (pair == null && !a.equals(b) && AspectCombinations.result(level.registryAccess(), aspect(a), aspect(b)) != null) pair = List.of(aspect(a), aspect(b));
        }
        if (!check(pair != null, "no two primal aspects combine")) return;
        AspectPools.setForCommand(player, pair, 500);
        use(pos, ItemStack.EMPTY);
        check(player.containerMenu != player.inventoryMenu, "the Research Table did not open");

        int had = pool(pair), spent = 0, uses = 0;
        for (int i = 0; i < 200; i++) {
            if (prism.getSource() < 100) {
                spent += 1000 - prism.getSource();
                prism.getSourceStorage().setSource(1000);
            }
            desk.combineAspects(player, pair.get(0), pair.get(1), false, false);
            uses += 2;
        }
        spent -= prism.getSource();
        int kept = uses - (had - pool(pair));
        log("scribing prism kept {} of {} aspects for {} Source", kept, uses, spent);
        check(spent == uses * 50, uses + " aspects cost " + spent + " Source, wanted 50 each");
        check(kept > uses * 0.25 && kept < uses * 0.45, "the prism kept " + kept + " of " + uses + " aspects, wanted about 35%");

        prism.getSourceStorage().setSource(49);
        prism = reload(pos.above());
        had = pool(pair);
        for (int i = 0; i < 20; i++) desk.combineAspects(player, pair.get(0), pair.get(1), false, false);
        check(had - pool(pair) == 40 && prism.getSource() == 49, "with 49 Source the prism kept " + (40 - had + pool(pair)) + " aspects and has " + prism.getSource());
        player.closeContainer();

        SourceJarTile jar = sourceJar(pos.offset(0, 0, -4), 1000);
        prism.getSourceStorage().setSource(0);
        tick(40);
        check(prism.getSource() == 400 && jar.getSource() == 600, "two seconds drew " + prism.getSource() + " Source, wanted 400");
    }

    // --- Spell Prism ---

    private void prismFill() {
        BlockPos pos = at.offset(-3, 0, 0);
        IAspectContainer jar = essentiaJar(pos, "lux", 20);
        put(pos.above(), ATRegistry.THAUMIC_SPELL_PRISM.get());
        ThaumicSpellPrismBlockEntity prism = be(pos.above());
        tick(150);
        check(prism.getStoredAmount() == 10, "ten pulls put " + prism.getStoredAmount() + " essentia in");
        tick(150);
        check(prism.getStoredAmount() == 16 && jar.amountOf(aspect("lux")) == 4, "a full prism holds " + prism.getStoredAmount() + " and left " + jar.amountOf(aspect("lux")));
        prism = reload(pos.above());
        check(prism.getStoredAmount() == 16 && aspect("lux").equals(prism.getStoredAspect()), "a reload left " + prism.getStoredAmount() + " of " + prism.getStoredAspect());
        var mined = net.minecraft.world.level.block.Block.getDrops(level.getBlockState(pos.above()), level, pos.above(), prism).getFirst();
        ThaumicSpellPrismBlockEntity placed = new ThaumicSpellPrismBlockEntity(pos.above(), level.getBlockState(pos.above()));
        placed.applyComponentsFromItemStack(mined);
        check(placed.getStoredAmount() == 16 && aspect("lux").equals(placed.getStoredAspect()), "a mined prism came back with " + placed.getStoredAmount() + " of " + placed.getStoredAspect());
        essentiaJar(pos.offset(4, 0, 0), "herba", 5);
        put(pos.offset(4, 1, 0), ATRegistry.THAUMIC_SPELL_PRISM.get());
        tick(35);
        ThaumicSpellPrismBlockEntity idle = be(pos.offset(4, 1, 0));
        check(idle.getStoredAmount() == 0, "the prism took Herba, which does nothing in it");
    }

    private IronGolem golem(BlockPos pos) {
        IronGolem golem = EntityType.IRON_GOLEM.create(level);
        golem.moveTo(Vec3.atBottomCenterOf(pos));
        golem.setNoAi(true);
        level.addFreshEntity(golem);
        golem.setHealth(50);
        return golem;
    }

    /** Fills a prism from a jar below it, sends a Harm bolt through it at a golem, and returns what the hit took. */
    private float shoot(BlockPos pos, String aspect, IronGolem golem) {
        put(pos, Blocks.AIR);
        put(pos.below(), Blocks.AIR);
        if (aspect != null) essentiaJar(pos.below(), aspect, 1);
        put(pos, ATRegistry.THAUMIC_SPELL_PRISM.get().defaultBlockState().setValue(ThaumicSpellPrismBlock.FACING, Direction.EAST));
        ThaumicSpellPrismBlockEntity prism = be(pos);
        if (aspect != null) check(until(20, () -> prism.getStoredAmount() == 1), "the prism took no " + aspect);
        stand(player, at.offset(0, 0, 6));
        // The golem may stand close to the last one's hurt cooldown.
        tick(10);
        float health = golem == null ? 0 : golem.getHealth();
        java.util.function.Consumer<net.neoforged.neoforge.event.entity.living.LivingDamageEvent.Post> watch = event -> {
            if (event.getEntity() == golem) log("prism {} damage {} raw {} applied {}", aspect,
                    event.getSource().getMsgId(), event.getOriginalDamage(), event.getNewDamage());
        };
        var bus = net.neoforged.neoforge.common.NeoForge.EVENT_BUS;
        bus.addListener(net.neoforged.bus.api.EventPriority.LOWEST, false,
                net.neoforged.neoforge.event.entity.living.LivingDamageEvent.Post.class, watch);
        try {
            RealPathSelfTest.book(player, Vec3.atCenterOf(pos), MethodProjectile.INSTANCE, EffectHarm.INSTANCE);
            if (golem != null) until(60, () -> golem.getHealth() != health);
            else tick(40);
        } finally {
            bus.unregister(watch);
        }
        if (aspect != null) check(prism.getStoredAmount() == 0, "a spell used no " + aspect);
        return golem == null ? 0 : health - golem.getHealth();
    }

    private void prismEffects() {
        BlockPos pos = at.offset(0, 1, -5), target = pos.offset(4, -1, 0);
        IronGolem golem = golem(target);
        float plain = shoot(pos, null, golem);
        if (!check(plain > 0, "a spell through an empty prism did no damage")) return;
        record Want(Holder<MobEffect> effect, int amplifier, int ticks, float bonus) {}
        Map<String, Want> wanted = new LinkedHashMap<>();
        wanted.put("ignis", new Want(null, 0, 0, 2));
        wanted.put("gelum", new Want(MobEffects.MOVEMENT_SLOWDOWN, 1, 100, 1.5f));
        wanted.put("perditio", new Want(MobEffects.WEAKNESS, 1, 100, 2));
        // The flux hit leaves one stack, and the spell after it sets off a Resonant Detonation: 1.65 times the spell, plus 2, plus 1 a stack.
        wanted.put("vitium", new Want(MobEffects.WITHER, 1, 120, 3 + plain * 0.65f + 2 + 1));
        wanted.put("lux", new Want(MobEffects.GLOWING, 0, 200, 0));
        wanted.put("victus", new Want(null, 0, 0, -4));
        wanted.put("motus", new Want(null, 0, 0, 0));
        wanted.put("vacuos", new Want(null, 0, 0, 0));
        for (var e : wanted.entrySet()) {
            golem.discard();
            golem = golem(target);
            float took = shoot(pos, e.getKey(), golem);
            Want want = e.getValue();
            check(Math.abs(took - plain - want.bonus) < 0.3f, e.getKey() + " hit for " + took + ", a plain spell for " + plain + ", wanted " + want.bonus + " more");
            if (want.effect != null) {
                var effect = golem.getEffect(want.effect);
                check(effect != null && effect.getAmplifier() == want.amplifier && Math.abs(effect.getDuration() - want.ticks) <= 2,
                        e.getKey() + " gave " + effect + ", wanted level " + (want.amplifier + 1) + " for " + want.ticks + " ticks");
            }
            if (e.getKey().equals("ignis")) check(golem.isOnFire(), "ignis did not burn");
        }
        golem.discard();

        // On a wall Lux leaves a light and Vacuos pulls items in.
        for (int y = 0; y < 3; y++) for (int z = -1; z <= 1; z++) put(target.offset(1, y, z), Blocks.STONE);
        BlockPos before = target.above();
        shoot(pos, "lux", null);
        check(level.getBlockState(before).is(BlockRegistry.LIGHT_BLOCK.get()), "Lux left " + level.getBlockState(before) + " on the wall");
        put(before, Blocks.AIR);
        ItemEntity item = drop(new ItemStack(Items.DIAMOND), Vec3.atCenterOf(before).add(0, 0, 3));
        item.setNoGravity(true);
        double away = item.position().distanceTo(Vec3.atCenterOf(before));
        double[] nearest = {away};
        put(pos.below(), Blocks.AIR);
        put(pos, Blocks.AIR);
        essentiaJar(pos.below(), "vacuos", 1);
        put(pos, ATRegistry.THAUMIC_SPELL_PRISM.get().defaultBlockState().setValue(ThaumicSpellPrismBlock.FACING, Direction.EAST));
        tick(30);
        RealPathSelfTest.book(player, Vec3.atCenterOf(pos), MethodProjectile.INSTANCE, EffectHarm.INSTANCE);
        until(40, () -> {
            nearest[0] = Math.min(nearest[0], item.position().distanceTo(Vec3.atCenterOf(before)));
            return false;
        });
        check(nearest[0] < away - 0.4, "Vacuos moved an item from " + away + " to " + nearest[0] + " blocks from the hit");
    }

    // --- mined ---

    private void mined() {
        List<String> ids = new ArrayList<>(List.of("aurelian_sourcelink", "essentia_sourcelink", "prismatic_vis_condenser",
                "hex_prismatic_vis_condenser", "source_stabilizer_pylon", "source_scribing_prism", "thaumic_spell_prism", "wixie_crucible_cap"));
        for (String optional : List.of("thauminite_source_jar", "thauminite_relay", "thauminite_spell_turret", "umbral_sourcelink")) {
            if (BuiltInRegistries.BLOCK.containsKey(ArsThaumaturgia.id(optional))) ids.add(optional);
        }
        for (String aspect : com.arsthaumaturgia.registry.ATCritters.BUDDING.keySet()) ids.add("budding_" + aspect + "_crystal");
        BlockPos pos = at.offset(0, 0, 2);
        for (String name : ids) {
            Block block = id("ars_thaumaturgia:" + name).block();
            put(pos, block);
            mine(pos, id("minecraft:iron_pickaxe").stack());
            List<ItemStack> drops = dropsNear(pos, 2);
            check(level.getBlockState(pos).isAir() && drops.size() == 1 && drops.getFirst().is(block.asItem()) && drops.getFirst().getCount() == 1,
                    name + " gave " + drops);
            level.getEntitiesOfClass(ItemEntity.class, new net.minecraft.world.phys.AABB(pos).inflate(3)).forEach(ItemEntity::discard);
        }
    }
}
