package com.goodcontent.statusjournal;

import com.goodcontent.statusjournal.diagnostics.PlaytestLog;
import java.util.ArrayList;
import java.util.Properties;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;
import static com.goodcontent.statusjournal.NativeOpenRequest.Response.*;

/** Deterministic client handoff lifecycle, not a rendered/native-interaction verdict. */
class NativeOpenRequestTest {
    @Test void diagnosticAttemptsAreLocalAndTimedOutNativeResponsesAreNotSuccesses() {
        var records = new ArrayList<String>();
        PlaytestLog.Sink sink = new PlaytestLog.Sink() {
            public boolean enabled(String category, String level) { return true; }
            public void write(String category, String level, String message) { records.add(message); }
        };
        var request = new NativeOpenRequest(new PlaytestLog("status_journal", sink, () -> 0, new Properties()));
        assertTrue(request.begin(0));
        for (int i = 0; i < 100; i++) assertTrue(request.waiting());
        assertEquals(1, records.size());
        assertTrue(request.expire(NativeOpenRequest.TIMEOUT_NANOS));
        assertEquals(DRAIN_THEN_VANILLA, request.acceptResponse(NativeOpenRequest.TIMEOUT_NANOS));
        assertEquals(3, records.size());
        assertTrue(records.get(1).contains("reason=timeout"));
        assertTrue(records.get(2).contains("result=drained"));
        assertTrue(records.get(2).contains("local_attempt=1"));
        assertTrue(request.begin(4_000_000_000L));
        assertEquals(ACCEPT, request.acceptResponse(4_000_000_001L));
        assertTrue(records.get(4).contains("local_attempt=2"));
        assertTrue(records.get(4).contains("reason=native_response"));
    }

    @Test void nativeReplyCompletesExactlyOneRequestAndAllowsReopening() {
        var request = new NativeOpenRequest();
        assertTrue(request.begin(100));
        assertTrue(request.waiting());
        assertFalse(request.begin(101));
        assertEquals(ACCEPT, request.acceptResponse(101));
        assertFalse(request.outstanding());
        assertTrue(request.begin(102));
    }

    @Test void noFixedDelayBeforeAcceptingAnImmediateReply() {
        var request = new NativeOpenRequest();
        request.begin(0);
        assertEquals(ACCEPT, request.acceptResponse(1));
        assertFalse(request.expire(NativeOpenRequest.TIMEOUT_NANOS));
    }

    @Test void timeoutFallsBackOnceAndCannotMistakeALateReplyForANewRequest() {
        var request = new NativeOpenRequest();
        request.begin(20);
        assertFalse(request.expire(19 + NativeOpenRequest.TIMEOUT_NANOS));
        assertTrue(request.expire(20 + NativeOpenRequest.TIMEOUT_NANOS));
        assertFalse(request.waiting());
        assertTrue(request.outstanding());
        assertFalse(request.expire(Long.MAX_VALUE));
        assertFalse(request.begin(21 + NativeOpenRequest.TIMEOUT_NANOS));
        assertEquals(DRAIN_THEN_VANILLA, request.acceptResponse(21 + NativeOpenRequest.TIMEOUT_NANOS), "Close the exact late menu before opening fallback");
        assertTrue(request.begin(22 + NativeOpenRequest.TIMEOUT_NANOS));
        assertEquals(ACCEPT, request.acceptResponse(23 + NativeOpenRequest.TIMEOUT_NANOS));
    }

    @Test void escapeSecondInventoryPressAndForeignScreensDrainInsteadOfReopening() {
        for (String reason : new String[] {"escape", "inventory", "backpack", "pause", "death"}) {
            var request = new NativeOpenRequest();
            request.begin(0);
            request.abandon();
            request.abandon();
            assertFalse(request.waiting(), reason);
            assertFalse(request.expire(NativeOpenRequest.TIMEOUT_NANOS), reason);
            assertFalse(request.begin(1), reason);
            assertEquals(DRAIN, request.acceptResponse(1), reason);
            assertFalse(request.outstanding(), reason);
            assertTrue(request.begin(2), reason);
        }
    }

    @Test void newConnectionResetsBothWaitingAndDrainingRequests() {
        var request = new NativeOpenRequest();
        request.begin(0);
        request.abandon();
        request.reset();
        assertFalse(request.outstanding());
        assertTrue(request.begin(1));
        assertEquals(ACCEPT, request.acceptResponse(1));
        request.begin(2);
        request.reset();
        assertFalse(request.waiting());
        assertFalse(request.outstanding());
        assertFalse(request.expire(Long.MAX_VALUE));
        assertTrue(request.begin(3));
    }

    @Test void sameConnectionWorldOrPlayerReplacementMustStillDrainAnOldReply() {
        var request = new NativeOpenRequest();
        request.begin(0);
        request.abandon();
        assertTrue(request.outstanding());
        assertFalse(request.begin(1));
        assertEquals(DRAIN, request.acceptResponse(1));
        assertTrue(request.begin(2));
    }

    @Test void nativeHotkeyAndOtherUnsolicitedOpensAreUntouchedWhenIdle() {
        var request = new NativeOpenRequest();
        assertEquals(ACCEPT, request.acceptResponse(0));
        request.abandon();
        assertFalse(request.outstanding());
        assertEquals(ACCEPT, request.acceptResponse(1));
    }

    @Test void responseAtDeadlineBeforeNextTickDrainsThenFallsBackExactlyOnce() {
        var request = new NativeOpenRequest();
        assertTrue(request.begin(5));
        assertEquals(DRAIN_THEN_VANILLA, request.acceptResponse(5 + NativeOpenRequest.TIMEOUT_NANOS));
        assertFalse(request.expire(6 + NativeOpenRequest.TIMEOUT_NANOS));
        assertFalse(request.outstanding());
        assertTrue(request.begin(7 + NativeOpenRequest.TIMEOUT_NANOS));
    }

    @Test void secondInventoryRequestDefersAndEscapeOrForeignScreenCancelsItsFallback() {
        var request = new NativeOpenRequest();
        assertTrue(request.begin(0));
        assertTrue(request.deferVanilla());
        assertFalse(request.deferVanilla());
        assertEquals(DRAIN_THEN_VANILLA, request.acceptResponse(2));
        assertTrue(request.begin(3));
        assertTrue(request.deferVanilla());
        request.abandon();
        assertEquals(DRAIN, request.acceptResponse(4));
    }

    @Test void monotonicDeadlineSupportsNegativeNanoTimeAndWraparound() {
        var request = new NativeOpenRequest();
        long start = Long.MAX_VALUE - 100;
        assertTrue(request.begin(start));
        assertFalse(request.expire(start + NativeOpenRequest.TIMEOUT_NANOS - 1));
        assertTrue(request.expire(start + NativeOpenRequest.TIMEOUT_NANOS));
    }
}
