package com.bettercontent.journaltestsupport;

import com.bettercontent.betterjournalinventory.JournalInventoryScreen;
import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import dev.emi.emi.api.EmiApi;
import dev.emi.emi.api.recipe.handler.EmiCraftContext;
import dev.emi.emi.registry.EmiRecipeFiller;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.ClickType;
import net.minecraft.world.inventory.RecipeBookMenu;
import net.minecraft.world.item.ItemStack;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.eventbus.api.EventPriority;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.AtomicMoveNotSupportedException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.util.Set;

/**
 * Fixture-only client driver. Never shipped in the production artifact.
 *
 * One outstanding request per player, atomically published by the orchestrator:
 * request-PLAYER.json {run_id, request_id, action, slot?, button?, click_type?, recipe_id?}.
 * IDs are opaque JSON strings of 1..256 characters. The run/player must exactly match the JVM
 * bc.journal.contract.run_id/player properties. Actions are open/reopen/click/close/snapshot/emi_fill/recipe_fill/resize.
 * Before click/emi_fill/recipe_fill/snapshot/resize, the request MUST include minimum_state_id and
 * pre_snapshot {menu_id,menu_type,slots:[{index,item,count,nbt},...]}. The client waits for that
 * authoritative state before dispatch; open/reopen/close are exempt. Optional pre_snapshot.cursor is
 * also checked. Both pre- and post-dispatch waits share the same 200-tick total timeout.
 * Click uses vanilla menu indices, including -999 outside; click_type is a ClickType enum name.
 * recipe_fill requests one recipe-book placement; emi_fill requests one EMI FILL_BUTTON/NONE fill.
 *
 * After dispatch, dispatched-PLAYER.json contains IDs, action, dispatch_tick and status=dispatched.
 * The driver sends a read-only journalbarrier command on the same connection AFTER the action.
 * The server observes normal synchronization only (never a forced resend), then publishes
 * sync-PLAYER.json {run_id,request_id,minimum_state_id?,snapshot?}. The optional snapshot's menu_id
 * is also checked. Matching sync is mandatory even for snapshot/no-op actions. After observing it,
 * the client waits for the minimum state ID and five identical client snapshots (at least ten ticks
 * after dispatch), then writes response-PLAYER.json {IDs,action,status,detail,snapshot,...}.
 * A passed response proves dispatch plus stable post-barrier observation, NOT recipe/click semantics;
 * those require comparison against the independent server oracle. Geometry is not pixel evidence.
 * Open passively waits for any late server-close packet to clear the screen before queuing the
 * normal inventory key; it never closes another screen. Waiting is included in the 200-tick total
 * request timeout. No server/menu mutation, pointer or pixel synthesis.
 */
@Mod.EventBusSubscriber(modid = "better_journal_test_support", value = Dist.CLIENT)
public final class JournalContractClient {
    private static final Logger LOGGER = LoggerFactory.getLogger("better_journal_test_support/client");
    private static final int TIMEOUT_TICKS = 200;
    private static final Set<String> ACTIONS = Set.of("open", "reopen", "click", "close", "snapshot", "emi_fill", "recipe_fill", "resize");
    private static final long MAX_REQUEST_BYTES = 4 * 1024 * 1024;
    private static final long MAX_OBSERVATION_BYTES = 4 * 1024 * 1024;
    private static long tick;
    private static Pending pending;
    private static String completedKey = "";
    private static String badRequest = "";
    private static boolean badDirectoryReported;

    private JournalContractClient() {}

    private static final class Pending {
        final JsonObject request;
        final Path directory;
        final String player;
        final String key;
        final long start;
        boolean dispatched;
        boolean openQueued;
        boolean reopenClosed;
        long dispatchTick = -1;
        long syncTick = -1;
        String previous = "";
        int stable;
        String pathDetail = "";

        Pending(JsonObject request, Path directory, String player, String key) {
            this.request = request;
            this.directory = directory;
            this.player = player;
            this.key = key;
            this.start = tick;
        }
    }

