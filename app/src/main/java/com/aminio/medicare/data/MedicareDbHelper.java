package com.aminio.medicare.data;

import android.content.Context;
import android.database.sqlite.SQLiteDatabase;
import android.database.sqlite.SQLiteOpenHelper;

/**
 * SQLite schema for Medicare. Mirrors the Main5 SQLAlchemy models exactly,
 * preserving every foreign key, index, CHECK constraint and partial-unique
 * index that guarantees the app's data-integrity rules.
 *
 * Storage conventions:
 *  - Timestamps (created_at, scheduled_at, ...) are INTEGER epoch-millis in UTC.
 *  - Calendar dates (start_date/end_date) are TEXT ISO-8601 (yyyy-MM-dd) in the
 *    owning schedule's local timezone.
 *  - Times-of-day (scheduled_time) are TEXT "HH:mm".
 *  - Decimal quantities are TEXT so the inventory ledger stays exact (parsed as
 *    BigDecimal); never REAL/float.
 */
public final class MedicareDbHelper extends SQLiteOpenHelper {

    public static final String DB_NAME = "medicare.db";
    private static final int DB_VERSION = 1;

    public MedicareDbHelper(Context context) {
        super(context.getApplicationContext(), DB_NAME, null, DB_VERSION);
    }

    @Override
    public void onConfigure(SQLiteDatabase db) {
        super.onConfigure(db);
        db.setForeignKeyConstraintsEnabled(true);
    }

    @Override
    public void onCreate(SQLiteDatabase db) {
        db.execSQL(SQL_USERS);
        db.execSQL(SQL_USERS_INDEX);
        db.execSQL(SQL_USERS_INDEX_EMAIL);

        db.execSQL(SQL_MEDICINES);
        db.execSQL(SQL_MEDICINES_INDEX_USER);
        db.execSQL(SQL_MEDICINES_INDEX_NAME);
        db.execSQL(SQL_MEDICINES_INDEX_ACTIVE);

        db.execSQL(SQL_SCHEDULES);
        db.execSQL(SQL_SCHEDULES_INDEX_MED);
        db.execSQL(SQL_SCHEDULES_INDEX_USER);
        db.execSQL(SQL_SCHEDULE_DAYS);
        db.execSQL(SQL_SCHEDULE_DAYS_INDEX);
        db.execSQL(SQL_SCHEDULE_TIMES);
        db.execSQL(SQL_SCHEDULE_TIMES_INDEX);
        db.execSQL(SQL_SCHEDULE_REVISIONS);
        db.execSQL(SQL_SCHEDULE_REVISIONS_INDEX);

        db.execSQL(SQL_DOSE_EVENTS);
        db.execSQL(SQL_DOSE_INDEX_USER);
        db.execSQL(SQL_DOSE_INDEX_MED);
        db.execSQL(SQL_DOSE_INDEX_SCHED);
        db.execSQL(SQL_DOSE_INDEX_SCHEDULED);
        db.execSQL(SQL_DOSE_INDEX_STATUS);
        db.execSQL(SQL_DOSE_UQ_SLOT);

        db.execSQL(SQL_INVENTORY);
        db.execSQL(SQL_INVENTORY_INDEX_USER);
        db.execSQL(SQL_INVENTORY_TX);
        db.execSQL(SQL_INVENTORY_TX_INDEX_INV);
        db.execSQL(SQL_INVENTORY_TX_INDEX_USER);
        db.execSQL(SQL_INVENTORY_TX_INDEX_DOSE);
        db.execSQL(SQL_INVENTORY_TX_INDEX_TYPE);
        db.execSQL(SQL_INVENTORY_TX_UQ_CONSUMED);

        db.execSQL(SQL_NOTIFICATIONS);
        db.execSQL(SQL_NOTIFICATIONS_INDEX_USER);
        db.execSQL(SQL_NOTIFICATIONS_INDEX_READ);
        db.execSQL(SQL_NOTIFICATIONS_UQ_DEDUPE);

        db.execSQL(SQL_AUDIT_LOGS);
        db.execSQL(SQL_AUDIT_INDEX_ACTOR);
        db.execSQL(SQL_AUDIT_INDEX_TARGET);
        db.execSQL(SQL_AUDIT_INDEX_ACTION);

        db.execSQL(SQL_SYSTEM_SETTINGS);
    }

