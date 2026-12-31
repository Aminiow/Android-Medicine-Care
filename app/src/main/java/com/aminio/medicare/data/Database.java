package com.aminio.medicare.data;

import android.content.Context;
import android.database.sqlite.SQLiteDatabase;

/**
 * Process-wide access to the SQLite database. Lazily opens the helper. Repositories
 * receive this via {@link com.aminio.medicare.MedicareApp#db()}.
 */
public final class Database {

    private final MedicareDbHelper helper;

    private Database(Context context) {
        this.helper = new MedicareDbHelper(context);
    }

    private static volatile Database instance;

    public static Database init(Context context) {
        if (instance == null) {
            synchronized (Database.class) {
                if (instance == null) instance = new Database(context);
            }
        }
        return instance;
    }

    public static Database get() {
        if (instance == null) throw new IllegalStateException("Database not initialised");
        return instance;
    }

    public SQLiteDatabase readable() { return helper.getReadableDatabase(); }
    public SQLiteDatabase writable() { return helper.getWritableDatabase(); }
}
