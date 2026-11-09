package asia.uap.reclaim.smartmatch;

import com.google.gson.*;
import java.io.FileReader;
import java.nio.file.*;
import java.time.Duration;
import java.util.*;

/**
 * Section 6.9 evaluation against a REAL provider. Reads smartmatch.properties + the seeded dataset,
 * runs Stage 0 -> 1 -> 2 for all 60 queries, prints Recall@3, Stage-1 Recall@10, precision, p95 latency.
 * Run: java -cp out:lib-gson.jar asia.uap.reclaim.smartmatch.LiveEval smartmatch.properties ../data
 * Uses ~180 API calls (120 embeddings + 60 rankings); AiGovernor spaces the calls (call.delay.ms) and stops at daily.cap (default 200), so it stays inside the free tier.
 */
public final class LiveEval {
    public static void main(String[] a) throws Exception {
        Properties p = new Properties(); try (var r = new FileReader(a[0])) { p.load(r); }
        Duration to = Duration.ofMillis(Long.parseLong(p.getProperty("timeout.ms", "8000")));
        AiGovernor gov = AiGovernor.fromProperties(p);   // spacing, daily cap and cool-down: the eval is governed like the app
        String dimsP = p.getProperty("embed.dimensions", "").trim();
        EmbeddingProvider emb = new CompatEmbeddingProvider(p.getProperty("embed.baseUrl"), p.getProperty("embed.apiKey"),
                p.getProperty("embed.model"), dimsP.isEmpty() ? null : Integer.valueOf(dimsP), to, gov);
        RankingProvider rank = new CompatRankingProvider(p.getProperty("rank.baseUrl"), p.getProperty("rank.apiKey"),
                p.getProperty("rank.model"), Boolean.parseBoolean(p.getProperty("rank.jsonMode", "true")), to, gov);
        MatchService svc = new MatchService(emb, rank);

        // Build the same 120 reports as eval/stage1_eval.py
        List<Report> R = new ArrayList<>(); Map<Integer, Integer> pairOf = new HashMap<>();
        JsonArray pairs = JsonParser.parseString(Files.readString(Path.of(a[1], "pairs.json"))).getAsJsonArray();
        for (int i = 0; i < pairs.size(); i++) {
            JsonArray x = pairs.get(i).getAsJsonArray();
            String fd = x.get(4).getAsString();
            R.add(new Report(R.size(), "lost", x.get(0).getAsString(), x.get(1).getAsString(), x.get(2).getAsString(), "")); pairOf.put(R.size() - 1, i);
            R.add(new Report(R.size(), "found", fd.split(",")[0], x.get(3).getAsString(), fd, x.get(5).getAsString())); pairOf.put(R.size() - 1, i);
        }
        for (JsonElement e : JsonParser.parseString(Files.readString(Path.of(a[1], "distractors.json"))).getAsJsonArray()) {
            JsonArray x = e.getAsJsonArray();
            R.add(new Report(R.size(), x.get(0).getAsString(), x.get(2).getAsString(), x.get(1).getAsString(), x.get(3).getAsString(), ""));
        }

        Map<Integer, float[]> V = new HashMap<>();
        for (Report r : R) { float[] v = svc.tryEmbed(r); if (v != null) V.put(r.id(), v); }
        System.out.printf("embedded %d/%d reports with %s%n", V.size(), R.size(), emb.modelId());

        int q = 0, s1hit = 0, top3 = 0, shown = 0, shownTrue = 0, degraded = 0; List<Long> lat = new ArrayList<>();
        for (Report src : R) {
            Integer pr = pairOf.get(src.id()); if (pr == null) continue; q++;
            int truth = R.stream().filter(r -> pr.equals(pairOf.get(r.id())) && !r.type().equals(src.type())).findFirst().orElseThrow().id();
            List<Report> cands = R.stream().filter(r -> !r.type().equals(src.type())).toList();
            // Stage-1 recall@10, measured independently of the LLM
            float[] sv = V.get(src.id());
            if (sv != null) {
                List<Report> s1 = cands.stream().filter(c -> V.containsKey(c.id()))
                        .sorted((x, y) -> Double.compare(Vectors.cosine(sv, V.get(y.id())), Vectors.cosine(sv, V.get(x.id())))).limit(10).toList();
                if (s1.stream().anyMatch(c -> c.id() == truth)) s1hit++;
            }
            // The eval measures the model, not the rate limit: wait out a cool-down, and retry once if this very query hit the 429.
            // (The app itself refuses during a cool-down; that is the governor doing its job.)
            List<Suggestion> out; long t;
            int attempt = 0;
            do {
                while (gov.coolRemainingSeconds() > 0) Thread.sleep(1000);
                t = System.nanoTime();
                out = svc.match(src, sv, cands, V);
            } while (!out.isEmpty() && out.get(0).confidence() == null && gov.coolRemainingSeconds() > 0 && ++attempt < 2);
            lat.add((System.nanoTime() - t) / 1_000_000);
            if (!out.isEmpty() && out.get(0).confidence() == null) degraded++;
            if (out.stream().limit(3).anyMatch(s -> s.matchedId() == truth)) top3++;
            for (Suggestion s : out) if (s.confidence() != null) { shown++; if (s.matchedId() == truth) shownTrue++; }
           
        }
        Collections.sort(lat);
        System.out.printf("queries %d | Stage-1 recall@10 %.0f%% | end-to-end recall@3 %.0f%% | precision@>=%d %.0f%% (%d shown) | degraded %d | stage-2 latency p50 %d ms p95 %d ms%n",
                q, 100.0 * s1hit / q, 100.0 * top3 / q, MatchService.MIN_CONFIDENCE, shown == 0 ? 0 : 100.0 * shownTrue / shown, shown, degraded,
                lat.get(lat.size() / 2), lat.get((int) Math.ceil(lat.size() * 0.95) - 1));
    }
}
