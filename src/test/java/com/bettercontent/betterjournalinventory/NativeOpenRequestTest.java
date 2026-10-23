package com.bettercontent.betterjournalinventory;

import com.bettercontent.betterjournalinventory.diagnostics.PlaytestLog;
import java.util.ArrayList;
import java.util.Properties;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

/** Deterministic client handoff lifecycle, not a rendered/native-interaction verdict. */
class NativeOpenRequestTest {
    @Test void diagnosticAttemptsAreLocalAndTimedOutNativeResponsesAreNotSuccesses() {
        var records = new ArrayList<String>();
        PlaytestLog.Sink sink = new PlaytestLog.Sink() {
            public boolean enabled(String category, String level) { return true; }
            public void write(String category, String level, String message) { records.add(message); }
        };
        var request = new NativeOpenRequest(new PlaytestLog("better_journal_inventory", sink, () -> 0, new Properties()));
        assertTrue(request.begin(0));
        for (int i = 0; i < 100; i++) assertTrue(request.waiting());
        assertEquals(1, records.size());
        assertTrue(request.expire(NativeOpenRequest.TIMEOUT_NANOS));
        assertFalse(request.acceptResponse());
        assertEquals(3, records.size());
        assertTrue(records.get(1).contains("reason=timeout"));
        assertTrue(records.get(2).contains("result=drained"));
        assertTrue(records.get(2).contains("local_attempt=1"));
        assertTrue(request.begin(4_000_000_000L));
        assertTrue(request.acceptResponse());
        assertTrue(records.get(4).contains("local_attempt=2"));
        assertTrue(records.get(4).contains("reason=native_response"));
    }

    @Test void nativeReplyCompletesExactlyOneRequestAndAllowsReopening() {
        var request = new NativeOpenRequest();
        assertTrue(request.begin(100));
        assertTrue(request.waiting());
        assertFalse(request.begin(101));
        assertTrue(request.acceptResponse());
        assertFalse(request.outstanding());
        assertTrue(request.begin(102));
    }

    @Test void noFixedDelayBeforeAcceptingAnImmediateReply() {
        var request = new NativeOpenRequest();
        request.begin(0);
        assertTrue(request.acceptResponse());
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
        assertFalse(request.acceptResponse(), "Timed-out menu must close without rendering");
        assertTrue(request.begin(22 + NativeOpenRequest.TIMEOUT_NANOS));
        assertTrue(request.acceptResponse());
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
            assertFalse(request.acceptResponse(), reason);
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
        assertTrue(request.acceptResponse());
        request.begin(2);
        request.reset();
        assertFalse(request.waiting());
        assertFalse(request.expire(Long.MAX_VALUE));
    }

    @Test void sameConnectionWorldOrPlayerReplacementMustStillDrainAnOldReply() {
        var request = new NativeOpenRequest();
        request.begin(0);
        request.abandon();
        assertTrue(request.outstanding());
        assertFalse(request.begin(1));
        assertFalse(request.acceptResponse());
        assertTrue(request.begin(2));
    }

    @Test void nativeHotkeyAndOtherUnsolicitedOpensAreUntouchedWhenIdle() {
        var request = new NativeOpenRequest();
        assertTrue(request.acceptResponse());
        request.abandon();
        assertFalse(request.outstanding());
        assertTrue(request.acceptResponse());
    }

    @Test void monotonicDeadlineSupportsNegativeNanoTimeAndWraparound() {
        var request = new NativeOpenRequest();
        long start = Long.MAX_VALUE - 100;
        assertTrue(request.begin(start));
        assertFalse(request.expire(start + NativeOpenRequest.TIMEOUT_NANOS - 1));
        assertTrue(request.expire(start + NativeOpenRequest.TIMEOUT_NANOS));
    }
}
