package asia.uap.reclaim.smartmatch;

import java.util.List;

public interface RankingProvider {
    record Ranked(int itemId, int confidence, String reason) {}
    /** Ranks ONLY the given candidates. Output may still contain garbage; MatchService validates it. */
    List<Ranked> rank(Report source, List<Report> candidates) throws Exception;
}
