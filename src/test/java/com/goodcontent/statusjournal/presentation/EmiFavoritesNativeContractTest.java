package com.goodcontent.statusjournal.presentation;

import org.junit.jupiter.api.Test;
import org.objectweb.asm.ClassReader;
import org.objectweb.asm.tree.*;
import java.nio.file.Files;
import java.nio.file.Path;
import java.security.MessageDigest;
import java.util.HexFormat;
import java.util.zip.ZipFile;
import static org.junit.jupiter.api.Assertions.*;

class EmiFavoritesNativeContractTest {
    @Test void pinnedNativeUniquenessRequiresFallbackInsteadOfDuplicatePageAndSubpanel() throws Exception {
        Path jar = Path.of(System.getProperty("journal.emi.native"));
        assertEquals("ea320200878e4a49196760234a22da763671520a", HexFormat.of().formatHex(
            MessageDigest.getInstance("SHA-1").digest(Files.readAllBytes(jar))));
        try (var zip = new ZipFile(jar.toFile())) {
            var node = new ClassNode();
            new ClassReader(zip.getInputStream(zip.getEntry("dev/emi/emi/config/SidebarPages.class"))).accept(node, 0);
            var unique = node.methods.stream().filter(m -> m.name.equals("unique") && m.desc.equals("()V")).findFirst().orElseThrow();
            boolean readsPages = false, readsSubpanels = false, removesDuplicateSubpanel = false;
            for (var instruction : unique.instructions) {
                if (instruction instanceof FieldInsnNode field) {
                    if (field.name.equals("pages")) readsPages = true;
                    if (field.name.equals("subpanels")) { assertTrue(readsPages); readsSubpanels = true; }
                }
                if (readsSubpanels && instruction instanceof MethodInsnNode call
                        && call.owner.equals("java/util/List") && call.name.equals("remove")) removesDuplicateSubpanel = true;
            }
            assertTrue(readsPages && readsSubpanels && removesDuplicateSubpanel,
                    "Native pages take precedence and remove duplicate subpanel types; config must not duplicate Favorites");
            var space = new ClassNode();
            new ClassReader(zip.getInputStream(zip.getEntry("dev/emi/emi/screen/EmiScreenManager$ScreenSpace.class"))).accept(space, 0);
            assertTrue(space.fields.stream().anyMatch(f -> f.name.equals("pageSize") && f.desc.equals("I")));
            assertTrue(space.methods.stream().anyMatch(m -> m.name.equals("getType") && m.desc.equals("()Ldev/emi/emi/config/SidebarType;")));
            var exclusions = new ClassNode();
            new ClassReader(zip.getInputStream(zip.getEntry("dev/emi/emi/registry/EmiExclusionAreas.class"))).accept(exclusions, 0);
            assertTrue(exclusions.methods.stream().anyMatch(m -> m.name.equals("getExclusion")
                    && m.desc.equals("(Ldev/emi/emi/screen/EmiScreenBase;)Ljava/util/List;")
                    && (m.access & org.objectweb.asm.Opcodes.ACC_PUBLIC) != 0));
            var bounds = new ClassNode();
            new ClassReader(zip.getInputStream(zip.getEntry("dev/emi/emi/api/widget/Bounds.class"))).accept(bounds, 0);
            assertEquals("java/lang/Record", bounds.superName, "Exclusion snapshots require immutable native bounds");
        }
    }

    @Test void fallbackOnlyChangesNativePagesAndRestoresOnJournalAndScreenTransitions() throws Exception {
        String source = Files.readString(Path.of("src/main/java/com/goodcontent/statusjournal/NativeFavoritesLayout.java"));
        assertTrue(source.contains("screen != fallbackScreen"));
        assertTrue(source.contains("screen.width != width"));
        assertTrue(source.contains("handled.getXSize() != nativeWidth"));
        assertTrue(source.contains("!base.bounds().equals(nativeBounds)"));
        int active = source.indexOf("if (savedPages != null &&");
        int checked = source.indexOf("!EmiExclusionAreas.getExclusion(base).equals(exclusions)");
        int fits = source.indexOf("if (NativeFavoritesCapacity.concurrentFits(panel.space.pageSize, favoriteCapacity)) return;");
        int captured = source.indexOf("exclusions = List.copyOf(EmiExclusionAreas.getExclusion(base))");
        assertTrue(active >= 0 && checked > active && fits > checked && captured > fits,
                "Native exclusions are only queried when validating or capturing the fallback");
        assertFalse(source.substring(0, active).contains("getExclusion(base)"));
        assertTrue(source.contains("p.type != SidebarType.FAVORITES"));
        assertTrue(source.contains("new SidebarPages.SidebarPage(SidebarType.FAVORITES)"));
        assertTrue(source.contains("EmiConfig.rightSidebarPages.pages = savedPages"));
        assertTrue(source.contains("EmiConfig.rightSidebarSubpanels.subpanels = savedSubpanels"));
        assertFalse(source.contains("drawString"));
        assertFalse(source.contains("mouseClicked"));
        String bounds = Files.readString(Path.of("src/main/java/com/goodcontent/statusjournal/EmiJournalBounds.java"));
        assertTrue(bounds.contains("NativeFavoritesLayout.apply(screen)"));
        assertTrue(bounds.contains("NativeFavoritesLayout.restore()"));
    }
}
