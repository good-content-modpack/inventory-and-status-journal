package com.bettercontent.betterjournalinventory.core;

import com.bettercontent.journaltestsupport.diagnostics.NonfiniteRotationMixinPlugin;
import java.io.InputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.HashSet;
import java.util.Map;
import java.util.Set;
import org.junit.jupiter.api.Test;
import org.objectweb.asm.ClassReader;
import org.objectweb.asm.ClassVisitor;
import org.objectweb.asm.MethodVisitor;
import org.objectweb.asm.Opcodes;
import static org.junit.jupiter.api.Assertions.*;

/** No world/runtime control: fixture identity, source isolation and native bytecode evidence only. */
final class NonfiniteRotationProbeIsolationTest {
    private static final Path DIAGNOSTICS = Path.of("src/testSupport/java/com/bettercontent/journaltestsupport/diagnostics");
    private static String source(String name) throws Exception { return Files.readString(DIAGNOSTICS.resolve(name + ".java")); }

    @Test void explicitFixtureGateUsesPresentIdentityNotAnInventedRequiredPlayer() {
        assertTrue(NonfiniteRotationMixinPlugin.explicitFixture("20261008T120014Z-1206958", "/home/dev/evidence"));
        assertFalse(NonfiniteRotationMixinPlugin.explicitFixture(null, "/home/dev/evidence"));
        assertFalse(NonfiniteRotationMixinPlugin.explicitFixture("", "/home/dev/evidence"));
        assertFalse(NonfiniteRotationMixinPlugin.explicitFixture("unrelated", "/home/dev/evidence"));
        assertFalse(NonfiniteRotationMixinPlugin.explicitFixture("20261008T120014Z-1206958", "relative"));
        assertFalse(NonfiniteRotationMixinPlugin.explicitFixture("20261008T120014Z-1206958", "\u0000"));
        assertFalse(NonfiniteRotationMixinPlugin.explicitFixture("20261008T120014Z-1206958", null));
        // Pure predicate does not read or write system properties, initialize native registries, or require player.
    }

    @Test void bothNativeEntriesAreRemappedRequiredNoncancellingObservers() throws Exception {
        String mixin = source("NonfiniteRotationMixin");
        assertTrue(mixin.contains("@Mixin(Entity.class)"));
        assertTrue(mixin.contains("method = \"setYRot(F)V\""));
        assertTrue(mixin.contains("method = \"setXRot(F)V\""));
        assertEquals(2, mixin.split("require = 1", -1).length - 1);
        assertEquals(2, mixin.split(java.util.regex.Pattern.quote("@At(\"HEAD\")"), -1).length - 1);
        assertFalse(mixin.contains("remap = false"));
        assertFalse(mixin.contains("cancellable = true"));
        for (String forbidden : new String[]{"cancel(", "setReturnValue(", "@Redirect", "@Overwrite", "@Modify", "@Shadow"})
            assertFalse(mixin.contains(forbidden), forbidden);
    }

    @Test void boundedNullSafeObservationCannotRepairOrSuppressNativeFault() throws Exception {
        String probe = source("NonfiniteRotationProbe");
        assertTrue(probe.contains("if (Float.isFinite(requested)) return;"));
        assertTrue(probe.contains("LIMIT = 16"));
        assertTrue(probe.contains("STACK_LIMIT = 64"));
        assertTrue(probe.contains("synchronized (DISTINCT)"));
        assertTrue(probe.contains("DISTINCT.size() >= LIMIT"));
        assertTrue(probe.contains("nativeType == null"));
        assertTrue(probe.contains("level == null"));
        assertTrue(probe.contains("catch (Throwable observerFailure)"));
        for (String required : new String[]{"entity.getYRot()", "entity.getXRot()", "entity.getUUID()", "entity.position()", "getStackTrace()", "stack_truncated", "support_sha256", ".info("})
            assertTrue(probe.contains(required), required);
        for (String forbidden : new String[]{".setYRot(", ".setXRot(", "setPos(", "setDeltaMovement(", "setHealth(", "System.setProperty(", "sendToServer(", "save(", "load(", "Math.clamp", "Emi", ".warn(", ".error("})
            assertFalse(probe.contains(forbidden), forbidden);
    }

