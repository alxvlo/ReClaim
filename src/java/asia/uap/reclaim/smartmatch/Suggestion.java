package asia.uap.reclaim.smartmatch;

/** One row of match_suggestions. confidence/reason are null when Stage 2 was unavailable. */
public record Suggestion(int sourceId, int matchedId, double similarity, Integer confidence, String reason) {}
