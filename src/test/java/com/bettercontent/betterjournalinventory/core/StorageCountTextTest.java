package com.bettercontent.betterjournalinventory.core;

import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.util.Locale;

import static org.junit.jupiter.api.Assertions.*;

class StorageCountTextTest {
    @Test
    void formatsNativeAndExtremeCountsWithoutRoundingUp() {
        assertEquals("1", StorageCountText.format(1));
        assertEquals("128", StorageCountText.format(128));
        assertEquals("256", StorageCountText.format(256));
        assertEquals("999", StorageCountText.format(999));
        assertEquals("1k", StorageCountText.format(1000));
        assertEquals("1k", StorageCountText.format(1024));
        assertEquals("1.9k", StorageCountText.format(1999));
        assertEquals("10k", StorageCountText.format(10_000));
        assertEquals("999k", StorageCountText.format(999_999));
        assertEquals("1m", StorageCountText.format(1_000_000));
        assertEquals("999m", StorageCountText.format(999_999_999));
        assertEquals("1b", StorageCountText.format(1_000_000_000));
        assertEquals("2.1b", StorageCountText.format(Integer.MAX_VALUE));
    }

    @Test
    void everySampleIsPositiveAndNeverClaimsMoreThanStored() {
        for (int count : new int[]{1, 9, 10, 99, 100, 128, 256, 999, 1000, 1024, 1099, 1100, 1999,
            9999, 10_000, 10_999, 99_999, 100_000, 999_999, 1_000_000, 1_099_999, 1_999_999,
            9_999_999, 10_000_000, 999_999_999, 1_000_000_000, Integer.MAX_VALUE}) {
            String compact = StorageCountText.format(count);
            assertTrue(compact.matches("[0-9]+([.][0-9])?[kmb]?"));
            assertTrue(compact.length() <= 4);
            BigDecimal represented = represented(compact);
            assertTrue(represented.signum() > 0);
            assertTrue(represented.compareTo(BigDecimal.valueOf(count)) <= 0);
            String scientific = StorageCountText.scientific(count);
            assertTrue(scientific.length() <= 3);
            BigDecimal narrow = new BigDecimal(scientific);
            assertTrue(narrow.signum() > 0);
            assertTrue(narrow.compareTo(BigDecimal.valueOf(count)) <= 0);
        }
    }

    @Test
    void scientificFallbackFitsThreeCharactersWithoutFalseSuffixMagnitude() {
        assertEquals("1e2", StorageCountText.scientific(128));
        assertEquals("9e5", StorageCountText.scientific(999_999));
        assertEquals("2e9", StorageCountText.scientific(Integer.MAX_VALUE));
    }

    @Test
    void decimalSeparatorAndDigitsAreLocaleIndependent() {
        Locale original = Locale.getDefault();
        try {
            for (Locale locale : new Locale[]{Locale.FRANCE, Locale.GERMANY, Locale.forLanguageTag("ar-EG")}) {
                Locale.setDefault(locale);
                assertEquals("2.1b", StorageCountText.format(Integer.MAX_VALUE));
                assertEquals("1.9k", StorageCountText.format(1999));
                assertEquals("128", StorageCountText.format(128));
                assertEquals("2e9", StorageCountText.scientific(Integer.MAX_VALUE));
            }
        } finally { Locale.setDefault(original); }
    }

    @Test
    void emptyOrInvalidCountsAreNotInventedPositiveLabels() {
        for (int count : new int[]{0, -1, Integer.MIN_VALUE}) {
            assertThrows(IllegalArgumentException.class, () -> StorageCountText.format(count));
            assertThrows(IllegalArgumentException.class, () -> StorageCountText.scientific(count));
        }
    }

    private static BigDecimal represented(String text) {
        char suffix = text.charAt(text.length() - 1);
        long unit = suffix == 'k' ? 1000 : suffix == 'm' ? 1_000_000 : suffix == 'b' ? 1_000_000_000 : 1;
        return new BigDecimal(unit == 1 ? text : text.substring(0, text.length() - 1)).multiply(BigDecimal.valueOf(unit));
    }
}
