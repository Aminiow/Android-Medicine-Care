package com.aminio.medicare.model;

import com.aminio.medicare.model.Enums.MedicineCategory;
import java.math.BigDecimal;

/** A medicine owned by a profile. Never hard-deleted while dose history exists. */
public class Medicine {
    public long id;
    public long userId;
    public String name;
    public String genericName;
    public String brandName;
    public MedicineCategory category = MedicineCategory.TABLET;
    public String description;
    public String instructions;
    public String notes;
    public String imagePath;
    public BigDecimal doseAmount;
    public String doseUnit;
    public String administrationMethod;
    // Safety constraints (user-configured, never inferred)
    public BigDecimal maxDailyAmount;
    public Integer minIntervalMinutes;
    public String missedDoseInstructions;
    public boolean isActive = true;
    public boolean isPaused = false;
    public Long archivedAt;
    public long createdAt;
    public long updatedAt;

    public boolean isArchived() { return !isActive; }
    public boolean canGenerateDoses() { return isActive && !isPaused; }
}
