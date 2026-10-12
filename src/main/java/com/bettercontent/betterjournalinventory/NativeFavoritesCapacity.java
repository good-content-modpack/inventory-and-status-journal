package com.bettercontent.betterjournalinventory;

/** Native ScreenSpace capacity, not stack count: an empty Favorites list still reserves its grid. */
final class NativeFavoritesCapacity {
    private NativeFavoritesCapacity() {}
    static boolean concurrentFits(int indexCapacity, boolean favoriteCapacity) {
        return indexCapacity > 0 && favoriteCapacity;
    }
}
