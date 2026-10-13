package com.bettercontent.betterjournalinventory;

import org.junit.jupiter.api.Test;
import java.nio.file.Files;
import java.nio.file.Path;
import static org.junit.jupiter.api.Assertions.*;

/** Presentation arithmetic/source boundaries, not native XP synchronization or visual acceptance. */
class RecordExperienceTest {
    @Test void gainSpendAndZeroAreReadOnlyCurrentProgressNotPeak() {
        assertEquals(0, RecordGeometry.xpFill(100, 0));
        assertEquals(25, RecordGeometry.xpFill(100, .25f));
        assertEquals(75, RecordGeometry.xpFill(100, .75f));
        assertEquals(10, RecordGeometry.xpFill(100, .10f));
        assertEquals(0, RecordGeometry.xpFill(100, Float.NaN));
        assertEquals(100, RecordGeometry.xpFill(100, 2));
        assertEquals(0, RecordGeometry.xpFill(100, -1));
    }
    @Test void bothLayoutsDeriveScrollBodyAndNutritionFromTheSameShift() {
        for (boolean narrow : new boolean[]{false, true}) {
            int nutrition = RecordGeometry.nutritionTop(narrow);
            int rowHeight = narrow ? 34 : 20;
            int model = RecordGeometry.modelTop(narrow, 8, rowHeight);
            assertEquals(nutrition + 8 * rowHeight + 8, model);
            assertEquals(model + 102, RecordGeometry.contentHeight(narrow, 8, rowHeight));
            assertTrue(RecordGeometry.afterHeader(narrow ? 256 : 141) + 18 < nutrition);
            assertTrue(RecordGeometry.PEAK_TOP + 10 < RecordGeometry.afterHeader(63));
            assertTrue(model + 63 + 18 < RecordGeometry.contentHeight(narrow, 8, rowHeight));
        }
    }
    @Test void bothDrawPathsReadNativePlayerWithoutPacketsOrBackpackOwnership() throws Exception {
        String source = Files.readString(Path.of("src/main/java/com/bettercontent/betterjournalinventory/JournalClient.java"));
        String xp = source.substring(source.indexOf("private static void renderExperience"), source.indexOf("private static void renderAttributeLabels"));
        assertTrue(xp.contains("player.experienceLevel"));
        assertTrue(xp.contains("player.experienceProgress"));
        assertFalse(xp.contains("sendToServer"));
        assertFalse(xp.contains("ClientCache"));
        assertEquals(2, source.split("renderExperience\\(g, mc, l\\);", -1).length - 1);
        assertTrue(source.contains("\"Attribute points\""));
        assertTrue(source.contains("\"Life peak\""));
        assertFalse(source.contains(" / Pk "));
        assertTrue(source.contains("s instanceof InventoryScreen"));
        assertTrue(source.contains("top.theillusivec4.curios.client.gui.CuriosScreen"));
        assertFalse(source.contains("BackpackScreen"));
        assertTrue(source.contains("RecordGeometry.nutritionTop(l.narrow())"));
        assertTrue(source.contains("by=l.y()+RecordGeometry.afterHeader(62)"));
    }
}
