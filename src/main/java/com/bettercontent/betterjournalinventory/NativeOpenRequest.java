package com.bettercontent.betterjournalinventory;

/** One native open in flight. Curios has no request nonce, so abandoned replies must drain
 * before another automatic request can be sent. Contains no inventory or menu state. */
final class NativeOpenRequest {
    static final long TIMEOUT_NANOS = 3_000_000_000L;
    private enum State { IDLE, WAITING, DRAINING }
    private State state = State.IDLE;
    private long startedAt;

    boolean begin(long now) {
        if (state != State.IDLE) return false;
        state = State.WAITING;
        startedAt = now;
        return true;
    }

    boolean waiting() { return state == State.WAITING; }
    boolean outstanding() { return state != State.IDLE; }
    void abandon() { if (waiting()) state = State.DRAINING; }

    boolean expire(long now) {
        if (!waiting() || now - startedAt < TIMEOUT_NANOS) return false;
        abandon();
        return true;
    }

    /** Unsolicited native opens are untouched; abandoned replies are closed, never displayed. */
    boolean acceptResponse() {
        boolean accept = state != State.DRAINING;
        reset();
        return accept;
    }

    void reset() { state = State.IDLE; startedAt = 0; }
}
