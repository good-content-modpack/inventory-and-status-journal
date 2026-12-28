package com.goodcontent.statusjournal.presentation;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import org.joml.Matrix4fc;
import org.joml.Vector3f;

/** Render-local spatial lookup for fixed native slot rectangles in container coordinates. */
final class SlotLabelIndex {
    private static final int CELL = 18;
    private record Origin(int x, int y) {}
    private final Map<Long, List<Origin>> buckets = new HashMap<>();

    void add(int x, int y) {
        var origin = new Origin(x, y);
        for (int bx = Math.floorDiv(x, CELL); bx <= Math.floorDiv(x + CELL - 1, CELL); bx++) {
            for (int by = Math.floorDiv(y, CELL); by <= Math.floorDiv(y + CELL - 1, CELL); by++) {
                buckets.computeIfAbsent(key(bx, by), ignored -> new ArrayList<>()).add(origin);
            }
        }
    }

    boolean contains(float x, float y) {
        for (Origin origin : candidates(x, y)) {
            if (x >= origin.x && x < origin.x + CELL && y >= origin.y && y < origin.y + CELL) return true;
        }
        return false;
    }

    int candidateCount(float x, float y) { return candidates(x, y).size(); }

    private List<Origin> candidates(float x, float y) {
        return buckets.getOrDefault(key((int) Math.floor(x / CELL), (int) Math.floor(y / CELL)), List.of());
    }

    private static long key(int x, int y) { return ((long) x << 32) | (y & 0xffffffffL); }

    static Vector3f screenPosition(Matrix4fc pose, float x, float y) {
        return pose.transformPosition(x, y, 0, new Vector3f());
    }
}
