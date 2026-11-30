package asia.uap.reclaim.smartmatch;

/** one suggested match */
public record Suggestion(int sourceId, int matchedId, double similarity, Integer confidence, String reason) {}
