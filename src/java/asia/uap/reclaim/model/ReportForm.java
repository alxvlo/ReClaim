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

    private static final List<String> TERMS = List.of("2025-2026 Term 1", "2025-2026 Term 2", "2025-2026 Term 3",
            "2026-2027 Term 1", "2026-2027 Term 2", "2026-2027 Term 3");

    private final ReportType type;
    private final String itemName;
    private final String category;
    private final String description;
    private final String location;
    private final String dateLostFound;
    private final LocalDate date;
    private final String term;

    /** A blank term is filled in from the date (Aug to Dec = Term 1, Jan to Apr = Term 2, May to Jul = Term 3). */
    public ReportForm(String type, String itemName, String category, String description, String location,
                      String dateLostFound, String term) {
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
        this.term = term.isEmpty() && parsed != null ? termFor(parsed) : term;
    }

    /** The academic term a date falls in, in the same "2026-2027 Term 1" form the list uses. */
    public static String termFor(LocalDate d) {
        int m = d.getMonthValue();
        int startYear = m >= 8 ? d.getYear() : d.getYear() - 1;
        int term = m >= 8 ? 1 : m <= 4 ? 2 : 3;
        return startYear + "-" + (startYear + 1) + " Term " + term;
    }

    public ReportType getType() { return type; }
    public String getItemName() { return itemName; }
    public String getCategory() { return category; }
    public String getDescription() { return description; }
    public String getLocation() { return location; }
    public String getDateLostFound() { return dateLostFound; }
    public LocalDate getDate() { return date; }
    public String getTerm() { return term; }
    public List<String> getCategories() { return CATEGORIES; }
    public List<String> getTerms() { return TERMS; }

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
        if (!TERMS.contains(term) && date != null) errors.add("Choose an academic term.");
        return errors;
    }
}
