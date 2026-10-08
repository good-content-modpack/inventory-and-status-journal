package com.bettercontent.journaltestsupport;

import com.bettercontent.betterjournalinventory.JournalBagContainer;
import com.bettercontent.betterjournalinventory.JournalMenu;
import com.google.gson.Gson;
import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import com.mojang.brigadier.arguments.StringArgumentType;
import net.minecraft.commands.Commands;
import net.minecraft.commands.arguments.EntityArgument;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.Direction;
import net.minecraftforge.common.capabilities.ForgeCapabilities;
import net.minecraftforge.items.ItemHandlerHelper;
import net.p3pp3rf1y.sophisticatedbackpacks.backpack.BackpackStorage;
import net.p3pp3rf1y.sophisticatedcore.api.IStorageWrapper;
import net.p3pp3rf1y.sophisticatedcore.settings.memory.MemorySettingsCategory;
import net.p3pp3rf1y.sophisticatedcore.upgrades.stack.StackUpgradeItem;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.Tag;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.MinecraftServer;
import net.minecraft.world.level.saveddata.SavedData;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.SimpleMenuProvider;
import net.minecraft.world.inventory.ClickType;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraftforge.event.RegisterCommandsEvent;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.server.ServerLifecycleHooks;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.items.IItemHandler;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import top.theillusivec4.curios.api.CuriosApi;

import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.nio.file.StandardOpenOption;
import java.util.HashSet;
import java.util.IdentityHashMap;
import java.util.Map;
import java.util.Set;
import java.util.TreeSet;

/**
 * Destructive save/read-only verify for DISPOSABLE fixture players and worlds only.
 * Command: journalcheckpoint PLAYER RUN save|verify. Requires permission 4 and exact JVM
 * bc.journal.contract.player/run_id plus absolute bc.journal.contract.dir.
 *
 * save closes the menu, equips a fresh native netherite120 fixture backpack with one legal
 * Omega upgrade, tagged off-face300/MAX counts and an empty NBT-sensitive memory-filter cell,
 * then produces/merges 4 planks into an existing stack of 60 through a real
 * JournalMenu QUICK_MOVE (server-semantic layer only), and invokes the normal player save.
 * World storage is saved by the subsequent genuine disconnect/stop or integrated save/quit lifecycle.
 * It requires exactly 64 live planks in that one merged stack, without manually flushing the mutated
 * bag handler. It publishes checkpoint-PLAYER-RUN.json
 * with the expected full storage snapshot. A durable .save-claimed file prevents destructive
 * retries, including after failed save/restart. verify never seeds, closes menus, saves players,
 * repairs UUIDs, or otherwise changes storage. It compares counts, complete serialized stack
 * NBT (including ForgeCaps), worn/cosmetic Curios, bag UUID, bag slots and upgrades, and every
 * physical inventory slot, native settings and serialized upgrade metadata. After exact
 * comparison, fresh UP/main129 Forge getters must independently match native cells/limits/filter
 * without mutating storage. One verify per connection permits reconnect then restart checks
 * against the SAME expected checkpoint. A repeated verify in the same connection is rejected.
 *
 * Each accepted/failed command logs exactly one journal-checkpoint-report JSON object with
 * schema bc.journal.checkpoint.v1, run_id, player, operation, status and detail. Report files
 * checkpoint-report-PLAYER-RUN-OPERATION.json are supplementary; the harness parses log markers
 * scoped to each command. No restore command exists: harness disposable-fixture retention and
 * cleanup apply, and this command must never run against a player-owned world.
 *
 * Integrated QuickPlay only: explicit bc.journal.contract.singleplayer=save|verify opts into
 * immediate fixture setup at the FIRST server END with the exact fully joined player and its
 * Curios backpack slot available. Server recipes are already loaded; EMI/client readiness is
 * irrelevant to this server-semantic checkpoint. Serialized setup/save completes before the
 * unmodified production client diagnostics schedule their exit. Missing player/Curios at 160
 * ticks emits a failed report. Dedicated servers and JVMs without the property never activate
 * this hook. Prior command attempts suppress the hook.
 */
@Mod.EventBusSubscriber(modid = "better_journal_test_support")
public final class JournalCheckpoint {
    private static final Logger LOGGER = LoggerFactory.getLogger("better_journal_test_support/checkpoint");
    private static final Gson GSON = new Gson();
    private static final Map<ServerPlayer, Set<String>> VERIFIED = new IdentityHashMap<>();
    private static final Map<ServerPlayer, Set<String>> ATTEMPTED = new IdentityHashMap<>();
    private static final Map<MinecraftServer, IntegratedAttempt> INTEGRATED = new IdentityHashMap<>();

