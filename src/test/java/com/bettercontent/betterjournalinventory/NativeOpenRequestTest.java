package com.bettercontent.betterjournalinventory;

import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

/** Deterministic client handoff lifecycle, not a rendered/native-interaction verdict. */
class NativeOpenRequestTest {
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
