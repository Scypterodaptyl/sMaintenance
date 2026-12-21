package com.scypter.smaintenance.core.time;

import org.junit.jupiter.api.Test;

import java.util.TimeZone;

import static org.junit.jupiter.api.Assertions.*;

class StartTimeTest {
    static final TimeZone UTC = TimeZone.getTimeZone("UTC");
    static final long NOON = 12 * 3_600_000L;

    @Test void durationStillWorks() {
        assertEquals(7_200_000L, StartTime.parseDelay("2h", NOON, UTC));
    }

    @Test void laterToday() {
        assertEquals(6 * 3_600_000L, StartTime.parseDelay("18:00", NOON, UTC));
        assertEquals(6 * 3_600_000L, StartTime.parseDelay("18:00", NOON - 3 * 3_600_000L, TimeZone.getTimeZone("GMT+3")));
    }

    @Test void pastOrNowMeansTomorrow() {
        assertEquals(21 * 3_600_000L, StartTime.parseDelay("9:00", NOON, UTC));
        assertEquals(24 * 3_600_000L, StartTime.parseDelay("12:00", NOON, UTC));
    }

    @Test void rejectsBadClock() {
        for (String bad : new String[]{"24:00", "12:60", "12:5", "12:", "abc", ""}) {
            assertThrows(IllegalArgumentException.class, () -> StartTime.parseDelay(bad, NOON, UTC), bad);
        }
    }
}