    @Override
    public void onUpgrade(SQLiteDatabase db, int oldVersion, int newVersion) {
        // v1 is the initial shipped schema. Future migrations append here,
        // guarded by `if (oldVersion < N)`, and never drop user data.
    }

    // ---------------------------------------------------------------- tables

    private static final String SQL_USERS =
            "CREATE TABLE users (" +
            "id INTEGER PRIMARY KEY AUTOINCREMENT, " +
            "first_name TEXT NOT NULL, " +
            "last_name TEXT NOT NULL, " +
            "username TEXT NOT NULL UNIQUE, " +
            "email TEXT, " +
            "phone TEXT, " +
            "password_hash TEXT NOT NULL, " +
            "role TEXT NOT NULL DEFAULT 'user', " +
            "account_status TEXT NOT NULL DEFAULT 'active', " +
            "timezone TEXT NOT NULL DEFAULT 'UTC', " +
            "language TEXT NOT NULL DEFAULT 'en', " +
            "date_format TEXT NOT NULL DEFAULT 'YYYY-MM-DD', " +
            "time_format TEXT NOT NULL DEFAULT '24h', " +
            "theme TEXT NOT NULL DEFAULT 'system', " +
            "notification_preferences_json TEXT, " +
            "failed_login_count INTEGER NOT NULL DEFAULT 0, " +
            "locked_until INTEGER, " +
            "last_login_at INTEGER, " +
            "created_at INTEGER NOT NULL, " +
            "updated_at INTEGER NOT NULL)";

    private static final String SQL_USERS_INDEX =
            "CREATE INDEX ix_users_username ON users(username)";
    private static final String SQL_USERS_INDEX_EMAIL =
            "CREATE INDEX ix_users_email ON users(email)";

    private static final String SQL_MEDICINES =
            "CREATE TABLE medicines (" +
            "id INTEGER PRIMARY KEY AUTOINCREMENT, " +
            "user_id INTEGER NOT NULL REFERENCES users(id) ON DELETE CASCADE, " +
            "name TEXT NOT NULL, " +
            "generic_name TEXT, " +
            "brand_name TEXT, " +
            "category TEXT NOT NULL DEFAULT 'tablet', " +
            "description TEXT, " +
            "instructions TEXT, " +
            "notes TEXT, " +
            "image_path TEXT, " +
            "dose_amount TEXT, " +
            "dose_unit TEXT, " +
            "administration_method TEXT, " +
            "max_daily_amount TEXT, " +
            "min_interval_minutes INTEGER, " +
            "missed_dose_instructions TEXT, " +
            "is_active INTEGER NOT NULL DEFAULT 1, " +
            "is_paused INTEGER NOT NULL DEFAULT 0, " +
            "archived_at INTEGER, " +
            "created_at INTEGER NOT NULL, " +
            "updated_at INTEGER NOT NULL)";

    private static final String SQL_MEDICINES_INDEX_USER =
            "CREATE INDEX ix_medicines_user ON medicines(user_id)";
    private static final String SQL_MEDICINES_INDEX_NAME =
            "CREATE INDEX ix_medicines_name ON medicines(name)";
    private static final String SQL_MEDICINES_INDEX_ACTIVE =
            "CREATE INDEX ix_medicines_active ON medicines(is_active)";

