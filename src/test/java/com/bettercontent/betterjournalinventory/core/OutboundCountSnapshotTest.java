package com.bettercontent.betterjournalinventory.core;

import org.junit.jupiter.api.Test;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import static org.junit.jupiter.api.Assertions.*;

class OutboundCountSnapshotTest {
    // Minecraft-free stand-in for the native adapter: structural tags, not object/toString equality.
    private record Cell(int slot, String item, Map<String, String> tag, int quantity) {}
    private static Cell cell(int slot, String item, int quantity) {
        return new Cell(slot, item, Map.of(), quantity);
    }
    private static OutboundCountSnapshot<Cell> snapshot(int state, List<Cell> cells) {
        return capture("bag/revision1/capacity120", "configuration1", state, cells);
    }
    private static OutboundCountSnapshot<Cell> capture(Object binding, Object configuration,
            int state, List<Cell> cells) {
        return OutboundCountSnapshot.capture(binding, configuration, state, cells,
            c -> new Cell(c.slot(), c.item(), new HashMap<>(c.tag()), c.quantity()));
    }
    private static boolean same(OutboundCountSnapshot<Cell> now, OutboundCountSnapshot<Cell> previous) {
        return now.sameAs(previous, Cell::slot, Cell::quantity,
            (a, b) -> a.item().equals(b.item()) && a.tag().equals(b.tag()));
    }

    @Test void firstSnapshotTransmitsAndSameStateStructurallyEqualSnapshotDeduplicates() {
        var before = snapshot(1, List.of(cell(137, "oak_log", 2), cell(138, "air", 0)));
        assertFalse(same(before, null));
        assertTrue(same(snapshot(1, List.of(cell(137, "oak_log", 2), cell(138, "air", 0))), before));
    }

    @Test void acceptedPredictionChangesSameStateContentsAndStillTransmits() {
        var before = snapshot(1, List.of(cell(137, "oak_log", 2), cell(138, "air", 0)));
        var after = snapshot(1, List.of(cell(137, "oak_log", 1), cell(138, "torch", 7)));
        assertFalse(same(after, before));
        assertTrue(same(snapshot(1, List.of(cell(137, "oak_log", 1), cell(138, "torch", 7))), after));
    }

    @Test void sameStateQuantityChangeAloneTransmitsWithoutIntOverflowOrByteTruncation() {
        var max = snapshot(1, List.of(cell(138, "stone", Integer.MAX_VALUE)));
        assertTrue(same(snapshot(1, List.of(cell(138, "stone", Integer.MAX_VALUE))), max));
        assertFalse(same(snapshot(1, List.of(cell(138, "stone", Integer.MAX_VALUE - 1))), max));
        assertFalse(same(snapshot(1, List.of(cell(138, "stone", 64))), max));
        assertFalse(same(snapshot(1, List.of(cell(138, "stone", 0))), max));
    }

    @Test void sameStateNativeItemOrNbtIdentityChangeTransmits() {
        var before = snapshot(1, List.of(new Cell(138, "torch", Map.of("run", "first"), 7)));
        assertFalse(same(snapshot(1, List.of(new Cell(138, "bowl", Map.of("run", "first"), 7))), before));
        assertFalse(same(snapshot(1, List.of(new Cell(138, "torch", Map.of("run", "second"), 7))), before));
        assertFalse(same(snapshot(1, List.of(cell(138, "torch", 7))), before));
    }

    @Test void structuralNbtEqualityIgnoresIndependentObjectAndMapInsertionOrder() {
        var first = new java.util.LinkedHashMap<String, String>();
        first.put("run", "first"); first.put("kind", "native");
        var second = new java.util.LinkedHashMap<String, String>();
        second.put("kind", "native"); second.put("run", "first");
        assertTrue(same(snapshot(1, List.of(new Cell(138, new String("torch"), second, 7))),
            snapshot(1, List.of(new Cell(138, "torch", first, 7)))));
    }

    @Test void absoluteIdShapeAndOrderChangesTransmitWithoutAliasAggregation() {
        var before = snapshot(1, List.of(cell(10, "stone", 64), cell(46, "stone", 64)));
        assertFalse(same(snapshot(1, List.of(cell(10, "stone", 64), cell(47, "stone", 64))), before));
        assertFalse(same(snapshot(1, List.of(cell(10, "stone", 64))), before));
        assertFalse(same(snapshot(1, List.of(cell(10, "stone", 64), cell(46, "stone", 64), cell(138, "air", 0))), before));
        assertFalse(same(snapshot(1, List.of(cell(46, "stone", 64), cell(10, "stone", 64))), before));
        assertTrue(same(snapshot(1, List.of(cell(10, "stone", 64), cell(46, "stone", 64))), before));
    }

    @Test void stateOnlyChangeIncludingWraparoundTransmits() {
        var cells = List.of(cell(138, "torch", 7));
        assertFalse(same(snapshot(2, cells), snapshot(1, cells)));
        assertFalse(same(snapshot(0, cells), snapshot(32767, cells)));
    }

    @Test void bindingOrConfigurationChangeTransmitsEvenWithSameStateAndCells() {
        var cells = List.of(cell(138, "torch", 7));
        var before = capture("bag/revision1", "config1", 1, cells);
        assertFalse(same(capture("bag/revision2", "config1", 1, cells), before));
        assertFalse(same(capture("bag/revision1", "config2", 1, cells), before));
        assertFalse(same(capture("bag/revision1", null, 1, cells), before));
        assertTrue(same(capture("bag/revision1", null, 1, cells), capture("bag/revision1", null, 1, cells)));
    }

    @Test void captureDetachesMutableIdentityAndListFromLiveSource() {
        var tags = new HashMap<String, String>(); tags.put("run", "original");
        var live = new ArrayList<Cell>(); live.add(new Cell(138, "torch", tags, 7));
        var captured = snapshot(1, live);
        tags.put("run", "changed"); live.clear();
        assertTrue(same(snapshot(1, List.of(new Cell(138, "torch", Map.of("run", "original"), 7))), captured));
        assertFalse(same(snapshot(1, List.of(new Cell(138, "torch", tags, 7))), captured));
    }

    @Test void blockedUnchangedSnapshotDeduplicatesAndNonPositiveChangesStillTransmitAuthority() {
        var full = List.of(cell(137, "stone", Integer.MAX_VALUE), cell(138, "stone", Integer.MAX_VALUE));
        assertTrue(same(snapshot(1, full), snapshot(1, full)));
        // Dedup does not choose UI destinations or discard decreases; existing intent logic does that.
        assertFalse(same(snapshot(1, List.of(cell(137, "stone", Integer.MAX_VALUE), cell(138, "stone", Integer.MAX_VALUE - 1))),
            snapshot(1, full)));
    }
}
