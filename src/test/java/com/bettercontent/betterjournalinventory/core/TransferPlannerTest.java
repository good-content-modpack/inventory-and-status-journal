package com.bettercontent.betterjournalinventory.core;

import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

class TransferPlannerTest {
    /** 0-25 container, 26-34 hotbar, 35-61 main, 62-87 bag, 88 upgrade. */
    private static SurfacePlan plan() {
        List<SlotRef> slots = new ArrayList<>();
        for (int i = 0; i < 26; i++) slots.add(SlotRef.container(i));
        for (int i = 0; i < 9; i++) slots.add(SlotRef.player(i, 26 + i));
        for (int i = 9; i < 36; i++) slots.add(SlotRef.player(i, 35 + (i - 9)));
        for (int i = 0; i < 26; i++) slots.add(SlotRef.of(JournalRole.BAG, 62 + i));
        slots.add(SlotRef.of(JournalRole.UPGRADE, 88));
        return SurfacePlanner.plan("MysteryMenu", false, slots);
    }

    @Test
    void containerSourceGoesHotbarThenBag() {
        List<Integer> destinations = TransferPlanner.destinations(plan(), 3);
        assertEquals(List.of(26, 27, 28), destinations.subList(0, 3));
        assertEquals(JournalRole.BAG, plan().role(destinations.get(9)));
    }

    @Test
    void bagSourceGoesContainerThenHotbar() {
        List<Integer> destinations = TransferPlanner.destinations(plan(), 70);
        assertEquals(JournalRole.CONTAINER, plan().role(destinations.get(0)));
        assertEquals(JournalRole.HOTBAR, plan().role(destinations.get(destinations.size() - 1)));
    }

    @Test
    void hotbarSourceGoesBagThenContainer() {
        List<Integer> destinations = TransferPlanner.destinations(plan(), 27);
        assertEquals(JournalRole.BAG, plan().role(destinations.get(0)));
        assertEquals(JournalRole.CONTAINER, plan().role(destinations.get(destinations.size() - 1)));
    }

    @Test
    void mainGridIsNeverADestination() {
        for (int source : new int[]{3, 27, 70}) {
            for (int destination : TransferPlanner.destinations(plan(), source)) {
                assertNotMain(plan().role(destination));
            }
        }
    }

    private static void assertNotMain(JournalRole role) {
        assertFalse(role == JournalRole.MAIN, "main grid leaked into destinations");
    }

    @Test
    void upgradeAndInertSourcesDelegateToHost() {
        assertTrue(TransferPlanner.delegatesToHost(plan(), 88));
        assertTrue(TransferPlanner.delegatesToHost(plan(), 40));
        assertNull(TransferPlanner.destinations(plan(), 88));
    }

    @Test
    void sourceNeverTargetsItself() {
        for (int source : new int[]{3, 27, 70}) {
            assertFalse(TransferPlanner.destinations(plan(), source).contains(source));
        }
    }

    @Test
    void destinationsAreOrderedByMenuIndexInsideEachRegion() {
        List<Integer> destinations = TransferPlanner.destinations(plan(), 3);
        List<Integer> bag = destinations.stream().filter(d -> plan().role(d) == JournalRole.BAG).toList();
        for (int i = 1; i < bag.size(); i++) assertTrue(bag.get(i - 1) < bag.get(i));
    }
}