    @SubscribeEvent(priority = EventPriority.LOWEST)
    public static void tick(TickEvent.ClientTickEvent event) {
        if (event.phase != TickEvent.Phase.END) return;
        tick++;
        String configured = System.getProperty("bc.journal.contract.dir", "");
        if (configured.isBlank()) return;
        final Path directory;
        try {
            directory = Path.of(configured);
            if (!directory.isAbsolute()) throw new IllegalArgumentException("bc.journal.contract.dir must be absolute");
        } catch (RuntimeException failure) {
            if (!badDirectoryReported) LOGGER.error("Journal fixture client disabled: {}", failure.toString());
            badDirectoryReported = true;
            return;
        }
        Minecraft mc = Minecraft.getInstance();
        if (pending != null) {
            try {
                advance(mc);
            } catch (Exception failure) {
                finish(mc, "failed", failure.getClass().getSimpleName() + ": " + failure.getMessage());
            }
            return;
        }
        if (tick % 4 != 0 || mc.player == null || mc.level == null || mc.gameMode == null) return;
        String player = mc.player.getGameProfile().getName();
        if (!player.matches("[A-Za-z0-9_]{1,16}")
            || !player.equals(System.getProperty("bc.journal.contract.player"))) return;
        Path requestFile = directory.resolve("request-" + player + ".json");
        if (!Files.isRegularFile(requestFile)) return;
        try {
            if (Files.size(requestFile) > MAX_REQUEST_BYTES) throw new IOException("request exceeds 4 MiB");
            JsonObject request = readJson(requestFile);
            requireId(request, "run_id");
            requireId(request, "request_id");
            if (!request.get("run_id").getAsString().equals(System.getProperty("bc.journal.contract.run_id")))
                throw new IllegalArgumentException("request run_id does not match configured fixture run");
            String key = request.get("run_id") + ":" + request.get("request_id");
            if (key.equals(completedKey)) return;
            Path responseFile = directory.resolve("response-" + player + ".json");
            if (Files.isRegularFile(responseFile) && matches(request, readJson(responseFile))) {
                completedKey = key;
                return; // Do not replay an already completed action after reconnect/restart.
            }
            pending = new Pending(request, directory, player, key);
            dispatch(mc);
        } catch (Exception failure) {
            if (pending != null) finish(mc, "failed", failure.getClass().getSimpleName() + ": " + failure.getMessage());
            else if (!failure.toString().equals(badRequest)) {
                badRequest = failure.toString();
                LOGGER.warn("Invalid journal fixture client request: {}", badRequest);
            }
        }
    }