    private static final class IntegratedAttempt {
        int ticks;
        boolean finished;
    }
    private static final long MAX_EXPECTED_BYTES = 4 * 1024 * 1024;

    private JournalCheckpoint() {}

    @SubscribeEvent
    public static void register(RegisterCommandsEvent event) {
        event.getDispatcher().register(Commands.literal("journalcheckpoint").requires(source -> source.hasPermission(4))
            .then(Commands.argument("player", EntityArgument.player())
                .then(Commands.argument("runId", StringArgumentType.word())
                    .then(Commands.literal("save").executes(context -> execute(
                        EntityArgument.getPlayer(context, "player"), StringArgumentType.getString(context, "runId"), "save")))
                    .then(Commands.literal("verify").executes(context -> execute(
                        EntityArgument.getPlayer(context, "player"), StringArgumentType.getString(context, "runId"), "verify"))))));
    }

    @SubscribeEvent
    public static void singleplayerTick(TickEvent.ServerTickEvent event) {
        if (event.phase != TickEvent.Phase.END) return;
        String operation = System.getProperty("bc.journal.contract.singleplayer", "");
        if (operation.isBlank()) return;
        MinecraftServer server = ServerLifecycleHooks.getCurrentServer();
        if (server == null || server.isDedicatedServer()) return;
        IntegratedAttempt attempt = INTEGRATED.computeIfAbsent(server, ignored -> new IntegratedAttempt());
        if (attempt.finished) return;
        attempt.ticks++;
        String playerName = System.getProperty("bc.journal.contract.player", "");
        String run = System.getProperty("bc.journal.contract.run_id", "");
        try {
            require(Set.of("save", "verify").contains(operation), "invalid singleplayer fixture operation");
            require(playerName.matches("[A-Za-z0-9_]{1,16}") && run.matches("[A-Za-z0-9_.-]{1,128}"),
                "missing/unsafe singleplayer fixture identity");
            Path directory = Path.of(System.getProperty("bc.journal.contract.dir", ""));
            require(directory.isAbsolute(), "singleplayer fixture directory must be absolute");
            ServerPlayer player = server.getPlayerList().getPlayerByName(playerName);
            if (player != null && ATTEMPTED.getOrDefault(player, Set.of()).contains(run + ":" + operation)) {
                attempt.finished = true;
                return; // Never duplicate an explicit checkpoint command in this JVM connection.
            }
            boolean joined = player != null && !player.isRemoved()
                && player.connection != null && server.getPlayerList().getPlayer(player.getUUID()) == player
                && player.serverLevel().getPlayerByUUID(player.getUUID()) == player;
            boolean curiosReady = joined && CuriosApi.getCuriosInventory(player).resolve()
                .flatMap(handler -> handler.getStacksHandler("better_backpack"))
                .map(handler -> handler.getStacks().getSlots() > 0).orElse(false);
            if (curiosReady) {
                attempt.finished = true;
                execute(player, run, operation); // Same serialized normal server-thread implementation.
            } else if (attempt.ticks >= 160) {
                throw new IllegalStateException("singleplayer fixture fully joined player/Curios slot timed out at 160 server ticks");
            }
        } catch (Exception failure) {
            attempt.finished = true;
            JsonObject report = new JsonObject();
            report.addProperty("schema", "bc.journal.checkpoint.v1");
            report.addProperty("run_id", run);
            report.addProperty("player", playerName);
            report.addProperty("operation", operation);
            report.addProperty("status", "failed");
            report.addProperty("detail", failure.getClass().getSimpleName() + ": " + failure.getMessage());
            LOGGER.info("journal-checkpoint-report {}", GSON.toJson(report));
        }
    }

