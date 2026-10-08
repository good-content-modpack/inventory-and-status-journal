package com.bettercontent.journaltestsupport;

import com.bettercontent.betterjournalinventory.JournalInventoryScreen;
import com.bettercontent.betterjournalinventory.JournalMenu;
import com.bettercontent.betterjournalinventory.JournalMenus;
import com.bettercontent.betterjournalinventory.JournalSurfaceChrome;
import com.bettercontent.betterjournalinventory.StorageBinding;
import net.minecraftforge.client.ForgeHooksClient;
import org.lwjgl.glfw.GLFW;
import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import dev.emi.emi.api.EmiApi;
import dev.emi.emi.api.recipe.handler.EmiCraftContext;
import dev.emi.emi.registry.EmiRecipeFiller;
import dev.emi.emi.screen.RecipeScreen;
import dev.emi.emi.platform.EmiClient;
import com.bettercontent.betterjournalinventory.ForeignCraftingEmiHandler;
import com.bettercontent.betterjournalinventory.ForeignCraftingEmiPromotion;
import com.bettercontent.betterjournalinventory.StorageClientNetwork;
import net.minecraft.world.inventory.CraftingMenu;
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
import java.util.LinkedHashMap;
import java.util.HashSet;
import java.util.Map;
import java.util.Objects;

/**
 * Fixture-only client driver. Never shipped in the production artifact.
 *
 * One outstanding request per player, atomically published by the orchestrator:
 * request-PLAYER.json {run_id, request_id, action, slot?, button?, click_type?, recipe_id?}.
 * IDs are opaque JSON strings of 1..256 characters. The run/player must exactly match the JVM
 * bc.journal.contract.run_id/player properties. Actions are open/reopen/click/close/snapshot/emi_fill/recipe_fill,
 * page_next/page_previous/pagination_all. Page actions use normal Forge/screen logical-key callbacks,
 * never pointer synthesis. pagination_all traverses at most 32 pages (one key/observation per tick),
 * validates real slot coverage/geometry and unchanged contents/IDs, then restores the initial page.
 * Before click/emi_fill/recipe_fill/snapshot or any page/foreign EMI action, the request MUST include minimum_state_id and
 * pre_snapshot {menu_id,menu_type,slots:[{index,item,count,nbt},...]}. The client waits for that
 * authoritative state before dispatch; open/reopen/close are exempt. Optional pre_snapshot.cursor is
 * also checked. Both pre- and post-dispatch waits share the same 200-tick total timeout.
 * Click uses vanilla menu indices, including -999 outside; click_type is a ClickType enum name.
 * recipe_fill requests one recipe-book placement; emi_fill requests one EMI FILL_BUTTON/NONE fill.
 * foreign_emi_fill/refill/background/failed_fill use a real CraftingMenu and RecipeScreen overlay.
 * All require recipe_id. Fill/refill additionally require ingredient_bag_index (>26) and destination_slot;
 * background requires destination_slot. Destination is an actual menu ID off page zero at the existing
 * viewport. Preparation uses normal PageUp callbacks only; no resize, GUI-scale or pointer input.
 * Responses include foreign_emi observations of query/action intent, accepted typed-send sequence,
 * native backing identity, source coverage, authoritative consumption and visible destination reveal.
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
 * Geometry snapshots use the actual unchanged viewport; multi-viewport pixel/pointer review is human-only.
 * Open passively waits for any late server-close packet to clear the screen before queuing the
 * normal inventory key; it never closes another screen. Waiting is included in the 200-tick total
 * request timeout. No server/menu mutation, pointer or pixel synthesis.
 */
