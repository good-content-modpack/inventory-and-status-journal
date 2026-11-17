package com.bettercontent.betterjournalinventory.presentation;

import org.junit.jupiter.api.Test;
import java.nio.file.*;
import java.security.MessageDigest;
import java.util.*;
import java.util.regex.Pattern;
import static org.junit.jupiter.api.Assertions.*;

/** Pins original archived panel methods, not a redesigned replacement panel. */
class OriginalJournalPanelsTest {
    private static final Path MAIN=Path.of("src/main/java/com/bettercontent/betterjournalinventory");
    private static String source(String name) throws Exception { return Files.readString(MAIN.resolve(name+".java")); }
    private static String methodHash(String source,String name) throws Exception {
        var match=Pattern.compile("private static [^\\n]+\\b"+name+"\\(").matcher(source);
        assertTrue(match.find(),name);
        int start=source.indexOf('{',match.start()), end=start+1, depth=1;
        while(depth>0){char c=source.charAt(end++);if(c=='{')depth++;else if(c=='}')depth--;}
        // The approved XP header moves these two panels without redesigning their content.
        String body=source.substring(start,end)
            .replace("RecordGeometry.afterHeader(63)", "63")
            .replace("RecordGeometry.nutritionTop(false)", "190")
            .replaceAll("//[^\\n]*", "").replaceAll("\\s+", "");
        return HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256").digest(body.getBytes(java.nio.charset.StandardCharsets.UTF_8)));
    }
    @Test void originalRecordAndEmiMethodsPreserved() throws Exception {
        String client=source("JournalClient");
        // Archived panel hashes except nutrition, now intentionally derived from Diet's synced suite; whitespace/comments excluded.
        var original=Map.of(
            "renderStats","02d15cff22b47c5ba9b374cd6a49eb0606be246be201c60dfffad4b7c4072d2e",
            "readableBadgeColor","b2f069619daf9d081e215f62209142398feeff27d70b68b0f7d90392cc716c5e",
            // Approved palette change: nutrition bar background now uses JournalPalette.BACKGROUND.
            "renderNutrition","df922fc53f050205aa3616333d316d350ee81ce3f87fa936f3b96a9c17f69a10",
            "nutritionThresholds","8cf2d32635335414c285740b11e3c45ce40ddca7bb3e8268247559f3b96b0565",
            "allocate","937a467f3bf0bb7a56386a4db4f6ba617ccc5e5d8ccb34f75fba74781c3f3117",
            "journalEmiButton","95ce86acad3640dc8dcecd82e43a5af50e8500765760a6341b5ac21eb38e84fe",
            "renderEmiNavigation","ea1e28b0c18cff378177b6d7760cb65c909bee5a6df43ea50380ba7b02daa497");
        for(var entry:original.entrySet())assertEquals(entry.getValue(),methodHash(client,entry.getKey()),entry.getKey());
        // Body feedback is intentionally shared with Door; unrelated archived panels remain pinned.
        assertTrue(client.contains("MendUi.progress(g, mc.font, body, x, y + 14, width)"));
    }
    @Test void nativeSlotsAndPlayerModelAreNotTouched() throws Exception {
        String client=source("JournalClient"), bounds=source("EmiJournalBounds");
        assertFalse(client.contains("renderEntityInInventory"));
        for(String token:List.of("JournalInventoryScreen","JournalMenu","JournalPacking","StorageIntent","getMenu().slots","slot.x =","slot.y =")) {
            assertFalse(client.contains(token),token);assertFalse(bounds.contains(token),token);
        }
        assertFalse(client.contains("NativeCombinedInventory"));
        assertTrue(client.contains("s instanceof InventoryScreen"));
        assertTrue(client.contains("top.theillusivec4.curios.client.gui.CuriosScreen"));
        assertTrue(client.contains("getRecipeBookComponent().isVisible()"));
    }
    @Test void originalIndexFavoritesAndTemporaryConfigRestorationRemain() throws Exception {
        String client=source("JournalClient"),bounds=source("EmiJournalBounds");
        for(String token:List.of("INDEX / EMI","FAVORITES","STATS","PLAN","mendAction","STANCES","HEALTH","NUTRITION"))assertTrue(client.contains(token),token);
        assertTrue(bounds.contains("SidebarType.INDEX"));assertTrue(bounds.contains("SidebarType.FAVORITES"));
        assertTrue(bounds.contains("EmiConfig.rightSidebarMargins = original"));
        assertTrue(bounds.contains("search.setBordered(originalSearchBordered)"));
        assertTrue(source("JournalEmiPlugin").contains("if (!JournalClient.owned(candidate) || !JournalClient.showEmi(candidate)) return null"));
        assertFalse(source("JournalEmiPlugin").contains("addRecipeHandler"));
    }
}