    private static int execute(ServerPlayer player, String run, String operation) {
        String name = player.getGameProfile().getName();
        JsonObject report = new JsonObject();
        report.addProperty("schema", "bc.journal.checkpoint.v1");
        report.addProperty("run_id", run);
        report.addProperty("player", name);
        report.addProperty("operation", operation);
        Path directory = null;
        boolean passed = false;
        String detail;
        try {
            require(name.equals(System.getProperty("bc.journal.contract.player"))
                && run.equals(System.getProperty("bc.journal.contract.run_id")), "exact JVM fixture identity rejected");
            require(name.matches("[A-Za-z0-9_]{1,16}") && run.matches("[A-Za-z0-9_.-]{1,128}"), "unsafe fixture identity path");
            require(Set.of("save", "verify").contains(operation), "invalid checkpoint operation");
            require(ATTEMPTED.computeIfAbsent(player, ignored -> new HashSet<>()).add(run + ":" + operation),
                "duplicate checkpoint operation in the same player connection");
            directory = Path.of(System.getProperty("bc.journal.contract.dir", ""));
            require(directory.isAbsolute(), "fixture directory must be absolute");
            require(!player.isRemoved() && player.isAlive(), "fixture player unavailable");
            Path expectedFile = directory.resolve("checkpoint-" + name + "-" + run + ".json");
            if (operation.equals("save")) {
                Files.createDirectories(directory);
                require(!Files.exists(expectedFile), "duplicate save: expected checkpoint already exists");
                // Reserve before any mutation. A failed attempt is retained and must not be retried.
                Files.writeString(directory.resolve("checkpoint-" + name + "-" + run + ".save-claimed"),
                    player.getUUID() + "\n", StandardCharsets.UTF_8, StandardOpenOption.CREATE_NEW, StandardOpenOption.WRITE);
                player.closeContainer();
                require(player.containerMenu == player.inventoryMenu && player.inventoryMenu.getCarried().isEmpty(),
                    "fixture menu/cursor did not close cleanly");
                seed(player, run);
                player.getInventory().setChanged();
                player.inventoryMenu.broadcastFullState();
                JsonObject beforeSave = snapshot(player);
                player.server.getPlayerList().saveAll();
                // The subsequent genuine server stop/restart (or integrated save/quit) saves world
                // storage. Do not stall this command with an additional global chunk flush.
                String saveMismatch = mismatch("save", beforeSave, snapshot(player));
                require(saveMismatch == null, "save mutated authoritative storage: " + saveMismatch);
                JsonObject expected = new JsonObject();
                expected.addProperty("schema", "bc.journal.checkpoint.expected.v1");
                expected.addProperty("run_id", run);
                expected.addProperty("player", name);
                expected.addProperty("player_uuid", player.getUUID().toString());
                expected.add("snapshot", beforeSave);
                atomic(expectedFile, expected);
                passed = true;
                detail = "real JournalMenu QUICK_MOVE produced/merged 60+4=64 planks in one existing stack; saved labeled player normally and persisted full storage oracle before genuine world lifecycle save";
            } else {
                require(VERIFIED.computeIfAbsent(player, ignored -> new HashSet<>()).add(run),
                    "duplicate verify in the same player connection");
                require(player.containerMenu == player.inventoryMenu && player.inventoryMenu.getCarried().isEmpty(),
                    "verify requires reconnected player with no open menu/cursor");
                require(Files.isRegularFile(expectedFile) && Files.size(expectedFile) <= MAX_EXPECTED_BYTES,
                    "missing or oversized expected checkpoint");
                JsonObject expected = JsonParser.parseString(Files.readString(expectedFile, StandardCharsets.UTF_8)).getAsJsonObject();
                require("bc.journal.checkpoint.expected.v1".equals(expected.get("schema").getAsString())
                    && run.equals(expected.get("run_id").getAsString()) && name.equals(expected.get("player").getAsString())
                    && player.getUUID().toString().equals(expected.get("player_uuid").getAsString()),
                    "persisted checkpoint identity/schema mismatch");
                JsonObject actual = snapshot(player);
                JsonObject observed = new JsonObject();
                observed.addProperty("run_id", run); observed.addProperty("player", name);
                observed.addProperty("player_uuid", player.getUUID().toString()); observed.add("snapshot", actual);
                atomic(directory.resolve("checkpoint-observed-" + name + "-" + run + "-" + System.nanoTime() + ".json"), observed);
                String mismatch = mismatch("storage", expected.get("snapshot"), actual);
                require(mismatch == null, mismatch == null ? "" : mismatch);
                observeFreshMain(player, directory, name, run);
                passed = true;
                detail = "persisted native120/Omega storage, settings and upgrades matched; fresh Forge UP/main129 getters matched full counts/NBT/filter/limits without mutation";
            }
        } catch (Exception failure) {
            detail = failure.getClass().getSimpleName() + ": " + failure.getMessage();
        }
        report.addProperty("status", passed ? "passed" : "failed");
        report.addProperty("detail", detail);
        // Report publication failure is itself a failure, never a silent successful checkpoint.
        if (directory != null) {
            try {
                atomic(directory.resolve("checkpoint-report-" + name + "-" + run + "-" + operation + ".json"), report);
            } catch (Exception failure) {
                passed = false;
                report.addProperty("status", "failed");
                report.addProperty("detail", detail + "; report publication failed: " + failure);
            }
        }
        LOGGER.info("journal-checkpoint-report {}", GSON.toJson(report));
        return passed ? 1 : 0;
    }

