package com.goodcontent.statusjournal;

import org.junit.jupiter.api.Test;

import java.util.concurrent.atomic.AtomicInteger;

import static org.junit.jupiter.api.Assertions.assertEquals;

class WidgetRestorationTest {
    private final WidgetRestoration<StringBuilder> restoration = new WidgetRestoration<>();
    private final AtomicInteger captures = new AtomicInteger();

    private Runnable capture(StringBuilder widget) {
        captures.incrementAndGet();
        String original = widget.toString();
        return () -> widget.replace(0, widget.length(), original);
    }

    @Test void lateWidgetCapturesBeforeMutationAndKeepsOriginalAcrossFrames() {
        restoration.prepare(null, this::capture);
        assertEquals(0, captures.get());
        StringBuilder widget = new StringBuilder("native");
        restoration.prepare(widget, this::capture);
        widget.replace(0, widget.length(), "journal");
        restoration.prepare(widget, this::capture);
        restoration.clear();
        assertEquals("native", widget.toString());
        assertEquals(1, captures.get());
    }

    @Test void replacementRestoresOldWidgetAndMaintainsSeparateSnapshotForNewWidget() {
        StringBuilder one = new StringBuilder("original A"), two = new StringBuilder("original B");
        restoration.prepare(one, this::capture);
        one.setLength(0);
        restoration.prepare(two, this::capture);
        assertEquals("original A", one.toString());
        assertEquals("original B", two.toString());
        two.setLength(0);
        restoration.clear();
        assertEquals("original B", two.toString());
        assertEquals(2, captures.get());
    }
}
