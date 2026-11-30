package asia.uap.reclaim.smartmatch;

/** Item attributes only: no names, emails or student numbers. This class is the PII boundary. */
public record Report(int id, String type, String name, String category, String description, String location) {

    /** The text that gets sent to the AI. It's built here and nowhere else. */
    public String canonicalText() {
        StringBuilder sb = new StringBuilder();
        sb.append(name).append(". ").append(description).append(". Category: ").append(category).append('.');
        if (location != null && !location.isBlank()) sb.append(" Location: ").append(location).append('.');
        return sb.toString();
    }

    /** Smart Search: the only other text sent out. It comes from what the student typed, with no account data. */
    public static String searchText(String description, String where) {
        return description + (where == null || where.isBlank() ? "" : " Location: " + where + ".");
    }
}
