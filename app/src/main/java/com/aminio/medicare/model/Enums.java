package com.aminio.medicare.model;

/** String-backed enum helpers mirroring the Main5 SQLAlchemy enums. */
public final class Enums {
    private Enums() {}

    public enum UserRole {
        USER("user"), ADMIN("admin"), OWNER("owner");
        public final String code;
        UserRole(String c) { code = c; }
        public static UserRole fromCode(String c) {
            for (UserRole r : values()) if (r.code.equals(c)) return r;
            return USER;
        }
        public boolean isAdmin() { return this == ADMIN || this == OWNER; }
        public boolean isOwner() { return this == OWNER; }
    }

    public enum AccountStatus {
        ACTIVE("active"), SUSPENDED("suspended"), DISABLED("disabled");
        public final String code;
        AccountStatus(String c) { code = c; }
        public static AccountStatus fromCode(String c) {
            for (AccountStatus s : values()) if (s.code.equals(c)) return s;
            return ACTIVE;
        }
    }

    public enum MedicineCategory {
        TABLET("tablet"), CAPSULE("capsule"), SYRUP("syrup"), LIQUID("liquid"),
        INJECTION("injection"), CREAM("cream"), OINTMENT("ointment"), DROPS("drops"),
        SPRAY("spray"), INHALER("inhaler"), POWDER("powder"), OTHER("other");
        public final String code;
        MedicineCategory(String c) { code = c; }
        public static MedicineCategory fromCode(String c) {
            for (MedicineCategory v : values()) if (v.code.equals(c)) return v;
            return TABLET;
        }
    }

    public enum ScheduleType {
        WEEKDAYS("weekdays"), DAILY("daily"), TIMES("times"),
        FREQUENCY("frequency"), INTERVAL("interval");
        public final String code;
        ScheduleType(String c) { code = c; }
        public static ScheduleType fromCode(String c) {
            for (ScheduleType v : values()) if (v.code.equals(c)) return v;
            return DAILY;
        }
    }

    public enum DoseStatus {
        UPCOMING("upcoming"), TAKEN("taken"), FORGOTTEN("forgotten"),
        SKIPPED("skipped"), CANCELLED("cancelled");
        public final String code;
        DoseStatus(String c) { code = c; }
        public static DoseStatus fromCode(String c) {
            for (DoseStatus v : values()) if (v.code.equals(c)) return v;
            return UPCOMING;
        }
    }

    public enum InventoryType {
        COUNTABLE("countable"), LIQUID("liquid"),
        MULTIPLE_PACKAGES("multiple_packages"), USAGE_BASED("usage_based");
        public final String code;
        InventoryType(String c) { code = c; }
        public static InventoryType fromCode(String c) {
            for (InventoryType v : values()) if (v.code.equals(c)) return v;
            return COUNTABLE;
        }
    }

    public enum InventoryTransactionType {
        INITIAL("initial"), DOSE_CONSUMED("dose_consumed"),
        MANUAL_ADJUSTMENT("manual_adjustment"), REFILL("refill"),
        CORRECTION("correction"), REVERSAL("reversal");
        public final String code;
        InventoryTransactionType(String c) { code = c; }
        public static InventoryTransactionType fromCode(String c) {
            for (InventoryTransactionType v : values()) if (v.code.equals(c)) return v;
            return MANUAL_ADJUSTMENT;
        }
    }

    public enum NotificationType {
        UPCOMING_DOSE("upcoming_dose"), DOSE_DUE("dose_due"), DOSE_OVERDUE("dose_overdue"),
        MISSED_DOSE("missed_dose"), LOW_INVENTORY("low_inventory"), RUNNING_OUT("running_out"),
        SCHEDULE_CHANGED("schedule_changed"), SYSTEM("system");
        public final String code;
        NotificationType(String c) { code = c; }
        public static NotificationType fromCode(String c) {
            for (NotificationType v : values()) if (v.code.equals(c)) return v;
            return SYSTEM;
        }
    }
}
