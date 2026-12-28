package com.arsthaumaturgia;

import com.arsthaumaturgia.critter.FamiliarPech;
import com.arsthaumaturgia.registry.ATCritters;
import com.mojang.blaze3d.platform.NativeImage;
import com.mojang.brigadier.arguments.StringArgumentType;
import java.io.IOException;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.client.Minecraft;
import net.minecraft.commands.Commands;
import net.minecraft.network.chat.Component;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.RegisterCommandsEvent;
import org.lwjgl.opengl.GL11;

/**
 * Test-only look at the Pech familiar's in-game recolor (never in the jar). {@code /atpech spawn} puts a still one before
 * the player, {@code /atpech pack <name>} reloads the resources with run/client/resourcepacks/name on top ({@code none} for
 * no pack), {@code /atpech ready} answers whether that is done, {@code /atpech dump <name>} saves the texture on the graphics
 * card to screenshots.
 */
@EventBusSubscriber(modid = ArsThaumaturgia.MODID, value = Dist.CLIENT)
public final class PlaytestPechSelfTest {
    private static volatile boolean busy;

    private PlaytestPechSelfTest() {}

    @SubscribeEvent
    public static void onCommands(RegisterCommandsEvent event) {
        event.getDispatcher().register(Commands.literal("atpech").requires(s -> s.hasPermission(2))
                .then(Commands.literal("spawn").executes(c -> {
                    var player = c.getSource().getPlayerOrException();
                    var pech = new FamiliarPech(ATCritters.FAMILIAR_PECH.get(), player.level());
                    pech.setOwnerID(player.getUUID());
                    pech.setNoAi(true);
                    pech.moveTo(player.getX(), player.getY(), player.getZ() + 1.6, 160, 0);
                    pech.setYBodyRot(160);
                    pech.setYHeadRot(160);
                    return player.level().addFreshEntity(pech) ? 1 : 0;
                }))
                .then(Commands.literal("ready").executes(c -> {
                    boolean done = !busy;
                    c.getSource().sendSuccess(() -> Component.literal(done ? "pech ready" : "pech busy"), false);
                    return done ? 1 : 0;
                }))
                .then(Commands.literal("pack").then(Commands.argument("name", StringArgumentType.word()).executes(c -> {
                    String name = StringArgumentType.getString(c, "name");
                    busy = true;
                    Minecraft.getInstance().execute(() -> reload(name));
                    return 1;
                })))
                .then(Commands.literal("dump").then(Commands.argument("name", StringArgumentType.word()).executes(c -> {
                    String name = StringArgumentType.getString(c, "name");
                    Minecraft.getInstance().execute(() -> dump(name));
                    return 1;
                }))));
    }

    private static void reload(String name) {
        Minecraft mc = Minecraft.getInstance();
        var packs = mc.getResourcePackRepository();
        packs.reload();
        List<String> selected = new ArrayList<>(packs.getSelectedIds());
        selected.removeIf(id -> id.startsWith("file/"));
        if (!name.equals("none")) selected.add("file/" + name);
        packs.setSelected(selected);
        ArsThaumaturgia.LOGGER.info("ATPECH packs {}", packs.getSelectedIds());
        mc.reloadResourcePacks().whenComplete((done, error) -> {
            if (error != null) ArsThaumaturgia.LOGGER.error("ATPECH reload failed", error);
            busy = false;
        });
    }

    private static void dump(String name) {
        Minecraft mc = Minecraft.getInstance();
        mc.getTextureManager().getTexture(FamiliarPech.TEXTURE).bind();
        int width = GL11.glGetTexLevelParameteri(GL11.GL_TEXTURE_2D, 0, GL11.GL_TEXTURE_WIDTH);
        int height = GL11.glGetTexLevelParameteri(GL11.GL_TEXTURE_2D, 0, GL11.GL_TEXTURE_HEIGHT);
        try (NativeImage image = new NativeImage(width, height, false)) {
            image.downloadTexture(0, false);
            image.writeToFile(mc.gameDirectory.toPath().resolve("screenshots/pech_texture_" + name + ".png"));
            ArsThaumaturgia.LOGGER.info("ATPECH dumped {} {}x{}", name, width, height);
        } catch (IOException e) {
            ArsThaumaturgia.LOGGER.error("ATPECH dump failed", e);
        }
    }
}
