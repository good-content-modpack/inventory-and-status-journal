package com.goodcontent.statusjournal.presentation;

import java.nio.file.Files;
import java.nio.file.Path;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

final class RuntimeRefmapBuildContractTest {
    @Test
    void tracksAndPackagesAggregateProcessorSidecars() throws Exception {
        String build = Files.readString(Path.of("build.gradle.kts"));
        assertTrue(build.contains("outputs.file(generatedRefmap)"));
        assertTrue(build.contains("tmp/compileJava/compileJava-mappings.tsrg"));
        assertTrue(build.contains("options.isIncremental = false"));
        assertTrue(build.contains("from(generatedRefmap) { rename { \"status_journal.refmap.json\" } }"));
    }

    @Test
    void validatesAllProductionMappingsBeforeStageWithoutCycle() throws Exception {
        String build = Files.readString(Path.of("build.gradle.kts"));
        String gate = build.split("val verifyRuntimeRefmap by", 2)[1].split("val stageRuntimeJar by", 2)[0];
        String stage = build.split("val stageRuntimeJar by", 2)[1].split("tasks.named<Test>", 2)[0];
        assertTrue(gate.contains("reobfJar/output.jar"));
        assertTrue(gate.contains("config[\"refmap\"] == \"status_journal.refmap.json\""));
        assertTrue(gate.contains("registered.toSet() == expected.keys"));
        assertTrue(gate.contains("types.keys == expected.keys.map"));
        assertTrue(gate.contains("mappings.keys == selectors.keys"));
        assertTrue(gate.contains("data[\"searge\"]"));
        assertTrue(gate.contains("check(mapped == exactReference)"));
        assertTrue(gate.contains("contentEquals(generatedRefmap.get().asFile.readBytes())"));
        assertTrue(gate.contains("requireSide(\"mixins\", common) + requireSide(\"client\", expected.keys - common) + requireSide(\"server\", emptySet())"));
        assertTrue(gate.contains("NativeCuriosRecipeBookMixin") && gate.contains("NativeCuriosPolymorphMixin"));
        assertTrue(gate.contains("Lnet/minecraft/client/gui/GuiGraphics;m_280312_") && gate.contains("f_170041_:Z"));
        assertTrue(gate.contains("Lnet/minecraft/world/item/crafting/RecipeManager;m_44015_("));
        assertFalse(gate.contains("dependsOn(stageRuntimeJar)"));
        assertTrue(stage.contains("dependsOn(verifyRuntimeRefmap, verifyNativeBoundary)"));
        assertTrue(stage.contains("archiveFileName.map"));
        assertTrue(build.contains("annotations == 1 && actual.size == expected.size && actual.toSet() == expected"));
        assertTrue(build.contains("inputs.files(layout.buildDirectory.file(\"reobfJar/output.jar\"), layout.projectDirectory.file(\"build.gradle.kts\"))"));
    }
}
