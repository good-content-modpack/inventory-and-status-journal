package com.bettercontent.journalreview;

import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.ItemStack;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import top.theillusivec4.curios.api.CuriosApi;
import top.theillusivec4.curios.common.CuriosConfig;
import java.nio.file.Files;
import java.nio.file.Path;

/** Native fixture setup only. No pointer input, custom menu or production gameplay changes. */
@Mod("journal_review_support")
public final class JournalReview {
    static Path root() { return Path.of(System.getProperty("journal.review.root")); }
    static String request(String side) throws Exception {
        Path path = root().resolve(side + ".request");
        if (!Files.isRegularFile(path)) return null;
        String command = Files.readString(path).trim();
        Files.delete(path);
        return command;
    }
    @Mod.EventBusSubscriber(modid="journal_review_support")
    public static final class Server {
        @SubscribeEvent public static void tick(TickEvent.ServerTickEvent event) throws Exception {
            if (event.phase != TickEvent.Phase.END) return;
            String request = request("server");
            if (request == null) return;
            var server = net.minecraftforge.server.ServerLifecycleHooks.getCurrentServer();
            if (request.equals("stop")) { server.halt(false); return; }
            var players = server.getPlayerList().getPlayers();
            if (players.isEmpty()) throw new IllegalStateException("Review player absent");
            var player = players.get(0);
            switch (request) {
                case "admission" -> BackpackAdmissionObservation.observe(player);
                case "xp-zero" -> { player.setExperienceLevels(0); player.setExperiencePoints(0); }
                case "xp-gain" -> player.giveExperiencePoints(150);
                case "xp-spend" -> player.onEnchantmentPerformed(ItemStack.EMPTY, 3);
                case "legacy" -> CuriosConfig.SERVER.enableLegacyMenu.set(true);
                case "modern" -> CuriosConfig.SERVER.enableLegacyMenu.set(false);
                case "bag", "no-bag", "large-bag" -> {
                    var handler = CuriosApi.getCuriosInventory(player).resolve().orElseThrow();
                    var slots = handler.getStacksHandler("better_backpack").orElseThrow().getStacks();
                    slots.setStackInSlot(0, request.equals("no-bag") ? ItemStack.EMPTY : new ItemStack(
                        BuiltInRegistries.ITEM.get(new ResourceLocation("sophisticatedbackpacks",
                            request.equals("large-bag") ? "netherite_backpack" : "backpack"))));
                }
                default -> throw new IllegalArgumentException(request);
            }
            Files.writeString(root().resolve("server.ack"), request + " level=" + player.experienceLevel + " progress=" + player.experienceProgress);
        }
    }
}
