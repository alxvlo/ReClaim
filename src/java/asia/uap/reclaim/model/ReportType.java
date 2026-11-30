package asia.uap.reclaim.model;

public enum ReportType {
    LOST, FOUND;

    /** turns text into a type, null if unknown */
    public static ReportType parse(String s) {
        try {
            return s == null || s.isEmpty() ? null : valueOf(s);
        } catch (IllegalArgumentException e) {
            return null;
        }
    }
}