    private static void dispatch(Minecraft mc) throws IOException {
        Pending p = pending;
        String action = string(p.request, "action");
        if (!ACTIONS.contains(action)) throw new IllegalArgumentException("unsupported action: " + action);
        if (!Set.of("open", "reopen", "close").contains(action) && !preDispatchReady(mc, p.request)) {
            p.pathDetail = "waiting for authoritative pre_snapshot and minimum_state_id";
            return;
        }
        AbstractContainerMenu menu = mc.player.containerMenu;
        switch (action) {
            case "open", "reopen" -> {
                if (action.equals("reopen") && !p.reopenClosed) {
                    if (!(mc.screen instanceof AbstractContainerScreen<?>)) throw new IllegalStateException("reopen requires the current container screen");
                    mc.screen.onClose(); p.reopenClosed = true; p.pathDetail = "normal screen close before reopen"; return;
                }
                if (mc.player.isCreative() || mc.player.isSpectator())
                    throw new IllegalStateException("open requires a survival player");
                if (mc.screen != null) {
                    p.pathDetail = "waiting for existing screen to close naturally";
                    return;
                }
                // The production ClientTick START inventory-key subscriber consumes this logical key
                // click next tick and sends its usual OpenJournal packet. No native input is injected.
                KeyMapping.click(mc.options.keyInventory.getKey());
                p.openQueued = true;
                p.pathDetail = "inventory-key entry";
                return; // Publish dispatch only after that START subscriber has had a tick to run.
            }
            case "click" -> {
                if (!(mc.screen instanceof AbstractContainerScreen<?> screen) || screen.getMenu() != menu)
                    throw new IllegalStateException("click requires the current container screen");
                int slot = integer(p.request, "slot", -1);
                if (slot != -999 && (slot < 0 || slot >= menu.slots.size()))
                    throw new IllegalArgumentException("slot must be a live menu index or -999");
                if (slot != -999 && !snapshot(mc).getAsJsonArray("slots").get(slot).getAsJsonObject().get("reachable").getAsBoolean())
                    throw new IllegalStateException("requested click targets a hidden/offscreen/inactive slot " + slot);
                int button = integer(p.request, "button", 0);
                ClickType type = ClickType.valueOf(string(p.request, "click_type"));
                mc.gameMode.handleInventoryMouseClick(menu.containerId, slot, button, type, mc.player);
                p.pathDetail = "gameMode.handleInventoryMouseClick/" + type;
            }
            case "close" -> {
                if (!(mc.screen instanceof AbstractContainerScreen<?>))
                    throw new IllegalStateException("close requires a container screen");
                mc.screen.onClose();
                p.pathDetail = "container-screen.onClose";
            }
            case "snapshot" -> p.pathDetail = "read-only snapshot";
            case "resize" -> {
                int width = integer(p.request, "width", 0), height = integer(p.request, "height", 0);
                if (!((width == 1280 && height == 720) || (width == 1920 && height == 1080)))
                    throw new IllegalArgumentException("only the two acceptance viewports are allowed");
                org.lwjgl.glfw.GLFW.glfwSetWindowSize(mc.getWindow().getWindow(), width, height);
                p.pathDetail = "native window resize (no pointer input)";
            }
            case "recipe_fill" -> {
                if (!(menu instanceof RecipeBookMenu<?>)
                    || !(mc.screen instanceof AbstractContainerScreen<?> screen) || screen.getMenu() != menu)
                    throw new IllegalStateException("recipe_fill requires the current RecipeBookMenu screen");
                var recipe = mc.level.getRecipeManager().byKey(new ResourceLocation(string(p.request, "recipe_id")))
                    .orElseThrow(() -> new IllegalArgumentException("unknown recipe_id"));
                mc.gameMode.handlePlaceRecipe(menu.containerId, recipe, false);
                p.pathDetail = "gameMode.handlePlaceRecipe";
            }
            case "emi_fill" -> {
                if (!(mc.screen instanceof JournalInventoryScreen screen) || screen.getMenu() != menu)
                    throw new IllegalStateException("emi_fill requires the current journal screen");
                var recipe = EmiApi.getRecipeManager().getRecipe(new ResourceLocation(string(p.request, "recipe_id")));
                if (recipe == null) throw new IllegalArgumentException("EMI recipe_id not registered");
                var handler = EmiRecipeFiller.getFirstValidHandler(recipe, screen);
                if (handler == null || !handler.getClass().getName().equals(
                    "com.bettercontent.betterjournalinventory.JournalEmiPlugin$JournalRecipeHandler"))
                    throw new IllegalStateException("registered journal EMI handler unavailable");
                if (!EmiRecipeFiller.performFill(recipe, screen, EmiCraftContext.Type.FILL_BUTTON,
                    EmiCraftContext.Destination.NONE, 1))
                    throw new IllegalStateException("registered EMI fill rejected request");
                p.pathDetail = "EmiRecipeFiller.performFill/registered JournalRecipeHandler/FILL_BUTTON/NONE/1";
            }
            default -> throw new IllegalArgumentException("unsupported action: " + action);
        }
        publishDispatch();
    }

