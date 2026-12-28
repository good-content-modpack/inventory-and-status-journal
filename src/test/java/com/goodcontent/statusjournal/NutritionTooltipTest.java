package com.goodcontent.statusjournal;

import org.junit.jupiter.api.Test;
import java.nio.file.Files;
import java.nio.file.Path;
import static org.junit.jupiter.api.Assertions.*;

/** Source contract: guide rows are variable-length and include non-threshold entries. */
class NutritionTooltipTest {
    @Test void tooltipMatchesThresholdRatherThanAssumingFourGuideRows() throws Exception {
        String source = Files.readString(Path.of("src/main/java/com/goodcontent/statusjournal/JournalClient.java"));
        String tooltip = source.substring(source.indexOf("private static void renderNutritionTooltip"), source.indexOf("static boolean scrollNutrition"));
        assertFalse(tooltip.contains(".get(i)"));
        assertTrue(tooltip.contains("DietBenefits.current(aspect, state)"));
        assertTrue(tooltip.contains("NutritionMarkerTooltip.forTier(threshold, DietBenefits.guide(aspect, state)"));
        assertFalse(tooltip.substring(0, tooltip.indexOf("Component.literal(effect)")).contains("DietBenefits.current("));
    }

    @Test void minimumWidthUsesSeparatePaintedMarkerBoundsAndRealGuideEntries() {
        int width = 39, barX = 100, barY = 44;
        var first = RecordGeometry.nutritionMarker(barX, barY, width, .2f);
        var second = RecordGeometry.nutritionMarker(barX, barY, width, .4f);
        assertTrue(first.contains(108, 44));
        assertTrue(second.contains(116, 44));
        assertFalse(first.contains(112, 44));
        assertFalse(second.contains(112, 44));
        assertFalse(first.contains(108, 40));
        assertFalse(first.contains(108, 51));
        record Tier(float at, String effect) {}
        var guide = java.util.List.of(new Tier(.4f, "Forty benefit"), new Tier(.2f, "Current benefit"));
        assertEquals("Forty benefit", NutritionMarkerTooltip.forTier(.4f, guide, Tier::at, Tier::effect));
        assertEquals("No effect listed for this tier", NutritionMarkerTooltip.forTier(.8f, guide, Tier::at, Tier::effect));
    }

    @Test void attributeRowsHitTheSameLabelAndPointsGeometryAfterScroll() {
        for (boolean narrow : new boolean[]{true, false}) {
            var layout = new RecordGeometry(narrow, 8, false);
            var row = layout.statBox(12, 8, narrow ? 88 : 240, 3);
            int scroll = 41;
            int pointerY = row.y() + 3 - scroll;
            assertTrue(row.contains(row.x() + 9, pointerY + scroll));
            assertTrue(row.contains(row.right() - 10, pointerY + scroll));
            assertFalse(row.contains(row.right(), pointerY + scroll));
            assertFalse(row.contains(row.x(), row.y() + row.height()));
        }
    }
}
