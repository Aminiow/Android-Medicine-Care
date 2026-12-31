package com.aminio.medicare.model;

import java.math.BigDecimal;
import java.time.LocalTime;

/** A single time-of-day entry within a schedule. */
public class ScheduleTime {
    public long id;
    public long scheduleId;
    public LocalTime scheduledTime;
    public BigDecimal doseAmount;
    public String doseUnit;
    public String instructions;
}
