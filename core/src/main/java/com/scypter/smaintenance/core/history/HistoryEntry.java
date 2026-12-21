package com.scypter.smaintenance.core.history;

import com.scypter.smaintenance.core.message.Messages;
import com.scypter.smaintenance.core.time.TimeFormatter;

import java.util.Date;
import java.util.Map;

public final class HistoryEntry {
    public long at;
    public String scope;
    public String by;
    public String reason;
    public long durationMs;
    public long endedAt;
    public String endedBy;

    public HistoryEntry() {
    }

    public HistoryEntry(long at, String scope, String by, String reason, long durationMs) {
        this.at = at;
        this.scope = scope;
        this.by = by;
        this.reason = reason;
        this.durationMs = durationMs;
    }

    public Map<String, String> placeholders(Messages messages) {
        boolean ended = endedAt > 0;
        return Messages.ph("time", new Date(at).toString(),
                "server", String.valueOf(scope),
                "enabled_by", String.valueOf(by),
                "reason", reason == null || reason.isEmpty() ? "-" : reason,
                "time_left", durationMs > 0 ? TimeFormatter.format(durationMs) : "-",
                "actual", ended ? TimeFormatter.format(endedAt - at) : "-",
                "ended_by", !ended ? "-" : endedBy == null ? messages.plain("history-auto", "timer") : endedBy);
    }
}