    private static final String SQL_SCHEDULES =
            "CREATE TABLE schedules (" +
            "id INTEGER PRIMARY KEY AUTOINCREMENT, " +
            "medicine_id INTEGER NOT NULL REFERENCES medicines(id) ON DELETE CASCADE, " +
            "user_id INTEGER NOT NULL REFERENCES users(id) ON DELETE CASCADE, " +
            "schedule_type TEXT NOT NULL DEFAULT 'daily', " +
            "start_date TEXT NOT NULL, " +
            "end_date TEXT, " +
            "interval_hours INTEGER, " +
            "timezone TEXT NOT NULL, " +
            "is_active INTEGER NOT NULL DEFAULT 1, " +
            "created_at INTEGER NOT NULL, " +
            "updated_at INTEGER NOT NULL, " +
            "CHECK (schedule_type != 'interval' OR (interval_hours IS NOT NULL AND interval_hours > 0)))";

    private static final String SQL_SCHEDULES_INDEX_MED =
            "CREATE INDEX ix_schedules_medicine ON schedules(medicine_id)";
    private static final String SQL_SCHEDULES_INDEX_USER =
            "CREATE INDEX ix_schedules_user ON schedules(user_id)";

    private static final String SQL_SCHEDULE_DAYS =
            "CREATE TABLE schedule_days (" +
            "id INTEGER PRIMARY KEY AUTOINCREMENT, " +
            "schedule_id INTEGER NOT NULL REFERENCES schedules(id) ON DELETE CASCADE, " +
            "weekday INTEGER NOT NULL, " +
            "UNIQUE (schedule_id, weekday), " +
            "CHECK (weekday >= 0 AND weekday <= 6))";

    private static final String SQL_SCHEDULE_DAYS_INDEX =
            "CREATE INDEX ix_schedule_days_sched ON schedule_days(schedule_id)";

    private static final String SQL_SCHEDULE_TIMES =
            "CREATE TABLE schedule_times (" +
            "id INTEGER PRIMARY KEY AUTOINCREMENT, " +
            "schedule_id INTEGER NOT NULL REFERENCES schedules(id) ON DELETE CASCADE, " +
            "scheduled_time TEXT NOT NULL, " +
            "dose_amount TEXT, " +
            "dose_unit TEXT, " +
            "instructions TEXT, " +
            "UNIQUE (schedule_id, scheduled_time))";

    private static final String SQL_SCHEDULE_TIMES_INDEX =
            "CREATE INDEX ix_schedule_times_sched ON schedule_times(schedule_id)";

    private static final String SQL_SCHEDULE_REVISIONS =
            "CREATE TABLE schedule_revisions (" +
            "id INTEGER PRIMARY KEY AUTOINCREMENT, " +
            "schedule_id INTEGER NOT NULL REFERENCES schedules(id) ON DELETE CASCADE, " +
            "changed_by_user_id INTEGER REFERENCES users(id) ON DELETE SET NULL, " +
            "previous_configuration TEXT NOT NULL, " +
            "new_configuration TEXT NOT NULL, " +
            "reason TEXT, " +
            "changed_at INTEGER NOT NULL)";

    private static final String SQL_SCHEDULE_REVISIONS_INDEX =
            "CREATE INDEX ix_schedule_revisions_sched ON schedule_revisions(schedule_id)";

