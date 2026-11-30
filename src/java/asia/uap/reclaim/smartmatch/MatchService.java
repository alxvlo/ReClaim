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

/** finds likely matches for a report */
public final class MatchService {
    private static final Logger LOG = Logger.getLogger(MatchService.class.getName());
    public static final int SHORTLIST = 10, MIN_CONFIDENCE = 60;

    private final GeminiClient ai;

    public MatchService(GeminiClient ai) { this.ai = ai; }

    /** the vector for the text, or null if it fails */
    public float[] tryEmbed(String text) {
        try { return ai.embed(text); }
        catch (Exception e) { LOG.warning("embedding failed: " + e.getMessage()); return null; }
    }

    /** a vector and the hash of its text */
    public record Embedded(float[] vector, String hash) {}

    /** skips the call when the text has not changed */
    public Embedded refreshEmbedding(Report r, String storedHash) {
        String hash = sha256(r.canonicalText());
        return hash.equals(storedHash) ? null : new Embedded(tryEmbed(r.canonicalText()), hash);
    }

    static String sha256(String s) {
        try { return HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256").digest(s.getBytes(StandardCharsets.UTF_8))); }
        catch (NoSuchAlgorithmException e) { throw new IllegalStateException(e); }
    }

    /** shortlists by similarity, then asks the AI to rank */
    public List<Suggestion> match(Report source, float[] sourceVec, List<Report> candidates, Map<Integer, float[]> vectors) {
        if (sourceVec == null) return List.of();                        // no vector, no suggestions

        // shortlist the 10 closest
        List<Map.Entry<Report, Double>> scored = new ArrayList<>();
        for (Report c : candidates) {
            float[] v = vectors.get(c.id());
            if (v != null) scored.add(Map.entry(c, Vectors.cosine(sourceVec, v)));
        }
        scored.sort((a, b) -> Double.compare(b.getValue(), a.getValue()));
        Map<Integer, Double> sim = new LinkedHashMap<>();
        List<Report> shortlist = new ArrayList<>();
        for (var e : scored.subList(0, Math.min(SHORTLIST, scored.size()))) { sim.put(e.getKey().id(), e.getValue()); shortlist.add(e.getKey()); }
        if (shortlist.isEmpty()) return List.of();                      // nothing to rank

        // ask the AI to rank, else keep the 3 closest
        List<GeminiClient.Ranked> ranked;
        try { ranked = ai.rank(source, shortlist); }
        catch (Exception e) {
            LOG.warning("ranking failed, storing similarity-only suggestions: " + e.getMessage());
            List<Suggestion> fallback = new ArrayList<>();
            for (var s : sim.entrySet().stream().limit(3).toList()) fallback.add(new Suggestion(source.id(), s.getKey(), s.getValue(), null, null));
            return fallback;
        }

        // drop invented ids, duplicates and low scores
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

    /** adds the reverse suggestion for each one */
    public static List<Suggestion> withReciprocals(List<Suggestion> s) {
        List<Suggestion> all = new ArrayList<>(s);
        for (Suggestion x : s) all.add(new Suggestion(x.matchedId(), x.sourceId(), x.similarity(), x.confidence(), x.reason()));
        return all;
    }
}
