package asia.uap.reclaim.smartmatch;

/** One row of match_suggestions. confidence and reason are null when Stage 2 didn't run. */
public record Suggestion(int sourceId, int matchedId, double similarity, Integer confidence, String reason) {}