    private static final String SQL_DOSE_EVENTS =
            "CREATE TABLE dose_events (" +
            "id INTEGER PRIMARY KEY AUTOINCREMENT, " +
            "medicine_id INTEGER NOT NULL REFERENCES medicines(id) ON DELETE RESTRICT, " +
            "schedule_id INTEGER REFERENCES schedules(id) ON DELETE SET NULL, " +
            "schedule_time_id INTEGER REFERENCES schedule_times(id) ON DELETE SET NULL, " +
            "user_id INTEGER NOT NULL REFERENCES users(id) ON DELETE CASCADE, " +
            "scheduled_at INTEGER NOT NULL, " +
            "status TEXT NOT NULL DEFAULT 'upcoming', " +
            "actual_taken_at INTEGER, " +
            "marked_forgotten_at INTEGER, " +
            "marked_skipped_at INTEGER, " +
            "quantity_consumed TEXT, " +
            "quantity_consumed_unit TEXT, " +
            "notes TEXT, " +
            "is_manual INTEGER NOT NULL DEFAULT 0, " +
            "created_at INTEGER NOT NULL, " +
            "updated_at INTEGER NOT NULL, " +
            "CHECK ((CASE WHEN actual_taken_at IS NOT NULL THEN 1 ELSE 0 END) + " +
            "(CASE WHEN marked_forgotten_at IS NOT NULL THEN 1 ELSE 0 END) + " +
            "(CASE WHEN marked_skipped_at IS NOT NULL THEN 1 ELSE 0 END) <= 1), " +
            "CHECK (status != 'taken' OR actual_taken_at IS NOT NULL), " +
            "CHECK (status != 'forgotten' OR marked_forgotten_at IS NOT NULL), " +
            "CHECK (status != 'skipped' OR marked_skipped_at IS NOT NULL), " +
            "CHECK (quantity_consumed IS NULL OR CAST(quantity_consumed AS REAL) >= 0))";

    private static final String SQL_DOSE_INDEX_USER =
            "CREATE INDEX ix_dose_user ON dose_events(user_id)";
    private static final String SQL_DOSE_INDEX_MED =
            "CREATE INDEX ix_dose_medicine ON dose_events(medicine_id)";
    private static final String SQL_DOSE_INDEX_SCHED =
            "CREATE INDEX ix_dose_schedule ON dose_events(schedule_id)";
    private static final String SQL_DOSE_INDEX_SCHEDULED =
            "CREATE INDEX ix_dose_scheduled ON dose_events(scheduled_at)";
    private static final String SQL_DOSE_INDEX_STATUS =
            "CREATE INDEX ix_dose_status ON dose_events(status)";
    // Partial unique index: idempotent scheduling (one generated dose per slot).
    private static final String SQL_DOSE_UQ_SLOT =
            "CREATE UNIQUE INDEX uq_dose_schedule_slot ON dose_events(schedule_id, scheduled_at) " +
            "WHERE schedule_id IS NOT NULL";

    private static final String SQL_INVENTORY =
            "CREATE TABLE inventory (" +
            "id INTEGER PRIMARY KEY AUTOINCREMENT, " +
            "medicine_id INTEGER NOT NULL UNIQUE REFERENCES medicines(id) ON DELETE CASCADE, " +
            "user_id INTEGER NOT NULL REFERENCES users(id) ON DELETE CASCADE, " +
            "inventory_type TEXT NOT NULL DEFAULT 'countable', " +
            "initial_quantity TEXT NOT NULL, " +
            "current_quantity TEXT NOT NULL, " +
            "unit TEXT NOT NULL, " +
            "low_stock_threshold TEXT, " +
            "version INTEGER NOT NULL DEFAULT 1, " +
            "updated_at INTEGER NOT NULL, " +
            "CHECK (CAST(current_quantity AS REAL) >= 0), " +
            "CHECK (CAST(initial_quantity AS REAL) >= 0))";

    private static final String SQL_INVENTORY_INDEX_USER =
            "CREATE INDEX ix_inventory_user ON inventory(user_id)";

    private static final String SQL_INVENTORY_TX =
            "CREATE TABLE inventory_transactions (" +
            "id INTEGER PRIMARY KEY AUTOINCREMENT, " +
            "inventory_id INTEGER NOT NULL REFERENCES inventory(id) ON DELETE CASCADE, " +
            "user_id INTEGER NOT NULL REFERENCES users(id) ON DELETE CASCADE, " +
            "transaction_type TEXT NOT NULL, " +
            "quantity_change TEXT NOT NULL, " +
            "balance_after TEXT NOT NULL, " +
            "unit TEXT NOT NULL, " +
            "dose_event_id INTEGER REFERENCES dose_events(id) ON DELETE SET NULL, " +
            "reason TEXT, " +
            "created_at INTEGER NOT NULL, " +
            "CHECK (CAST(balance_after AS REAL) >= 0))";

