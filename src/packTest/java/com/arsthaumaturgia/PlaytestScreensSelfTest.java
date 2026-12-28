package com.arsthaumaturgia;

import com.hollingsworth.arsnouveau.api.documentation.entry.DocEntry;
import com.hollingsworth.arsnouveau.api.registry.DocumentationRegistry;
import com.hollingsworth.arsnouveau.client.gui.documentation.PageHolderScreen;
import com.leclowndu93150.thaumaturge.client.screen.research.ThaumonomiconBrowserScreen;
import com.mojang.blaze3d.pipeline.RenderTarget;
import java.util.ArrayDeque;
import java.util.Comparator;
import java.util.Deque;
import net.minecraft.client.Minecraft;
import net.minecraft.client.Screenshot;
import net.minecraft.commands.Commands;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.RenderFrameEvent;
import net.neoforged.neoforge.event.RegisterCommandsEvent;

/**
 * Test-only pictures of our screens for the hidden client playtest (never in the jar). {@code /atshots notebook} saves every
 * spread of our Worn Notebook entries (glyph entries are written by Ars Nouveau and left out), {@code /atshots research}
 * opens the Thaumonomicon on our tab. {@code /atshots left} answers with how many pictures are still to come.
 */
@EventBusSubscriber(modid = ArsThaumaturgia.MODID, value = Dist.CLIENT)
public final class PlaytestScreensSelfTest {
    /** Frames drawn between opening a page and saving it. */
    private static final int FRAMES = 4;

    private static final Deque<Shot> QUEUE = new ArrayDeque<>();
    private static int drawn;
    private static volatile int left;

    private record Shot(String name, Runnable open) {}

    private PlaytestScreensSelfTest() {}

    @SubscribeEvent
    public static void onCommands(RegisterCommandsEvent event) {
        event.getDispatcher().register(Commands.literal("atshots").requires(s -> s.hasPermission(2))
                .then(Commands.literal("notebook").executes(c -> onClient(PlaytestScreensSelfTest::notebook)))
                .then(Commands.literal("research").executes(c -> onClient(PlaytestScreensSelfTest::research)))
                .then(Commands.literal("left").executes(c -> {
                    c.getSource().sendSuccess(() -> Component.literal("pictures left " + left), false);
                    return left == 0 ? 1 : 0;
                })));
    }

    private static int onClient(Runnable work) {
        left++;
        Minecraft.getInstance().execute(() -> {
            try {
                work.run();
            } finally {
                left = QUEUE.size();
            }
        });
        return 1;
    }

    private static void notebook() {
        DocumentationRegistry.getEntries().stream()
                .filter(entry -> entry.id().getNamespace().equals(ArsThaumaturgia.MODID) && !entry.id().getPath().startsWith("glyph_"))
                .sorted(Comparator.comparing(DocEntry::id))
                .forEach(entry -> {
                    int spreads = Math.max(1, (entry.pages().size() + 1) / 2);
                    ArsThaumaturgia.LOGGER.info("ATSHOTS {} has {} pages", entry.id(), entry.pages().size());
                    for (int i = 0; i < spreads; i++) {
                        int spread = i;
                        QUEUE.add(new Shot("nb_" + entry.id().getPath() + "_" + (i + 1), () -> {
                            PageHolderScreen screen = new PageHolderScreen(entry);
                            Minecraft.getInstance().setScreen(screen);
                            for (int turn = 0; turn < spread; turn++) {
                                screen.arrowIndex++;
                                screen.onArrowIndexChange();
                            }
                        }));
                    }
                });
        QUEUE.add(new Shot(null, () -> Minecraft.getInstance().setScreen(null)));
    }

    private static void research() {
        try {
            var field = ThaumonomiconBrowserScreen.class.getDeclaredField("persistedCategoryId");
            field.setAccessible(true);
            field.set(null, ResourceLocation.fromNamespaceAndPath(ArsThaumaturgia.MODID, ArsThaumaturgia.MODID));
        } catch (ReflectiveOperationException e) {
            ArsThaumaturgia.LOGGER.error("ATSHOTS could not pick the research tab", e);
        }
        Minecraft.getInstance().setScreen(new ThaumonomiconBrowserScreen());
    }

    /** Granting every chapter queues minutes of toasts that would cover the right side of each picture. */
    @SubscribeEvent
    public static void beforeFrame(RenderFrameEvent.Pre event) {
        Minecraft.getInstance().getToasts().clear();
    }

    @SubscribeEvent
    public static void onFrame(RenderFrameEvent.Post event) {
        Shot shot = QUEUE.peek();
        if (shot == null) return;
        if (drawn == 0) shot.open().run();
        if (++drawn <= FRAMES) return;
        drawn = 0;
        if (shot.name() != null) {
            Minecraft mc = Minecraft.getInstance();
            RenderTarget target = mc.getMainRenderTarget();
            Screenshot.grab(mc.gameDirectory, shot.name() + ".png", target, done -> {});
        }
        QUEUE.remove();
        left = QUEUE.size();
    }
}
