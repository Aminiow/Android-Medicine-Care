package com.aminio.medicare.model;

/** An append-only audit trail entry. */
public class AuditLog {
    public long id;
    public Long actorUserId;
    public Long targetUserId;
    public String action;
    public String resourceType;
    public Long resourceId;
    public String metadataJson;
    public String device;
    public long createdAt;
}