@Mod.EventBusSubscriber(modid = "better_journal_test_support", value = Dist.CLIENT)
public final class JournalContractClient {
    private static final Logger LOGGER = LoggerFactory.getLogger("better_journal_test_support/client");
    private static final int TIMEOUT_TICKS = 200;
    private static final Set<String> ACTIONS = Set.of("open", "reopen", "click", "close", "snapshot", "emi_fill", "recipe_fill",
        "page_next", "page_previous", "pagination_all", "foreign_emi_fill", "foreign_emi_refill", "foreign_emi_background", "foreign_emi_failed_fill");
    private static final int MAX_PAGINATION_PAGES = 32;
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
        Pagination pagination;
        ForeignEmi foreignEmi;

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
            case "page_next", "page_previous" -> {
                var screen = currentStorageScreen(mc);
                dispatchPageKey(screen, action.equals("page_next") ? 1 : -1);
                p.pathDetail = "logical PageUp/PageDown through Forge screen key callbacks (no mouse)";
            }
            case "pagination_all" -> {
                if (p.pagination == null) p.pagination = new Pagination(mc, currentStorageScreen(mc));
                if (!p.pagination.advance(mc)) {
                    p.pathDetail = "bounded logical-key page traversal/restore; " + p.pagination.covered.size() + " cells observed";
                    return;
                }
                p.pathDetail = "logical PageUp/PageDown all-page coverage; initial page restored; geometry only";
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
            case "foreign_emi_fill", "foreign_emi_refill", "foreign_emi_background", "foreign_emi_failed_fill" -> {
                if(p.foreignEmi==null)p.foreignEmi=new ForeignEmi(mc,p.request);
                if(!p.foreignEmi.dispatch(mc)) {
                    p.pathDetail="foreign EMI: normal logical PageUp preparation to page zero";
                    return;
                }
                p.pathDetail="foreign EMI/real RecipeScreen/public performFill/default native transport/"+p.foreignEmi.mode;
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

    /** Real presentation backing only; an EMI overlay is not pointer/hit-test reachability evidence. */
    private static AbstractContainerScreen<?> backingScreen(Minecraft mc) {
        AbstractContainerScreen<?> screen=mc.screen instanceof AbstractContainerScreen<?> container ? container
            : mc.screen instanceof RecipeScreen recipe ? recipe.old : null;
        return screen!=null && mc.player!=null && screen.getMenu()==mc.player.containerMenu ? screen : null;
    }

    private static final class ForeignEmi {
        final AbstractContainerScreen<?> screen;
        final CraftingMenu menu;
        final StorageBinding binding;
        final String mode, recipeId;
        final int destination, ingredient;
        int initialPage=-1, sourceSlot=-1;
        boolean queryPending, beforePending, afterPending, overlayMatches, sourceCovered, canCraft, executed;
        Boolean fillResult;
        long sequenceBefore=-1, sequenceQuery=-1, sequenceAfter=-1;
        String handlerClass="", stage="preparation";
        JsonObject baseline;
        RecipeScreen overlay;
        ForeignEmi(Minecraft mc,JsonObject request) {
            mode=string(request,"action").substring("foreign_emi_".length());recipeId=string(request,"recipe_id");
            if(!Set.of("fill","refill","background","failed_fill").contains(mode))throw new IllegalArgumentException("invalid foreign_emi mode");
            screen=currentStorageScreen(mc);
            if(!(screen.getMenu() instanceof CraftingMenu nativeMenu) || nativeMenu.getClass()!=CraftingMenu.class)
                throw new IllegalStateException("foreign_emi requires the real native CraftingMenu");
            menu=nativeMenu;binding=storageBinding(menu);
            destination=mode.equals("failed_fill") ? -1 : integer(request,"destination_slot",-1);
            ingredient=Set.of("fill","refill").contains(mode) ? integer(request,"ingredient_bag_index",-1) : -1;
        }
        @SuppressWarnings({"unchecked","rawtypes"})
        boolean dispatch(Minecraft mc) {
            requireContext(mc);
            if(storagePage(screen)>0) { dispatchPageKey(screen,-1);return false; }
            initialPage=storagePage(screen);baseline=snapshot(mc);
            beforePending=JournalSurfaceChrome.hasPendingStorageIntent(screen);
            sequenceBefore=StorageClientNetwork.emiIntentSequence();
            if(beforePending)throw new IllegalStateException("foreign EMI prestate has a pending intent");
            if(destination>=0) {
                var cells=storageCells(mc,menu);
                if(!cells.containsKey(destination) || cells.get(destination)<=26 || storagePages(screen)<2
                    || storagePresented(screen,destination))throw new IllegalStateException("requested destination must be a real surplus cell off page zero at the actual viewport");
            } else if(!mode.equals("failed_fill"))throw new IllegalArgumentException("destination_slot required");
            var recipe=EmiApi.getRecipeManager().getRecipe(new ResourceLocation(recipeId));
            if(recipe==null)throw new IllegalArgumentException("foreign EMI recipe_id not registered");
            if(!EmiClient.onServer)throw new IllegalStateException("foreign EMI fixture requires the pinned native server fill transport");
            stage="opening real recipe overlay";
            EmiApi.displayRecipe(recipe);
            if(!(mc.screen instanceof RecipeScreen actual) || actual.old!=screen)
                throw new IllegalStateException("public EMI displayRecipe did not retain the actual crafting screen");
            overlay=actual;overlayMatches=actual.old.getMenu()==menu && menu==mc.player.containerMenu;
            var context=(AbstractContainerScreen<CraftingMenu>)screen;
            var handler=EmiRecipeFiller.getFirstValidHandler(recipe,context);
            handlerClass=handler==null ? "" : handler.getClass().getName();
            if(!(handler instanceof ForeignCraftingEmiHandler owned))throw new IllegalStateException("owned foreign EMI handler unavailable: "+ForeignCraftingEmiPromotion.availability()+" selected="+handlerClass);
            stage="background inventory/support queries";
            var inventory=handler.getInventory(context);
            canCraft=handler.canCraft(recipe,new EmiCraftContext(context,inventory,EmiCraftContext.Type.FILL_BUTTON,EmiCraftContext.Destination.NONE,1));
            queryPending=JournalSurfaceChrome.hasPendingStorageIntent(screen);
            sequenceQuery=StorageClientNetwork.emiIntentSequence();
            if(queryPending || sequenceQuery!=sequenceBefore)throw new IllegalStateException("EMI background queries captured an intent");
            if(Set.of("fill","refill").contains(mode)) {
                if(ingredient<=26)throw new IllegalArgumentException("ingredient_bag_index must be beyond native aliases");
                for(var cell:storageCells(mc,menu).entrySet())if(cell.getValue()==ingredient)sourceSlot=cell.getKey();
                sourceCovered=sourceSlot>=0 && owned.getInputSources(menu).contains(menu.slots.get(sourceSlot));
                if(!sourceCovered)throw new IllegalStateException("actual registered EMI handler omits requested surplus ingredient cell "+ingredient);
                if(!canCraft)throw new IllegalStateException("native full-capacity EMI query reports recipe not craftable");
            }
            stage="actual action";
            if(!mode.equals("background"))fillResult=EmiRecipeFiller.performFill(recipe,context,EmiCraftContext.Type.FILL_BUTTON,EmiCraftContext.Destination.NONE,1);
            afterPending=JournalSurfaceChrome.hasPendingStorageIntent(screen);
            sequenceAfter=StorageClientNetwork.emiIntentSequence();
            if(Set.of("fill","refill").contains(mode)) {
                if(!Boolean.TRUE.equals(fillResult) || !afterPending || sequenceAfter!=sequenceBefore+1
                    || StorageClientNetwork.emiIntentMenu()!=menu.containerId || mc.screen!=screen)
                    throw new IllegalStateException("actual native EMI fill did not emit one matching typed outbound intent and restore its native screen");
            } else {
                if(mode.equals("failed_fill") && (canCraft || !Boolean.FALSE.equals(fillResult)))
                    throw new IllegalStateException("expected ordinary uncraftable EMI fill rejection");
                if(afterPending || sequenceAfter!=sequenceBefore || mc.screen!=overlay)
                    throw new IllegalStateException("query/rejected fill emitted an intent or changed its recipe overlay");
            }
            executed=true;stage="waiting for natural authoritative poststate";
            return true;
        }
        private void requireContext(Minecraft mc) {
            if(mc.player==null || mc.player.containerMenu!=menu || backingScreen(mc)!=screen
                || !Objects.equals(binding,storageBinding(menu)))throw new IllegalStateException("foreign EMI native menu/screen/binding changed");
        }
        void verifyPost(Minecraft mc) {
            requireContext(mc);
            if(!executed)throw new IllegalStateException("foreign EMI action not executed");
            boolean pendingIntent=JournalSurfaceChrome.hasPendingStorageIntent(screen);
            if(pendingIntent)throw new IllegalStateException("foreign EMI intent not consumed by the authoritative poststate");
            if(Set.of("fill","refill").contains(mode)) {
                if(StorageClientNetwork.emiIntentSequence()!=sequenceAfter)throw new IllegalStateException("additional EMI action occurred during the foreign fill fixture");
                JsonObject cell=snapshot(mc).getAsJsonArray("slots").get(destination).getAsJsonObject();
                int before=baseline.getAsJsonArray("slots").get(destination).getAsJsonObject().get("count").getAsInt();
                if(storagePage(screen)==initialPage || !cell.get("storage_visible").getAsBoolean() || cell.get("count").getAsInt()<=before)
                    throw new IllegalStateException("authoritative return did not reveal/increase the requested off-page destination");
            } else {
                if(storagePage(screen)!=initialPage || StorageClientNetwork.emiIntentSequence()!=sequenceBefore)
                    throw new IllegalStateException("background update/rejected fill changed the page or captured an intent");
                if(destination>=0 && storagePresented(screen,destination))throw new IllegalStateException("background update revealed the off-page destination");
                if(mode.equals("failed_fill")) {
                    JsonObject after=snapshot(mc);
                    if(!baseline.get("cursor").equals(after.get("cursor")))throw new IllegalStateException("failed EMI fill changed cursor");
                    var old=baseline.getAsJsonArray("slots");var now=after.getAsJsonArray("slots");
                    if(old.size()!=now.size())throw new IllegalStateException("failed EMI fill changed native slot IDs");
                    for(int index=0;index<old.size();index++)for(String field:new String[]{"index","item","count","nbt"})
                        if(!old.get(index).getAsJsonObject().get(field).equals(now.get(index).getAsJsonObject().get(field)))
                            throw new IllegalStateException("failed EMI fill changed slot "+index+"/"+field);
                }
            }
            stage="behavioral client observations passed; server ledger oracle still required";
        }
        JsonObject observation(Minecraft mc) {
            JsonObject value=new JsonObject();
            value.addProperty("mode",mode);value.addProperty("recipe_id",recipeId);value.addProperty("stage",stage);
            value.addProperty("handler",handlerClass);value.addProperty("promotion",ForeignCraftingEmiPromotion.availability());
            value.addProperty("menu_id",menu.containerId);value.addProperty("overlay_class",overlay==null ? "" : overlay.getClass().getName());
            value.addProperty("backing_identity",overlayMatches);value.addProperty("on_server",EmiClient.onServer);
            value.addProperty("source_covered",sourceCovered);value.addProperty("ingredient_bag_index",ingredient);value.addProperty("ingredient_menu_slot",sourceSlot);
            value.addProperty("destination_slot",destination);value.addProperty("initial_page",initialPage);value.addProperty("final_page",storagePage(screen));
            value.addProperty("pending_before",beforePending);value.addProperty("pending_query",queryPending);value.addProperty("pending_after",afterPending);
            boolean intent=JournalSurfaceChrome.hasPendingStorageIntent(screen);
            value.addProperty("pending_final",intent);value.addProperty("intent_consumed",afterPending && !intent);
            value.addProperty("can_craft",canCraft);value.addProperty("fill_result",Boolean.TRUE.equals(fillResult));
            value.addProperty("fill_action_attempted",fillResult!=null);
            value.addProperty("typed_sequence_before",sequenceBefore);value.addProperty("typed_sequence_after_queries",sequenceQuery);
            value.addProperty("typed_sequence_after_action",sequenceAfter);value.addProperty("typed_sequence_final",StorageClientNetwork.emiIntentSequence());
            value.addProperty("typed_intent_menu",StorageClientNetwork.emiIntentMenu());
            value.addProperty("typed_outbound_captured",sequenceAfter==sequenceBefore+1 && sequenceBefore>=0 && StorageClientNetwork.emiIntentMenu()==menu.containerId);
            value.addProperty("destination_presented",destination>=0 && storagePresented(screen,destination));
            value.addProperty("context_still_live",mc.player!=null && mc.player.containerMenu==menu && backingScreen(mc)==screen);
            return value;
        }
    }

    private static AbstractContainerScreen<?> currentStorageScreen(Minecraft mc) {
        if (!(mc.screen instanceof AbstractContainerScreen<?> screen) || screen.getMenu() != mc.player.containerMenu)
            throw new IllegalStateException("pagination requires the current container screen");
        if (storageBinding(screen.getMenu()) == null)
            throw new IllegalStateException("pagination requires an authoritative storage binding");
        if (!(screen instanceof JournalInventoryScreen) && !JournalSurfaceChrome.layoutLimit(screen).isEmpty())
            throw new IllegalStateException("foreign storage layout limit: " + JournalSurfaceChrome.layoutLimit(screen));
        return screen;
    }
    private static StorageBinding storageBinding(AbstractContainerMenu menu) {
        return menu instanceof JournalMenu journal ? journal.binding() : JournalMenus.surplus(menu).betterjournalinventory$binding();
    }
    private static int storagePage(AbstractContainerScreen<?> screen) {
        return screen instanceof JournalInventoryScreen journal ? journal.storagePage() : JournalSurfaceChrome.storagePage(screen);
    }
    private static int storagePages(AbstractContainerScreen<?> screen) {
        return screen instanceof JournalInventoryScreen journal ? journal.storagePageCount() : JournalSurfaceChrome.storagePageCount(screen);
    }
    private static boolean storagePresented(AbstractContainerScreen<?> screen, int index) {
        return screen instanceof JournalInventoryScreen journal ? journal.storageSlotVisible(index) : JournalSurfaceChrome.storageSlotPresented(screen, index);
    }
    /** Absolute menu IDs -> logical bag indices, using ordered descriptor metadata, not Curios capacity. */
    private static Map<Integer, Integer> storageCells(Minecraft mc, AbstractContainerMenu menu) {
        Map<Integer, Integer> cells = new LinkedHashMap<>();
        StorageBinding binding = storageBinding(menu);
        if (binding == null) return cells;
        if (menu instanceof JournalMenu journal) {
            for (int index = 0; index < journal.bagCount(); index++) cells.put(journal.bagStart() + index, index);
        } else {
            var access = JournalMenus.surplus(menu);
            int start = access.betterjournalinventory$surplusStart(), count = access.betterjournalinventory$surplusCount();
            int bagStart = access.betterjournalinventory$surplusBagStart();
            if (start < 0 || count < 0 || (long) start + count > menu.slots.size()
                || bagStart < 0 || (long) bagStart + count > binding.capacity())
                throw new IllegalStateException("foreign descriptor/slot installation is not ready");
            for (int index = 0; index < menu.slots.size(); index++) {
                var slot = menu.getSlot(index);
                int bagIndex = slot.getSlotIndex() - 9;
                if (slot.container == mc.player.getInventory() && bagIndex >= 0 && bagIndex < Math.min(bagStart, binding.capacity()))
                    cells.put(index, bagIndex);
            }
            for (int local = 0; local < count; local++) cells.put(start + local, bagStart + local);
        }
        return cells;
    }
    /** Same screen-key callback chain as KeyboardHandler, without hardware/pointer synthesis. */
    private static void dispatchPageKey(AbstractContainerScreen<?> screen, int direction) {
        int before = storagePage(screen), expected = Math.max(0, Math.min(storagePages(screen) - 1, before + direction));
        int key = direction > 0 ? GLFW.GLFW_KEY_PAGE_DOWN : GLFW.GLFW_KEY_PAGE_UP;
        if (!ForgeHooksClient.onScreenKeyPressedPre(screen, key, 0, 0)
            && !screen.keyPressed(key, 0, 0)) ForgeHooksClient.onScreenKeyPressedPost(screen, key, 0, 0);
        if (!ForgeHooksClient.onScreenKeyReleasedPre(screen, key, 0, 0)
            && !screen.keyReleased(key, 0, 0)) ForgeHooksClient.onScreenKeyReleasedPost(screen, key, 0, 0);
        if (storagePage(screen) != expected)
            throw new IllegalStateException("logical storage key did not reach page " + expected + "; text focus/modifier/handler may have intercepted it");
    }

    /** One logical key or page observation per tick; bounded to fit the existing 200-tick request budget. */
    private static final class Pagination {
        final AbstractContainerScreen<?> screen;
        final AbstractContainerMenu menu;
        final StorageBinding binding;
        final int initialPage, pageCount;
        final Map<Integer, Integer> cells;
        final JsonObject baseline;
        final Set<Integer> covered = new HashSet<>();
        final JsonArray observations = new JsonArray();
        boolean walking, restoring, complete;
        int nextPage;
        Pagination(Minecraft mc, AbstractContainerScreen<?> screen) {
            this.screen = screen; this.menu = screen.getMenu(); this.binding = storageBinding(menu);
            this.initialPage = storagePage(screen); this.pageCount = storagePages(screen);
            if (pageCount < 1 || pageCount > MAX_PAGINATION_PAGES)
                throw new IllegalStateException("pagination_all requires 1.." + MAX_PAGINATION_PAGES + " pages, got " + pageCount);
            cells = storageCells(mc, menu);
            if (cells.size() != binding.capacity() || new HashSet<>(cells.values()).size() != binding.capacity())
                throw new IllegalStateException("descriptor bag cells/aliases do not cover capacity exactly once");
            baseline = snapshot(mc);
        }
        boolean advance(Minecraft mc) {
            if (mc.screen != screen || mc.player.containerMenu != menu || !Objects.equals(binding, storageBinding(menu))
                || storagePages(screen) != pageCount || !cells.equals(storageCells(mc, menu)))
                throw new IllegalStateException("screen/menu/storage binding changed during pagination_all");
            JsonObject observed = snapshot(mc);
            assertInventoryUnchanged(observed);
            if (!walking) {
                if (storagePage(screen) > 0) { dispatchPageKey(screen, -1); return false; }
                walking = true;
            }
            if (restoring) {
                if (storagePage(screen) != initialPage) {
                    dispatchPageKey(screen, storagePage(screen) < initialPage ? 1 : -1); return false;
                }
                complete = true;
                return true;
            }
            if (storagePage(screen) != nextPage) throw new IllegalStateException("unexpected page during traversal");
            observePage(observed);
            nextPage++;
            if (nextPage < pageCount) { dispatchPageKey(screen, 1); return false; }
            if (covered.size() != cells.size()) throw new IllegalStateException("pagination omitted real bag menu IDs: covered=" + covered.size() + "/" + cells.size());
            restoring = true;
            return false;
        }
        private void assertInventoryUnchanged(JsonObject observed) {
            if (!baseline.get("cursor").equals(observed.get("cursor"))) throw new IllegalStateException("pagination changed cursor");
            JsonArray before = baseline.getAsJsonArray("slots"), after = observed.getAsJsonArray("slots");
            if (before.size() != after.size()) throw new IllegalStateException("pagination changed slot IDs/count");
            for (int index = 0; index < before.size(); index++) for (String field : new String[]{"index", "container_index", "container_class", "item", "count", "nbt", "active"})
                if (!before.get(index).getAsJsonObject().get(field).equals(after.get(index).getAsJsonObject().get(field)))
                    throw new IllegalStateException("pagination inventory changed at slot " + index + "/" + field);
        }
        private void observePage(JsonObject observed) {
            JsonArray slots = observed.getAsJsonArray("slots"), visible = new JsonArray(), bounds = new JsonArray();
            for (int id : cells.keySet()) {
                JsonObject cell = slots.get(id).getAsJsonObject();
                if (!cell.get("active").getAsBoolean()) throw new IllegalStateException("real bag slot inactive: " + id);
                if (cell.get("storage_presented").getAsBoolean()) {
                    if (!cell.get("reachable").getAsBoolean()) throw new IllegalStateException("presented bag slot outside viewport: " + id);
                    for (int other = 0; other < slots.size(); other++) {
                        JsonObject peer = slots.get(other).getAsJsonObject();
                        if (other != id && peer.get("reachable").getAsBoolean() && overlaps(cell, peer))
                            throw new IllegalStateException("bag slot overlaps reachable slot " + id + "/" + other);
                    }
                    int persistentAliases = menu instanceof JournalMenu ? 0 : JournalMenus.surplus(menu).betterjournalinventory$surplusBagStart();
                    if (covered.contains(id) && cells.get(id) >= persistentAliases)
                        throw new IllegalStateException("paged bag cell presented on multiple pages: " + id);
                    covered.add(id); visible.add(id); bounds.add(cellBounds(cell));
                } else if (cell.get("reachable").getAsBoolean() || cell.get("x").getAsInt() > -1000 || cell.get("y").getAsInt() > -1000)
                    throw new IllegalStateException("offpage slot remains reachable/non-sentinel: " + id);
            }
            if (!cells.isEmpty() && visible.isEmpty()) throw new IllegalStateException("storage page has no reachable bag cells");
            JsonObject page = new JsonObject();
            page.addProperty("page", nextPage); page.add("storage_visible", visible); page.add("storage_visible_bounds", bounds);
            observations.add(page);
        }
        JsonObject observation() {
            JsonObject value = new JsonObject();
            value.addProperty("pagination_all_passed", complete);
            value.addProperty("cellcount", covered.size()); value.addProperty("pagecount", pageCount);
            value.addProperty("capacity", binding.capacity()); value.addProperty("initial_page", initialPage);
            value.addProperty("restored_page", storagePage(screen));
            value.addProperty("geometry_evidence", "real slot coordinates/active flags only; no pointer, hit-test invocation, or pixel signoff");
            value.add("pages", observations.deepCopy());
            return value;
        }
    }
    private static boolean overlaps(JsonObject a, JsonObject b) {
        int ax = a.get("screen_x").getAsInt(), ay = a.get("screen_y").getAsInt();
        int bx = b.get("screen_x").getAsInt(), by = b.get("screen_y").getAsInt();
        return ax < bx + 16 && ax + 16 > bx && ay < by + 16 && ay + 16 > by;
    }
    private static JsonObject cellBounds(JsonObject cell) {
        JsonObject bounds = new JsonObject();
        bounds.add("index", cell.get("index"));
        bounds.add("storage_bag_index", cell.get("storage_bag_index"));
        bounds.add("x", cell.get("screen_x")); bounds.add("y", cell.get("screen_y"));
        bounds.addProperty("width", 16); bounds.addProperty("height", 16);
        return bounds;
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
        if (tick - p.dispatchTick >= 10 && tick - p.syncTick >= 5 && p.stable >= 5) {
            if(p.foreignEmi!=null)p.foreignEmi.verifyPost(mc);
            finish(mc, "passed", "normal client path dispatched; matching server barrier and stable client snapshot observed");
        }
    }

    private static JsonObject snapshot(Minecraft mc) {
        JsonObject snapshot = new JsonObject();
        snapshot.addProperty("screen_class", mc.screen == null ? "" : mc.screen.getClass().getName());
        int width = mc.screen == null ? mc.getWindow().getGuiScaledWidth() : mc.screen.width;
        int height = mc.screen == null ? mc.getWindow().getGuiScaledHeight() : mc.screen.height;
        snapshot.addProperty("screen_width", width);
        snapshot.addProperty("screen_height", height);
        if(mc.screen instanceof com.bettercontent.betterjournalinventory.JournalInventoryScreen journal) {
            snapshot.addProperty("storage_page",journal.storagePage());
            snapshot.addProperty("storage_pages",journal.storagePageCount());
            snapshot.addProperty("storage_first_visible",journal.firstVisibleStorageSlot());
        }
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
        AbstractContainerScreen<?> screen = backingScreen(mc);
        snapshot.addProperty("storage_geometry_screen_class",screen==null ? "" : screen.getClass().getName());
        snapshot.addProperty("storage_overlay",mc.screen instanceof RecipeScreen);
        int left = screen == null ? 0 : screen.getGuiLeft();
        int top = screen == null ? 0 : screen.getGuiTop();
        Map<Integer, Integer> storage = screen == null ? Map.of() : storageCells(mc, menu);
        StorageBinding binding = storageBinding(menu);
        if (screen != null && binding != null) {
            snapshot.addProperty("storage_page", storagePage(screen));
            snapshot.addProperty("storage_pages", storagePages(screen));
            snapshot.addProperty("storage_capacity", binding.capacity());
            if (!(screen instanceof JournalInventoryScreen)) {
                var access = JournalMenus.surplus(menu);
                int first = access.betterjournalinventory$surplusStart();
                for (int id = first; id < first + access.betterjournalinventory$surplusCount(); id++)
                    if (storagePresented(screen, id)) { first = id; break; }
                snapshot.addProperty("storage_first_visible", first);
                snapshot.addProperty("storage_layout_limit", JournalSurfaceChrome.layoutLimit(screen));
            }
        }
        JsonArray slots = new JsonArray(), storageVisible = new JsonArray(), storageBounds = new JsonArray(), storageIds = new JsonArray();
        for (int id : storage.keySet()) storageIds.add(id);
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
            boolean presented = storage.containsKey(index) && storagePresented(screen, index);
            cell.addProperty("storage", storage.containsKey(index));
            cell.addProperty("storage_bag_index", storage.getOrDefault(index, -1));
            cell.addProperty("storage_presented", presented);
            cell.addProperty("storage_visible", presented && cell.get("reachable").getAsBoolean());
            if (cell.get("storage_visible").getAsBoolean()) {
                storageVisible.add(index); storageBounds.add(cellBounds(cell));
            }
            slots.add(cell);
        }
        snapshot.add("slots", slots);
        snapshot.add("storage_ids", storageIds);
        snapshot.add("storage_visible", storageVisible);
        snapshot.add("storage_visible_bounds", storageBounds);
        if (pending != null && pending.pagination != null) {
            JsonObject observation = pending.pagination.observation();
            snapshot.add("pagination_all", observation);
            snapshot.addProperty("pagination_all_passed", pending.pagination.complete);
            snapshot.addProperty("pagination_all_cellcount", pending.pagination.covered.size());
            snapshot.addProperty("pagination_all_pagecount", pending.pagination.pageCount);
        }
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
            if(p.foreignEmi!=null)response.add("foreign_emi",p.foreignEmi.observation(mc));
            if (p.pagination != null) {
                response.add("pagination_all", p.pagination.observation());
                response.addProperty("pagination_all_passed", p.pagination.complete);
                response.addProperty("pagination_all_cellcount", p.pagination.covered.size());
                response.addProperty("pagination_all_pagecount", p.pagination.pageCount);
            }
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