    private static void seed(ServerPlayer player, String run) {
        var curios = CuriosApi.getCuriosInventory(player).resolve().orElseThrow();
        var worn = curios.getStacksHandler("better_backpack").orElseThrow().getStacks();
        require(worn.getSlots() > 0, "fixture backpack Curios slot unavailable");
        worn.setStackInSlot(0, tagged("sophisticatedbackpacks:netherite_backpack", 1, run, "equipped-bag"));
        // Initialize the fixture UUID through the public production binding only during save.
        com.bettercontent.betterjournalinventory.PortableStorageAccess.ensureInitialized(player);
        JournalBagContainer.handler(player).orElseThrow();
        var bag = FixtureBackpack.equipped(player).orElseThrow();
        require(bag.slots().getSlots() == 120, "pinned netherite capacity must be exactly120");
        installOmega(player, bag);
        MemorySettingsCategory memory = bag.wrapper().getSettingsHandler().getTypeCategory(MemorySettingsCategory.class);
        require(memory != null, "native memory settings absent");
        ItemStack accepted = filterTemplate(run);
        ItemStack rejected = tagged("minecraft:amethyst_shard", 1, run, "memory-rejected");
        memory.setIgnoreNbt(false);
        memory.setFilter(118, accepted);
        require(memory.isSlotSelected(118) && memory.matchesFilter(118, accepted)
            && !memory.matchesFilter(118, rejected), "native NBT-sensitive memory filter setup failed");
        for (int index = 0; index < bag.slots().getSlots(); index++) bag.slots().setStackInSlot(index, ItemStack.EMPTY);
        for (int index = 0; index < 9; index++) player.getInventory().setItem(index, ItemStack.EMPTY);
        bag.slots().setStackInSlot(0, tagged("minecraft:oak_planks", 17, run, "bag-first"));
        bag.slots().setStackInSlot(1, tagged("minecraft:glass_bottle", 11, run, "bag-second"));
        bag.slots().setStackInSlot(117, tagged("minecraft:bowl", 5, run, "bag-bowl"));
        var access = com.bettercontent.betterjournalinventory.PortableStorageAccess.resolve(player,
            com.bettercontent.betterjournalinventory.PortableStorageAccess.binding(player)).orElseThrow();
        ItemStack offFace = tagged("minecraft:torch", 300, run, "bag-off-face300");
        ItemStack maximum = tagged("minecraft:cobblestone", Integer.MAX_VALUE, run, "bag-last-max");
        require(bag.slots().getStackLimit(27, offFace) == Integer.MAX_VALUE
            && bag.slots().getStackLimit(119, maximum) == Integer.MAX_VALUE, "native Omega seed limits differ");
        require(access.insert(27, offFace.copy(), false).isEmpty(), "native300 seed remainder");
        require(access.insert(119, maximum.copy(), false).isEmpty(), "native MAX seed remainder");
        require(stack(offFace).equals(stack(bag.slots().getStackInSlot(27)))
            && stack(maximum).equals(stack(bag.slots().getStackInSlot(119))), "native oversized seed count/full NBT differs");
        require(bag.slots().getStackInSlot(118).isEmpty() && bag.slots().isItemValid(118, accepted, player)
            && !bag.slots().isItemValid(118, rejected, player), "empty native NBT filter must remain active");
        player.getInventory().setItem(0, tagged("minecraft:honey_block", 3, run, "hotbar-first"));
        player.getInventory().setItem(8, tagged("minecraft:bucket", 1, run, "hotbar-last"));
        craftMergedOutput(player, bag);
    }

    private static ItemStack filterTemplate(String run) {
        return tagged("minecraft:amethyst_shard", 1, run, "memory-accepted");
    }

