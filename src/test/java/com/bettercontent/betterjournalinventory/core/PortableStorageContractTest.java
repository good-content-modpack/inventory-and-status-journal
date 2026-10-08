package com.bettercontent.betterjournalinventory.core;

import org.junit.jupiter.api.Test;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import static org.junit.jupiter.api.Assertions.*;

/** Full-capacity pure routing tests plus mechanical native-facade/Forge lifecycle contracts. */
class PortableStorageContractTest {
    private static final class Stack implements BagFace.ItemStackView {
        final String key; int count; final int maximum;
        Stack(String key, int count, int maximum) { this.key = key; this.count = count; this.maximum = maximum; }
        @Override public boolean isEmpty() { return count == 0; }
        @Override public int count() { return count; }
        @Override public void setCount(int count) { this.count = count; }
        @Override public boolean sameAs(BagFace.ItemStackView other) { return key.equals(((Stack)other).key); }
        @Override public int maxStackSize() { return maximum; }
        @Override public BagFace.ItemStackView copy() { return new Stack(key, count, maximum); }
    }
    private static final class Face implements BagFace.Face {
        final Stack[] hotbar = new Stack[9]; final Stack[] bag; final boolean[] allowed; final int[] limits;
        final List<Integer> changed = new ArrayList<>();
        Face(int capacity) {
            bag = new Stack[capacity]; allowed = new boolean[capacity]; limits = new int[capacity];
            for (int i = 0; i < 9; i++) hotbar[i] = new Stack("stone", 64, 64);
            for (int i = 0; i < capacity; i++) { bag[i] = new Stack("stone", 64, 64); allowed[i] = true; limits[i] = 64; }
        }
        @Override public BagFace.ItemStackView hotbar(int index) { return hotbar[index]; }
        @Override public void hotbarSet(int index, BagFace.ItemStackView stack) { hotbar[index] = (Stack)stack.copy(); }
        @Override public int capacity() { return bag.length; }
        @Override public BagFace.ItemStackView bag(int index) { return bag[index]; }
        @Override public void bagSet(int index, BagFace.ItemStackView stack) { bag[index] = (Stack)stack.copy(); changed.add(index); }
        @Override public boolean bagMayPlace(int index, BagFace.ItemStackView stack) { return allowed[index]; }
        @Override public int bagLimit(int index) { return limits[index]; }
    }
    @Test void pickupReachesTheLastNativeCellBeyondTheRetiredSeventyTwoSlotLimit() {
        for (int capacity : new int[]{108, 216}) {
            Face face = new Face(capacity); face.bag[capacity - 1] = new Stack("", 0, 64);
            BagFace.ItemStackView remainder = BagFace.pickup(face, new Stack("canvas", 12, 64));
            assertTrue(remainder.isEmpty()); assertEquals(12, face.bag[capacity - 1].count);
            assertEquals(List.of(capacity - 1), face.changed);
        }
    }
    @Test void nativeBagLimitsCanExceedItemMaximumWhileHotbarRemainsOrdinary() {
        Face face = new Face(108); face.bag[107] = new Stack("", 0, 64); face.limits[107] = 256;
        BagFace.ItemStackView remaining = BagFace.pickup(face, new Stack("oak", 300, 64));
        assertEquals(256, face.bag[107].count); assertEquals(44, remaining.count());
        Face hotbar = new Face(108);
        for (int i = 0; i < 9; i++) hotbar.hotbar[i] = new Stack("", 0, 64);
        assertTrue(BagFace.pickup(hotbar, new Stack("oak", 300, 64)).isEmpty());
        for (Stack stack : hotbar.hotbar) assertTrue(stack.count <= stack.maximum);
    }
    @Test void filtersNbtAndFullSlotsPreserveRejectedRemainders() {
        Face face = new Face(108); face.bag[105] = new Stack("oak:{label:a}", 63, 64);
        face.bag[106] = new Stack("", 0, 64); face.allowed[106] = false;
        face.bag[107] = new Stack("oak:{label:b}", 63, 64);
        var remainder = BagFace.pickup(face, new Stack("oak:{label:a}", 4, 64));
        assertEquals(3, remainder.count()); assertEquals(64, face.bag[105].count); assertEquals(63, face.bag[107].count);
        assertEquals(List.of(105), face.changed, "merge must notify the precise destination through bagSet");
    }
    @Test void recipeVirtualCodecUsesActualCapacityAndRejectsOverflowAndOutOfRange() {
        assertEquals(200, BagFace.bagSlotOf(BagFace.virtualOf(200, 216), 216));
        assertEquals(-1, BagFace.bagSlotOf(BagFace.VIRTUAL_BASE + 216, 216));
        assertEquals(26, BagFace.bagSlotOf(35, 108));
        assertEquals(-1, BagFace.bagSlotOf(36, 108));
        assertFalse(BagFace.isVirtual(BagFace.VIRTUAL_BASE, 0));
        assertThrows(IllegalArgumentException.class, () -> BagFace.virtualOf(108, 108));
        assertThrows(IllegalArgumentException.class, () -> BagFace.virtualOf(Integer.MAX_VALUE));
        assertEquals(216, BagFace.cappedCapacity(216), "legacy helper must not silently reintroduce the 72-slot cap");
    }
    @Test void noncreativePickerOwnsOnlyRealAliasesAndConservesDisplacedStacks() throws Exception {
        String inventory = Files.readString(sources().resolve("mixin/InventoryFaceMixin.java"));
        String hooks = inventory.substring(inventory.indexOf("@Inject(method = \"pickSlot\""), inventory.indexOf("// Container defaults"));
        assertEquals(2, hooks.split(java.util.regex.Pattern.quote("if (player.getAbilities().instabuild) return"), -1).length - 1,
            "both native creative picker methods must remain untouched");
        String binding = Files.readString(sources().resolve("BagFaceBinding.java"));
        String picker = binding.substring(binding.indexOf("public static void pickSlot"), binding.indexOf("public static Integer freeSlot"));
        assertTrue(picker.contains("if (!BagFace.isMainFace(index)) return"));
        assertFalse(picker.contains("virtualOf"));
        assertTrue(picker.contains("Math.min(source.getCount(), source.getMaxStackSize())"));
        assertTrue(picker.contains("access.insert(bagIndex, displaced, false)"));
        assertTrue(picker.contains("pickup(inventory, remainder)"));
        assertTrue(picker.contains("if (!remainder.isEmpty()) inventory.player.drop(remainder, false)"));
        assertFalse(picker.contains("inventory.items.set(index"), "no raw-main array can become a second store");
        String preview = picker.substring(picker.indexOf("if (inventory.player.level().isClientSide)"), picker.indexOf("ItemStack source"));
        assertFalse(preview.contains("drop(")); assertFalse(preview.contains("extract("));
        // Native-limit picker contract model: partial source, blocked displacement, retained drop.
        Face face = new Face(27); face.bag[26] = new Stack("oak", 200, 64); face.limits[26] = 256;
        Stack displaced = new Stack("torch", 64, 64);
        int sourceBefore = face.bag[26].count + displaced.count;
        face.bag[26].count -= 64; face.hotbar[0] = new Stack("oak", 64, 64);
        for (int b = 0; b < face.capacity(); b++) face.allowed[b] = false;
        var retainedDrop = BagFace.pickup(face, displaced);
        assertEquals(64, retainedDrop.count());
        assertEquals(sourceBefore, face.bag[26].count + face.hotbar[0].count + retainedDrop.count());
    }
    private Path sources() { return Path.of("src/main/java/com/bettercontent/betterjournalinventory"); }
    @Test void facadeReadsCannotInitializeUuidAndNativeWritesHonorLimitsFiltersAndUpgradeCallbacks() throws Exception {
        String backpack = Files.readString(sources().resolve("PortableBackpack.java"));
        String read = backpack.substring(backpack.indexOf("static Optional<Access> equipped"), backpack.indexOf("static void ensureInitialized"));
        assertFalse(read.contains("setContentsUuid")); assertFalse(read.contains("randomUUID"));
        String facade = Files.readString(sources().resolve("PortableStorageAccess.java"));
        assertTrue(facade.contains("getStackLimit(index, stack)"));
        assertTrue(facade.contains("isItemValid(index, stack, player)"));
        assertTrue(facade.contains("insertItemOnlyToSlot(index, stack, simulate)"));
        assertTrue(facade.contains("extractItem(index, amount, simulate)"));
        assertTrue(facade.contains("onContentsChanged(index)"));
        assertTrue(facade.contains("getWrappersThatImplementFromMainStorage(ISlotChangeResponseUpgrade.class)"));
        assertTrue(facade.contains("expected.equals(observe(player, bag)) && matches(bag, expected)"));
        assertFalse(facade.contains("MAX_BAG_SLOTS"));
        String replace = facade.substring(facade.indexOf("public boolean replace"), facade.indexOf("public void markChanged"));
        assertFalse(replace.contains("respond(access, index)"), "Slot.setChanged owns GUI replacement response exactly once");
        assertTrue(facade.substring(facade.indexOf("public void markChanged")).contains("respond(access, index)"));
    }
    @Test void simulationsAndClientAdoptionNeverInitializeOrPublishNativeContents() throws Exception {
        String facade = Files.readString(sources().resolve("PortableStorageAccess.java"));
        String operations = facade.substring(facade.indexOf("public ItemStack insert"), facade.indexOf("public boolean replace"));
        assertFalse(operations.contains("ensureInitialized")); assertFalse(operations.contains("setContentsUuid"));
        assertTrue(operations.contains("if (!simulate && remainder.getCount() < stack.getCount())"));
        assertTrue(operations.contains("if (!simulate && !extracted.isEmpty())"));
        String adoption = facade.substring(facade.indexOf("public static synchronized boolean acceptClientBinding"), facade.indexOf("public static Optional<PortableStorageAccess> resolve"));
        assertTrue(adoption.contains("matches(PortableBackpack.equipped(player), descriptor)"));
        assertTrue(adoption.contains("descriptor.revision() < previous.revision()"));
        assertFalse(adoption.contains("setStackInSlot")); assertFalse(adoption.contains("setContentsUuid"));
        String replacement = facade.substring(facade.indexOf("public boolean replace"), facade.indexOf("public void markChanged"));
        assertTrue(replacement.contains("if (!player.level().isClientSide && !stack.isEmpty()"),
            "authoritative client count restore must not reject existing native stacks due to current filters/limits");
        String handler = Files.readString(sources().resolve("PortablePlayerItemHandler.java"));
        assertTrue(handler.contains("public void invalidate() { active = false; }"));
        assertTrue(handler.contains("return active && player.isAlive() && !player.isRemoved()"));
        assertTrue(handler.contains("if (!simulate)"));
    }
    @Test void containersCaptureBindingAndDirtyNotificationsCannotCrossIntoAReplacementBag() throws Exception {
        String container = Files.readString(sources().resolve("JournalBagContainer.java"));
        assertTrue(container.contains("JournalBagContainer(Player player, StorageBinding binding)"));
        assertTrue(container.contains("PortableStorageAccess.resolve(player, binding)"));
        assertTrue(container.contains("return binding.capacity()"));
        String slot = Files.readString(sources().resolve("JournalBagSlot.java"));
        assertTrue(slot.contains("((JournalBagContainer) container).markChanged(getSlotIndex())"));
        assertTrue(slot.contains("slotLimit(getSlotIndex(), stack)"));
        assertTrue(slot.contains("Math.min(amount, present.getMaxStackSize())"));
    }
    @Test void forgeOverridesExistingPlayerCapabilityAndLeavesDirectionalGearUntouched() throws Exception {
        String mixin = Files.readString(sources().resolve("mixin/PlayerForgeCapabilityMixin.java"));
        assertTrue(mixin.contains("@Mixin(Player.class)"));
        assertTrue(mixin.contains("capability != ForgeCapabilities.ITEM_HANDLER"));
        assertTrue(mixin.contains("facing.getAxis().isHorizontal()) return"));
        assertTrue(mixin.contains("journalMainCapability.invalidate()"));
        assertFalse(mixin.contains("AttachCapabilities" + "Event"));
        String handler = Files.readString(sources().resolve("PortablePlayerItemHandler.java"));
        assertTrue(handler.contains("9 + binding.capacity()"));
        assertTrue(handler.contains("binding.equals(PortableStorageAccess.binding(player))"));
        assertTrue(handler.contains("a.insert(slot - 9, stack, simulate)"));
        assertTrue(handler.contains("PlayerArmorInvWrapper")); assertTrue(handler.contains("PlayerOffhandInvWrapper"));
    }
    @Test void migrationWaitsForCuriosAndDropsEveryUnacceptedRemainderEvenAfterPartialInsert() throws Exception {
        String inventory = Files.readString(sources().resolve("mixin/InventoryFaceMixin.java"));
        assertFalse(inventory.contains("@Inject(method = \"load\""));
        String lifecycle = Files.readString(sources().resolve("PortableStorageLifecycle.java"));
        assertTrue(lifecycle.contains("if (!ready) return"));
        assertTrue(lifecycle.indexOf("ensureInitialized(player)") < lifecycle.indexOf("drainLegacy(player.getInventory(), player)"));
        String binding = Files.readString(sources().resolve("BagFaceBinding.java"));
        assertTrue(binding.contains("if (!stack.isEmpty()) player.drop(stack, false)"));
        assertTrue(binding.contains("contents.accountStack(a.item(b), a.item(b).getCount())"));
        String free = binding.substring(binding.indexOf("public static Integer freeSlot"), binding.indexOf("public static Integer mergeSlot"));
        assertFalse(free.contains("virtualOf"));
    }
}
