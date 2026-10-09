package com.bettercontent.betterjournalinventory;

/** Synchronous native GUI restoration is not explicit crafting selection. No saved state. */
public final class NativeSavedTabVisibility {
    private static final ThreadLocal<Boolean> RESTORING = ThreadLocal.withInitial(() -> false);
    private NativeSavedTabVisibility() {}
    public static boolean isRestoring() { return RESTORING.get(); }
    public static boolean enter() {
        boolean previous = RESTORING.get();
        RESTORING.set(true);
        return previous;
    }
    public static void exit(boolean previous) {
        if (previous) RESTORING.set(true); else RESTORING.remove();
    }
}
