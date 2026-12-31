package com.aminio.medicare;

import android.app.Application;

import com.aminio.medicare.data.Database;

/**
 * Application entry point. Wires singletons (database, session, reminder engine)
 * during startup.
 */
public class MedicareApp extends Application {

    private static MedicareApp instance;
    private Services services;

    public static MedicareApp get() { return instance; }

    @Override
    public void onCreate() {
        super.onCreate();
        instance = this;
        Database.init(this);
        services = new Services(Database.get());
    }

    public Database db() { return Database.get(); }
    public Services services() { return services; }
}
