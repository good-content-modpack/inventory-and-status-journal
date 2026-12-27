package com.goodcontent.statusjournal.presentation;

import org.junit.jupiter.api.Test;
import org.objectweb.asm.ClassReader;
import org.objectweb.asm.tree.ClassNode;
import org.objectweb.asm.tree.FieldInsnNode;
import org.objectweb.asm.tree.MethodInsnNode;
import org.objectweb.asm.tree.TypeInsnNode;

import static org.junit.jupiter.api.Assertions.*;

class OptionalScreenBoundaryTest {
    @Test void genericButtonMixinDoesNotResolveProviderOrDeathScreenTypes() throws Exception {
        var node = read("mixin/JournalButtonTextMixin");
        var hook = node.methods.stream().filter(method -> method.name.startsWith("statusjournal$skipNative")).findFirst().orElseThrow();
        boolean delegatesOwnership = false;
        for (var instruction : hook.instructions) {
            if (instruction instanceof TypeInsnNode type) {
                assertFalse(type.desc.contains("perliferpgstats") || type.desc.contains("crossmodfixes")
                        || type.desc.endsWith("DeathScreen"), type.desc);
            }
            if (instruction instanceof MethodInsnNode call && call.owner.endsWith("/MenuJournalChrome")) {
                assertEquals("replacesPauseLabel", call.name);
                delegatesOwnership = true;
            }
        }
        assertTrue(delegatesOwnership, "The common mixin must consult the same presentation ownership as the chrome");
    }

    @Test void optionalWidgetContainsLinkageFailureAndDoesNotLatchOrdinaryInvocationFailure() throws Exception {
        var node = read("BetterPartyJournalClient");
        var init = node.methods.stream().filter(method -> method.name.equals("init")).findFirst().orElseThrow();
        var linkage = init.tryCatchBlocks.stream().filter(block -> "java/lang/LinkageError".equals(block.type)).findFirst().orElseThrow();
        var invoked = init.tryCatchBlocks.stream().filter(block -> "java/lang/reflect/InvocationTargetException".equals(block.type)).findFirst().orElseThrow();
        assertNotSame(linkage.handler, invoked.handler);
        assertTrue(init.tryCatchBlocks.stream().anyMatch(block -> "java/lang/RuntimeException".equals(block.type)));
        boolean cachesStructuralFailure = false;
        for (var cursor = linkage.handler.getNext(); cursor != null; cursor = cursor.getNext()) {
            if (cursor instanceof FieldInsnNode field && field.name.equals("incompatible")) {
                cachesStructuralFailure = true;
                break;
            }
        }
        assertTrue(cachesStructuralFailure);
    }

    private static ClassNode read(String name) throws Exception {
        String path = "/com/goodcontent/statusjournal/" + name + ".class";
        try (var input = OptionalScreenBoundaryTest.class.getResourceAsStream(path)) {
            assertNotNull(input, path);
            var node = new ClassNode();
            new ClassReader(input).accept(node, 0);
            return node;
        }
    }
}
