package com.goodcontent.statusjournal;

import com.goodcontent.statusjournal.diagnostics.PlaytestDiagnostics;
import com.goodcontent.statusjournal.diagnostics.PlaytestLog;

/** One native open in flight. Curios has no request nonce, so abandoned replies must drain
 * before another automatic request can be sent. Contains no inventory or menu state. */
final class NativeOpenRequest {
    static final long TIMEOUT_NANOS = 3_000_000_000L;
    private enum State { IDLE, WAITING, DRAINING }
    enum Response { ACCEPT, DRAIN, DRAIN_THEN_VANILLA }
    private State state = State.IDLE;
    private boolean vanillaRequested;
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
        vanillaRequested = false;
        if (waiting()) { state = State.DRAINING; outcome("draining", "abandoned"); }
    }

    /** A second inventory press requests vanilla, but may not expose interactive slots before a native close. */
    boolean deferVanilla() {
        if (!outstanding() || vanillaRequested) return false;
        state = State.DRAINING;
        vanillaRequested = true;
        outcome("draining", "vanilla_requested");
        return true;
    }

    boolean expire(long now) {
        if (!waiting() || now - startedAt < TIMEOUT_NANOS) return false;
        state = State.DRAINING;
        vanillaRequested = true;
        outcome("draining", "timeout");
        return true;
    }

    /** Unsolicited native opens are untouched; abandoned replies are closed, never displayed. */
    Response acceptResponse(long now) {
        expire(now); // A queued reply can be processed before the next END tick after a stall.
        Response response = state != State.DRAINING ? Response.ACCEPT
                : vanillaRequested ? Response.DRAIN_THEN_VANILLA : Response.DRAIN;
        boolean accept = response == Response.ACCEPT;
        outcome(accept ? "accepted" : "drained", state == State.IDLE ? "unsolicited_native_open"
                : accept ? "native_response" : "abandoned_native_response");
        clear();
        return response;
    }

    void reset() {
        if (state != State.IDLE) outcome("reset", "connection_context_changed");
        clear();
    }

    private void clear() { state = State.IDLE; startedAt = 0; vanillaRequested = false; }

    private void outcome(String result, String reason) {
        if (diagnostics.enabled("opening")) {
            diagnostics.event("opening", "inventory.native_open", "client", result, reason,
                    () -> PlaytestLog.fields("local_attempt", attempt, "state", state));
        }
    }
}
