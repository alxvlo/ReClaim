package asia.uap.reclaim.model;

import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;

public class Claim {

    private static final DateTimeFormatter DISPLAY = DateTimeFormatter.ofPattern("MMM d, yyyy h:mm a");

    private int id, itemId, claimantId;
    private String itemName, itemStatus, claimantName, explanation, status, decidedByName, decisionNote;
    private boolean itemVerified;
    private LocalDateTime createdAt, decidedAt;

    public int getId() { return id; }
    public void setId(int id) { this.id = id; }
    public int getItemId() { return itemId; }
    public void setItemId(int itemId) { this.itemId = itemId; }
    public int getClaimantId() { return claimantId; }
    public void setClaimantId(int claimantId) { this.claimantId = claimantId; }
    public String getItemName() { return itemName; }
    public void setItemName(String itemName) { this.itemName = itemName; }
    public String getItemStatus() { return itemStatus; }
    public void setItemStatus(String itemStatus) { this.itemStatus = itemStatus; }
    public boolean isItemVerified() { return itemVerified; }
    public void setItemVerified(boolean itemVerified) { this.itemVerified = itemVerified; }
    public String getClaimantName() { return claimantName; }
    public void setClaimantName(String claimantName) { this.claimantName = claimantName; }
    public String getExplanation() { return explanation; }
    public void setExplanation(String explanation) { this.explanation = explanation; }
    public String getStatus() { return status; }
    public void setStatus(String status) { this.status = status; }
    public String getDecidedByName() { return decidedByName; }
    public void setDecidedByName(String decidedByName) { this.decidedByName = decidedByName; }
    public String getDecisionNote() { return decisionNote; }
    public void setDecisionNote(String decisionNote) { this.decisionNote = decisionNote; }
    public void setCreatedAt(LocalDateTime createdAt) { this.createdAt = createdAt; }
    public void setDecidedAt(LocalDateTime decidedAt) { this.decidedAt = decidedAt; }
    public String getCreatedDisplay() { return createdAt == null ? "" : createdAt.format(DISPLAY); }
    public String getDecidedDisplay() { return decidedAt == null ? "" : decidedAt.format(DISPLAY); }
    public boolean isPending() { return "PENDING".equals(status); }
}
