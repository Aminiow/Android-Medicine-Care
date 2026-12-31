package com.aminio.medicare;

import com.aminio.medicare.auth.Session;
import com.aminio.medicare.data.AuditRepository;
import com.aminio.medicare.data.Database;
import com.aminio.medicare.data.DoseRepository;
import com.aminio.medicare.data.InventoryRepository;
import com.aminio.medicare.data.MedicineRepository;
import com.aminio.medicare.data.NotificationRepository;
import com.aminio.medicare.data.ScheduleRepository;
import com.aminio.medicare.data.SystemSettingsRepository;
import com.aminio.medicare.data.UserRepository;
import com.aminio.medicare.domain.ScheduleEngine;

/** Lazily-constructed singletons for repositories, the engine and the session. */
public final class Services {

    private final Database db;
    private volatile UserRepository users;
    private volatile MedicineRepository medicines;
    private volatile ScheduleRepository schedules;
    private volatile DoseRepository doses;
    private volatile InventoryRepository inventory;
    private volatile NotificationRepository notifications;
    private volatile AuditRepository audit;
    private volatile SystemSettingsRepository settings;
    private volatile ScheduleEngine engine;
    private final Session session = new Session();

    public Services(Database db) { this.db = db; }

    public Database db() { return db; }
    public Session session() { return session; }

    public UserRepository users() { if (users == null) users = new UserRepository(db); return users; }
    public MedicineRepository medicines() { if (medicines == null) medicines = new MedicineRepository(db); return medicines; }
    public ScheduleRepository schedules() { if (schedules == null) schedules = new ScheduleRepository(db); return schedules; }
    public DoseRepository doses() { if (doses == null) doses = new DoseRepository(db); return doses; }
    public InventoryRepository inventory() { if (inventory == null) inventory = new InventoryRepository(db); return inventory; }
    public NotificationRepository notifications() { if (notifications == null) notifications = new NotificationRepository(db); return notifications; }
    public AuditRepository audit() { if (audit == null) audit = new AuditRepository(db); return audit; }
    public SystemSettingsRepository settings() { if (settings == null) settings = new SystemSettingsRepository(db); return settings; }
    public ScheduleEngine engine() { if (engine == null) engine = new ScheduleEngine(db); return engine; }
}