    @Test void compiledProbeHasNoNativeFieldWritesOrNativeMutatorCalls() throws Exception {
        try (InputStream input = getClass().getClassLoader().getResourceAsStream("com/bettercontent/journaltestsupport/diagnostics/NonfiniteRotationProbe.class")) {
            assertNotNull(input);
            new ClassReader(input).accept(new ClassVisitor(Opcodes.ASM9) {
                @Override public MethodVisitor visitMethod(int access, String name, String descriptor, String signature, String[] exceptions) {
                    return new MethodVisitor(Opcodes.ASM9) {
                        @Override public void visitFieldInsn(int opcode, String owner, String name, String descriptor) {
                            assertFalse(owner.startsWith("net/minecraft/") && (opcode == Opcodes.PUTFIELD || opcode == Opcodes.PUTSTATIC), owner + "." + name);
                        }
                        @Override public void visitMethodInsn(int opcode, String owner, String name, String descriptor, boolean isInterface) {
                            if (owner.startsWith("net/minecraft/"))
                                assertFalse(Set.of("setYRot", "setXRot", "m_146922_", "m_146926_", "setPos", "setDeltaMovement", "save", "load").contains(name), owner + "." + name);
                        }
                    };
                }
            }, ClassReader.SKIP_DEBUG | ClassReader.SKIP_FRAMES);
        }
    }

    @Test void pinnedNativeNamedOrRuntimeSettersRetainFiniteCheckAndOriginalLogPath() throws Exception {
        Map<String, String> axes = Map.of("setYRot", "yaw", "m_146922_", "yaw", "setXRot", "pitch", "m_146926_", "pitch");
        Set<String> setters = new HashSet<>(), finiteChecks = new HashSet<>(), originalLogs = new HashSet<>(), discardBeforeAssign = new HashSet<>();
        try (InputStream input = getClass().getClassLoader().getResourceAsStream("net/minecraft/world/entity/Entity.class")) {
            assertNotNull(input, "Pinned Forge native Entity bytecode must be available without class initialization");
            new ClassReader(input).accept(new ClassVisitor(Opcodes.ASM9) {
                @Override public MethodVisitor visitMethod(int access, String name, String descriptor, String signature, String[] exceptions) {
                    String axis = axes.get(name);
                    if (axis == null || !"(F)V".equals(descriptor)) return null;
                    setters.add(axis);
                    return new org.objectweb.asm.tree.MethodNode(Opcodes.ASM9, access, name, descriptor, signature, exceptions) {
                        @Override public void visitEnd() {
                            org.objectweb.asm.tree.AbstractInsnNode finiteCall = null;
                            for (var instruction : instructions) {
                                if (instruction instanceof org.objectweb.asm.tree.MethodInsnNode call
                                        && "java/lang/Float".equals(call.owner) && "isFinite".equals(call.name)
                                        && "(F)Z".equals(call.desc)) { finiteCall = instruction; break; }
                            }
                            assertNotNull(finiteCall, axis);
                            finiteChecks.add(axis);
                            var branch = finiteCall.getNext();
                            while (branch != null && branch.getOpcode() < 0) branch = branch.getNext();
                            assertTrue(branch instanceof org.objectweb.asm.tree.JumpInsnNode && branch.getOpcode() == Opcodes.IFNE,
                                "Native finite check must branch to the assignment path: " + axis);
                            boolean logged = false, returned = false;
                            // Runtime SRG returns directly; Forge's recompiled named class uses GOTO
                            // to a shared return. Follow the actual nonfinite CFG, not textual order.
                            var instruction = branch.getNext();
                            for (int steps = 0; instruction != null && steps < 64; steps++) {
                                assertFalse(instruction.getOpcode() == Opcodes.PUTFIELD || instruction.getOpcode() == Opcodes.PUTSTATIC,
                                    "Nonfinite path must not assign any native field: " + axis);
                                if (instruction instanceof org.objectweb.asm.tree.MethodInsnNode call
                                        && "net/minecraft/Util".equals(call.owner)
                                        && Set.of("logAndPauseIfInIde", "m_143785_").contains(call.name)
                                        && "(Ljava/lang/String;)V".equals(call.desc)) logged = true;
                                if (instruction.getOpcode() == Opcodes.RETURN) { returned = true; break; }
                                if (instruction instanceof org.objectweb.asm.tree.JumpInsnNode jump) {
                                    assertEquals(Opcodes.GOTO, jump.getOpcode(), "Unexpected conditional in native nonfinite path");
                                    instruction = jump.label;
                                } else instruction = instruction.getNext();
                            }
                            assertTrue(logged && returned, "Nonfinite path must log and return without assignment: " + axis);
                            originalLogs.add(axis);
                            discardBeforeAssign.add(axis);
                            boolean finiteAssignment = false;
                            for (org.objectweb.asm.tree.AbstractInsnNode next = ((org.objectweb.asm.tree.JumpInsnNode) branch).label;
                                    next != null; next = next.getNext()) {
                                if (next instanceof org.objectweb.asm.tree.FieldInsnNode field && field.getOpcode() == Opcodes.PUTFIELD
                                        && "net/minecraft/world/entity/Entity".equals(field.owner) && "F".equals(field.desc)) finiteAssignment = true;
                                if (next.getOpcode() == Opcodes.RETURN) break;
                            }
                            assertTrue(finiteAssignment, "Native finite path must retain its normal rotation assignment: " + axis);
                        }
                    };
                }
            }, ClassReader.SKIP_DEBUG | ClassReader.SKIP_FRAMES);
        }
        assertEquals(Set.of("yaw", "pitch"), setters);
        assertEquals(setters, finiteChecks);
        assertEquals(setters, originalLogs);
        assertEquals(setters, discardBeforeAssign);
    }

