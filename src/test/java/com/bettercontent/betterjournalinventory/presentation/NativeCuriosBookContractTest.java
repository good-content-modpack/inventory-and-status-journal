package com.bettercontent.betterjournalinventory.presentation;

import org.junit.jupiter.api.Test;
import org.objectweb.asm.ClassReader;
import org.objectweb.asm.tree.*;
import java.nio.file.Files;
import java.nio.file.Path;
import java.security.MessageDigest;
import java.util.HexFormat;
import java.util.zip.ZipFile;
import static org.junit.jupiter.api.Assertions.*;

/** Pinned upstream selectors/order; not a visual or synthetic-pointer acceptance test. */
class NativeCuriosBookContractTest {
    private static ClassNode type(ZipFile zip, String name) throws Exception {
        ClassNode node = new ClassNode();
        var entry = zip.getEntry(name + ".class");
        assertNotNull(entry, name);
        try (var in = zip.getInputStream(entry)) { new ClassReader(in).accept(node, 0); }
        return node;
    }
    private static MethodNode method(ClassNode node, String name) {
        return node.methods.stream().filter(m -> m.name.equals(name)).findFirst().orElseThrow();
    }
    @Test void bothNativeInitializersAndToggleCallbacksMatchSuppressionHooks() throws Exception {
        Path pin = Path.of(System.getProperty("journal.curios.native"));
        assertEquals("452175b95ad3db6ff58bb8968f6bf7a9d1e0f480", HexFormat.of().formatHex(
                MessageDigest.getInstance("SHA-1").digest(Files.readAllBytes(pin))));
        try (var zip = new ZipFile(pin.toFile())) {
            String book = "net/minecraft/client/gui/screens/recipebook/RecipeBookComponent";
            // Production overrides are SRG-named; Curios-owned helpers/lambdas stay native.
            for (String name : new String[]{"CuriosScreen", "CuriosScreenV2"}) {
                var node = type(zip, "top/theillusivec4/curios/client/gui/" + name);
                var init = method(node, "m_7856_");
                int initializations = 0, initIndex = -1, placementIndex = -1;
                for (int i = 0; i < init.instructions.size(); i++) {
                    var insn = init.instructions.get(i);
                    if (insn instanceof MethodInsnNode call && call.owner.equals(book) && call.name.equals("m_100309_")) {
                        initializations++; initIndex = i;
                        assertEquals("(IILnet/minecraft/client/Minecraft;ZLnet/minecraft/world/inventory/RecipeBookMenu;)V", call.desc);
                    }
                    if (insn instanceof MethodInsnNode call && call.name.equals("updateScreenPosition")) placementIndex = i;
                }
                assertEquals(1, initializations, name);
                if (name.equals("CuriosScreen")) assertTrue(placementIndex > initIndex);
                int buttons = 0;
                for (var insn : init.instructions)
                    if (insn instanceof MethodInsnNode call && call.owner.equals("net/minecraft/client/gui/components/ImageButton")
                            && call.name.equals("<init>")) {
                        buttons++;
                        assertEquals("(IIIIIIILnet/minecraft/resources/ResourceLocation;Lnet/minecraft/client/gui/components/Button$OnPress;)V", call.desc);
                    }
                assertEquals(1, buttons, "Exactly one native recipe ImageButton: " + name);
                String callback = name.equals("CuriosScreen") ? "lambda$init$1" : "lambda$init$0";
                long toggles = 0;
                for (var insn : method(node, callback).instructions)
                    if (insn instanceof MethodInsnNode call && call.owner.equals(book) && call.name.equals("m_100384_")) toggles++;
                assertEquals(1, toggles);
                assertNotNull(method(node, "m_181908_"));
                assertNotNull(method(node, "m_88315_"));
            }
        }
    }
}
