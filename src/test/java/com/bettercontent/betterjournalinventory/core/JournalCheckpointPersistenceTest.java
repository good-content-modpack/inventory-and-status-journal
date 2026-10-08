package com.bettercontent.betterjournalinventory.core;

import org.junit.jupiter.api.Test;
import java.nio.file.Files;
import java.nio.file.Path;
import static org.junit.jupiter.api.Assertions.*;

/** Minecraft-free source guards; these are not runtime persistence acceptance. */
class JournalCheckpointPersistenceTest {
    private String source() throws Exception {
        return Files.readString(Path.of("src/testSupport/java/com/bettercontent/journaltestsupport/JournalCheckpoint.java"));
    }
    private String section(String text, String start, String end) {
        int first = text.indexOf(start);
        assertTrue(first >= 0, "missing source boundary: " + start);
        int last = text.indexOf(end, first + start.length());
        assertTrue(last > first, "missing source boundary: " + end);
        return text.substring(first, last);
    }

    @Test void saveOwnsAllDestructiveSetupAndVerifyOnlyComparesThenObserves() throws Exception {
        String text = source();
        String execute = section(text, "private static int execute", "private static void seed");
        String save = section(execute, "if (operation.equals(\"save\"))", "} else {");
        String verify = section(execute, "} else {", "} catch (Exception failure)");
        assertTrue(save.contains("seed(player, run)"));
        assertTrue(save.contains("player.server.getPlayerList().saveAll()"));
        assertTrue(save.contains("StandardOpenOption.CREATE_NEW"));
        assertTrue(verify.indexOf("mismatch(\"storage\"") < verify.indexOf("observeFreshMain(player"));
        for (String forbidden : new String[]{"seed(", "ensureInitialized", "installOmega", "setStackInSlot",
            "setFilter", "saveAll", "openScreen", "saveInventory", "reloadFrom"}) {
            assertFalse(verify.contains(forbidden), "verify must not repair/setup: " + forbidden);
        }
        assertEquals(1, text.split(java.util.regex.Pattern.quote("seed(player, run);"), -1).length - 1);
        assertEquals(1, text.split(java.util.regex.Pattern.quote("installOmega(player, bag);"), -1).length - 1);
    }

    @Test void native120SeedsSeparateOversizedItemsAndPreservesTheMergeOnlyTarget() throws Exception {
        String text = source();
        String seed = section(text, "private static void seed", "private static ItemStack filterTemplate");
        assertTrue(seed.contains("sophisticatedbackpacks:netherite_backpack"));
        assertTrue(seed.contains("bag.slots().getSlots() == 120"));
        assertTrue(seed.contains("tagged(\"minecraft:glass_bottle\", 11"));
        assertTrue(seed.contains("setStackInSlot(117, tagged(\"minecraft:bowl\", 5"));
        assertTrue(seed.contains("tagged(\"minecraft:torch\", 300"));
        assertTrue(seed.contains("tagged(\"minecraft:cobblestone\", Integer.MAX_VALUE"));
        assertTrue(seed.contains("access.insert(27, offFace.copy(), false).isEmpty()"));
        assertTrue(seed.contains("access.insert(119, maximum.copy(), false).isEmpty()"));
        assertTrue(seed.contains("memory.setIgnoreNbt(false)"));
        assertTrue(seed.contains("memory.setFilter(118, accepted)"));
        assertTrue(seed.contains("getStackInSlot(118).isEmpty()"));
        assertTrue(text.contains("tagged(\"minecraft:amethyst_shard\", 1, run, \"memory-accepted\")"));
        String craft = section(text, "private static void craftMergedOutput", "private static long plankCount");
        assertTrue(craft.contains("new ItemStack(Items.OAK_PLANKS, 60)"));
        assertTrue(craft.contains("result.getCount() == 4"));
        assertTrue(craft.contains("menu.clicked(JournalMenu.RESULT, 0, ClickType.QUICK_MOVE, player)"));
        assertTrue(craft.contains("total == 64"));
        assertTrue(craft.contains("first.getCount() == 64"));
        assertFalse(craft.contains("saveInventory"));
    }

