package com.nstut.machinometry.core;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

class RateTrackerTest {
    @Test void samplesCompletedWorldTicksRegardlessOfTickerOrder() {
        RateTracker tracker = new RateTracker();
        tracker.recordCommitted(40, 10);
        tracker.tick(10);
        assertEquals(0, tracker.lastTick());
        tracker.recordCommitted(40, 10);
        tracker.recordCommitted(7, 11);
        tracker.tick(11);
        assertEquals(80, tracker.lastTick());
        tracker.tick(12);
        assertEquals(7, tracker.lastTick());
        tracker.tick(16);
        assertEquals(0, tracker.lastTick());
        assertEquals(87, tracker.total());
    }

    @Test
    void recordsCommittedTransferAndNormalizesWarmupWindow() {
        RateTracker tracker = new RateTracker();
        tracker.recordCommitted(5);
        tracker.tick();
        assertEquals(5, tracker.lastTick());
        assertEquals(100.0, tracker.oneSecondRate(), 0.0001);
        assertEquals(5, tracker.total());
    }

    @Test
    void oneSecondWindowTracksLastTwentyTicks() {
        RateTracker tracker = new RateTracker();
        for (int tick = 0; tick < 40; tick++) {
            tracker.recordCommitted(2);
            tracker.tick();
        }
        assertEquals(40.0, tracker.oneSecondRate(), 0.0001);
        assertEquals(40.0, tracker.tenSecondRate(), 0.0001);
        assertEquals(80, tracker.total());
        assertEquals(2, tracker.peakTick());
    }

    @Test
    void rejectsNonPositiveMeasurementsAndSaturatesTotal() {
        RateTracker tracker = new RateTracker();
        tracker.recordCommitted(-1);
        tracker.recordCommitted(0);
        assertEquals(0, tracker.total());
        tracker.restoreTotal(Long.MAX_VALUE - 1);
        tracker.recordCommitted(5);
        assertEquals(Long.MAX_VALUE, tracker.total());
    }

    @Test
    void windowCanExceedLongWithoutBiasingRateOrSurvivingEviction() {
        RateTracker tracker = new RateTracker();
        for (int i = 0; i < 205; i++) {
            tracker.recordCommitted(Long.MAX_VALUE);
            tracker.tick();
        }
        assertEquals(Long.MAX_VALUE * 20.0, tracker.oneSecondRate());
        assertEquals(Long.MAX_VALUE * 20.0, tracker.tenSecondRate());
        for (int i = 0; i < 200; i++) {
            tracker.recordCommitted(3);
            tracker.tick();
        }
        assertEquals(60.0, tracker.oneSecondRate());
        assertEquals(60.0, tracker.tenSecondRate());
        tracker.resetRates();
        assertEquals(0.0, tracker.oneSecondRate());
        assertEquals(0.0, tracker.tenSecondRate());
        assertEquals(Long.MAX_VALUE, tracker.total());
    }
}
