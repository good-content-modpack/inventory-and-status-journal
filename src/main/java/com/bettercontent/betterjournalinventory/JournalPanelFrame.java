package com.bettercontent.betterjournalinventory;

import java.util.function.Supplier;

/** One immutable snapshot and one successful base draw per render invocation. */
public final class JournalPanelFrame {
    private JournalPanelLayout layout;
    private boolean drawn;
    public JournalPanelLayout snapshot(Supplier<JournalPanelLayout> compute) {
        if (layout == null) layout = compute.get();
        return layout;
    }
    public boolean drawn() { return drawn; }
    public void markDrawn() { drawn = true; }
}
