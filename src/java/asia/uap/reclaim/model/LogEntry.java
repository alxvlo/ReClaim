package asia.uap.reclaim.model;

import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;

public class LogEntry {

    private static final DateTimeFormatter DISPLAY = DateTimeFormatter.ofPattern("MMM d, yyyy h:mm:ss a");

    private final String actorName, action, entityType, details;
    private final int entityId;
    private final LocalDateTime createdAt;

    public LogEntry(String actorName, String action, String entityType, int entityId, String details, LocalDateTime createdAt) {
        this.actorName = actorName;
        this.action = action;
        this.entityType = entityType;
        this.entityId = entityId;
        this.details = details;
        this.createdAt = createdAt;
    }

    public String getActorName() { return actorName; }
    public String getAction() { return action; }
    public String getEntityType() { return entityType; }
    public int getEntityId() { return entityId; }
    public String getDetails() { return details; }
    public String getCreatedDisplay() { return createdAt.format(DISPLAY); }
}
