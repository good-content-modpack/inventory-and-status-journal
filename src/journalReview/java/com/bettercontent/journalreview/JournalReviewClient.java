package com.bettercontent.journalreview;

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
import java.nio.file.Files;

/** Calls native open/reload APIs and captures the real framebuffer. Never synthesizes pointer input. */
@Mod.EventBusSubscriber(modid="journal_review_support", value=Dist.CLIENT)
public final class JournalReviewClient {
    private static String capture;
    private static int delay;
    @SubscribeEvent public static void tick(TickEvent.ClientTickEvent event) throws Exception {
        if (event.phase != TickEvent.Phase.END) return;
        var mc = Minecraft.getInstance();
        if (capture != null && --delay == 0) {
            try (var image = Screenshot.takeScreenshot(mc.getMainRenderTarget())) {
                image.writeToFile(JournalReview.root().resolve(capture + ".png"));
            }
            var player = mc.player;
            String data = "{\"screen\":\"" + (mc.screen == null ? "null" : mc.screen.getClass().getName())
                + "\",\"menu\":\"" + (player == null ? "null" : player.containerMenu.getClass().getName())
                + "\",\"framebuffer\":\"" + mc.getWindow().getWidth() + "x" + mc.getWindow().getHeight()
                + "\",\"gui\":\"" + mc.getWindow().getGuiScaledWidth() + "x" + mc.getWindow().getGuiScaledHeight()
                + "\",\"scale\":" + mc.getWindow().getGuiScale()
                + ",\"level\":" + (player == null ? -1 : player.experienceLevel)
                + ",\"progress\":" + (player == null ? -1 : player.experienceProgress) + ",\"pointer_input\":false}";
            Files.writeString(JournalReview.root().resolve(capture + ".json"), data);
            capture = null;
        }
        String request = JournalReview.request("client");
        if (request == null) return;
        if (request.startsWith("capture ")) {
            capture = request.substring(8);
            if (!capture.matches("[a-zA-Z0-9_-]+")) throw new IllegalArgumentException(capture);
            delay = 40;
            return;
        }
        if (request.equals("stop")) { mc.stop(); return; }
        if (request.equals("reload")) {
            mc.reloadResourcePacks().thenRun(() -> {
                try { Files.writeString(JournalReview.root().resolve("client.ack"), "reload"); }
                catch (java.io.IOException failure) { throw new java.io.UncheckedIOException(failure); }
            });
            return;
        }
        if (mc.player == null) throw new IllegalStateException("Review player absent");
        switch (request) {
            case "close" -> mc.player.closeContainer();
            case "inventory" -> mc.setScreen(new InventoryScreen(mc.player));
            case "curios" -> NetworkHandler.INSTANCE.sendToServer(new CPacketOpenCurios(ItemStack.EMPTY));
            case "backpack" -> {
                var type = Class.forName("net.p3pp3rf1y.sophisticatedbackpacks.network.SBPPacketHandler");
                var handler = type.getField("INSTANCE").get(null);
                var message = Class.forName("net.p3pp3rf1y.sophisticatedbackpacks.network.BackpackOpenMessage").getConstructor().newInstance();
                type.getMethod("sendToServer", Object.class).invoke(handler, message);
            }
            default -> throw new IllegalArgumentException(request);
        }
        Files.writeString(JournalReview.root().resolve("client.ack"), request);
    }
}
