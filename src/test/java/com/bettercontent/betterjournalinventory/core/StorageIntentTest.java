package com.bettercontent.betterjournalinventory.core;

import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

class StorageIntentTest {
    private static StorageIntent.Item item(String identity, int count) { return new StorageIntent.Item(identity, count); }

    @Test
    void oversizedBackgroundCountIsNotAnActionDestination() {
        StorageIntent intent = new StorageIntent();
        List<StorageIntent.Item> full = List.of(item("planks", 512), item("stone", 300));
        assertEquals(-1, intent.firstPositive("binding", full));
        intent.begin("binding", full, 20);
        assertEquals(-1, intent.firstPositive("binding", full));
        assertTrue(intent.pending());
        assertEquals(-1, intent.firstPositive("binding", List.of(item("planks", 64), item("stone", 300))));
        assertTrue(intent.pending());
        assertEquals(0, intent.firstPositive("binding", List.of(item("planks", 516), item("stone", 300))));
        assertFalse(intent.pending());
    }

    @Test
    void firstPositiveIdentityDeltaRevealsAndConsumesOnlyOnce() {
        StorageIntent intent = new StorageIntent();
        intent.begin("binding", List.of(item("old/nbt", 128), item("planks", 2), item("", 0)), 20);
        assertEquals(0, intent.firstPositive("binding", List.of(item("different/nbt", 1), item("planks", 3), item("stone", 1))));
        assertEquals(-1, intent.firstPositive("binding", List.of(item("different/nbt", 1), item("planks", 3), item("stone", 1))));
    }

    @Test
    void bindingCapacityChangeAndTimeoutCannotRevealUnrelatedUpdates() {
        StorageIntent intent = new StorageIntent();
        intent.begin("binding1", List.of(item("planks", 60)), 2);
        assertEquals(-1, intent.firstPositive("binding2", List.of(item("planks", 64))));
        assertFalse(intent.pending());
        intent.begin("binding2", List.of(item("planks", 60)), 2);
        assertEquals(-1, intent.firstPositive("binding2", List.of(item("planks", 64), item("stone", 1))));
        assertFalse(intent.pending());
        intent.begin("binding2", List.of(item("planks", 60)), 2);
        intent.tick(); assertTrue(intent.pending());
        intent.tick(); assertFalse(intent.pending());
        assertEquals(-1, intent.firstPositive("binding2", List.of(item("planks", 64))));
    }

    @Test
    void journalRevealReachesOffpageDestinationWhilePassiveTicksKeepPage() {
        StorageIntent intent = new StorageIntent();
        StoragePages pages = new StoragePages();
        pages.configure("binding", 180, 76);
        var before = new java.util.ArrayList<StorageIntent.Item>(java.util.Collections.nCopies(180, item("", 0)));
        var after = new java.util.ArrayList<>(before);
        before.set(140, item("planks", 512));
        after.set(140, item("planks", 516));
        intent.begin("binding", before, 20);
        assertEquals(0, pages.page());
        int destination = intent.firstPositive("binding", after);
        assertEquals(140, destination);
        assertTrue(pages.reveal(destination));
        assertTrue(pages.visible(destination));
        int page = pages.page();
        assertEquals(-1, intent.firstPositive("binding", after));
        pages.configure("binding", 180, 76);
        assertEquals(page, pages.page());
    }
}