    private static final String SQL_INVENTORY_TX_INDEX_INV =
            "CREATE INDEX ix_inv_tx_inventory ON inventory_transactions(inventory_id)";
    private static final String SQL_INVENTORY_TX_INDEX_USER =
            "CREATE INDEX ix_inv_tx_user ON inventory_transactions(user_id)";
    private static final String SQL_INVENTORY_TX_INDEX_DOSE =
            "CREATE INDEX ix_inv_tx_dose ON inventory_transactions(dose_event_id)";
    private static final String SQL_INVENTORY_TX_INDEX_TYPE =
            "CREATE INDEX ix_inv_tx_type ON inventory_transactions(transaction_type)";
    // Partial unique index: a dose consumes stock at most once.
    private static final String SQL_INVENTORY_TX_UQ_CONSUMED =
            "CREATE UNIQUE INDEX uq_inv_tx_dose_consumed ON inventory_transactions(dose_event_id) " +
            "WHERE transaction_type = 'dose_consumed' AND dose_event_id IS NOT NULL";

    private static final String SQL_NOTIFICATIONS =
            "CREATE TABLE notifications (" +
            "id INTEGER PRIMARY KEY AUTOINCREMENT, " +
            "user_id INTEGER NOT NULL REFERENCES users(id) ON DELETE CASCADE, " +
            "type TEXT NOT NULL, " +
            "title TEXT NOT NULL, " +
            "message TEXT NOT NULL, " +
            "is_read INTEGER NOT NULL DEFAULT 0, " +
            "read_at INTEGER, " +
            "related_medicine_id INTEGER REFERENCES medicines(id) ON DELETE SET NULL, " +
            "related_dose_id INTEGER REFERENCES dose_events(id) ON DELETE SET NULL, " +
            "dedupe_key TEXT UNIQUE, " +
            "created_at INTEGER NOT NULL)";

    private static final String SQL_NOTIFICATIONS_INDEX_USER =
            "CREATE INDEX ix_notifications_user ON notifications(user_id)";
    private static final String SQL_NOTIFICATIONS_INDEX_READ =
            "CREATE INDEX ix_notifications_read ON notifications(is_read)";
    private static final String SQL_NOTIFICATIONS_UQ_DEDUPE =
            "CREATE UNIQUE INDEX uq_notifications_dedupe ON notifications(dedupe_key) " +
            "WHERE dedupe_key IS NOT NULL";

    private static final String SQL_AUDIT_LOGS =
            "CREATE TABLE audit_logs (" +
            "id INTEGER PRIMARY KEY AUTOINCREMENT, " +
            "actor_user_id INTEGER REFERENCES users(id) ON DELETE SET NULL, " +
            "target_user_id INTEGER REFERENCES users(id) ON DELETE SET NULL, " +
            "action TEXT NOT NULL, " +
            "resource_type TEXT, " +
            "resource_id INTEGER, " +
            "metadata_json TEXT, " +
            "device TEXT, " +
            "created_at INTEGER NOT NULL)";

    private static final String SQL_AUDIT_INDEX_ACTOR =
            "CREATE INDEX ix_audit_actor ON audit_logs(actor_user_id)";
    private static final String SQL_AUDIT_INDEX_TARGET =
            "CREATE INDEX ix_audit_target ON audit_logs(target_user_id)";
    private static final String SQL_AUDIT_INDEX_ACTION =
            "CREATE INDEX ix_audit_action ON audit_logs(action)";

    private static final String SQL_SYSTEM_SETTINGS =
            "CREATE TABLE system_settings (" +
            "key TEXT PRIMARY KEY, " +
            "value TEXT NOT NULL, " +
            "description TEXT, " +
            "updated_at INTEGER NOT NULL)";
}
