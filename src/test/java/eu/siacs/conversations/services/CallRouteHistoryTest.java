package eu.siacs.conversations.services;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;

import org.junit.Test;

public class CallRouteHistoryTest {
    @Test
    public void learnsOnlyFromThreeMostRecentCalls() {
        assertFalse(CallRouteHistory.prefersSpeaker("SS"));
        assertFalse(CallRouteHistory.prefersSpeaker("SNS"));
        assertTrue(CallRouteHistory.prefersSpeaker(CallRouteHistory.append("NSS", true)));
        assertEquals("SSN", CallRouteHistory.append("SSS", false));
        assertFalse(CallRouteHistory.prefersSpeaker("SSN"));
    }

    @Test
    public void usesTimeNotToggleCount() {
        final var sample = new CallRouteHistory.Sample();
        sample.start(100, true, false);
        sample.route(200, true, true);
        sample.route(900, true, false);
        assertEquals(Boolean.TRUE, sample.finish(1100));
        assertNull(sample.finish(1200));
    }

    @Test
    public void aTieAndHeadsetTimeDoNotCountAsSpeaker() {
        final var sample = new CallRouteHistory.Sample();
        sample.start(100, true, true);
        sample.route(600, true, false);
        assertEquals(Boolean.FALSE, sample.finish(1100));
    }

    @Test
    public void ignoresCallsWithoutAConfirmedRoute() {
        final var sample = new CallRouteHistory.Sample();
        assertNull(sample.finish(50));
        sample.start(100, false, false);
        assertNull(sample.finish(500));
    }
}
