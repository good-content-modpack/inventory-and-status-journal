package com.bettercontent.betterjournalinventory.core;

import java.util.List;
import java.util.Objects;
import java.util.function.BiPredicate;
import java.util.function.ToIntFunction;
import java.util.function.UnaryOperator;

/**
 * Detached outbound dedup state only, never storage authority or a client prediction baseline.
 * A vanilla state ID need not advance when the server accepts correctly predicted contents.
 * Native adapters supply structural identity equality and copy mutable identity/NBT/capability data.
 * Binding/configuration keys must be immutable value identities; null configuration is permitted.
 */
public final class OutboundCountSnapshot<T> {
    private final Object binding;
    private final Object configuration;
    private final int state;
    private final List<T> slots;

    private OutboundCountSnapshot(Object binding, Object configuration, int state, List<T> slots) {
        this.binding = Objects.requireNonNull(binding);
        this.configuration = configuration;
        this.state = state;
        this.slots = List.copyOf(slots);
    }

    /** Detach each row, not just the list; callers must not retain live native stack/tag references. */
    public static <T> OutboundCountSnapshot<T> capture(Object binding, Object configuration, int state,
            List<T> slots, UnaryOperator<T> detach) {
        Objects.requireNonNull(detach);
        return new OutboundCountSnapshot<>(binding, configuration, state,
            slots.stream().map(detach).toList());
    }

    /** Exact ordered absolute IDs/full int counts; no aggregation of physical-cell aliases. */
    public boolean sameAs(OutboundCountSnapshot<T> previous, ToIntFunction<T> slotId,
            ToIntFunction<T> quantity, BiPredicate<T, T> sameNativeIdentity) {
        if (previous == null || state != previous.state
                || !Objects.equals(binding, previous.binding)
                || !Objects.equals(configuration, previous.configuration)
                || slots.size() != previous.slots.size()) return false;
        for (int index = 0; index < slots.size(); index++) {
            T current = slots.get(index), old = previous.slots.get(index);
            if (slotId.applyAsInt(current) != slotId.applyAsInt(old)
                    || quantity.applyAsInt(current) != quantity.applyAsInt(old)
                    || !sameNativeIdentity.test(current, old)) return false;
        }
        return true;
    }
}
