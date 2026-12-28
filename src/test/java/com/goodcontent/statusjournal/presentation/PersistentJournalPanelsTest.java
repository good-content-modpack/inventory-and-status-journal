package com.goodcontent.statusjournal.presentation;

import com.goodcontent.statusjournal.*;
import org.junit.jupiter.api.Test;
import java.nio.file.*;
import java.util.concurrent.atomic.AtomicInteger;
import static org.junit.jupiter.api.Assertions.*;

class PersistentJournalPanelsTest {
    private static final Path MAIN=Path.of("src/main/java/com/goodcontent/statusjournal");
    private static String source(String file) throws Exception { return Files.readString(MAIN.resolve(file)); }
    @Test void vanillaFailingReferenceHasBothWidePanels() {
        var layout=JournalPanelLayout.fit(1147,480,485,661,323);
        assertTrue(layout.supported()); assertFalse(layout.narrow());
        assertEquals(300,layout.record().width()); assertEquals(300,layout.emi().width());
        assertTrue(layout.record().right()<485); assertTrue(layout.emi().x()>661);
    }
    @Test void panelsStayPinnedToScreenEdgesAcrossSizesAndOffCentreMenus() {
        for (int[] bounds : new int[][] {
                {1147,480,485,661,323}, {1600,600,712,888,383},
                {1147,480,308,661,323}, {640,360,232,408,263},
                {432,240,128,304,203}}) {
            var layout=JournalPanelLayout.fit(bounds[0],bounds[1],bounds[2],bounds[3],bounds[4]);
            assertTrue(layout.supported());
            assertEquals(JournalPanelLayout.GAP,layout.record().x());
            assertEquals(bounds[0]-JournalPanelLayout.GAP,layout.emi().right());
            assertTrue(layout.record().right()<=bounds[2]-JournalPanelLayout.GAP);
            assertTrue(layout.emi().x()>=bounds[3]+JournalPanelLayout.GAP);
        }
    }
    @Test void narrowNativeInventoryKeepsTwoSeparatePersistentPanels() {
        var layout=JournalPanelLayout.fit(640,360,232,408,263);
        assertTrue(layout.supported()); assertTrue(layout.narrow());
        assertTrue(layout.record().width()>=112); assertTrue(layout.emi().width()>=96);
        assertFalse(layout.record().contains(232,100)); assertFalse(layout.emi().contains(408,100));
        assertTrue(layout.record().right()<layout.emi().x());
    }
    @Test void exactMinimumAndBelowMinimumDoNotSilentlyOverlap() {
        assertTrue(JournalPanelLayout.fit(432,240,128,304,203).supported());
        var small=JournalPanelLayout.fit(430,240,127,303,203);
        assertFalse(small.supported()); assertEquals(432,small.minimumWidth());
        assertFalse(JournalPanelLayout.fit(432,150,128,304,203).supported());
    }
    @Test void minimumUsesCenteredParityInsteadOfCurrentWidthAndCarriesNativeMode() throws Exception {
        var shortView = JournalPanelLayout.fit(640, 200, 232, 408, 183);
        assertFalse(shortView.supported());
        assertEquals(432, shortView.minimumWidth());
        assertEquals(216, shortView.minimumHeight());
        assertEquals(432, JournalPanelLayout.fit(431, 240, 127, 303, 183).minimumWidth());
        assertEquals(435, JournalPanelLayout.fit(435, 240, 147, 323, 183).minimumWidth()); // Right side limits this offset.
        var oneColumn = JournalPanelLayout.fit(726, 240, 275, 451, 203);
        var twoColumns = JournalPanelLayout.fit(728, 240, 276, 452, 203);
        assertEquals(259, oneColumn.record().width()); assertTrue(oneColumn.narrow());
        assertEquals(260, twoColumns.record().width()); assertFalse(twoColumns.narrow());
        assertTrue(source("JournalClient.java").contains("emi.width(), panels.narrow())"));
    }
    @Test void snapshotIsMemoizedAndForegroundAndFallbackShareDrawMarker() {
        var frame=new JournalPanelFrame(); var calls=new AtomicInteger();
        var first=frame.snapshot(()->{calls.incrementAndGet();return JournalPanelLayout.fit(1147,480,485,661,323);});
        assertSame(first,frame.snapshot(()->{calls.incrementAndGet();throw new AssertionError("late widget/native changes must wait for next frame");}));
        assertEquals(1,calls.get()); assertFalse(frame.drawn()); frame.markDrawn(); assertTrue(frame.drawn());
        var next=new JournalPanelFrame(); assertFalse(next.drawn());
        assertNotEquals(first,next.snapshot(()->JournalPanelLayout.fit(1147,480,308,661,323)));
    }
    @Test void eligibilityDoesNotDependOnCuriosReadinessBagPresenceOrDecoration() throws Exception {
        String client=source("JournalClient.java");
        String owned=client.substring(client.indexOf("public static boolean owned("),client.indexOf("static boolean showRecord("));
        assertTrue(owned.contains("instanceof InventoryScreen")); assertTrue(owned.contains("CuriosScreen"));
        for(String forbidden:new String[]{"ENABLED", "isSpectator", "isCreative", "getContentsUuid", "getCuriosInventory"}) assertFalse(owned.contains(forbidden));
        assertFalse(client.contains("compactPage"));assertFalse(client.contains("RECORD / EMI"));assertFalse(client.contains("GLFW_KEY_J"));
        String bounds=client.substring(client.indexOf("private static JournalPanelLayout computeSnapshot"),client.indexOf("private record Layout"));
        assertFalse(bounds.contains("children()")); assertFalse(bounds.contains("AbstractWidget"));
        assertTrue(source("presentation/ContainerThemeContext.java").contains("JournalClient.owned(screen) || JournalPresentationConfig.ENABLED.get()"));
    }
    @Test void warningsAndGraphicsStateAreBoundedAndScoped() throws Exception {
        String client=source("JournalClient.java");
        assertTrue(client.contains("warnedScreen == screen && size.equals(warnedSize)"));
        assertTrue(client.contains("displayClientMessage"));
        assertTrue(client.contains("finally { g.pose().popPose(); g.disableScissor(); }"));
        assertTrue(client.contains("finally { if (previous == null) FRAME.remove(); else FRAME.set(previous); }"));
        assertFalse(client.contains("setGuiScale"));
        assertFalse(client.contains("nativeAvailableHeight"));
        assertFalse(client.contains("setNumberOfRows"));
    }
    @Test void belowFitNoticeIsReadableInForegroundAndNamesActualMenuAndDimensions() throws Exception {
        String client=source("JournalClient.java");
        String notice=client.substring(client.indexOf("private static JournalPanelLayout.Box noticeBox"),client.indexOf("public static void renderPersistentPanels"));
        assertTrue(notice.contains("if (!owned(screen) || snapshot(screen).supported()) return"));
        assertTrue(notice.contains("JournalNoticeLayout.fit(screen.width, JournalEffects.occupiedTop"));
        assertTrue(notice.contains("screen.getTitle()"));
        assertTrue(notice.contains("layout.minimumWidth()"));
        assertTrue(notice.contains("layout.minimumHeight()"));
        assertTrue(notice.contains("font.plainSubstrByWidth(title, box.width()-12)"));
        assertTrue(notice.contains("JournalEffects.tooltipAll(graphics, view, mouseX, mouseY, noticeDetails(screen))"));
        assertTrue(client.contains("screen.getClass().getSimpleName()"));
        assertTrue(notice.contains("panel(graphics"));
        assertTrue(notice.contains("translate(0, 0, 600)"));
        assertTrue(notice.contains("finally { graphics.pose().popPose(); }"));
        assertTrue(client.contains("renderUnsupportedNotice(event.getScreen(), event.getGuiGraphics(), event.getMouseX(), event.getMouseY())"),
                "Foreground notice must receive current native mouse coordinates for effect hover details");
        assertFalse(client.contains("renderUnsupportedNotice(event.getScreen(), event.getGuiGraphics())"),
                "Do not restore the obsolete no-coordinate notice call");
    }
    @Test void textureSubstitutionPrecedesAcceleratedInnerBlitBypass() throws Exception {
        assertTrue(source("mixin/JournalGuiTextureMixin.java").contains("blit(Lnet/minecraft/resources/ResourceLocation;IIIIIIIFFII)V"));
        String refmap=Files.readString(Path.of("build/tmp/compileJava/compileJava-refmap.json"));
        assertTrue(refmap.contains("m_280312_"));
    }
    @Test void modalFallbackDelegatesToNativeEmiRendererOnce() throws Exception {
        String client=source("JournalClient.java"), bounds=source("EmiJournalBounds.java");
        assertTrue(client.contains("!presentationFrame.panels.drawn()"));
        assertTrue(client.contains("if(modalFallback && showEmi"));
        assertTrue(bounds.contains("EmiScreenManager.render(context,mouseX,mouseY,partialTick)"));
    }
    @Test void bookBoundsUseNativeOriginRatherThanCuriosMainFrame() throws Exception {
        String client=source("JournalClient.java"), access=source("mixin/NativeRecipeBookVisibilityAccess.java");
        assertFalse(client.contains("left -= 177"));
        assertTrue(client.contains("(book.journal$width()-147)/2-book.journal$xOffset()-30"));
        assertTrue(access.contains("@Accessor(\"xOffset\")")); assertTrue(access.contains("@Accessor(\"width\")"));
    }
    @Test void coloredBackgroundsBecomeDarkButArrowAndIconsStayExact() {
        String inventory="minecraft:textures/gui/container/inventory.png";
        int parchment=0x8090c4ef;
        int dark=InventoryBackgroundMasks.transform(inventory,256,256,40,40,parchment);
        assertNotEquals(parchment,dark);assertEquals(0x80,dark>>>24);
        assertEquals(parchment,InventoryBackgroundMasks.transform(inventory,256,256,140,30,parchment));
        assertEquals(parchment,InventoryBackgroundMasks.transform("sophisticatedcore:textures/gui/icons.png",256,256,40,40,parchment));
        assertEquals(parchment,InventoryBackgroundMasks.transform("curios:textures/gui/inventory_revamp.png",256,256,145,8,parchment));
        assertEquals(parchment,InventoryBackgroundMasks.transform(inventory,512,512,40,40,parchment));
        assertEquals(0x00010203,InventoryBackgroundMasks.transform(inventory,256,256,40,40,0x00010203));
    }
    @Test void knownNativeBackgroundSheetsAndButtonsHaveMasksNotAtlases() {
        for(String id:new String[]{"minecraft:textures/gui/widgets.png","minecraft:textures/gui/recipe_book.png","curios:textures/gui/inventory.png","curios:textures/gui/inventory_revamp.png","sophisticatedcore:textures/gui/storage_background_9.png","sophisticatedcore:textures/gui/storage_background_12_wider.png","sophisticatedcore:textures/gui/gui_controls.png"}) assertTrue(InventoryBackgroundMasks.known(id,256,256),id);
        assertFalse(InventoryBackgroundMasks.known("minecraft:textures/atlas/blocks.png",256,256));
        assertTrue(InventoryBackgroundMasks.background("sophisticatedcore:textures/gui/gui_controls.png",200,200));
        assertFalse(InventoryBackgroundMasks.background("sophisticatedcore:textures/gui/gui_controls.png",115,180));
    }
    @Test void themeCacheSeparatesMandatoryAndOptionalAndRetainsReloadBudget() throws Exception {
        String cache=source("presentation/GuiTextureThemeCache.java");
        assertTrue(cache.contains("record Key(ResourceLocation original, boolean mandatory)"));
        assertTrue(cache.contains("CACHE.clear();SKIP.clear();BUDGET.reset();generation++"));
        int selectMask = cache.indexOf("InventoryBackgroundMasks.find");
        int rejectUnknown = cache.indexOf("if(key.mandatory() && mask==null)");
        int lookup = cache.indexOf("getResourceManager().getResource(");
        int decode = cache.indexOf("NativeImage.read");
        int budget = cache.indexOf("if(!BUDGET.fits");
        int transform = cache.indexOf("mask.transform");
        assertTrue(selectMask >= 0 && rejectUnknown > selectMask && lookup > rejectUnknown);
        assertTrue(budget > lookup && decode > budget && transform > decode);
        assertTrue(cache.contains("retaining native texture"));
        assertTrue(source("EmiJournalBounds.java").contains("!JournalClient.showEmi(screen)"));
    }
}
