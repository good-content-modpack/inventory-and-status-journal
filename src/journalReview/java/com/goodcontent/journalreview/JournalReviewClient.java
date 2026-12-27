package com.goodcontent.journalreview;

import net.minecraft.client.Minecraft;
import net.minecraft.client.Screenshot;
import net.minecraft.client.gui.screens.inventory.InventoryScreen;
import net.minecraft.world.item.ItemStack;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import top.theillusivec4.curios.common.network.NetworkHandler;
import top.theillusivec4.curios.common.network.client.CPacketOpenCurios;
import net.p3pp3rf1y.sophisticatedbackpacks.network.SBPPacketHandler;
import net.p3pp3rf1y.sophisticatedbackpacks.network.BackpackOpenMessage;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;

/** Calls native open/reload APIs and captures the real framebuffer. Never synthesizes pointer input. */
@Mod.EventBusSubscriber(modid="journal_review_support", value=Dist.CLIENT)
public final class JournalReviewClient {
    private static String capture;
    private static int delay;
    private static boolean reloading;

    @SubscribeEvent public static void tick(TickEvent.ClientTickEvent event) {
        if (event.phase != TickEvent.Phase.END || JournalReview.root() == null) return;
        if (capture != null) {
            if (delay > 0) delay--;
            return; // Leave the next request unclaimed until this one finishes.
        }
        if (reloading) return;
        try {
            String request = ReviewCommands.claim(JournalReview.root(), "client");
            if (request != null) apply(Minecraft.getInstance(), request);
        } catch (IOException | RuntimeException error) { JournalReview.failed("client", "request_failed", error); }
    }

    @SubscribeEvent public static void rendered(TickEvent.RenderTickEvent event) {
        if (event.phase != TickEvent.Phase.END || capture == null || delay > 0) return;
        String name = capture;
        capture = null;
        try { captureFrame(Minecraft.getInstance(), JournalReview.root(), name); }
        catch (IOException | RuntimeException error) { JournalReview.failed("client", "capture_failed", error); }
    }

    private static void captureFrame(Minecraft mc, Path root, String name) throws IOException {
        Path pending = Files.createTempFile(root, "capture-", ".png");
        try (var image = Screenshot.takeScreenshot(mc.getMainRenderTarget())) {
            var player = mc.player;
            String data = "{\"screen\":\"" + (mc.screen == null ? "null" : mc.screen.getClass().getName())
                + "\",\"menu\":\"" + (player == null ? "null" : player.containerMenu.getClass().getName())
                + "\",\"framebuffer\":\"" + mc.getWindow().getWidth() + "x" + mc.getWindow().getHeight()
                + "\",\"gui\":\"" + mc.getWindow().getGuiScaledWidth() + "x" + mc.getWindow().getGuiScaledHeight()
                + "\",\"scale\":" + mc.getWindow().getGuiScale()
                + ",\"level\":" + (player == null ? -1 : player.experienceLevel)
                + ",\"progress\":" + (player == null ? -1 : player.experienceProgress) + ",\"pointer_input\":false}";
            image.writeToFile(pending);
            Files.move(pending, root.resolve(name + ".png"), StandardCopyOption.ATOMIC_MOVE, StandardCopyOption.REPLACE_EXISTING);
            ReviewCommands.write(root, name + ".json", data);
            JournalReview.acknowledge("client", "capture " + name);
        } finally { Files.deleteIfExists(pending); }
    }

    private static void apply(Minecraft mc, String request) {
        if (request.startsWith("capture ")) {
            String name = request.substring(8);
            if (!ReviewCommands.captureName(name)) throw new IllegalArgumentException("Invalid review capture name");
            capture = name;
            delay = 40;
            return;
        }
        if (request.equals("stop")) { JournalReview.acknowledge("client", request); mc.stop(); return; }
        if (request.equals("reload")) {
            var reload = mc.reloadResourcePacks();
            reloading = true;
            reload.whenComplete((ignored, error) -> mc.execute(() -> {
                reloading = false;
                if (error == null) JournalReview.acknowledge("client", request);
                else JournalReview.failed("client", "reload_failed", error);
            }));
            return;
        }
        if (mc.player == null) throw new IllegalStateException("Review player absent");
        switch (request) {
            case "close" -> mc.player.closeContainer();
            case "inventory" -> mc.setScreen(new InventoryScreen(mc.player));
            case "curios" -> NetworkHandler.INSTANCE.sendToServer(new CPacketOpenCurios(ItemStack.EMPTY));
            case "backpack" -> SBPPacketHandler.INSTANCE.sendToServer(new BackpackOpenMessage());
            default -> throw new IllegalArgumentException("Unknown client review command");
        }
        JournalReview.acknowledge("client", request);
    }
}
