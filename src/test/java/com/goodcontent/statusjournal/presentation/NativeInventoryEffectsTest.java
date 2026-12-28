package com.goodcontent.statusjournal.presentation;

import org.junit.jupiter.api.Test;
import org.objectweb.asm.ClassReader;
import org.objectweb.asm.tree.ClassNode;
import java.nio.file.Files;
import java.nio.file.Path;
import java.security.MessageDigest;
import java.util.HexFormat;
import java.util.zip.ZipFile;
import static org.junit.jupiter.api.Assertions.*;

/** Source/native boundary contracts only; paired real framebuffer review remains independent. */
class NativeInventoryEffectsTest {
    @Test void cancellationIsPersonalInventoryOnlyAndIndependentOfPresentationAndEquipment() throws Exception {
        String source = Files.readString(Path.of("src/main/java/com/goodcontent/statusjournal/JournalClient.java"));
        int start = source.indexOf("public static void suppressNativeInventoryEffects(");
        assertTrue(start >= 0);
        String handler = source.substring(start, source.indexOf("\n    }", start));
        assertTrue(handler.contains("ScreenEvent.RenderInventoryMobEffects event"));
        assertTrue(handler.contains("owned(screen) && (noticeBox(screen).height() > 0 || effects(screen).layout().box().height() > 0)"));
        assertTrue(handler.contains("event.setCanceled(true)"));
        assertFalse(handler.contains("showRecord("));
        assertFalse(handler.contains("enabled"));
        assertFalse(handler.contains("getPlayer"));
        assertFalse(handler.contains("removeEffect"));
        int owner = source.indexOf("public static boolean owned(Screen s)");
        String scope = source.substring(owner, source.indexOf(";}", owner));
        assertTrue(scope.contains("s instanceof InventoryScreen"));
        assertTrue(scope.contains("top.theillusivec4.curios.client.gui.CuriosScreen"));
        assertFalse(scope.contains("Backpack"));
    }

    @Test void essentialReplacementDrawsBeforeTheOptionalFitReturn() throws Exception {
        String source = Files.readString(Path.of("src/main/java/com/goodcontent/statusjournal/JournalClient.java"));
        int start = source.indexOf("public static void renderPersistentPanels(");
        String draw = source.substring(start, source.indexOf("@SubscribeEvent public static void closing", start));
        assertTrue(draw.contains("if (!owned(screen)) return;"));
        assertTrue(draw.indexOf("JournalEffects.draw(") < draw.indexOf("if (!showRecord(screen)) return;"));
        assertFalse(draw.contains("enabled"));
        assertTrue(draw.contains("frame.effectsDrawn = true"));
        assertTrue(source.contains("JournalEffects.clear()"));
    }

    @Test void bothPinnedCuriosVariantsInheritTheNativeEffectRenderer() throws Exception {
        Path pin = Path.of(System.getProperty("journal.curios.native"));
        assertEquals("452175b95ad3db6ff58bb8968f6bf7a9d1e0f480", HexFormat.of().formatHex(
                MessageDigest.getInstance("SHA-1").digest(Files.readAllBytes(pin))));
        try (var zip = new ZipFile(pin.toFile())) {
            for (String name : new String[]{"CuriosScreen", "CuriosScreenV2"}) {
                var node = new ClassNode();
                try (var in = zip.getInputStream(zip.getEntry("top/theillusivec4/curios/client/gui/" + name + ".class"))) {
                    new ClassReader(in).accept(node, 0);
                }
                assertEquals("net/minecraft/client/gui/screens/inventory/EffectRenderingInventoryScreen", node.superName);
            }
        }
    }
}
