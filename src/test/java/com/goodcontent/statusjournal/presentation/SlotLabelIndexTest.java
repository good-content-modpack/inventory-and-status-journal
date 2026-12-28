package com.goodcontent.statusjournal.presentation;

import org.joml.Matrix4f;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

final class SlotLabelIndexTest {
    @Test void translatedScaledCountIsInsideItsNativeSlotButNearbyHeadingIsNot() {
        var slots = new SlotLabelIndex();
        slots.add(48, 16);
        var pose = new Matrix4f().translation(120, 80, 0).scale(.5f);
        var count = SlotLabelIndex.screenPosition(pose, 100, 52);
        assertEquals(170f, count.x());
        assertEquals(106f, count.y());
        assertTrue(slots.contains(count.x() - 120, count.y() - 80));
        var heading = SlotLabelIndex.screenPosition(pose, 100, 8);
        assertFalse(slots.contains(heading.x() - 120, heading.y() - 80));
    }

    @Test void largeGridUsesOnlyNearbyBucketsAndPreservesExactEdges() {
        var slots = new SlotLabelIndex();
        for (int y = -191; y < 1805; y += 18) {
            for (int x = -191; x < 1805; x += 18) slots.add(x, y);
        }
        assertTrue(slots.contains(-191, -191));
        assertFalse(slots.contains(-191.25f, -191));
        assertTrue(slots.contains(1000.5f, 1000.5f));
        assertTrue(slots.candidateCount(1000.5f, 1000.5f) <= 4);
        assertEquals(0, slots.candidateCount(10_000, 10_000));
    }
}
