package com.scypter.smaintenance.core;

import com.scypter.smaintenance.core.state.MaintenanceState;

public interface MaintenanceListener {
    void onEnabled(MaintenanceState state);

    void onDisabled(MaintenanceState state, boolean automatic, String by);

    void onScheduled(MaintenanceState state);

    void onScheduleCancelled();

    void onWarning(long remainingMillis);

    void onChanged();

    default void onEndWarning(long remainingMillis) {
    }

    default void onOverdue(MaintenanceState state) {
    }

    default void onEdited(MaintenanceState state, String by, String what) {
    }
}