    private static void installOmega(ServerPlayer player, FixtureBackpack.Access bag) {
        ItemStack upgrade = new ItemStack(JournalContract.item("sophisticatedbackpacks:stack_upgrade_omega_tier"));
        require(upgrade.getItem() instanceof StackUpgradeItem, "native Omega item type differs");
        var allowed = ((StackUpgradeItem) upgrade.getItem()).canAddUpgradeTo(bag.wrapper(), upgrade, false, false);
        require(allowed.isSuccessful(), "native Omega is illegal: " + allowed.getErrorMessage());
        var upgrades = bag.wrapper().getUpgradeHandler();
        int size = upgrades.getSlots(), target = -1;
        for (int slot = 0; slot < size; slot++) {
            require(upgrades.getStackInSlot(slot).isEmpty(), "fresh bag already has an upgrade");
            if (target < 0 && upgrades.isItemValid(slot, upgrade)) target = slot;
        }
        require(target >= 0, "native Omega has no legal upgrade cell");
        var binding = com.bettercontent.betterjournalinventory.PortableStorageAccess.binding(player);
        ItemStack upgradeBefore = upgrade.copy();
        ItemStack expected = bag.stack().copy();
        require(expected.hasTag() && expected.getTag().contains("renderInfo", Tag.TAG_COMPOUND), "native render envelope absent");
        CompoundTag render = expected.getTag().getCompound("renderInfo");
        require(render.contains("upgradeItems", Tag.TAG_LIST), "native upgrade icons absent");
        ListTag icons = render.getList("upgradeItems", Tag.TAG_COMPOUND).copy();
        require(icons.size() == size, "native icon cardinality differs");
        for (int slot = 0; slot < size; slot++) require(icons.getCompound(slot).getString("id").equals("minecraft:air"),
            "fresh bag has a rendered upgrade");
        icons.set(target, ItemHandlerHelper.copyStackWithSize(upgradeBefore, 1).save(new CompoundTag()));
        render.put("upgradeItems", icons); // Prediction on a detached copy; never repair the native envelope.
        require(upgrades.insertItem(target, upgrade, false).isEmpty(), "native Omega insertion remainder");
        require(stack(upgradeBefore).equals(stack(upgrades.getStackInSlot(target))), "installed Omega differs");
        CompoundTag serialized = upgrades.serializeNBT().copy();
        ListTag records = serialized.getList("Items", Tag.TAG_COMPOUND);
        CompoundTag record = upgradeBefore.save(new CompoundTag()); record.putInt("Slot", target);
        require(serialized.getInt("Size") == size && records.size() == 1 && records.getCompound(0).equals(record),
            "native Omega serialized Size/Slot/count/NBT differs");
        require(stack(expected).equals(stack(bag.stack())), "Omega changed more than the predicted native icon");
        require(binding.equals(com.bettercontent.betterjournalinventory.PortableStorageAccess.binding(player))
            && upgrades.getSlots() == size, "Omega changed native UUID/capacity/revision/upgrade cells");
        require(upgrades.getTypeWrappers(StackUpgradeItem.TYPE).size() == 1
            && StackUpgradeItem.getInventorySlotLimit(bag.wrapper()) == Integer.MAX_VALUE,
            "native Omega wrapper/limit inactive");
    }

    private static void craftMergedOutput(ServerPlayer player, FixtureBackpack.Access bag) {
        // This plain input deliberately permits vanilla stacking. Other labeled fixture locations
        // remain intact. Merge ONLY into the existing stack: a later insertion into an empty
        // slot could accidentally flush/repair a dirty-cache defect. Never reset the target.
        bag.slots().setStackInSlot(0, new ItemStack(Items.OAK_PLANKS, 60));
        var binding=com.bettercontent.betterjournalinventory.PortableStorageAccess.binding(player);
        net.minecraftforge.network.NetworkHooks.openScreen(player,new SimpleMenuProvider((id, inventory, owner) -> new JournalMenu(id, inventory,binding),
            Component.literal("Journal checkpoint craft-merge fixture")),binding::write);
        try {
            require(player.containerMenu instanceof JournalMenu, "checkpoint did not open real JournalMenu");
            JournalMenu menu = (JournalMenu) player.containerMenu;
            menu.getSlot(JournalMenu.CRAFT_START).set(new ItemStack(Items.OAK_LOG, 1));
            ItemStack result = menu.getSlot(JournalMenu.RESULT).getItem();
            require(result.is(Items.OAK_PLANKS) && result.getCount() == 4,
                "checkpoint oak-log recipe result must be 4 planks; actual=" + result);
            menu.clicked(JournalMenu.RESULT, 0, ClickType.QUICK_MOVE, player);
            long total = plankCount(player, bag.slots());
            ItemStack first = bag.slots().getStackInSlot(0);
            require(total == 64, "real QUICK_MOVE plank accounting failed: expected64 actual=" + total);
            require(first.is(Items.OAK_PLANKS) && first.getCount() == 64,
                "real QUICK_MOVE first-stack merge failed: expected64 actual=" + first);
            for (int index = JournalMenu.CRAFT_START; index < JournalMenu.HOTBAR_START; index++)
                require(menu.getSlot(index).getItem().isEmpty(), "real QUICK_MOVE left crafting input in slot " + index);
            require(menu.getSlot(JournalMenu.RESULT).getItem().isEmpty() && menu.getCarried().isEmpty(),
                "real QUICK_MOVE left result/cursor contents");
        } finally {
            player.closeContainer(); // Exercise the normal close lifecycle, including failure cleanup.
        }
        require(plankCount(player, bag.slots()) == 64, "normal close changed crafted plank accounting");
    }