    @Test void omegaUsesNativeLegalityAndPredictsOnlyTheDetachedRenderIconDelta() throws Exception {
        String omega = section(source(), "private static void installOmega", "private static void craftMergedOutput");
        assertTrue(omega.contains("sophisticatedbackpacks:stack_upgrade_omega_tier"));
        assertTrue(omega.contains("canAddUpgradeTo(bag.wrapper(), upgrade, false, false)"));
        assertTrue(omega.contains("upgrades.isItemValid(slot, upgrade)"));
        assertTrue(omega.contains("upgrades.insertItem(target, upgrade, false).isEmpty()"));
        assertTrue(omega.contains("ItemStack expected = bag.stack().copy()"));
        assertTrue(omega.contains("ItemHandlerHelper.copyStackWithSize(upgradeBefore, 1).save(new CompoundTag())"));
        assertTrue(omega.contains("render.put(\"upgradeItems\", icons)"));
        assertTrue(omega.contains("records.size() == 1 && records.getCompound(0).equals(record)"));
        assertTrue(omega.contains("record.putInt(\"Slot\", target)"));
        assertTrue(omega.contains("binding.equals("));
        assertTrue(omega.contains("getTypeWrappers(StackUpgradeItem.TYPE).size() == 1"));
        assertFalse(omega.contains("remove(\"renderInfo\")"));
        assertFalse(omega.contains("bag.stack().getTag().put"));
    }

    @Test void snapshotRequiresExistingTypedMetadataAndRetainsFullIntegerAndCapabilityNbt() throws Exception {
        String text = source();
        String existing = section(text, "private static CompoundTag existingContents", "private static JsonObject snapshot");
        assertTrue(existing.contains("SavedData savedData = BackpackStorage.get()"));
        assertTrue(existing.contains("savedData.save(new CompoundTag()).copy()"));
        assertTrue(existing.contains("record.hasUUID(\"uuid\")"));
        assertTrue(existing.contains("record.contains(\"contents\", Tag.TAG_COMPOUND)"));
        assertTrue(existing.contains("found.contains(IStorageWrapper.SETTINGS_TAG, Tag.TAG_COMPOUND)"));
        assertFalse(existing.contains("getOrCreateBackpackContents("));
        assertFalse(existing.contains("setBackpackContents("));
        String snapshot = section(text, "private static JsonObject snapshot", "private static void observeFreshMain");
        assertTrue(snapshot.indexOf("existingContents(persistedId)") < snapshot.indexOf("getContainerSize()"));
        assertTrue(snapshot.contains("\"settings_nbt\""));
        assertTrue(snapshot.contains("\"upgrade_handler_nbt\""));
        for (String field : new String[]{"inventory", "cursor", "curios", "capacity", "stack", "slots", "upgrades"}) {
            assertTrue(snapshot.contains("\"" + field + "\""), "lost snapshot field: " + field);
        }
        assertTrue(text.contains("value.addProperty(\"count\", stack.getCount())"));
        assertTrue(text.contains("canonical(stack.save(new CompoundTag()))"));
    }

    @Test void freshVerticalMainObservationUsesOnlyGettersAndChecksNoNativeMutation() throws Exception {
        String read = section(source(), "private static void observeFreshMain", "private static JsonArray stacks");
        assertTrue(read.contains("player.getCapability(ForgeCapabilities.ITEM_HANDLER, Direction.UP)"));
        assertTrue(read.contains("main.getSlots() == 129"));
        assertTrue(read.contains("slot < 129"));
        assertTrue(read.contains("player.getInventory().items.get(slot) : bag.slots().getStackInSlot(slot - 9)"));
        assertTrue(read.contains("stack(independentlyRead).equals(observed)"));
        assertTrue(read.contains("main.getSlotLimit(36) == Integer.MAX_VALUE"));
        assertTrue(read.contains("main.getSlotLimit(128) == Integer.MAX_VALUE"));
        assertTrue(read.contains("main.isItemValid(127, accepted)"));
        assertTrue(read.contains("main.getStackInSlot(129).isEmpty()"));
        assertTrue(read.contains("JsonObject after = snapshot(player)"));
        assertTrue(read.contains("rootBefore.equals(existingContents(bag.id()))"));
        assertTrue(read.contains("before.equals(after)"));
        assertTrue(read.contains("\"native_before\""));
        assertTrue(read.contains("\"native_after\""));
        assertTrue(read.contains("checkpoint-forge-observed-"));
        for (String forbidden : new String[]{"insertItem(", "extractItem(", "ensureInitialized(", "journalRefreshItemCapability(",
            "setContentsUuid(", "setStackInSlot(", "setFilter(", "deserializeNBT(", "saveInventory(", "openScreen("}) {
            assertFalse(read.contains(forbidden), "pure observation contains mutation: " + forbidden);
        }
    }
}