    private static boolean preDispatchReady(Minecraft mc, JsonObject request) {
        if (!request.has("minimum_state_id") || !request.get("minimum_state_id").isJsonPrimitive()
            || !request.get("minimum_state_id").getAsJsonPrimitive().isNumber())
            throw new IllegalArgumentException("minimum_state_id must be a JSON integer");
        int minimum = request.get("minimum_state_id").getAsBigDecimal().intValueExact();
        if (minimum < 0 || minimum > 32767) throw new IllegalArgumentException("minimum_state_id outside vanilla range");
        if (!request.has("pre_snapshot") || !request.get("pre_snapshot").isJsonObject())
            throw new IllegalArgumentException("pre_snapshot authoritative object required before dispatch");
        JsonObject expected = request.getAsJsonObject("pre_snapshot");
        if (!expected.has("menu_id") || !expected.has("menu_type") || !expected.has("slots")
            || !expected.get("slots").isJsonArray())
            throw new IllegalArgumentException("pre_snapshot requires menu_id/menu_type/slots");
        if (mc.player.containerMenu.getStateId() < minimum) return false;
        JsonObject actual = snapshot(mc);
        if (!expected.get("menu_id").equals(actual.get("menu_id"))
            || !expected.get("menu_type").equals(actual.get("menu_type"))) return false;
        JsonArray expectedSlots = expected.getAsJsonArray("slots"), actualSlots = actual.getAsJsonArray("slots");
        if (expectedSlots.size() != actualSlots.size()) return false;
        for (int index = 0; index < expectedSlots.size(); index++) {
            JsonObject before = expectedSlots.get(index).getAsJsonObject();
            JsonObject observed = actualSlots.get(index).getAsJsonObject();
            for (String field : new String[]{"index", "item", "count", "nbt"}) {
                if (!before.has(field)) throw new IllegalArgumentException("pre_snapshot slot missing " + field);
                if (!before.get(field).equals(observed.get(field))) return false;
            }
        }
        if (expected.has("cursor")) {
            JsonObject before = expected.getAsJsonObject("cursor"), observed = actual.getAsJsonObject("cursor");
            for (String field : new String[]{"item", "count", "nbt"}) {
                if (!before.has(field)) throw new IllegalArgumentException("pre_snapshot cursor missing " + field);
                if (!before.get(field).equals(observed.get(field))) return false;
            }
        }
        return true;
    }

    private static void publishDispatch() throws IOException {
        Pending p = pending;
        JsonObject dispatched = envelope(p);
        dispatched.addProperty("status", "dispatched");
        dispatched.addProperty("dispatch_tick", tick);
        dispatched.addProperty("detail", p.pathDetail);
        writeJson(p.directory.resolve("dispatched-" + p.player + ".json"), dispatched);
        p.dispatched = true;
        p.dispatchTick = tick;
        // TCP ordering places this read-only server command after the actual inventory packet.
        // The barrier must not broadcastFullState or otherwise repair synchronization.
        Minecraft.getInstance().player.connection.sendCommand("journalbarrier " + string(p.request,"run_id") + " " + string(p.request,"request_id"));
    }

    private static void advance(Minecraft mc) throws IOException {
        Pending p = pending;
        if (tick - p.start >= TIMEOUT_TICKS) {
            finish(mc, "failed", !p.dispatched
                ? "timeout before dispatch: " + p.pathDetail
                : "timeout waiting for server sync and stable client observation");
            return;
        }
        if (mc.player == null || mc.level == null || !mc.player.getGameProfile().getName().equals(p.player)) {
            finish(mc, "failed", "player disconnected or changed during request");
            return;
        }
        if (!p.player.equals(System.getProperty("bc.journal.contract.player"))
            || !p.request.get("run_id").getAsString().equals(System.getProperty("bc.journal.contract.run_id")))
            throw new IllegalStateException("configured fixture identity changed during request");
        if (!p.dispatched) {
            if (Set.of("open", "reopen").contains(string(p.request, "action")) && p.openQueued) {
                publishDispatch(); // Open was queued at previous END; normal START has now run.
            } else {
                dispatch(mc); // Passive pre-state/open wait; dispatch executes at most once.
                if (!p.dispatched) return;
            }
        }
        if (Set.of("open", "reopen").contains(string(p.request, "action")) && !(mc.screen instanceof JournalInventoryScreen)) return;
        Path syncFile = p.directory.resolve("sync-" + p.player + ".json");
        if (!Files.isRegularFile(syncFile)) return;
        JsonObject sync = readJson(syncFile);
        if (!matches(p.request, sync)) return;
        AbstractContainerMenu menu = mc.player.containerMenu;
        if (sync.has("minimum_state_id") && menu.getStateId() < sync.get("minimum_state_id").getAsInt()) return;
        if (sync.has("snapshot") && sync.get("snapshot").isJsonObject()) {
            JsonObject server = sync.getAsJsonObject("snapshot");
            if (server.has("menu_id") && server.get("menu_id").getAsInt() != menu.containerId) return;
        }
        if (p.syncTick < 0) p.syncTick = tick;
        String observation = snapshot(mc).toString();
        if (observation.equals(p.previous)) p.stable++;
        else { p.previous = observation; p.stable = 1; }
        if (tick - p.dispatchTick >= 10 && tick - p.syncTick >= 5 && p.stable >= 5)
            finish(mc, "passed", "normal client path dispatched; matching server barrier and stable client snapshot observed");
    }

