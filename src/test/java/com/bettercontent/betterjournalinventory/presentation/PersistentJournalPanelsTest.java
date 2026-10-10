package com.bettercontent.betterjournalinventory.presentation;

import com.bettercontent.betterjournalinventory.*;
import org.junit.jupiter.api.Test;
import java.nio.file.*;
import java.util.concurrent.atomic.AtomicInteger;
import static org.junit.jupiter.api.Assertions.*;

class PersistentJournalPanelsTest {
    private static final Path MAIN=Path.of("src/main/java/com/bettercontent/betterjournalinventory");
    private static String source(String file) throws Exception { return Files.readString(MAIN.resolve(file)); }
    @Test void vanillaFailingReferenceHasBothWidePanels() {
        var layout=JournalPanelLayout.fit(1147,480,485,661,323);
        assertTrue(layout.supported()); assertFalse(layout.narrow());
        assertEquals(300,layout.record().width()); assertEquals(300,layout.emi().width());
        assertTrue(layout.record().right()<485); assertTrue(layout.emi().x()>661);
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
    @Test void lowerSectionFitsCentreAndDoesNotIntersectNativePlayerSlots() {
        for(int nativeWidth:new int[]{176,182,230,236}) {
            int nativeHeight=114+18*((CombinedInventoryLayout.nativeAvailableHeight(480)-114)/18);
            int left=CombinedInventoryLayout.nativeLeft(new java.awt.Rectangle(316,8,515,464),nativeWidth);
            int top=CombinedInventoryLayout.nativeTop(480,nativeHeight);
            int sectionLeft=CombinedInventoryLayout.equipmentLeft(left,nativeWidth);
            int sectionTop=CombinedInventoryLayout.equipmentTop(top,nativeHeight);
            assertEquals(left+nativeWidth/2.0,sectionLeft+160.0);
            assertEquals(top+nativeHeight+8,sectionTop);
            assertTrue(sectionTop+128<=472);
            var layout=JournalPanelLayout.fit(1147,480,Math.min(left,sectionLeft),Math.max(left+nativeWidth,sectionLeft+320),sectionTop+128);
            assertTrue(layout.supported());
        }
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
        String bounds=client.substring(client.indexOf("private static JournalPanelLayout computeSnapshot"),client.indexOf("public static java.awt.Rectangle availableCenterBounds"));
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
        String screen=source("mixin/NativeCombinedScreenMixin.java");
        assertTrue(screen.contains("updateDimensionsAndSlotPositions(I)V"));assertTrue(screen.contains("nativeAvailableHeight(available)"));
        assertTrue(screen.contains("method = {\"<init>\", \"resize\"}"));assertFalse(screen.contains("setNumberOfRows"));
    }
    @Test void belowFitNoticeIsReadableInForegroundAndNamesActualMenuAndDimensions() throws Exception {
        String client=source("JournalClient.java");
        String notice=client.substring(client.indexOf("private static void renderUnsupportedNotice"),client.indexOf("public static void renderPersistentPanels"));
        assertTrue(notice.contains("if (!owned(screen)) return"));
        assertTrue(notice.contains("if (layout.supported()) return"));
        assertTrue(notice.contains("screen.getTitle().getString()"));
        assertTrue(notice.contains("screen.getClass().getSimpleName()"));
        assertTrue(notice.contains("layout.minimumWidth()"));
        assertTrue(notice.contains("layout.minimumHeight()"));
        assertTrue(notice.contains("font.split"));
        assertTrue(notice.contains("panel(graphics"));
        assertTrue(notice.contains("translate(0, 0, 600)"));
        assertTrue(notice.contains("finally { graphics.pose().popPose(); }"));
        assertTrue(client.contains("renderUnsupportedNotice(event.getScreen(), event.getGuiGraphics())"));
    }
    @Test void lowerReservationResizeHookHasRuntimeObfuscatedMapping() throws Exception {
        String refmap=Files.readString(Path.of("build/tmp/compileJava/compileJava-refmap.json"));
        int start=refmap.indexOf("com/bettercontent/betterjournalinventory/mixin/NativeCombinedScreenMixin");
        assertTrue(start>=0);
        String mapping=refmap.substring(start,refmap.indexOf('}',start));
        assertTrue(mapping.contains("\"resize\"")); assertTrue(mapping.contains("m_6574_"));
        String mixin=source("mixin/NativeCombinedScreenMixin.java");
        assertTrue(mixin.contains("index = 0, require = 2, remap = true"));
        assertTrue(mixin.contains("updateDimensionsAndSlotPositions(I)V\", remap = false"));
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
        assertTrue(cache.contains("64L*1024*1024"));assertTrue(cache.contains("CACHE.clear();SKIP.clear();bytes=0;generation++"));
        assertTrue(cache.contains("InventoryBackgroundMasks.transform"));assertTrue(cache.contains("retaining native texture"));
        assertTrue(source("EmiJournalBounds.java").contains("!JournalClient.showEmi(screen)"));
    }
}
