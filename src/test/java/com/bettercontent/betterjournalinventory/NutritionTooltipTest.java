package com.bettercontent.betterjournalinventory;

import org.junit.jupiter.api.Test;
import java.nio.file.Files;
import java.nio.file.Path;
import static org.junit.jupiter.api.Assertions.*;

/** Source contract: guide rows are variable-length and include non-threshold entries. */
class NutritionTooltipTest {
    @Test void tooltipMatchesThresholdRatherThanAssumingFourGuideRows() throws Exception {
        String source = Files.readString(Path.of("src/main/java/com/bettercontent/betterjournalinventory/JournalClient.java"));
        String tooltip = source.substring(source.indexOf("private static void renderNutritionTooltip"), source.indexOf("static boolean scrollNutrition"));
        assertFalse(tooltip.contains(".get(i)"));
        assertTrue(tooltip.contains("String effect = DietBenefits.current(aspect, state);"));
        assertTrue(tooltip.contains("for (var tier : DietBenefits.guide(aspect, state))"));
        assertTrue(tooltip.contains("Float.compare(tier.value(), threshold) == 0"));
        assertTrue(tooltip.contains("effect = tier.effect();"));
    }
}
