package asia.uap.reclaim.smartmatch;

/** Only item attributes live here. No names, emails, student numbers: the PII boundary is this class. */
public record Report(int id, String type, String name, String category, String description, String location) {

    /** The one string that ever leaves the server. Built here, nowhere else. */
    public String canonicalText() {
        StringBuilder sb = new StringBuilder();
        sb.append(name).append(". ").append(description).append(". Category: ").append(category).append('.');
        if (location != null && !location.isBlank()) sb.append(" Location: ").append(location).append('.');
        return sb.toString();
    }

    /** Smart Search: the only other string that leaves the server, from what the student typed (no account data). */
    public static String searchText(String description, String where) {
        return description + (where == null || where.isBlank() ? "" : " Location: " + where + ".");
    }
}
