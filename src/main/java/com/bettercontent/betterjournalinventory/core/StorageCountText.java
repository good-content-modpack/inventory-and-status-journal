package com.bettercontent.betterjournalinventory.core;

/** Locale-independent display only. Truncates, never rounds an abbreviated quantity upward. */
public final class StorageCountText {
    private StorageCountText() {}

    public static String format(int count) {
        requirePositive(count);
        if (count < 1000) return Integer.toString(count);
        long unit = count >= 1_000_000_000 ? 1_000_000_000L : count >= 1_000_000 ? 1_000_000L : 1000L;
        String suffix = unit == 1_000_000_000L ? "b" : unit == 1_000_000L ? "m" : "k";
        long whole = count / unit;
        long tenth = ((count % unit) * 10L) / unit;
        return whole + (whole < 10 && tenth > 0 ? "." + tenth : "") + suffix;
    }

    /** Three ASCII characters at most, for narrow native alias cells/custom font metrics. */
    public static String scientific(int count) {
        requirePositive(count);
        int exponent = 0, leading = count;
        while (leading >= 10) { leading /= 10; exponent++; }
        return exponent == 0 ? Integer.toString(count) : leading + "e" + exponent;
    }

    private static void requirePositive(int count) {
        if (count <= 0) throw new IllegalArgumentException("stored count must be positive");
    }
}
