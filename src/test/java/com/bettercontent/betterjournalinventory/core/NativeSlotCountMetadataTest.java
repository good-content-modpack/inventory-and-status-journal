package com.bettercontent.betterjournalinventory.core;

import org.junit.jupiter.api.Test;
import java.nio.file.Files;
import java.nio.file.Path;
import static org.junit.jupiter.api.Assertions.*;

/** Source safety guards only; real same-equipped native menu and wire execution require fixture proof. */
class NativeSlotCountMetadataTest {
    private static String source(String name) throws Exception {
        return Files.readString(Path.of("src/main/java/com/bettercontent/betterjournalinventory/" + name + ".java"));
    }
    @Test
    void nativePhysicalCellsRequireTypedMembershipUuidGenerationAndActualHandlerIdentity() throws Exception {
        String s = source("StorageTransfers");
        String nativeBranch = s.substring(s.indexOf("Slot slot=menu.slots.get(slotId)"), s.indexOf("var extras = JournalMenus.surplus(menu)"));
        assertTrue(nativeBranch.contains("StorageContainerMenuBase<?> nativeMenu"));
        assertTrue(nativeBranch.contains("StorageInventorySlot nativeSlot"));
        assertTrue(nativeBranch.contains("nativeMenu.realInventorySlots.contains(slot)"));
        assertTrue(nativeBranch.contains("getContentsUuid().filter(binding.bagId()::equals)"));
        assertTrue(nativeBranch.contains("PortableStorageAccess.resolve(owner,binding).flatMap(PortableStorageAccess::handler)"));
        assertTrue(nativeBranch.contains("h==nativeSlot.getItemHandler()"));
        assertTrue(nativeBranch.contains("h==nativeMenu.getStorageWrapper().getInventoryHandler()"));
        assertTrue(nativeBranch.contains("int index=slot.getSlotIndex()"));
        assertTrue(nativeBranch.contains("index<0 || index>=binding.capacity()"));
        assertTrue(nativeBranch.contains("isPresent() ? index : -1"));
        assertFalse(nativeBranch.contains("slotId<binding.capacity()"), "never guess native menu slot ranges");
        assertFalse(nativeBranch.contains(".set("));
    }
    @Test
    void decoderBudgetsExistingAliasesWithoutOverflowAndRejectsDuplicateMenuIds() throws Exception {
        String s = source("StorageNetwork");
        String decoder = s.substring(s.indexOf("private static Counts readCounts"));
        assertTrue(decoder.contains("(long)n>(long)binding.capacity()+27L"));
        assertTrue(decoder.contains("n>b.readableBytes()/3"), "three-byte minimum per pair bounds allocation by actual wire bytes");
        assertTrue(decoder.indexOf("n>b.readableBytes()/3") < decoder.indexOf("new ArrayList<Count>(n)"));
        assertTrue(decoder.contains("new java.util.HashSet<Integer>()"));
        assertTrue(decoder.contains("slot<0 || !seen.add(slot) || count<0"));
        assertFalse(decoder.contains("seen.add(bagIndex"), "distinct existing menu aliases may address the same physical cell");
        assertEquals(2_147_483_674L, (long) Integer.MAX_VALUE + 27L);
    }
    @Test
    void existingSameBagNativeMenuStillAppendsNoCellsOrGuessedCoordinates() throws Exception {
        String s = source("SurplusInstaller");
        assertTrue(s.contains("nativeOwnBag ? binding.capacity()"));
        assertTrue(s.contains("count = binding.capacity()-first"));
        assertTrue(s.contains("for (int b=first;b<binding.capacity();b++)"));
        assertTrue(s.contains("getContentsUuid().filter(binding.bagId()::equals)"));
    }
    @Test
    void senderEnumeratesActualMenuIdsAndClientValidatesEntireBatchBeforeApplying() throws Exception {
        String sender = source("StorageNetwork");
        assertTrue(sender.contains("for(int i=0;i<menu.slots.size();i++)"));
        assertTrue(sender.contains("slots.add(new Count(i,identity,item.getCount()))"));
        String client = source("StorageClientNetwork");
        int validate = client.indexOf("StorageTransfers.bagIndex(menu,mc.player,entry.slot())");
        int apply = client.indexOf("menu.slots.get(entry.slot()).set(item)");
        assertTrue(validate >= 0 && validate < apply);
        assertTrue(client.contains("b<0 || b>=access.get().capacity()"));
        assertTrue(client.contains("entry.quantity()>access.get().limit(b,entry.identity())"));
        assertTrue(client.contains("packet.binding().equals(StorageTransfers.binding(menu))"));
    }
}
