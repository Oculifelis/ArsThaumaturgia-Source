package com.arsthaumaturgia;

import com.arsthaumaturgia.api.event.InfusionSourceCostEvent;
import com.arsthaumaturgia.data.ATDataTables;
import com.arsthaumaturgia.infusion.InfusionSource;
import com.hollingsworth.arsnouveau.common.block.tile.SourceJarTile;
import com.hollingsworth.arsnouveau.setup.registry.BlockRegistry;
import com.leclowndu93150.thaumaturge.content.infusion.BlockEntityInfusionMatrix;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.neoforge.common.NeoForge;

import java.lang.reflect.Field;
import java.lang.reflect.Method;
import java.util.List;
import java.util.Map;

/**
 * Infusion Source cost: the data table, the chunk sizes, the API event, drawing from a real Source Jar, and the
 * Infusion Matrix mixin paying a cycle and stalling (with the stability penalty) when no jar can pay.
 */
final class InfusionSourceSelfTest {
    private static boolean doubling;
    private static boolean listening;

    static void run(ServerLevel level, List<String> failures) {
        Map<String, Integer> expected = Map.ofEntries(
                Map.entry("budding_aer_crystal", 1500), Map.entry("budding_aqua_crystal", 1500),
                Map.entry("budding_ignis_crystal", 1500), Map.entry("budding_ordo_crystal", 1500),
                Map.entry("budding_perditio_crystal", 1500), Map.entry("budding_praecantatio_crystal", 1500),
                Map.entry("budding_terra_crystal", 1500), Map.entry("wand_rod_sourcewood", 2500),
                Map.entry("hex_prism_upgrade", 5000), Map.entry("source_focus_archmage", 10000),
                Map.entry("staff_rod_sourcewood", 16000), Map.entry("spell_whip", 2500),
                Map.entry("sourcewood_lance", 3000), Map.entry("lance_b", 5000), Map.entry("oathbound_spear", 4000),
                Map.entry("chakram_a", 4000));
        var recipes = level.getServer().getRecipeManager();
        for (var e : expected.entrySet()) {
            ResourceLocation id = ArsThaumaturgia.id("infusion/" + e.getKey());
            if (recipes.byKey(id).isEmpty()) failures.add("infusion_source: no recipe " + id);
            int cost = ATDataTables.infusionSourceCost(id);
            if (cost != e.getValue()) failures.add("infusion_source: " + id + " costs " + cost + ", expected " + e.getValue());
        }
        if (ATDataTables.infusionSourceCost(ResourceLocation.parse("thaumaturge:infusion/none")) != 0) {
            failures.add("infusion_source: unlisted recipe should cost 0");
        }

        if (InfusionSource.chunk(16000, 16000) != 800) failures.add("chunk(16000) != 800");
        if (InfusionSource.chunk(1500, 1500) != 100) failures.add("chunk(1500) != 100");
        if (InfusionSource.chunk(40000, 40000) != 1000) failures.add("chunk(40000) != 1000");
        if (InfusionSource.chunk(16000, 50) != 50) failures.add("chunk(16000, owed 50) != 50");

        BlockPos matrixPos = level.getSharedSpawnPos().atY(250);
        ResourceLocation staff = ArsThaumaturgia.id("infusion/staff_rod_sourcewood");
        if (!listening) {
            listening = true;
            NeoForge.EVENT_BUS.addListener((InfusionSourceCostEvent ev) -> {
                if (doubling) ev.setCost(ev.getCost() * 2);
            });
        }
        int plain = InfusionSource.costFor(level, matrixPos, null, staff);
        doubling = true;
        int doubled = InfusionSource.costFor(level, matrixPos, null, staff);
        doubling = false;
        if (plain != 16000) failures.add("costFor staff rod = " + plain + ", expected 16000");
        if (doubled != 32000) failures.add("InfusionSourceCostEvent listener did not change the cost (" + doubled + ")");

        // a real Source Jar three blocks from the matrix
        BlockPos jarPos = matrixPos.east(3);
        level.getChunkAt(jarPos);
        level.setBlockAndUpdate(jarPos, BlockRegistry.SOURCE_JAR.get().defaultBlockState());
        if (!(level.getBlockEntity(jarPos) instanceof SourceJarTile jar)) {
            failures.add("Source Jar block entity missing at " + jarPos);
            return;
        }
        try {
            jar.setSource(5000);
            if (!InfusionSource.take(level, matrixPos, 800)) failures.add("take(800) failed with a 5000 Source jar in range");
            if (jar.getSource() != 4200) failures.add("jar holds " + jar.getSource() + " after take(800), expected 4200");

            BlockState matrixState = BuiltInRegistries.BLOCK.get(ResourceLocation.parse("thaumaturge:infusion_matrix")).defaultBlockState();
            BlockEntityInfusionMatrix matrix = new BlockEntityInfusionMatrix(matrixPos, matrixState);
            Field owed = field("arsThaumaturgia$sourceOwed");
            Field total = field("arsThaumaturgia$sourceTotal");
            Field shortF = field("arsThaumaturgia$sourceShort");
            Field stability = field("stability");
            Method pay = BlockEntityInfusionMatrix.class.getDeclaredMethod("arsThaumaturgia$paySource", ServerLevel.class);
            pay.setAccessible(true);

            owed.setInt(matrix, 1600);
            total.setInt(matrix, 1600);
            if (!(boolean) pay.invoke(matrix, level)) failures.add("matrix cycle stalled with Source in range");
            if (owed.getInt(matrix) != 1500) failures.add("matrix owes " + owed.getInt(matrix) + " after one cycle, expected 1500");
            if (jar.getSource() != 4100) failures.add("jar holds " + jar.getSource() + " after a matrix cycle, expected 4100");

            jar.setSource(0);
            float before = stability.getFloat(matrix);
            if ((boolean) pay.invoke(matrix, level)) failures.add("matrix cycle paid with an empty jar");
            if (!shortF.getBoolean(matrix)) failures.add("matrix not marked short of Source");
            if (Math.abs(before - 0.25F - stability.getFloat(matrix)) > 1e-4) failures.add("stall did not cost 0.25 stability");
            if (owed.getInt(matrix) != 1500) failures.add("stalled cycle changed the Source owed");

            jar.setSource(2000);
            if (!(boolean) pay.invoke(matrix, level) || shortF.getBoolean(matrix)) failures.add("matrix did not resume after the jar was refilled");
            ArsThaumaturgia.LOGGER.info("Infusion Source self test: pay, stall and resume checked; jar now {}", jar.getSource());
        } catch (ReflectiveOperationException e) {
            failures.add("InfusionSourceMixin not applied as expected: " + e);
        } finally {
            level.setBlockAndUpdate(jarPos, Blocks.AIR.defaultBlockState());
        }
    }

    private static Field field(String name) throws NoSuchFieldException {
        Field f = BlockEntityInfusionMatrix.class.getDeclaredField(name);
        f.setAccessible(true);
        return f;
    }

    private InfusionSourceSelfTest() {}
}
