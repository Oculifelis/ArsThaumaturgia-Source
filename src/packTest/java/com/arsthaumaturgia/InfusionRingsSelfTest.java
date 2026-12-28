package com.arsthaumaturgia;

import com.arsthaumaturgia.summon.rings.FloatingRingsContent;
import com.arsthaumaturgia.summon.rings.InfusionRingsItem;
import com.leclowndu93150.thaumaturge.api.aspect.AspectIndexAccess;
import com.leclowndu93150.thaumaturge.content.infusion.BlockEntityInfusionMatrix;
import com.leclowndu93150.thaumaturge.registry.TTBlocks;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.network.chat.contents.TranslatableContents;
import net.minecraft.network.protocol.game.ClientboundSystemChatPacket;
import net.minecraft.server.MinecraftServer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;

import java.util.List;

/** The Infusion Rings go on a Runic Matrix and nowhere else, and drop when it goes. */
final class InfusionRingsSelfTest extends WorkshopStage {
    private InfusionRingsSelfTest(MinecraftServer server, List<String> failures) throws Exception {
        super(server, failures);
    }

    static void run(MinecraftServer server, List<String> failures) {
        try {
            new InfusionRingsSelfTest(server, failures).all();
        } catch (Exception e) {
            failures.add("InfusionRingsSelfTest: " + e);
        }
    }

    @Override
    protected void scenes() {
        scene("Infusion Rings placed on every side of a matrix", this::placed);
        scene("Infusion Rings used anywhere else", this::refused);
        scene("Infusion Rings when the matrix goes", this::matrixGone);
        scene("Infusion Rings mined by hand", this::mined);
        scene("Infusion Rings data", this::data);
    }

    private BlockPos matrix() {
        BlockPos pos = at.above(2);
        put(pos, TTBlocks.INFUSION_MATRIX.get());
        return pos;
    }

    private static Block rings() {
        return FloatingRingsContent.INFUSION_RINGS.get();
    }

    private ItemStack two() {
        return new ItemStack(FloatingRingsContent.INFUSION_RINGS_ITEM.get(), 2);
    }

    private boolean ringsAt(BlockPos pos) {
        return level.getBlockState(pos).is(rings());
    }

    private int dropped() {
        return dropsNear(at, 8).stream().filter(s -> s.is(FloatingRingsContent.INFUSION_RINGS_ITEM.get())).mapToInt(ItemStack::getCount).sum();
    }

    private int held() {
        return player.getItemInHand(InteractionHand.MAIN_HAND).getCount();
    }

    private void placed() {
        BlockPos matrix = matrix();
        for (Direction side : Direction.values()) {
            use(matrix, two(), side);
            check(ringsAt(matrix.above()), "a click on the " + side + " of the matrix placed nothing on top");
            check(held() == 1, "a click on the " + side + " left " + held() + " of 2 in hand");
            check(side == Direction.UP || !ringsAt(matrix.relative(side)), "a click on the " + side + " also placed rings there");
            check(level.getBlockEntity(matrix.above()) != null, "the rings have no block entity");
            tick(5);
            check(ringsAt(matrix.above()), "the rings did not stay on the matrix");
            level.removeBlock(matrix.above(), false);
        }
        put(at.above(4), Blocks.STONE);
        put(matrix.above(), Blocks.STONE);
        use(at.above(4), two(), Direction.WEST);
        use(matrix, two(), Direction.NORTH);
        check(level.getBlockState(matrix.above()).is(Blocks.STONE), "the rings replaced a block above the matrix");
        check(told(InfusionRingsItem.NO_ROOM), "no word about the block above the matrix");
    }

    private void refused() {
        BlockPos matrix = matrix();
        online.get(player).outboundMessages().clear();
        use(at.below(), two(), Direction.UP);
        check(!ringsAt(at) && held() == 2, "the rings went on plain stone");
        check(told(InfusionRingsItem.NEEDS_MATRIX), "no word about the matrix when used on stone");
        // Beside and below the matrix, from a neighbour block.
        put(matrix.east(2), Blocks.STONE);
        use(matrix.east(2), two(), Direction.WEST);
        check(!ringsAt(matrix.east()) && held() == 2, "the rings went beside the matrix");
        put(at, Blocks.STONE);
        use(at, two(), Direction.UP);
        check(!ringsAt(at.above()) && held() == 2, "the rings went under the matrix");
        // A block next to the free spot above the matrix is as good as the matrix itself.
        put(matrix.above().east(), Blocks.STONE);
        use(matrix.above().east(), two(), Direction.WEST);
        check(ringsAt(matrix.above()), "the spot above the matrix refused the rings from the side");
        // One set of rings is not a matrix for the next.
        use(matrix.above(), two(), Direction.UP);
        check(!ringsAt(matrix.above(2)) && held() == 2, "the rings stacked");
    }

    private boolean told(String key) {
        return online.get(player).outboundMessages().stream().anyMatch(o -> o instanceof ClientboundSystemChatPacket p && p.overlay()
                && p.content().getContents() instanceof TranslatableContents t && t.getKey().equals(key));
    }

    private void matrixGone() {
        BlockPos matrix = matrix();
        use(matrix, two(), Direction.UP);
        player.getInventory().clearContent();
        mine(matrix, id("minecraft:iron_pickaxe").stack());
        tick(3);
        check(level.getBlockState(matrix.above()).isAir(), "the rings hang in the air with no matrix");
        check(dropped() + player.getInventory().countItem(FloatingRingsContent.INFUSION_RINGS_ITEM.get()) == 1, "a mined matrix dropped " + dropped() + " rings");

        dropsAway();
        matrix = matrix();
        use(matrix, two(), Direction.UP);
        player.getInventory().clearContent();
        put(matrix, Blocks.STONE);
        tick(3);
        check(level.getBlockState(matrix.above()).isAir() && dropped() == 1, "a replaced matrix dropped " + dropped() + " rings");
    }

    private void dropsAway() {
        player.getInventory().clearContent();
        level.getEntitiesOfClass(net.minecraft.world.entity.item.ItemEntity.class, new net.minecraft.world.phys.AABB(at).inflate(16)).forEach(e -> e.discard());
    }

    private void mined() {
        BlockPos matrix = matrix();
        use(matrix, two(), Direction.UP);
        player.getInventory().clearContent();
        mine(matrix.above(), id("minecraft:iron_pickaxe").stack());
        tick(3);
        check(dropped() + player.getInventory().countItem(FloatingRingsContent.INFUSION_RINGS_ITEM.get()) == 1, "mined rings dropped " + dropped());
        check(level.getBlockEntity(matrix) instanceof BlockEntityInfusionMatrix, "mining the rings took the matrix too");
    }

    private void data() {
        check(!AspectIndexAccess.of(FloatingRingsContent.INFUSION_RINGS_ITEM.get()).isEmpty(), "the rings have no aspects");
        check(rings().defaultBlockState().is(net.minecraft.tags.BlockTags.MINEABLE_WITH_PICKAXE), "a pickaxe is not the tool for the rings");
        check(server.getRecipeManager().byKey(ArsThaumaturgia.id("infusion/infusion_rings")).isPresent(), "the rings have no recipe");
        var book = com.leclowndu93150.thaumaturge.api.research.IResearchEntry.REGISTRY_KEY;
        check(level.registryAccess().registryOrThrow(book).containsKey(ArsThaumaturgia.id("floating_rings")), "the rings have no chapter");
    }
}
