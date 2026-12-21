package com.scypter.smaintenance.core.history;

import com.scypter.smaintenance.core.message.Messages;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.*;

class HistoryLogTest {
    final Messages messages = new Messages(Messages.ph("history-auto", "auto"), "");

    @Test void closesNewestEntryOfScope() {
        HistoryLog log = new HistoryLog(new ArrayList<HistoryEntry>(), 50);
        log.add(new HistoryEntry(1_000, "a", "x", "r", 0));
        log.add(new HistoryEntry(2_000, "a", "x", "r", 60_000));
        log.add(new HistoryEntry(3_000, "b", "x", "r", 0));
        log.close("a", 92_000, null);
        Map<String, String> ph = log.last(2).get(1).placeholders(messages);
        assertEquals("1m", ph.get("time_left"));
        assertEquals("1m 30s", ph.get("actual"));
        assertEquals("auto", ph.get("ended_by"));
        assertEquals(0, log.last(1).get(0).endedAt);
        assertEquals(0, log.last(3).get(2).endedAt);
    }

    @Test void oldEntryHasNoActual() {
        Map<String, String> ph = new HistoryEntry(1_000, "a", "x", "", 0).placeholders(messages);
        assertEquals("-", ph.get("actual"));
        assertEquals("-", ph.get("ended_by"));
        assertEquals("-", ph.get("reason"));
    }
}
