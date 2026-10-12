package com.bettercontent.betterjournalinventory;

import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class NativeFavoritesCapacityTest {
    @Test void indexAndFavoritesBothNeedNativeGridCapacity() {
        assertTrue(NativeFavoritesCapacity.concurrentFits(1, true));
        assertTrue(NativeFavoritesCapacity.concurrentFits(100, true));
        assertFalse(NativeFavoritesCapacity.concurrentFits(0, true));
        assertFalse(NativeFavoritesCapacity.concurrentFits(100, false));
    }
}