    private static JsonObject snapshot(Minecraft mc) {
        JsonObject snapshot = new JsonObject();
        snapshot.addProperty("screen_class", mc.screen == null ? "" : mc.screen.getClass().getName());
        int width = mc.screen == null ? mc.getWindow().getGuiScaledWidth() : mc.screen.width;
        int height = mc.screen == null ? mc.getWindow().getGuiScaledHeight() : mc.screen.height;
        snapshot.addProperty("screen_width", width);
        snapshot.addProperty("screen_height", height);
        snapshot.addProperty("viewport_width", mc.getWindow().getWidth());
        snapshot.addProperty("viewport_height", mc.getWindow().getHeight());
        snapshot.addProperty("geometry_evidence", "client slot bounds only; not pixel signoff");
        if (mc.player == null) return snapshot;
        AbstractContainerMenu menu = mc.player.containerMenu;
        snapshot.addProperty("menu_id", menu.containerId);
        snapshot.addProperty("menu_type", menu == mc.player.inventoryMenu ? "minecraft:inventory"
            : String.valueOf(BuiltInRegistries.MENU.getKey(menu.getType())));
        snapshot.addProperty("menu_class", menu.getClass().getName());
        snapshot.addProperty("state_id", menu.getStateId());
        snapshot.addProperty("game_mode", mc.gameMode.getPlayerMode().getName());
        snapshot.addProperty("creative", mc.player.isCreative());snapshot.addProperty("spectator",mc.player.isSpectator());
        snapshot.add("cursor", stack(mc.player.containerMenu.getCarried()));
        AbstractContainerScreen<?> screen = mc.screen instanceof AbstractContainerScreen<?> container
            && container.getMenu() == menu ? container : null;
        int left = screen == null ? 0 : screen.getGuiLeft();
        int top = screen == null ? 0 : screen.getGuiTop();
        JsonArray slots = new JsonArray();
        for (int index = 0; index < menu.slots.size(); index++) {
            var slot = menu.slots.get(index);
            JsonObject cell = stack(slot.getItem());
            cell.addProperty("index", index);
            cell.addProperty("container_index", slot.getSlotIndex());
            cell.addProperty("container_class", slot.container.getClass().getName());
            cell.addProperty("active", slot.isActive());
            cell.addProperty("x", slot.x);
            cell.addProperty("y", slot.y);
            cell.addProperty("screen_x", left + slot.x);
            cell.addProperty("screen_y", top + slot.y);
            cell.addProperty("reachable", screen != null && slot.isActive()
                && left + slot.x >= 0 && top + slot.y >= 0
                && left + slot.x + 16 <= width && top + slot.y + 16 <= height);
            slots.add(cell);
        }
        snapshot.add("slots", slots);
        // Read-only fixture adapter observes the real equipped backpack and existing UUID.
        JsonObject bag = new JsonObject();
        var access = FixtureBackpack.equipped(mc.player);
        bag.addProperty("present", access.isPresent());
        bag.addProperty("id", access.map(value -> value.id().toString()).orElse(""));
        bag.addProperty("capacity", access.map(value -> value.slots().getSlots()).orElse(0));
        bag.add("stack", stack(access.map(FixtureBackpack.Access::stack).orElse(ItemStack.EMPTY)));
        snapshot.add("bag", bag);
        return snapshot;
    }

