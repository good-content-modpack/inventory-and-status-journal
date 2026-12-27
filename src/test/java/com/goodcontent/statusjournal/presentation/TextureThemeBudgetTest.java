package com.goodcontent.statusjournal.presentation;

import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class TextureThemeBudgetTest {
    private static final long MIB = 1024 * 1024;
    private static final long SHEET = 256 * 256 * 4;

    @Test void overBudgetSecondSheetDoesNotEvictTheFirstAndReloadClearsAdmission() {
        var budget = new TextureThemeBudget();
        assertTrue(budget.fits(false, 36 * MIB));
        budget.record(false, 36 * MIB);
        for (int frame = 0; frame < 5; frame++) assertFalse(budget.fits(false, 36 * MIB));
        assertTrue(budget.fits(false, 24 * MIB));
        budget.record(false, 24 * MIB);
        assertFalse(budget.fits(false, 1));
        budget.reset();
        assertTrue(budget.fits(false, 36 * MIB));
    }

    @Test void mandatorySheetsFitIndependentOfOptionalLoad() {
        var budget = new TextureThemeBudget();
        budget.record(false, 60 * MIB);
        for (int i = 0; i < 16; i++) budget.record(true, SHEET);
        assertFalse(budget.fits(true, 1));
        assertFalse(budget.fits(false, 1));
        assertFalse(budget.fits(true, Long.MAX_VALUE));
        budget.reset();
        assertTrue(budget.fits(true, 4 * MIB));
        assertTrue(budget.fits(false, 60 * MIB));
    }
}
