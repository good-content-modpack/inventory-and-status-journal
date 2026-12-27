package com.goodcontent.statusjournal;

import java.util.function.Function;

/** Capture before first mutation and restore that exact widget, not a later replacement. */
final class WidgetRestoration<T> {
    private T widget;
    private Runnable restore;

    void prepare(T next, Function<T, Runnable> capture) {
        if (next == widget) return;
        clear();
        if (next != null) {
            restore = capture.apply(next);
            widget = next;
        }
    }

    void clear() {
        Runnable previous = restore;
        widget = null;
        restore = null;
        if (previous != null) previous.run();
    }
}
