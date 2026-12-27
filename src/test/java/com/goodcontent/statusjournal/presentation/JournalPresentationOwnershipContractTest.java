package com.goodcontent.statusjournal.presentation;

import org.junit.jupiter.api.Test;
import java.nio.file.Files;
import java.nio.file.Path;
import static org.junit.jupiter.api.Assertions.*;

class JournalPresentationOwnershipContractTest {
    private static String source(String file) throws Exception {
        return Files.readString(Path.of("src/main/java/com/goodcontent/statusjournal", file));
    }

    @Test void integratedServerDoesNotSummarizeOrResetClientOnlyObservations() throws Exception {
        String lifecycle = source("diagnostics/PlaytestDiagnostics.java");
        assertFalse(lifecycle.contains("ServerTickEvent"));
        assertFalse(lifecycle.contains("ServerStoppedEvent"));
        assertFalse(lifecycle.contains("LOG.reset(\"server\")"));
        assertTrue(lifecycle.contains("LOG.summary(\"client\")"));
        assertTrue(lifecycle.contains("LOG.reset(\"client\")"));
        assertTrue(lifecycle.contains("LOG.status(\"common\""));
    }

    @Test void mandatoryChromeDoesNotRecolorForeignOrOutOfFrameLabels() throws Exception {
        String context = source("presentation/ContainerThemeContext.java");
        int start = context.indexOf("int labelColor(");
        int end = context.indexOf("void tooltipBegin(", start);
        assertTrue(start >= 0 && end > start);
        String scope = context.substring(start, end);
        int bounds = scope.indexOf("x<c.getGuiLeft()");
        int widgets = scope.indexOf("c.children()");
        int recolor = scope.indexOf("return JournalPalette.withAlpha(");
        assertTrue(bounds >= 0 && widgets > bounds && recolor > widgets);
        assertTrue(scope.contains("&& w.visible"));
        assertFalse(scope.contains("mandatory()"));
    }
}
