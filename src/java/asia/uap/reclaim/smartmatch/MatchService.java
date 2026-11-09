package asia.uap.reclaim.smartmatch;

import java.util.*;
import java.util.logging.Logger;

/**
 * Stage 1 (embeddings, local cosine) -> Stage 2 (LLM rank) -> validation -> suggestions.
 * Every network failure degrades instead of propagating; the report itself is already saved.
 */
public final class MatchService {
    private static final Logger LOG = Logger.getLogger(MatchService.class.getName());
    public static final int SHORTLIST = 10, MIN_CONFIDENCE = 60;

    private final EmbeddingProvider embedder; private final RankingProvider ranker;
    public MatchService(EmbeddingProvider embedder, RankingProvider ranker) { this.embedder = embedder; this.ranker = ranker; }

    /** Stage 0. Returns null if the embedding API fails; caller saves the report with embedding = NULL. */
    public float[] tryEmbed(Report r) {
        try { return embedder.embed(r.canonicalText()); }
        catch (Exception e) { LOG.warning("embed failed for item " + r.id() + ": " + e.getMessage()); return null; }
    }

    /** Smart Search: one embedding call for a {@link Report#searchText}; null if it fails or the governor refuses it. */
    public float[] tryEmbedText(String text) {
        try { return embedder.embed(text); }
        catch (Exception e) { LOG.warning("search embed failed: " + e.getMessage()); return null; }
    }

    /** vector is null when the embedding call failed or was refused; store the hash only together with a non-null vector. */
    public record Embedded(float[] vector, String hash) {}

    /** No wasted calls: returns null (keep the stored vector, no request) when the canonical text hashes to storedHash. */
    public Embedded refreshEmbedding(Report r, String storedHash) {
        String hash = sha256(r.canonicalText());
        return hash.equals(storedHash) ? null : new Embedded(tryEmbed(r), hash);
    }

    static String sha256(String s) {
        try { return java.util.HexFormat.of().formatHex(java.security.MessageDigest.getInstance("SHA-256").digest(s.getBytes(java.nio.charset.StandardCharsets.UTF_8))); }
        catch (java.security.NoSuchAlgorithmException e) { throw new IllegalStateException(e); }
    }

    /**
     * @param candidates open reports of the OPPOSITE type, already narrowed in SQL by date window only.
     *                   (Category is NOT a hard SQL filter: finders and owners pick different categories.)
     * @param vectors    item_id -> stored embedding (same embedding_model as the source)
     */
    public List<Suggestion> match(Report source, float[] sourceVec, List<Report> candidates, Map<Integer, float[]> vectors) {
        if (sourceVec == null) return List.of();                       // both-failed path: panel hidden

        // Stage 1: deterministic, no network.
        List<Map.Entry<Report, Double>> scored = new ArrayList<>();
        for (Report c : candidates) {
            float[] v = vectors.get(c.id());
            if (v != null) scored.add(Map.entry(c, Vectors.cosine(sourceVec, v)));
        }
        scored.sort((a, b) -> Double.compare(b.getValue(), a.getValue()));
        List<Map.Entry<Report, Double>> shortlist = scored.subList(0, Math.min(SHORTLIST, scored.size()));
        Map<Integer, Double> sim = new LinkedHashMap<>();
        for (var e : shortlist) sim.put(e.getKey().id(), e.getValue());

        if (shortlist.isEmpty()) return List.of();                       // nothing to rank: no call

        // Stage 2: one network call, fully optional.
        List<RankingProvider.Ranked> ranked;
        try { ranked = ranker.rank(source, shortlist.stream().map(Map.Entry::getKey).toList()); }
        catch (Exception e) {
            LOG.warning("rank failed, storing similarity-only suggestions: " + e.getMessage());
            List<Suggestion> fallback = new ArrayList<>();
            for (var e2 : sim.entrySet().stream().limit(3).toList())
                fallback.add(new Suggestion(source.id(), e2.getKey(), e2.getValue(), null, null));
            return fallback;
        }

        // Validation: only ids WE put in the shortlist survive; dedupe; threshold; clamp.
        List<Suggestion> out = new ArrayList<>(); Set<Integer> seen = new HashSet<>();
        for (var r : ranked) {
            if (!sim.containsKey(r.itemId())) { LOG.warning("discarded hallucinated item_id " + r.itemId()); continue; }
            if (!seen.add(r.itemId())) continue;
            int conf = Math.max(0, Math.min(100, r.confidence()));
            if (conf < MIN_CONFIDENCE) continue;
            out.add(new Suggestion(source.id(), r.itemId(), sim.get(r.itemId()), conf, r.reason()));
        }
        out.sort((a, b) -> b.confidence() - a.confidence());
        return out;
    }

    /** Bidirectional persistence: every suggestion is also written onto the matched report. */
    public static List<Suggestion> withReciprocals(List<Suggestion> s) {
        List<Suggestion> all = new ArrayList<>(s);
        for (Suggestion x : s) all.add(new Suggestion(x.matchedId(), x.sourceId(), x.similarity(), x.confidence(), x.reason()));
        return all;   // INSERT ... ON DUPLICATE KEY UPDATE, relying on uq_pair
    }
}
