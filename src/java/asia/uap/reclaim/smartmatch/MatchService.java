package asia.uap.reclaim.smartmatch;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.HexFormat;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.logging.Logger;

/**
 * The pipeline: Stage 1 (embeddings, cosine on our side), Stage 2 (one ranking call), validation, suggestions.
 * An AI failure never propagates. The report is already saved, so we just return less.
 */
public final class MatchService {
    private static final Logger LOG = Logger.getLogger(MatchService.class.getName());
    public static final int SHORTLIST = 10, MIN_CONFIDENCE = 60;

    private final GeminiClient ai;

    public MatchService(GeminiClient ai) { this.ai = ai; }

    /** Embeds the text. Returns null if the call fails or the governor refuses it; the caller carries on without. */
    public float[] tryEmbed(String text) {
        try { return ai.embed(text); }
        catch (Exception e) { LOG.warning("embedding failed: " + e.getMessage()); return null; }
    }

    /** vector is null when the embedding call failed or was refused. Only store the hash together with a real vector. */
    public record Embedded(float[] vector, String hash) {}

    /** Skips the call when the text is unchanged: returns null (keep the stored vector) if its hash equals storedHash. */
    public Embedded refreshEmbedding(Report r, String storedHash) {
        String hash = sha256(r.canonicalText());
        return hash.equals(storedHash) ? null : new Embedded(tryEmbed(r.canonicalText()), hash);
    }

    static String sha256(String s) {
        try { return HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256").digest(s.getBytes(StandardCharsets.UTF_8))); }
        catch (NoSuchAlgorithmException e) { throw new IllegalStateException(e); }
    }

    /**
     * @param candidates open reports of the opposite type. Category isn't a filter, since a finder and an owner often pick different ones.
     * @param vectors    item id to stored embedding, from the same embedding model as the source
     */
    public List<Suggestion> match(Report source, float[] sourceVec, List<Report> candidates, Map<Integer, float[]> vectors) {
        if (sourceVec == null) return List.of();                        // no embedding, no suggestions

        // Stage 1: the 10 closest candidates by cosine. No network.
        List<Map.Entry<Report, Double>> scored = new ArrayList<>();
        for (Report c : candidates) {
            float[] v = vectors.get(c.id());
            if (v != null) scored.add(Map.entry(c, Vectors.cosine(sourceVec, v)));
        }
        scored.sort((a, b) -> Double.compare(b.getValue(), a.getValue()));
        Map<Integer, Double> sim = new LinkedHashMap<>();
        List<Report> shortlist = new ArrayList<>();
        for (var e : scored.subList(0, Math.min(SHORTLIST, scored.size()))) { sim.put(e.getKey().id(), e.getValue()); shortlist.add(e.getKey()); }
        if (shortlist.isEmpty()) return List.of();                      // nothing to rank, no call

        // Stage 2: one ranking call. If it fails, fall back to the 3 closest by similarity (no confidence, no reason).
        List<GeminiClient.Ranked> ranked;
        try { ranked = ai.rank(source, shortlist); }
        catch (Exception e) {
            LOG.warning("ranking failed, storing similarity-only suggestions: " + e.getMessage());
            List<Suggestion> fallback = new ArrayList<>();
            for (var s : sim.entrySet().stream().limit(3).toList()) fallback.add(new Suggestion(source.id(), s.getKey(), s.getValue(), null, null));
            return fallback;
        }

        // Validation: keep only ids from our shortlist, no duplicates, nothing under MIN_CONFIDENCE. Confidence is clamped to 0-100.
        List<Suggestion> out = new ArrayList<>();
        Set<Integer> seen = new HashSet<>();
        for (GeminiClient.Ranked r : ranked) {
            if (!sim.containsKey(r.itemId())) { LOG.warning("discarded invented item_id " + r.itemId()); continue; }
            if (!seen.add(r.itemId())) continue;
            int conf = Math.max(0, Math.min(100, r.confidence()));
            if (conf < MIN_CONFIDENCE) continue;
            out.add(new Suggestion(source.id(), r.itemId(), sim.get(r.itemId()), conf, r.reason()));
        }
        out.sort((a, b) -> b.confidence() - a.confidence());
        return out;
    }

    /** Adds the mirror of each suggestion so the matched report shows it too (one row per pair and side, uq_pair). */
    public static List<Suggestion> withReciprocals(List<Suggestion> s) {
        List<Suggestion> all = new ArrayList<>(s);
        for (Suggestion x : s) all.add(new Suggestion(x.matchedId(), x.sourceId(), x.similarity(), x.confidence(), x.reason()));
        return all;
    }
}