    private static long plankCount(ServerPlayer player, IItemHandler bag) {
        long total = 0;
        for (int index = 0; index < bag.getSlots(); index++) {
            ItemStack stack = bag.getStackInSlot(index);
            if (stack.is(Items.OAK_PLANKS)) total += stack.getCount();
        }
        for (int index = 0; index < 9; index++) {
            ItemStack stack = player.getInventory().getItem(index);
            if (stack.is(Items.OAK_PLANKS)) total += stack.getCount();
        }
        return total;
    }

    private static ItemStack tagged(String id, int count, String run, String location) {
        ResourceLocation key = new ResourceLocation(id);
        require(BuiltInRegistries.ITEM.containsKey(key), "missing fixture item: " + id);
        ItemStack stack = new ItemStack(BuiltInRegistries.ITEM.get(key), count);
        CompoundTag label = new CompoundTag();
        label.putString("run_id", run);
        label.putString("location", location);
        stack.getOrCreateTag().put("bc_journal_checkpoint", label);
        return stack;
    }

    private static CompoundTag existingContents(java.util.UUID id) {
        // Public SavedData serialization only: no getOrCreate root or dirty/save-inventory callback.
        SavedData savedData = BackpackStorage.get();
        CompoundTag saved = savedData.save(new CompoundTag()).copy();
        require(saved.contains("backpackContents", Tag.TAG_LIST), "native contents registry absent");
        CompoundTag found = null;
        for (Tag entry : saved.getList("backpackContents", Tag.TAG_COMPOUND)) {
            CompoundTag record = (CompoundTag) entry;
            require(record.hasUUID("uuid"), "native contents record has no typed UUID");
            if (!id.equals(record.getUUID("uuid"))) continue;
            require(found == null && record.contains("contents", Tag.TAG_COMPOUND), "duplicate/malformed native owner root");
            found = record.getCompound("contents").copy();
        }
        require(found != null && found.contains(IStorageWrapper.SETTINGS_TAG, Tag.TAG_COMPOUND),
            "persisted native owner/settings root missing");
        return found;
    }

