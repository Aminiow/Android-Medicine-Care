package com.aminio.medicare.model;

import com.aminio.medicare.model.Enums.DoseStatus;
import java.math.BigDecimal;

/** The central record of a scheduled dose and what happened with it. */
public class DoseEvent {
    public long id;
    public long medicineId;
    public Long scheduleId;
    public Long scheduleTimeId;
    public long userId;
    public long scheduledAt;        // epoch millis UTC, immutable
    public DoseStatus status = DoseStatus.UPCOMING;
    public Long actualTakenAt;
    public Long markedForgottenAt;
    public Long markedSkippedAt;
    public BigDecimal quantityConsumed;
    public String quantityConsumedUnit;
    public String notes;
    public boolean isManual;
    public long createdAt;
    public long updatedAt;

    // Joined display field (populated by queries, not a column)
    public String medicineName;

    public boolean isActed() {
        return status == DoseStatus.TAKEN || status == DoseStatus.FORGOTTEN
                || status == DoseStatus.SKIPPED;
    }
}
