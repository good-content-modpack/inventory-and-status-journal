package com.goodcontent.statusjournal;

import java.util.function.Function;
import java.util.function.ToDoubleFunction;

final class NutritionMarkerTooltip {
    private NutritionMarkerTooltip() {}

    static <T> String forTier(float threshold, Iterable<T> guide,
            ToDoubleFunction<T> value, Function<T, String> effect) {
        for (T tier : guide) {
            if (Float.compare((float) value.applyAsDouble(tier), threshold) == 0) return effect.apply(tier);
        }
        return "No effect listed for this tier";
    }
}
