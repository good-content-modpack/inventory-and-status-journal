package com.bettercontent.betterjournalinventory.presentation;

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
        assertTrue(build.contains("from(generatedRefmap) { rename { \"better_journal_inventory.refmap.json\" } }"));
    }

    @Test
    void validatesAllProductionMappingsBeforeStageWithoutCycle() throws Exception {
        String build = Files.readString(Path.of("build.gradle.kts"));
        String gate = build.split("val verifyRuntimeRefmap by", 2)[1].split("val stageRuntimeJar by", 2)[0];
        String stage = build.split("val stageRuntimeJar by", 2)[1].split("tasks.named<Test>", 2)[0];
        assertTrue(gate.contains("reobfJar/output.jar"));
        assertTrue(gate.contains("config[\"refmap\"] == \"better_journal_inventory.refmap.json\""));
        assertTrue(gate.contains("registered.toSet() == expected.keys"));
        assertTrue(gate.contains("types.keys == expected.keys.map"));
        assertTrue(gate.contains("mappings.keys == selectors.keys"));
        assertTrue(gate.contains("data[\"searge\"]"));
        assertTrue(gate.contains("if (mapped.startsWith(\"L\")) mapped.substringAfter(';') else mapped"));
        assertTrue(gate.contains("NativeCuriosRecipeBookMixin") && gate.contains("NativeCuriosPolymorphMixin"));
        assertTrue(gate.contains("m_280312_") && gate.contains("m_100369_"));
        assertFalse(gate.contains("dependsOn(stageRuntimeJar)"));
        assertTrue(stage.contains("dependsOn(verifyRuntimeRefmap)"));
    }
}
