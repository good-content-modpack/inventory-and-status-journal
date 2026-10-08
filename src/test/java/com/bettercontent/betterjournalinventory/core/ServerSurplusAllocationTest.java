package com.bettercontent.betterjournalinventory.core;

import org.junit.jupiter.api.Test;
import java.nio.file.Files;
import java.nio.file.Path;
import static org.junit.jupiter.api.Assertions.*;

/** Source ownership/protocol guards. Native late-Curios and wire execution remain real fixture gates. */
class ServerSurplusAllocationTest {
    private static String source(String name) throws Exception {
        return Files.readString(Path.of("src/main/java/com/bettercontent/betterjournalinventory/" + name + ".java"));
    }
    @Test
    void allocationCarriesAllAuthoritativeIndicesAndExplicitSameBagIdentityChoice() throws Exception {
        String installer=source("SurplusInstaller"), network=source("StorageNetwork");
        assertTrue(installer.contains("record Allocation(int start, int first, int count, boolean nativeOwnBag)"));
        assertTrue(installer.contains("(long)first+count != binding.capacity()"));
        assertTrue(installer.contains("(long)start+count > Integer.MAX_VALUE"));
        assertTrue(installer.contains("first != binding.capacity() || count != 0 || binding.bagId()==null"));
        assertTrue(network.contains("SurplusInstaller.Allocation allocation"));
        assertTrue(network.contains("b.writeVarInt(p.allocation.start())"));
        assertTrue(network.contains("b.writeVarInt(p.allocation.first())"));
        assertTrue(network.contains("b.writeVarInt(p.allocation.count())"));
        assertTrue(network.contains("b.writeBoolean(p.allocation.nativeOwnBag())"));
        assertTrue(network.contains("new SurplusInstaller.Allocation(b.readVarInt(),b.readVarInt(),b.readVarInt(),b.readBoolean())"));
        assertTrue(network.contains("SurplusInstaller.allocation(menu,player,binding)"));
        assertTrue(network.contains("binding.toString()+\"|\"+allocation"), "fingerprint covers allocation changes");
        // At capacity 27 both roles have first=27/count=0; readiness must use the explicit server flag.
        assertTrue(installer.contains("if(!allocation.nativeOwnBag()) return true"));
        assertTrue(installer.contains("throw new IllegalArgumentException(\"allocation is server authored\")"));
    }
    @Test
    void clientAppendsOnlyServerRangeAfterExactBaseSlotAndHostValidation() throws Exception {
        String installer=source("SurplusInstaller"), client=source("StorageClientNetwork");
        String install=installer.substring(installer.indexOf("public static boolean installClient"),installer.indexOf("private static void append"));
        assertTrue(install.contains("shapeMatches(menu,player,binding,allocation,installed)"));
        assertTrue(install.contains("nativeBindingReady(menu,player,binding,allocation)"));
        assertTrue(install.contains("append(menu,player,binding,allocation.first(),allocation.start(),allocation.count())"));
        assertFalse(install.contains("window =="));
        assertFalse(install.contains("getContentsUuid"), "local UUID is only readiness validation, never an allocation decision");
        assertTrue(installer.contains("(long)allocation.start()+(installed ? allocation.count() : 0) != menu.slots.size()"));
        assertTrue(installer.contains("slot.index>=allocation.start() || menu.slots.get(slot.index)!=slot"));
        assertTrue(installer.contains("indices.size()==binding.capacity()"));
        assertTrue(installer.contains("player.level().isClientSide || menu instanceof JournalMenu"), "legacy guessing installer refuses clients");
        assertTrue(client.contains("SurplusInstaller.installClient(menu,mc.player,packet.binding(),packet.allocation())"));
        assertFalse(client.contains("SurplusInstaller.install(menu,mc.player"));
        assertTrue(client.contains("packet.allocation().equals(SurplusInstaller.Allocation.empty())"));
    }
    @Test
    void sameNativeReadinessNeverRepairsUuidOrContents() throws Exception {
        String installer=source("SurplusInstaller");
        String ready=installer.substring(installer.indexOf("public static boolean nativeBindingReady"),installer.indexOf("public static boolean installClient"));
        assertTrue(ready.contains("if(!allocation.nativeOwnBag()) return true"));
        assertTrue(ready.contains("getContentsUuid().filter(binding.bagId()::equals).isEmpty()"));
        assertTrue(ready.contains("PortableStorageAccess.resolve(player,binding).flatMap(PortableStorageAccess::handler)"));
        assertTrue(ready.contains("h==nativeMenu.getStorageWrapper().getInventoryHandler()"));
        for(String repair:new String[]{"setContentsUuid", "deserializeNBT", "setStackInSlot", "initializeContents", "reloadFrom", "ensureInitialized"})
            assertFalse(installer.contains(repair), repair);
    }
    @Test
    void boundedRetryClosesForeignMenuNormallyAndReportsActualIdentifiers() throws Exception {
        String client=source("StorageClientNetwork");
        assertTrue(client.contains("waiting.merge(packet.menu(),1,Integer::sum)>200"));
        assertTrue(client.contains("previous==null || !previous.binding().equals(packet.binding()) || !previous.allocation().equals(packet.allocation())"));
        assertFalse(client.contains("if(!packet.equals(pending.get"), "configuration-only refresh must not restart timeout");
        assertTrue(client.contains("screen.onClose()"));
        assertTrue(client.contains("else mc.player.closeContainer()"));
        assertTrue(client.contains("PortableBackpack.equipped(mc.player).map(PortableBackpack.Access::id)"));
        assertTrue(client.contains("nativeUUID="));
        assertTrue(client.contains("currentCuriosUUID="));
        assertTrue(client.indexOf("SurplusInstaller.installClient") < client.indexOf("new StorageNetwork.Ready"));
        assertFalse(client.contains("broadcastFullState"));
        assertFalse(client.contains("setContentsUuid"));
    }
}