    @Test void separateFixtureWiringRejectsMainLeakAndAuditsBothRuntimeTargets() throws Exception {
        String build = Files.readString(Path.of("build.gradle.kts"));
        String config = Files.readString(Path.of("src/testSupport/resources/better_journal_test_support.diagnostics.mixins.json"));
        assertFalse(Files.exists(Path.of("src/main/resources/better_journal_test_support.diagnostics.mixins.json")));
        assertFalse(Files.exists(Path.of("src/main/java/com/bettercontent/journaltestsupport/diagnostics")));
        for (String required : new String[]{"add(testSupport, \"better_journal_test_support.diagnostics.refmap.json\")", "testSupport.annotationProcessorConfigurationName", "exclude(\"better_journal_inventory.mixins.json\", \"better_journal_inventory.refmap.json\")", "exclude(\"better_journal_test_support.diagnostics.*\")", "m_146922_(F)V", "m_146926_(F)V", "injectionTargets == nativeTargets.keys", "Unmapped native observer getter"})
            assertTrue(build.contains(required), required);
        assertTrue(build.contains("add(testSupport.compileOnlyConfigurationName, fg.deobf(\"curse.maven:untamed-wilds-au-naturel-1399279:7441092\"))"));
        assertFalse(build.contains("config(\"better_journal_test_support.diagnostics.mixins.json\")"));
        assertTrue(config.contains("NonfiniteRotationMixinPlugin"));
        assertTrue(config.contains("UntamedSpeciesObservationMixin"));
        assertTrue(config.contains("better_journal_test_support.diagnostics.refmap.json"));
        String plugin = source("NonfiniteRotationMixinPlugin");
        assertTrue(plugin.contains("if (!enabled) return false;"));
        assertTrue(plugin.contains("FMLLoader.getLoadingModList()"));
        assertTrue(plugin.contains("\"4.0.4\".equals(mod.getVersion().toString())"));
        assertFalse(plugin.contains("Class.forName"));
        assertFalse(plugin.contains("NonfiniteRotationProbe."));
    }
}
