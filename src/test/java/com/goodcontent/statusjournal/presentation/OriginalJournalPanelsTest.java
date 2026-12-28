package com.goodcontent.statusjournal.presentation;

import org.junit.jupiter.api.Test;
import java.nio.file.*;
import java.security.MessageDigest;
import java.util.*;
import java.util.regex.Pattern;
import static org.junit.jupiter.api.Assertions.*;

/** Pins reviewed Record rendering and the untouched native/EMI boundaries. */
class OriginalJournalPanelsTest {
    private static final Path MAIN=Path.of("src/main/java/com/goodcontent/statusjournal");
    private static String source(String name) throws Exception { return Files.readString(MAIN.resolve(name+".java")); }
    private static String methodHash(String source,String name) throws Exception {
        var match=Pattern.compile("private static [^\\n]+\\b"+name+"\\(").matcher(source);
        assertTrue(match.find(),name);
        int start=source.indexOf('{',match.start()), end=start+1, depth=1;
        while(depth>0){char c=source.charAt(end++);if(c=='{')depth++;else if(c=='}')depth--;}
        String body=source.substring(start,end).replaceAll("//[^\\n]*", "").replaceAll("\\s+", "");
        return HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256").digest(body.getBytes(java.nio.charset.StandardCharsets.UTF_8)));
    }
    @Test void originalRecordAndEmiMethodsPreserved() throws Exception {
        String client=source("JournalClient");
        // Stats and nutrition now share responsive geometry; unrelated archived hashes stay pinned.
        var original=Map.of(
            "renderStats","20e0f74e098c0e1311bdba2a09afe089e429114a86c3e5c29bf84703b0e194cb",
            "readableBadgeColor","b2f069619daf9d081e215f62209142398feeff27d70b68b0f7d90392cc716c5e",
            "renderNutrition","4b63ef38219989278214bfbbad770e65d0c74c5041de92247a937113f69bb5d9",
            "nutritionThresholds","8cf2d32635335414c285740b11e3c45ce40ddca7bb3e8268247559f3b96b0565",
            "allocate","937a467f3bf0bb7a56386a4db4f6ba617ccc5e5d8ccb34f75fba74781c3f3117",
            "journalEmiButton","95ce86acad3640dc8dcecd82e43a5af50e8500765760a6341b5ac21eb38e84fe",
            "renderEmiNavigation","ea1e28b0c18cff378177b6d7760cb65c909bee5a6df43ea50380ba7b02daa497");
        // Pin the shared button/packet guard and prove reversing its extraction restores both prior bindings.
        assertEquals("2d02cbd7dc01e6a0ff185d1e62376c70098fc5ac9f4b0cd2f7f66b5931fe8e01",methodHash(client,"canAllocate"));
        assertEquals("8f6eddde24ee3211f5e0e99fcc0ebc4d48fbcdca6c169ecac98bc4ab6b794bcf",methodHash(client,"allocate"));
        String prior = client.replace("if (!canAllocate(def)) return;", "")
            .replace("var basis = stats.getManualBasis();", "if (stats.getUnspent() <= 0 || (def.getMaxPoints() >= 0 && stats.getAllocations().getOrDefault(def.getId(), 0) >= def.getMaxPoints())) return; var basis = stats.getManualBasis();");
        assertEquals("51632d93917c480e4de7acf7419bb81e2282548780f0206d50d44ca1e9f7af99",methodHash(prior,"allocate"));
        String archived = prior.replace("var basis = stats.getManualBasis();", "")
            .replace("if (basis == null) return;", "")
            .replace("new C2SApplyStats(requested, basis, java.util.UUID.randomUUID())", "new C2SApplyStats(requested)");
        for(var entry:original.entrySet())assertEquals(entry.getValue(),methodHash(entry.getKey().equals("allocate") ? archived : client,entry.getKey()),entry.getKey());
        // Body feedback is intentionally shared with Door; unrelated archived panels remain pinned.
        assertTrue(client.contains("MendUi.presentation(body)"));
        assertTrue(client.contains("Math.round(view.progress()*100)"));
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
        assertFalse(client.contains("new Action(\"STATS\""));assertFalse(client.contains("new Action(\"PLAN\""));
        for(String token:List.of("INDEX / EMI","FAVORITES","mendAction","Stance: ","HEALTH","NUTRITION"))assertTrue(client.contains(token),token);
        assertTrue(bounds.contains("SidebarType.INDEX"));assertTrue(bounds.contains("SidebarType.FAVORITES"));
        assertTrue(bounds.contains("EmiConfig.rightSidebarMargins = original"));
        assertTrue(bounds.contains("search.setBordered(originalSearchBordered)"));
        assertTrue(source("JournalEmiPlugin").contains("if (!JournalClient.owned(candidate) || !JournalClient.showEmi(candidate)) return null"));
        assertFalse(source("JournalEmiPlugin").contains("addRecipeHandler"));
    }
}