    private static JsonObject stack(ItemStack stack) {
        JsonObject value = new JsonObject();
        value.addProperty("item", stack.isEmpty() ? "minecraft:air" : BuiltInRegistries.ITEM.getKey(stack.getItem()).toString());
        value.addProperty("count", stack.isEmpty() ? 0 : stack.getCount());
        value.addProperty("nbt", stack.isEmpty() || stack.getTag() == null ? "" : stack.getTag().toString());
        return value;
    }

    private static void finish(Minecraft mc, String status, String detail) {
        Pending p = pending;
        if (p == null) return;
        try {
            JsonObject response = envelope(p);
            response.addProperty("status", status);
            response.addProperty("detail", detail);
            response.addProperty("client_path", p.pathDetail);
            response.addProperty("elapsed_ticks", tick - p.start);
            response.addProperty("server_sync_observed", p.syncTick >= 0);
            response.addProperty("stable_ticks", p.stable);
            try {
                response.add("snapshot", snapshot(mc));
            } catch (RuntimeException snapshotFailure) {
                response.addProperty("status", "failed");
                response.addProperty("detail", detail + "; snapshot failed: " + snapshotFailure);
                response.add("snapshot", new JsonObject());
            }
            try {
                Path images = p.directory.resolve("screenshots"); Files.createDirectories(images);
                String name = (string(p.request,"run_id") + "-" + string(p.request,"request_id")).replaceAll("[^A-Za-z0-9_.-]", "_") + ".png";
                Path imagePath = images.resolve(name);
                try (var image = net.minecraft.client.Screenshot.takeScreenshot(mc.getMainRenderTarget())) { image.writeToFile(imagePath); }
                response.addProperty("screenshot", imagePath.toString());
                response.addProperty("screenshot_claim", "native frame evidence only; manual pixel/interaction acceptance pending");
            } catch (Exception captureFailure) { response.addProperty("screenshot_error", captureFailure.toString()); }
            writeJson(p.directory.resolve("response-" + p.player + ".json"), response);
        } catch (Exception failure) {
            LOGGER.error("Unable to write journal fixture client response for {}: {}", p.key, failure.toString());
        } finally {
            completedKey = p.key;
            pending = null;
        }
    }

    private static JsonObject envelope(Pending p) {
        JsonObject object = new JsonObject();
        object.add("run_id", p.request.get("run_id").deepCopy());
        object.add("request_id", p.request.get("request_id").deepCopy());
        if (p.request.has("action")) object.add("action", p.request.get("action").deepCopy());
        object.addProperty("player", p.player);
        return object;
    }

    private static boolean matches(JsonObject request, JsonObject object) {
        return request.get("run_id").equals(object.get("run_id"))
            && request.get("request_id").equals(object.get("request_id"));
    }

    private static void requireId(JsonObject object, String field) {
        JsonElement value = object.get(field);
        if (value == null || !value.isJsonPrimitive() || !value.getAsJsonPrimitive().isString())
            throw new IllegalArgumentException(field + " must be a JSON string");
        String text = value.getAsString();
        if (text.isEmpty() || text.length() > 256)
            throw new IllegalArgumentException(field + " must contain 1..256 characters");
    }

    private static String string(JsonObject object, String field) {
        requireId(object, field);
        return object.get(field).getAsString();
    }

    private static int integer(JsonObject object, String field, int fallback) {
        return object.has(field) ? object.get(field).getAsInt() : fallback;
    }

    private static JsonObject readJson(Path path) throws IOException {
        if (Files.size(path) > MAX_OBSERVATION_BYTES)
            throw new IOException("fixture observation JSON exceeds 4 MiB: " + path.getFileName());
        return JsonParser.parseString(Files.readString(path, StandardCharsets.UTF_8)).getAsJsonObject();
    }

    private static void writeJson(Path path, JsonObject object) throws IOException {
        Path temporary = path.resolveSibling(path.getFileName() + ".client-writing");
        Files.writeString(temporary, object.toString() + "\n", StandardCharsets.UTF_8);
        try {
            Files.move(temporary, path, StandardCopyOption.ATOMIC_MOVE, StandardCopyOption.REPLACE_EXISTING);
        } catch (AtomicMoveNotSupportedException failure) {
            Files.move(temporary, path, StandardCopyOption.REPLACE_EXISTING);
        }
    }
}
