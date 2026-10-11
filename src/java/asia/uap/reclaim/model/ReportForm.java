package asia.uap.reclaim.model;

import java.time.LocalDate;
import java.time.format.DateTimeParseException;
import java.util.ArrayList;
import java.util.List;

/** A report as typed. Fields arrive trimmed; validate() is the only place the rules live. */
public class ReportForm {

    // Categories used in smartmatch-poc/data, so seed data lines up later
    private static final List<String> CATEGORIES = List.of("Electronics", "Bottles", "Keys", "Accessories", "IDs",
            "Umbrellas", "Wallets", "Clothing", "Books", "School supplies", "Food containers", "Bags", "Jewelry", "Others");

    private final ReportType type;
    private final String itemName;
    private final String category;
    private final String description;
    private final String location;
    private final String dateLostFound;
    private final LocalDate date;

    public ReportForm(String type, String itemName, String category, String description, String location,
                      String dateLostFound) {
        this.type = ReportType.parse(type);
        this.itemName = itemName;
        this.category = category;
        this.description = description;
        this.location = location;
        this.dateLostFound = dateLostFound;
        LocalDate parsed = null;
        try {
            parsed = LocalDate.parse(dateLostFound);
        } catch (DateTimeParseException e) {
            // validate() reports it
        }
        this.date = parsed;
    }

    public ReportType getType() { return type; }
    public String getItemName() { return itemName; }
    public String getCategory() { return category; }
    public String getDescription() { return description; }
    public String getLocation() { return location; }
    public String getDateLostFound() { return dateLostFound; }
    public LocalDate getDate() { return date; }
    public List<String> getCategories() { return CATEGORIES; }

    public List<String> validate() {
        List<String> errors = new ArrayList<>();
        if (type == null) errors.add("Choose Lost or Found.");
        if (itemName.isEmpty()) errors.add("Item name is required.");
        if (itemName.length() > 100) errors.add("Item name must be 100 characters or fewer.");
        if (!CATEGORIES.contains(category)) errors.add("Choose a category.");
        if (description.isEmpty()) errors.add("Description is required.");
        if (description.length() > 1000) errors.add("Description must be 1000 characters or fewer.");
        if (location.length() > 150) errors.add("Location must be 150 characters or fewer.");
        if (date == null) errors.add("Enter the date it was lost or found.");
        else if (date.isAfter(LocalDate.now())) errors.add("Date cannot be in the future.");
        return errors;
    }
}