    private static JsonObject snapshot(ServerPlayer player) {
        // Check persisted owner presence BEFORE any inventory/default facade getter can load a cache.
        var owner = CuriosApi.getCuriosInventory(player).resolve().orElseThrow()
            .getStacksHandler("better_backpack").orElseThrow().getStacks().getStackInSlot(0);
        var ownerWrapper = owner.getCapability(net.p3pp3rf1y.sophisticatedbackpacks.api.CapabilityBackpackWrapper.getCapabilityInstance())
            .resolve().orElseThrow();
        var persistedId = ownerWrapper.getContentsUuid().orElseThrow(() -> new IllegalStateException("persisted bag UUID missing"));
        CompoundTag nativeContents = existingContents(persistedId);
        JsonObject storage = new JsonObject();
        JsonArray inventory = new JsonArray();
        for (int index = 0; index < player.getInventory().getContainerSize(); index++)
            inventory.add(stack(player.getInventory().getItem(index)));
        storage.add("inventory", inventory);
        storage.add("cursor", stack(player.inventoryMenu.getCarried()));
        var handler = CuriosApi.getCuriosInventory(player).resolve().orElseThrow();
        JsonObject curios = new JsonObject();
        for (String type : new TreeSet<>(handler.getCurios().keySet())) {
            var slots = handler.getCurios().get(type);
            JsonObject curio = new JsonObject();
            curio.add("worn", stacks(slots.getStacks()));
            curio.add("cosmetic", stacks(slots.getCosmeticStacks()));
            JsonArray renders = new JsonArray();
            slots.getRenders().forEach(renders::add);
            curio.add("renders", renders);
            curios.add(type, curio);
        }
        storage.add("curios", curios);
        // Verify never calls the production binding that can initialize a server UUID.
        // Resolve the capability directly and require its ALREADY persisted identity.
        ItemStack equipped = handler.getStacksHandler("better_backpack").orElseThrow().getStacks().getStackInSlot(0);
        var wrapper = equipped.getCapability(net.p3pp3rf1y.sophisticatedbackpacks.api.CapabilityBackpackWrapper.getCapabilityInstance())
            .resolve().orElseThrow();
        JsonObject bag = new JsonObject();
        bag.addProperty("id", wrapper.getContentsUuid().orElseThrow(() -> new IllegalStateException("persisted bag UUID missing")).toString());
        bag.addProperty("capacity", wrapper.getInventoryHandler().getSlots());
        bag.add("stack", stack(equipped));
        bag.add("slots", stacks(wrapper.getInventoryHandler()));
        bag.add("upgrades", stacks(wrapper.getUpgradeHandler()));
        bag.addProperty("settings_nbt", canonical(nativeContents.getCompound(IStorageWrapper.SETTINGS_TAG)));
        bag.addProperty("upgrade_handler_nbt", canonical(wrapper.getUpgradeHandler().serializeNBT().copy()));
        require(persistedId.equals(wrapper.getContentsUuid().orElseThrow()), "native UUID changed during observation");
        storage.add("bag", bag);
        return storage;
    }

    private static void observeFreshMain(ServerPlayer player, Path directory, String name, String run) throws Exception {
        JsonObject before = snapshot(player);
        var bag = FixtureBackpack.equipped(player).orElseThrow();
        CompoundTag rootBefore = existingContents(bag.id());
        JsonObject observation = new JsonObject();
        observation.addProperty("schema", "bc.journal.checkpoint.forge.v1");
        observation.addProperty("run_id", run); observation.addProperty("player", name);
        observation.addProperty("player_uuid", player.getUUID().toString());
        observation.addProperty("bag_uuid", bag.id().toString());
        observation.add("native_before", before);
        try {
            // Fresh query on this joined player; no retained view, manual bridge refresh or initialization.
            IItemHandler main = player.getCapability(ForgeCapabilities.ITEM_HANDLER, Direction.UP)
                .orElseThrow(() -> new IllegalStateException("fresh Forge UP/main capability missing"));
            observation.addProperty("slots", main.getSlots());
            require(bag.slots().getSlots() == 120 && main.getSlots() == 129, "fresh UP/main must expose9+120 cells");
            JsonArray cells = new JsonArray(), limits = new JsonArray();
            observation.add("cells", cells); observation.add("limits", limits);
            for (int slot = 0; slot < 129; slot++) {
                ItemStack independentlyRead = slot < 9 ? player.getInventory().items.get(slot) : bag.slots().getStackInSlot(slot - 9);
                JsonObject observed = stack(main.getStackInSlot(slot)); cells.add(observed);
                require(stack(independentlyRead).equals(observed), "fresh Forge count/NBT mapping differs at " + slot);
                int limit = main.getSlotLimit(slot); limits.add(limit);
                int expectedLimit = slot < 9 ? 64 : bag.slots().getSlotLimit(slot - 9);
                require(limit == expectedLimit, "fresh Forge native limit differs at " + slot);
            }
            require(main.getSlotLimit(36) == Integer.MAX_VALUE && main.getSlotLimit(128) == Integer.MAX_VALUE,
                "fresh Forge clamped Omega off-face limits");
            ItemStack accepted = filterTemplate(run), rejected = tagged("minecraft:amethyst_shard", 1, run, "memory-rejected");
            boolean nativeAccepted = bag.slots().isItemValid(118, accepted, player);
            boolean nativeRejected = bag.slots().isItemValid(118, rejected, player);
            boolean forgeAccepted = main.isItemValid(127, accepted), forgeRejected = main.isItemValid(127, rejected);
            observation.addProperty("native_filter_accepted", nativeAccepted); observation.addProperty("native_filter_rejected", nativeRejected);
            observation.addProperty("filter_accepted", forgeAccepted); observation.addProperty("filter_rejected", forgeRejected);
            require(nativeAccepted && !nativeRejected && forgeAccepted && !forgeRejected, "persisted native/Forge NBT filter differs");
            boolean invalidEmpty = main.getStackInSlot(129).isEmpty(), invalidValid = main.isItemValid(129, accepted);
            int invalidLimit = main.getSlotLimit(129);
            observation.addProperty("invalid_bound_empty", invalidEmpty); observation.addProperty("invalid_bound_limit", invalidLimit);
            observation.addProperty("invalid_bound_valid", invalidValid);
            require(invalidEmpty && invalidLimit == 0 && !invalidValid, "fresh Forge invalid bound accessible");
            JsonObject after = snapshot(player);
            observation.add("native_after", after);
            observation.addProperty("native_root_unchanged", rootBefore.equals(existingContents(bag.id())));
            require(before.equals(after) && observation.get("native_root_unchanged").getAsBoolean(),
                "fresh Forge getters mutated native counts/NBT/settings/UUID");
            observation.addProperty("status", "passed");
        } catch (Exception failure) {
            observation.addProperty("status", "failed");
            observation.addProperty("detail", failure.getClass().getSimpleName() + ": " + failure.getMessage());
            throw failure;
        } finally {
            atomic(directory.resolve("checkpoint-forge-observed-" + name + "-" + run + "-" + System.nanoTime() + ".json"), observation);
        }
    }

