package com.goodcontent.journalreview;

import com.mojang.logging.LogUtils;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.ItemStack;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import top.theillusivec4.curios.api.CuriosApi;
import top.theillusivec4.curios.common.CuriosConfig;

import java.io.IOException;
import java.nio.file.Path;
import java.util.UUID;

/** Native fixture setup only. No pointer input, custom menu or production gameplay changes. */
@Mod("journal_review_support")
public final class JournalReview {
    private static final String FIXTURE_BAG = "journal_review_fixture_bag";

    private static final class Directory {
        static final Path ROOT = locate();
        private static Path locate() {
            try { return ReviewCommands.root(System.getProperty("journal.review.root")); }
            catch (IOException | RuntimeException invalid) {
                LogUtils.getLogger().warn("Journal review support is disabled: configure a writable -Djournal.review.root ({})", invalid.getMessage());
                return null;
            }
        }
    }

    static Path root() { return Directory.ROOT; }

    static void acknowledge(String side, String value) {
        try { ReviewCommands.write(root(), side + ".ack", value); }
        catch (IOException | RuntimeException failure) { LogUtils.getLogger().warn("Could not write Journal {} acknowledgement", side, failure); }
    }

    static void failed(String side, String reason, Throwable failure) {
        LogUtils.getLogger().warn("Journal {} review request rejected ({})", side, reason, failure);
        acknowledge(side, "error " + reason);
    }

    @Mod.EventBusSubscriber(modid="journal_review_support")
    public static final class Server {
        @SubscribeEvent public static void tick(TickEvent.ServerTickEvent event) {
            if (event.phase != TickEvent.Phase.END || root() == null) return;
            try {
                String request = ReviewCommands.claim(root(), "server");
                if (request != null) apply(event.getServer(), request);
            } catch (IOException | RuntimeException error) { failed("server", "request_failed", error); }
        }

        private static void apply(MinecraftServer server, String request) throws IOException {
            switch (request) {
                case "stop" -> { acknowledge("server", request); server.halt(false); return; }
                case "legacy", "modern" -> {
                    CuriosConfig.SERVER.enableLegacyMenu.set(request.equals("legacy"));
                    acknowledge("server", request);
                    return;
                }
                case "admission", "xp-zero", "xp-gain", "xp-spend", "bag", "no-bag", "large-bag" -> { }
                default -> throw new IllegalArgumentException("Unknown server review command");
            }
            ServerPlayer player = selectPlayer(server);
            switch (request) {
                case "admission" -> BackpackAdmissionObservation.observe(player);
                case "xp-zero" -> { player.setExperienceLevels(0); player.setExperiencePoints(0); }
                case "xp-gain" -> player.giveExperiencePoints(150);
                case "xp-spend" -> player.onEnchantmentPerformed(ItemStack.EMPTY, 3);
                case "bag", "no-bag", "large-bag" -> setFixtureBag(player, request);
                default -> throw new AssertionError("Validated review command was not handled");
            }
            acknowledge("server", request + " level=" + player.experienceLevel + " progress=" + player.experienceProgress);
        }

        private static ServerPlayer selectPlayer(MinecraftServer server) {
            var list = server.getPlayerList();
            String configured = System.getProperty("journal.review.player");
            if (configured != null && !configured.isBlank()) {
                ServerPlayer player = list.getPlayer(UUID.fromString(configured));
                if (player != null) return player;
                throw new IllegalStateException("Configured review player is not online");
            }
            if (list.getPlayerCount() != 1) throw new IllegalStateException("Review requires exactly one player or an explicit target UUID");
            return list.getPlayers().get(0);
        }

        private static void setFixtureBag(ServerPlayer player, String request) {
            ItemStack replacement = ItemStack.EMPTY;
            if (!request.equals("no-bag")) {
                var id = new ResourceLocation("sophisticatedbackpacks", request.equals("large-bag") ? "netherite_backpack" : "backpack");
                var item = BuiltInRegistries.ITEM.getOptional(id).orElseThrow(() -> new IllegalStateException("Missing fixture backpack " + id));
                replacement = new ItemStack(item);
                replacement.getOrCreateTag().putBoolean(FIXTURE_BAG, true);
            }
            var handler = CuriosApi.getCuriosInventory(player).resolve().orElseThrow();
            var slots = handler.getStacksHandler("better_backpack").orElseThrow().getStacks();
            ItemStack current = slots.getStackInSlot(0);
            if (!current.isEmpty()) {
                var tag = current.getTag();
                if (tag == null || !tag.getBoolean(FIXTURE_BAG)) throw new IllegalStateException("Refusing to replace a non-fixture backpack");
                if (!replacement.isEmpty() && current.is(replacement.getItem())) return; // Retries preserve the current stack.
                if (tag.size() != 1) throw new IllegalStateException("Refusing to remove a fixture backpack with saved data");
            }
            slots.setStackInSlot(0, replacement);
        }
    }
}
