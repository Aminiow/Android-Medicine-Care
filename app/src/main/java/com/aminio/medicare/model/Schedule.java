package com.aminio.medicare.model;

import com.aminio.medicare.model.Enums.ScheduleType;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;

/** A dosing schedule for a medicine. */
public class Schedule {
    public long id;
    public long medicineId;
    public long userId;
    public ScheduleType scheduleType = ScheduleType.DAILY;
    public LocalDate startDate;
    public LocalDate endDate;      // inclusive, nullable
    public Integer intervalHours;  // required for INTERVAL
    public String timezone = "UTC";
    public boolean isActive = true;
    public long createdAt;
    public long updatedAt;

    // Loaded children (not columns of `schedules`)
    public List<Integer> weekdays = new ArrayList<>();       // 0=Mon..6=Sun
    public List<ScheduleTime> times = new ArrayList<>();
}
