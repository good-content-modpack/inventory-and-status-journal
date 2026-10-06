package com.bettercontent.betterjournalinventory.core;

import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class SurplusRulesTest {
    @Test
    void destinationsPutHotbarFirstThenWindow() {
        List<Integer> targets = SurplusRules.destinations(List.of(50, 51, 52), List.of(30, 31));
        assertEquals(List.of(50, 51, 52, 30, 31), targets);
    }

    @Test
    void surplusBoundsAreExact() {
        assertTrue(SurplusRules.isSurplus(40, 40, 45));
        assertTrue(SurplusRules.isSurplus(84, 40, 45));
        assertFalse(SurplusRules.isSurplus(85, 40, 45));
        assertFalse(SurplusRules.isSurplus(39, 40, 45));
        assertFalse(SurplusRules.isSurplus(40, -1, 45));
    }

    @Test
    void destinationsStayOrderedAndUnique() {
        List<Integer> targets = SurplusRules.destinations(List.of(1, 2), List.of(3));
        assertEquals(3, targets.size());
        for (int i = 1; i < targets.size(); i++) assertTrue(targets.get(i - 1) < targets.get(i));
    }
}
