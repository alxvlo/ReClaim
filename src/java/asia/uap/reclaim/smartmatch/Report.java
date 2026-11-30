package asia.uap.reclaim.smartmatch;

/** item details only, no personal info */
public record Report(int id, String type, String name, String category, String description, String location) {

    /** the text we send to the AI */
    public String canonicalText() {
        StringBuilder sb = new StringBuilder();
        sb.append(name).append(". ").append(description).append(". Category: ").append(category).append('.');
        if (location != null && !location.isBlank()) sb.append(" Location: ").append(location).append('.');
        return sb.toString();
    }

    /** the text we send for a search */
    public static String searchText(String description, String where) {
        return description + (where == null || where.isBlank() ? "" : " Location: " + where + ".");
    }
}
