package asia.uap.reclaim.model;

import java.time.LocalDate;
import java.time.format.DateTimeFormatter;

public class ItemReport {

    private static final DateTimeFormatter DISPLAY = DateTimeFormatter.ofPattern("MMM d, yyyy");

    private int id, reporterId;
    private String reporterName, reporterFullName;   // "First L." for everyone, full name for staff and admin pages
    private ReportType type;
    private String itemName, category, description, location, term, status, removeReason, flagReason;
    private LocalDate dateLostFound;
    private boolean verified, flagged;

    public int getId() { return id; }
    public void setId(int id) { this.id = id; }
    public int getReporterId() { return reporterId; }
    public void setReporterId(int reporterId) { this.reporterId = reporterId; }
    public String getReporterName() { return reporterName; }
    public void setReporterName(String reporterName) { this.reporterName = reporterName; }
    public String getReporterFullName() { return reporterFullName; }
    public void setReporterFullName(String reporterFullName) { this.reporterFullName = reporterFullName; }
    public ReportType getType() { return type; }
    public void setType(ReportType type) { this.type = type; }
    public String getItemName() { return itemName; }
    public void setItemName(String itemName) { this.itemName = itemName; }
    public String getCategory() { return category; }
    public void setCategory(String category) { this.category = category; }
    public String getDescription() { return description; }
    public void setDescription(String description) { this.description = description; }
    public String getLocation() { return location; }
    public void setLocation(String location) { this.location = location; }
    public String getTerm() { return term; }
    public void setTerm(String term) { this.term = term; }
    public String getStatus() { return status; }
    public void setStatus(String status) { this.status = status; }
    public String getRemoveReason() { return removeReason; }
    public void setRemoveReason(String removeReason) { this.removeReason = removeReason; }
    public String getFlagReason() { return flagReason; }
    public void setFlagReason(String flagReason) { this.flagReason = flagReason; }
    public LocalDate getDateLostFound() { return dateLostFound; }
    public void setDateLostFound(LocalDate dateLostFound) { this.dateLostFound = dateLostFound; }
    public boolean isVerified() { return verified; }
    public void setVerified(boolean verified) { this.verified = verified; }
    public boolean isFlagged() { return flagged; }
    public boolean isRemoved() { return "REMOVED".equals(status); }
    public void setFlagged(boolean flagged) { this.flagged = flagged; }

    // fmt:formatDate cannot format java.time types
    public String getDateDisplay() { return dateLostFound.format(DISPLAY); }

    /** "0126": the board card's reference number. Not fmt:formatNumber, which pads only when the browser sends Accept-Language. */
    public String getRef() { return String.format("%04d", id); }
}