    private static JsonArray stacks(IItemHandler handler) {
        JsonArray values = new JsonArray();
        for (int index = 0; index < handler.getSlots(); index++) values.add(stack(handler.getStackInSlot(index)));
        return values;
    }

    private static JsonObject stack(ItemStack stack) {
        JsonObject value = new JsonObject();
        value.addProperty("item", BuiltInRegistries.ITEM.getKey(stack.getItem()).toString());
        value.addProperty("count", stack.getCount());
        value.addProperty("nbt", stack.getTag() == null ? "" : canonical(stack.getTag()));
        // Forge's ItemStack.save includes ForgeCaps, not just stack.getTag().
        value.addProperty("full_nbt", canonical(stack.save(new CompoundTag())));
        return value;
    }

    private static String canonical(Tag tag) {
        if (tag instanceof CompoundTag compound) {
            var fields = new java.util.ArrayList<String>();
            for (String key : new TreeSet<>(compound.getAllKeys())) fields.add(GSON.toJson(key) + ":" + canonical(compound.get(key)));
            return "{" + String.join(",", fields) + "}";
        }
        if (tag instanceof ListTag list) {
            var elements = new java.util.ArrayList<String>();
            for (Tag element : list) elements.add(canonical(element));
            return "[" + String.join(",", elements) + "]";
        }
        return tag.toString();
    }

    private static String mismatch(String path, JsonElement expected, JsonElement actual) {
        if (expected == null || actual == null) return "missing checkpoint field at " + path;
        if (expected.equals(actual)) return null;
        if (expected.isJsonObject() && actual.isJsonObject()) {
            JsonObject a = expected.getAsJsonObject(), b = actual.getAsJsonObject();
            if (!a.keySet().equals(b.keySet())) return "checkpoint field set differs at " + path;
            for (String key : new TreeSet<>(a.keySet())) {
                String difference = mismatch(path + "." + key, a.get(key), b.get(key));
                if (difference != null) return difference;
            }
        } else if (expected.isJsonArray() && actual.isJsonArray()) {
            JsonArray a = expected.getAsJsonArray(), b = actual.getAsJsonArray();
            if (a.size() != b.size()) return "checkpoint slot count differs at " + path;
            for (int index = 0; index < a.size(); index++) {
                String difference = mismatch(path + "[" + index + "]", a.get(index), b.get(index));
                if (difference != null) return difference;
            }
        }
        String a = expected.toString(), b = actual.toString();
        return "checkpoint value/count/NBT differs at " + path + " expected="
            + a.substring(0, Math.min(a.length(), 256)) + " actual=" + b.substring(0, Math.min(b.length(), 256));
    }

    private static void atomic(Path file, JsonObject json) throws Exception {
        Files.createDirectories(file.getParent());
        Path temporary = file.resolveSibling(file.getFileName() + ".checkpoint-writing");
        Files.writeString(temporary, GSON.toJson(json) + "\n", StandardCharsets.UTF_8);
        Files.move(temporary, file, StandardCopyOption.ATOMIC_MOVE, StandardCopyOption.REPLACE_EXISTING);
    }

    private static void require(boolean condition, String detail) {
        if (!condition) throw new IllegalStateException(detail);
    }
}
