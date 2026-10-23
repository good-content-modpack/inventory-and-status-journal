package com.bettercontent.betterjournalinventory;

import com.bettercontent.betterjournalinventory.diagnostics.PlaytestDiagnostics;
import com.bettercontent.betterjournalinventory.diagnostics.PlaytestLog;

/** One native open in flight. Curios has no request nonce, so abandoned replies must drain
 * before another automatic request can be sent. Contains no inventory or menu state. */
final class NativeOpenRequest {
    static final long TIMEOUT_NANOS = 3_000_000_000L;
    private enum State { IDLE, WAITING, DRAINING }
    private State state = State.IDLE;
    private long startedAt;
    private long attempt;
    private final PlaytestLog diagnostics;
    NativeOpenRequest() { this(PlaytestDiagnostics.LOG); }
    NativeOpenRequest(PlaytestLog diagnostics) { this.diagnostics = diagnostics; }

    boolean begin(long now) {
        if (state != State.IDLE) { outcome("rejected", "outstanding_native_reply"); return false; }
        state = State.WAITING;
        startedAt = now;
        attempt++;
        outcome("waiting", "local_request_admitted");
        return true;
    }

    boolean waiting() { return state == State.WAITING; }
    boolean outstanding() { return state != State.IDLE; }
    void abandon() {
        if (waiting()) { state = State.DRAINING; outcome("draining", "abandoned"); }
    }

    boolean expire(long now) {
        if (!waiting() || now - startedAt < TIMEOUT_NANOS) return false;
        state = State.DRAINING;
        outcome("draining", "timeout");
        return true;
    }

    /** Unsolicited native opens are untouched; abandoned replies are closed, never displayed. */
    boolean acceptResponse() {
        boolean accept = state != State.DRAINING;
        outcome(accept ? "accepted" : "drained", state == State.IDLE ? "unsolicited_native_open"
                : accept ? "native_response" : "abandoned_native_response");
        state = State.IDLE;
        startedAt = 0;
        return accept;
    }

    void reset() {
        if (state != State.IDLE) outcome("reset", "connection_context_changed");
        state = State.IDLE; startedAt = 0;
    }

    private void outcome(String result, String reason) {
        if (diagnostics.enabled("opening")) {
            diagnostics.event("opening", "inventory.native_open", "client", result, reason,
                    () -> PlaytestLog.fields("local_attempt", attempt, "state", state));
        }
    }
}
