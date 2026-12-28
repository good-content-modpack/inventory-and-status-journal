package com.goodcontent.statusjournal;

import org.junit.jupiter.api.Test;
import java.nio.file.Files;
import java.nio.file.Path;
import static org.junit.jupiter.api.Assertions.*;

/** Deterministic presentation contracts, not framebuffer or human-input acceptance. */
class JournalStatusPresentationTest {
    private static final Path MAIN = Path.of("src/main/java/com/goodcontent/statusjournal");
    private static String source(String name) throws Exception { return Files.readString(MAIN.resolve(name + ".java")); }
    @Test void suppliedNonDefaultPenaltiesAreNotRecomputedFromCountsOrTuning() {
        var p = JournalInjuryPenalties.supplied(.137, .31, .47, .213, .427, 9.75);
        assertEquals(.137, p.health());
        assertEquals(.78, p.movement(), 1e-9);
        assertEquals(.213, p.arms()); // already combined arms, not doubled
        assertEquals(.427, p.deathProbability());
        assertEquals(9.75, p.seconds());
        assertEquals(1, JournalInjuryPenalties.supplied(0, .8, .8, 0, 0, 0).movement());
    }
    @Test void injurySummaryAndMendFitAt1080pWithoutPushingMetersOffScreen() {
        for (boolean narrow : new boolean[]{false, true}) {
            var r = new RecordGeometry(narrow,5,true);
            assertTrue(r.mendTop() > r.bodyTop()+13+9);
            assertTrue(r.nutritionHeading() > r.mendTop()+18);
            assertTrue(r.contentHeight(5) > r.nutritionTop()+5*r.rowHeight());
            assertTrue(r.contentHeight(5) <= (narrow ? 344 : 524));
        }
    }
    @Test void rowsCompactOverflowAndUnsupportedGeometryNeverMoveNativeSlots() {
        var rows = JournalEffectLayout.fit(800, 300, 476, 200, 20);
        assertEquals(JournalEffectLayout.Mode.ROWS, rows.mode());
        assertEquals(7, rows.capacity());
        assertEquals(13, rows.maxScroll(20));
        assertEquals(192, rows.box().y() + rows.box().height());
        assertEquals(300, rows.box().x());
        var compact = JournalEffectLayout.fit(800, 300, 476, 50, 20);
        assertEquals(JournalEffectLayout.Mode.ICONS, compact.mode());
        assertEquals(9, compact.capacity());
        assertEquals(0, compact.maxScroll(20));
        assertEquals(JournalEffectLayout.Mode.UNSUPPORTED, JournalEffectLayout.fit(800, 300, 476, 20, 1).mode());
        assertEquals(JournalEffectLayout.Mode.UNSUPPORTED, JournalEffectLayout.fit(800, 300, 310, 200, 1).mode());
        assertEquals(JournalEffectLayout.Mode.EMPTY, JournalEffectLayout.fit(800, 300, 476, 200, 0).mode());
        assertEquals(JournalEffectLayout.Mode.ROWS, JournalEffectLayout.fit(800, 300, 476, 64, 1).mode());
    }
    @Test void effectDiagnosticCannotConsumePixelsWhenWidgetsLeaveNoSafeStrip() {
        for (int widgetTop : new int[]{20, 0, -80, Integer.MIN_VALUE}) {
            var hidden = JournalEffectLayout.fit(800, 300, 476, widgetTop, 5);
            assertEquals(JournalEffectLayout.Mode.UNSUPPORTED, hidden.mode());
            assertEquals(0, hidden.box().height());
            assertFalse(hidden.box().contains(310, 8));
            assertFalse(hidden.box().contains(310, 25));
        }
        var visible = JournalEffectLayout.fit(800, 300, 310, 30, 5);
        assertEquals(JournalEffectLayout.Mode.UNSUPPORTED, visible.mode());
        assertTrue(visible.box().contains(303, 9));
        assertTrue(visible.box().y() + visible.box().height() <= 30 - JournalEffectLayout.GAP);
        assertFalse(visible.box().contains(303, 30));
        assertEquals(0, JournalEffectLayout.fit(800, 300, 299, 200, 5).box().height());
    }
    @Test void activeEntriesAndSummaryUseOwnerDataWithoutHistoryOrInventedPerTypePenalties() throws Exception {
        String injuries = source("JournalInjuries");
        assertTrue(injuries.contains("MendUi.entries(body)"));
        assertTrue(injuries.contains("entry.region().translationKey()"));
        assertTrue(injuries.contains("entry.type().translationKey()"));
        assertTrue(injuries.contains("if (entries.isEmpty())"));
        assertTrue(injuries.contains("body == null"));
        assertFalse(injuries.contains("treatedCount"));
        assertFalse(injuries.contains("BodyRules"));
        assertFalse(injuries.contains("BodyTuning"));
        assertFalse(injuries.contains("Region.RIGHT_ARM).reduction()"));
        assertTrue(injuries.contains("if (epicFight)"));
        String client = source("JournalClient");
        for (String detail : new String[]{"JournalInjuries", "MendUi.entries", "body.regions()", "view.detail()", "MendUi.progress("})
            assertFalse(client.contains(detail), detail + " must not disclose maim details in the journal");
        assertTrue(client.contains("geometry(l).contentHeight(nutritionCount(mc))"));
        assertTrue(client.contains("l.y()+record.mendTop()"));
        assertFalse(client.contains("MendUi.renderList")); // preserve outer Record clip
    }
    @Test void nativeEffectsKeepVisibilityOrderingFormattingAndExtensionHooks() throws Exception {
        String effects = source("JournalEffects"), client = source("JournalClient");
        assertTrue(effects.contains("isVisibleInInventory(effect)).sorted()"));
        assertTrue(effects.contains("MobEffectUtil.formatDuration(effect, 1)"));
        assertTrue(effects.contains("renderInventoryIcon(effect, host"));
        assertTrue(effects.contains("renderInventoryText(effect, host"));
        assertTrue(effects.contains("view.effects().size() > capacity ? capacity - 1"));
        assertTrue(effects.contains("else if (index == shown) appendPage(lines, view, shown)"));
        assertTrue(effects.contains("for (int i = page.from(); i < page.to(); i++) describe"));
        assertTrue(effects.contains("widget.getY()"));
        assertTrue(effects.contains("NativeScreenBounds.occupiedTop"));
        assertTrue(effects.contains("if (!contains(view, x, y) || amount == 0) return false;"));
        assertTrue(effects.contains("return tooltipPage != page.index()"));
        assertTrue(effects.contains("static void tooltipAll("));
        assertTrue(source("JournalInjuries").contains("Component.translatableWithFallback"));
        assertTrue(client.contains("JournalEffects.scroll(effects(screen)"));
        assertTrue(client.contains("JournalEffects.scrollAll(effects(screen)"));
        assertTrue(client.contains("getMenu().getCarried().isEmpty()"));
        assertTrue(source("JournalEmiPlugin").contains("JournalClient.effects(screen).layout()"));
        for (String forbidden : new String[]{"removeEffect(", "addEffect(", "setDuration(", "slot.x =", "slot.y ="}) assertFalse(effects.contains(forbidden));
    }
}
