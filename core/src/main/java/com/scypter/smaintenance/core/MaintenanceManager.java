package com.scypter.smaintenance.core;

import com.scypter.smaintenance.core.state.MaintenanceState;
import com.scypter.smaintenance.core.time.TimeFormatter;

public final class MaintenanceManager {
    private final TimeSource time;
    private final MaintenanceState state;
    private final MaintenanceListener listener;
    private final long[] warningSeconds;
    private long lastWarnedSeconds = Long.MAX_VALUE;
    private long[] endWarningSeconds = new long[0];
    private boolean waitAtEnd;
    private long lastEndWarnedSeconds = Long.MAX_VALUE;

    public MaintenanceManager(TimeSource time, MaintenanceState state, MaintenanceListener listener, long[] warningSeconds) {
        this.time = time;
        this.state = state;
        this.listener = listener;
        this.warningSeconds = warningSeconds;
    }

    public synchronized void configureEnd(long[] warningSeconds, boolean wait) {
        this.endWarningSeconds = warningSeconds.clone();
        this.waitAtEnd = wait;
    }

    public synchronized boolean enable(String by, long durationMillis, String reason) {
        if (state.isEnabled()) {
            return false;
        }
        applyEnable(by, durationMillis, reason);
        return true;
    }

    private void applyEnable(String by, long durationMillis, String reason) {
        state.setEnabled(true);
        state.setEnabledBy(by);
        state.setReason(reason);
        applyEnd(durationMillis > 0 ? time.now() + durationMillis : 0);
        listener.onEnabled(state.copy());
        listener.onChanged();
    }

    private void applyEnd(long endAt) {
        state.setEndAt(endAt);
        state.setOverdue(false);
        lastEndWarnedSeconds = endAt > 0 ? seconds(endAt - time.now()) : Long.MAX_VALUE;
    }

    public synchronized boolean disable(String by) {
        if (!state.isEnabled()) {
            return false;
        }
        applyDisable(by, false);
        return true;
    }

    private void applyDisable(String by, boolean automatic) {
        state.setEnabled(false);
        applyEnd(0);
        listener.onDisabled(state.copy(), automatic, by);
        listener.onChanged();
    }

    public synchronized boolean schedule(String by, long delayMillis, long durationMillis, String reason) {
        if (delayMillis <= 0) {
            return false;
        }
        state.setScheduledStart(time.now() + delayMillis);
        state.setScheduledDuration(durationMillis);
        state.setScheduledReason(reason);
        state.setScheduledBy(by);
        lastWarnedSeconds = Long.MAX_VALUE;
        listener.onScheduled(state.copy());
        listener.onChanged();
        return true;
    }

    public synchronized boolean cancelSchedule() {
        if (state.getScheduledStart() <= 0) {
            return false;
        }
        clearSchedule();
        listener.onScheduleCancelled();
        listener.onChanged();
        return true;
    }

    private void clearSchedule() {
        state.setScheduledStart(0);
        state.setScheduledDuration(0);
        state.setScheduledReason(null);
        state.setScheduledBy(null);
    }

    public synchronized boolean extend(long millis) {
        return extend(null, millis);
    }

    public synchronized boolean extend(String by, long millis) {
        if (!state.isEnabled() || millis <= 0 || (state.getEndAt() <= 0 && !state.isOverdue())) {
            return false;
        }
        long from = state.isOverdue() ? time.now() : state.getEndAt();
        long next = from + millis;
        if (next < from) {
            return false;
        }
        editEnd(by, next);
        return true;
    }

    public synchronized boolean shorten(String by, long millis) {
        if (millis <= 0 || timeLeft() <= millis) {
            return false;
        }
        editEnd(by, state.getEndAt() - millis);
        return true;
    }

    public synchronized boolean setTimeLeft(String by, long millis) {
        if (!state.isEnabled()) {
            return false;
        }
        editEnd(by, millis > 0 ? time.now() + millis : 0);
        return true;
    }

    public synchronized boolean setReason(String by, String reason) {
        if (!state.isEnabled()) {
            return false;
        }
        state.setReason(reason);
        listener.onEdited(state.copy(), by, "reason=" + reason);
        listener.onChanged();
        return true;
    }

    private void editEnd(String by, long endAt) {
        applyEnd(endAt);
        listener.onEdited(state.copy(), by, "time_left=" + (endAt > 0 ? TimeFormatter.format(endAt - time.now()) : "-"));
        listener.onChanged();
    }

    public synchronized void tick() {
        long now = time.now();
        if (state.isEnabled() && state.getEndAt() > 0) {
            if (now < state.getEndAt()) {
                warnEnd(state.getEndAt() - now);
            } else if (waitAtEnd) {
                applyEnd(0);
                state.setOverdue(true);
                listener.onOverdue(state.copy());
                listener.onChanged();
            } else {
                applyDisable(null, true);
            }
        }
        long start = state.getScheduledStart();
        if (start > 0) {
            long left = start - now;
            if (left <= 0) {
                String by = state.getScheduledBy();
                String reason = state.getScheduledReason();
                long duration = state.getScheduledDuration();
                clearSchedule();
                if (!state.isEnabled()) {
                    applyEnable(by, duration, reason);
                } else {
                    listener.onChanged();
                }
            } else {
                warn(left);
            }
        }
    }

    private void warn(long leftMillis) {
        long mark = dueMark(warningSeconds, seconds(leftMillis), lastWarnedSeconds);
        if (mark >= 0) {
            lastWarnedSeconds = mark;
            listener.onWarning(leftMillis);
        }
    }

    private void warnEnd(long leftMillis) {
        long mark = dueMark(endWarningSeconds, seconds(leftMillis), lastEndWarnedSeconds);
        if (mark >= 0) {
            lastEndWarnedSeconds = mark;
            listener.onEndWarning(leftMillis);
        }
    }

    private static long seconds(long millis) {
        return (millis + 999) / 1000;
    }

    private static long dueMark(long[] marks, long leftSeconds, long lastWarned) {
        long best = -1;
        for (long mark : marks) {
            if (leftSeconds <= mark && mark < lastWarned && (best < 0 || mark < best)) {
                best = mark;
            }
        }
        return best;
    }

    public synchronized MaintenanceState snapshot() {
        return state.copy();
    }

    public synchronized boolean isEnabled() {
        return state.isEnabled();
    }

    public synchronized long timeLeft() {
        if (!state.isEnabled() || state.getEndAt() <= 0) {
            return 0;
        }
        return Math.max(0, state.getEndAt() - time.now());
    }

    public synchronized long startsIn() {
        if (state.getScheduledStart() <= 0) {
            return 0;
        }
        return Math.max(0, state.getScheduledStart() - time.now());
    }
}
