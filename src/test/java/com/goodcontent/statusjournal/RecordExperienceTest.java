package com.goodcontent.statusjournal;

import org.junit.jupiter.api.Test;
import java.nio.file.Files;
import java.nio.file.Path;
import static org.junit.jupiter.api.Assertions.*;

/** Presentation arithmetic/source boundaries, not native XP synchronization or visual acceptance. */
class RecordExperienceTest {
    @Test void reviewDataUsesPinnedCuriosNativeLoaderDirectories() throws Exception {
        Path resources = Path.of("src/journalReview/resources");
        try (var nativeJar = new java.util.zip.ZipFile(System.getProperty("journal.curios.native"))) {
            for (String kind : new String[]{"slots", "entities"}) {
                String type = kind.equals("slots") ? "CuriosSlotManager" : "CuriosEntityManager";
                var entry = nativeJar.getEntry("top/theillusivec4/curios/common/data/" + type + ".class");
                try (var input = nativeJar.getInputStream(entry)) {
                    assertTrue(new String(input.readAllBytes(), java.nio.charset.StandardCharsets.ISO_8859_1).contains("curios/" + kind));
                }
                String name = kind.equals("slots") ? "better_backpack" : "player";
                assertTrue(Files.isRegularFile(resources.resolve("data/curios/curios/" + kind + "/" + name + ".json")));
            }
        }
        assertTrue(Files.readString(resources.resolve("pack.mcmeta")).contains("\"pack_format\":15"));
        // Native Sophisticated Curios discovery queries item-slot metadata, not equip-event results.
        String tags = Files.readString(resources.resolve("data/curios/tags/items/better_backpack.json"));
        for (String tier : new String[]{"backpack", "copper_backpack", "iron_backpack", "gold_backpack", "diamond_backpack", "netherite_backpack"})
            assertTrue(tags.contains("\"sophisticatedbackpacks:" + tier + "\""));
    }
    @Test void gainSpendAndZeroAreReadOnlyCurrentProgressNotPeak() {
        assertEquals(0, RecordGeometry.xpFill(100, 0));
        assertEquals(25, RecordGeometry.xpFill(100, .25f));
        assertEquals(75, RecordGeometry.xpFill(100, .75f));
        assertEquals(10, RecordGeometry.xpFill(100, .10f));
        assertEquals(0, RecordGeometry.xpFill(100, Float.NaN));
        assertEquals(100, RecordGeometry.xpFill(100, 2));
        assertEquals(0, RecordGeometry.xpFill(100, -1));
    }
    @Test void referenceWideBudgetReservesTheXpHeaderAndKeepsMendVisible() {
        var wide = new RecordGeometry(false, 8, true);
        assertEquals(20, wide.rowHeight());
        assertTrue(wide.mendTop() + 18 < 464 - 3);
        for (boolean narrow : new boolean[]{false,true}) {
            var healthy = new RecordGeometry(narrow,5,false);
            assertTrue(healthy.contentHeight(5) <= (narrow ? 344 : 524), "1080p shows all five meters without scrolling");
        }
    }
    @Test void bothLayoutsFlowFromActualAttributesThroughHealthAndNutrition() {
        for (boolean narrow : new boolean[]{false, true}) {
            for (int defs = 0; defs <= 8; defs++) {
                var r = new RecordGeometry(narrow,defs,true);
                assertEquals(r.nutritionTop() + 8*r.rowHeight() + 8,r.contentHeight(8));
                assertTrue(RecordGeometry.PEAK_TOP + 10 < r.statY(0));
                assertTrue(r.statY(Math.max(0,defs-1)) + 12 < r.stanceTop());
                assertTrue(r.stanceTop() + 18 < r.bodyTop());
                assertTrue(r.mendTop() + 18 < r.nutritionHeading());
                assertTrue(r.nutritionHeading() + 10 < r.nutritionTop());
            }
        }
    }
    @Test void bothDrawPathsReadNativePlayerWithoutPacketsOrBackpackOwnership() throws Exception {
        String source = Files.readString(Path.of("src/main/java/com/goodcontent/statusjournal/JournalClient.java"));
        String xp = source.substring(source.indexOf("private static void renderExperience"), source.indexOf("private static void renderAttributeLabels"));
        assertTrue(xp.contains("player.experienceLevel"));
        assertTrue(xp.contains("player.experienceProgress"));
        assertFalse(xp.contains("sendToServer"));
        assertFalse(xp.contains("ClientCache"));
        assertEquals(1, source.split("renderExperience\\(g, mc, l\\);", -1).length - 1);
        assertTrue(source.contains("\"Attribute points\""));
        assertTrue(source.contains("\"Life peak\""));
        assertFalse(source.contains(" / Pk "));
        assertTrue(source.contains("s instanceof InventoryScreen"));
        assertTrue(source.contains("top.theillusivec4.curios.client.gui.CuriosScreen"));
        assertFalse(source.contains("BackpackScreen"));
        assertTrue(source.contains("record.nutritionTop() + index * rowHeight - recordScroll"));
        String row = "var row = record.statBox(l.contentX(), l.y(), l.innerWidth(), i);";
        assertTrue(source.contains(row + "\n            if (row.contains(e.getMouseX(), y)) { allocate(defs.get(i)); return; }"));
        assertTrue(source.contains(row + "\n            int x = row.x(), y = row.y();"));
        assertTrue(Files.readString(Path.of("src/main/java/com/goodcontent/statusjournal/RecordGeometry.java"))
                .contains("y + statY(index), column, STAT_ROW - 1"));
    }
}
