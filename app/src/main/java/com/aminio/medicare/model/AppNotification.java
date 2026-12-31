package com.aminio.medicare.model;

import com.aminio.medicare.model.Enums.NotificationType;

/** An in-app notification inbox entry. */
public class AppNotification {
    public long id;
    public long userId;
    public NotificationType type;
    public String title;
    public String message;
    public boolean isRead;
    public Long readAt;
    public Long relatedMedicineId;
    public Long relatedDoseId;
    public String dedupeKey;
    public long createdAt;
}
