package asia.uap.reclaim.model;

import java.io.Serializable;
import java.time.LocalDate;
import java.time.format.DateTimeFormatter;

public class ItemReport implements Serializable {

    private static final DateTimeFormatter DISPLAY = DateTimeFormatter.ofPattern("MMM d, yyyy");

    private int id;
    private final int reporterId;
    private final String reporterName;
    private final ReportType type;
    private final String itemName;
    private final String category;
    private final String description;
    private final String location;
    private final LocalDate dateLostFound;
    private final String status = "OPEN";

    public ItemReport(int reporterId, String reporterName, ReportType type, String itemName,
                      String category, String description, String location, LocalDate dateLostFound) {
        this.reporterId = reporterId;
        this.reporterName = reporterName;
        this.type = type;
        this.itemName = itemName;
        this.category = category;
        this.description = description;
        this.location = location;
        this.dateLostFound = dateLostFound;
    }

    public int getId() { return id; }
    public void setId(int id) { this.id = id; }
    public int getReporterId() { return reporterId; }
    public String getReporterName() { return reporterName; }
    public ReportType getType() { return type; }
    public String getItemName() { return itemName; }
    public String getCategory() { return category; }
    public String getDescription() { return description; }
    public String getLocation() { return location; }
    public LocalDate getDateLostFound() { return dateLostFound; }
    public String getStatus() { return status; }

    // fmt:formatDate cannot format java.time types
    public String getDateDisplay() { return dateLostFound.format(DISPLAY); }
}
