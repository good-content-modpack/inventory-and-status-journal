package com.bettercontent.betterjournalinventory.core;

import java.util.Objects;

/** Pure presentation state: identity, page anchor and reveal. Never changes logical inventory IDs. */
public final class StoragePages {
    private Object binding;
    private boolean initialized;
    private int capacity, pageSize = 1, page;

    /** New authoritative binding resets page zero; a resize retains the page containing the old first cell. */
    public void configure(Object binding, int capacity, int pageSize) {
        if (capacity < 0 || pageSize < 1) throw new IllegalArgumentException("invalid page capacity/size");
        int anchor = first();
        boolean reset = !initialized || !Objects.equals(this.binding, binding);
        this.binding = binding;
        this.capacity = capacity;
        this.pageSize = pageSize;
        initialized = true;
        page = reset ? 0 : Math.min(lastPage(), anchor / pageSize);
    }
    public int page() { return page; }
    public int size() { return pageSize; }
    public int count() { return capacity == 0 ? 1 : (capacity - 1) / pageSize + 1; }
    private int lastPage() { return count() - 1; }
    public int first() { return page * pageSize; }
    public int end() { return (int) Math.min((long) capacity, (long) first() + pageSize); }
    public boolean visible(int storageIndex) { return storageIndex >= first() && storageIndex < end(); }
    public boolean move(int direction) {
        int next = (int) Math.max(0, Math.min((long) lastPage(), (long) page + direction));
        boolean changed = next != page;
        page = next;
        return changed;
    }
    /** Only call for an authoritative destination of an explicit pending player action. */
    public boolean reveal(int storageIndex) {
        if (storageIndex < 0 || storageIndex >= capacity) return false;
        int next = storageIndex / pageSize;
        boolean changed = next != page;
        page = next;
        return changed;
    }
}
