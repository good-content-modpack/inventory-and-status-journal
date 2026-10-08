package com.bettercontent.betterjournalinventory.core;

import com.bettercontent.betterjournalinventory.StorageBinding;
import org.junit.jupiter.api.Test;
import java.util.UUID;
import java.nio.file.Files;
import java.nio.file.Path;
import static org.junit.jupiter.api.Assertions.*;

class StorageBindingTest {
    @Test void fullNativeRangesPreserveStableHotbarAndShiftOnlyMenuLocalEquipment() {
        for(int capacity:new int[]{0,27,72,81,108,120,144,216,432}) {
            var b=new StorageBinding(1,capacity==0?null:UUID.randomUUID(),7,capacity);
            assertEquals(14,b.bagStart());assertEquals(14+capacity,b.armorStart());
            assertEquals(b.armorStart()+4,b.offhandSlot());assertEquals(b.offhandSlot()+1,b.curiosStart());
            assertEquals(b.curiosStart()+24,b.menuSize());
        }
    }
    @Test void descriptorRejectsInvalidSchemaAndCapacity() {
        assertThrows(IllegalArgumentException.class,()->new StorageBinding(2,null,0,0));
        assertThrows(IllegalArgumentException.class,()->new StorageBinding(1,null,0,27));
        assertThrows(IllegalArgumentException.class,()->new StorageBinding(1,UUID.randomUUID(),-1,27));
        assertThrows(IllegalArgumentException.class,()->new StorageBinding(1,UUID.randomUUID(),0,-1));
    }
    @Test void descriptorAndIntegerCountsAreNotClientAuthoredItemActions() throws Exception {
        String net=Files.readString(Path.of("src/main/java/com/bettercontent/betterjournalinventory/StorageNetwork.java"));
        assertTrue(net.contains("p.binding.equals(PortableStorageAccess.binding(player))"));
        assertTrue(net.contains("b.writeVarInt(c.quantity)"));
        assertTrue(net.contains("READY.get(menu)"));
        String client=Files.readString(Path.of("src/main/java/com/bettercontent/betterjournalinventory/StorageClientNetwork.java"));
        assertTrue(client.contains("menu.getStateId()!=packet.state()"));
        assertTrue(client.contains("ItemStack.isSameItemSameTags(current,entry.identity())"));
        assertTrue(client.contains("entry.quantity()>access.get().limit"));
    }
}
