package asia.uap.reclaim.model;

public enum ReportType {
    LOST, FOUND;

    /** @return null for blank or unknown text */
    public static ReportType parse(String s) {
        try {
            return s == null || s.isEmpty() ? null : valueOf(s);
        } catch (IllegalArgumentException e) {
            return null;
        }
    }
}
