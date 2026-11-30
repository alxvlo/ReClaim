package asia.uap.reclaim.smartmatch;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonParser;
import java.io.FileReader;
import java.io.Reader;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Properties;

/**
 * The section 6.9 evaluation against the real provider (F14), run from the command line. It reads smartmatch.properties and
 * the sample data (30 pairs + 60 distractors = 120 reports, 60 queries, 180 calls), never the database. It prints Stage-1
 * Recall@10, end-to-end Recall@3, precision and ranking latency. Calls go through the AiGovernor, so they are spaced and
 * capped like in the app. After a rate-limit cool-down it waits and asks that query again once.
 *
 * Run it from the project folder after a build:
 *   java -cp "build/web/WEB-INF/classes;web/WEB-INF/lib/gson-2.13.1.jar" asia.uap.reclaim.smartmatch.LiveEval
 *        <tomcat>/conf/smartmatch.properties src/java/asia/uap/reclaim/smartmatch
 * Slashes are forward on purpose: in a Java comment a backslash before "u" is read as a unicode escape and breaks the build.
 */
public final class LiveEval {
    private LiveEval() {}

    /** reports: the pairs first (lost, found, lost, found, ...), then the distractors. pairOf: report id to pair index; distractors aren't in it. */
    record Corpus(List<Report> reports, Map<Integer, Integer> pairOf) {
        int queries() { return pairOf.size(); }                  // both reports of a pair are queries: 30 pairs, 60 queries
        int callsNeeded() { return reports.size() + queries(); }  // one embedding per report, one ranking per query
    }

    record Result(int queries, int stage1Hits, int top3Hits, int shown, int shownTrue, int degraded, long p50Ms, long p95Ms) {
        static double pct(int part, int whole) { return whole == 0 ? 0 : 100.0 * part / whole; }
        double recall10() { return pct(stage1Hits, queries); }
        double recall3() { return pct(top3Hits, queries); }
        double precision() { return pct(shownTrue, shown); }
    }

    public static void main(String[] a) throws Exception {
        Properties p = new Properties();
        try (Reader r = new FileReader(a[0])) { p.load(r); }
        AiGovernor gov = AiGovernor.fromProperties(p);
        GeminiClient ai = GeminiClient.fromProperties(p, gov);
        Corpus corpus;
        try (Reader pairs = new FileReader(Path.of(a[1], "pairs.json").toFile());
             Reader distractors = new FileReader(Path.of(a[1], "distractors.json").toFile())) {
            corpus = load(pairs, distractors);
        }
        System.out.printf("%d reports, %d queries, %d calls needed; model %s%n", corpus.reports().size(), corpus.queries(), corpus.callsNeeded(), ai.embedModelId());
        Result r = run(new MatchService(ai), gov, corpus);
        System.out.printf("queries %d | Stage-1 recall@10 %.1f%% | recall@3 %.1f%% | precision@>=%d %.1f%% (%d shown) | degraded %d | ranking latency p50 %d ms p95 %d ms%n",
                r.queries(), r.recall10(), r.recall3(), MatchService.MIN_CONFIDENCE, r.precision(), r.shown(), r.degraded(), r.p50Ms(), r.p95Ms());
        if (r.degraded() > 0) System.out.println("Some calls failed or were refused (daily cap?): those queries count as degraded, not as measurements of the model.");
    }

    /** pairs.json rows: [lostName, lostCategory, lostDescription, foundCategory, foundDescription, foundLocation].
     *  distractors.json rows: [type, category, name, description]. */
    static Corpus load(Reader pairs, Reader distractors) {
        List<Report> reports = new ArrayList<>();
        Map<Integer, Integer> pairOf = new HashMap<>();
        JsonArray ps = JsonParser.parseReader(pairs).getAsJsonArray();
        for (int i = 0; i < ps.size(); i++) {
            JsonArray x = ps.get(i).getAsJsonArray();
            String foundDesc = x.get(4).getAsString();
            reports.add(new Report(reports.size(), "lost", x.get(0).getAsString(), x.get(1).getAsString(), x.get(2).getAsString(), ""));
            pairOf.put(reports.size() - 1, i);
            reports.add(new Report(reports.size(), "found", foundDesc.split(",")[0], x.get(3).getAsString(), foundDesc, x.get(5).getAsString()));
            pairOf.put(reports.size() - 1, i);
        }
        for (JsonElement e : JsonParser.parseReader(distractors).getAsJsonArray()) {
            JsonArray x = e.getAsJsonArray();
            reports.add(new Report(reports.size(), x.get(0).getAsString(), x.get(2).getAsString(), x.get(1).getAsString(), x.get(3).getAsString(), ""));
        }
        return new Corpus(List.copyOf(reports), Map.copyOf(pairOf));
    }

    /** Embeds every report, runs the full pipeline for each query and checks it against the known pair. */
    static Result run(MatchService svc, AiGovernor gov, Corpus c) throws InterruptedException {
        List<Report> reports = c.reports();
        Map<Integer, float[]> vectors = new HashMap<>();
        int calls = 0;
        for (Report r : reports) {
            float[] v = svc.tryEmbed(r.canonicalText());
            if (v != null) vectors.put(r.id(), v);
            if (++calls % 20 == 0) System.out.printf("  %d of %d calls%n", calls, c.callsNeeded());
        }

        int q = 0, stage1 = 0, top3 = 0, shown = 0, shownTrue = 0, degraded = 0;
        List<Long> latency = new ArrayList<>();
        for (Report src : reports) {
            Integer pair = c.pairOf().get(src.id());
            if (pair == null) continue;                                       // distractors aren't queries
            int truth = reports.stream().filter(r -> pair.equals(c.pairOf().get(r.id())) && !r.type().equals(src.type())).findFirst().orElseThrow().id();
            List<Report> candidates = reports.stream().filter(r -> !r.type().equals(src.type())).toList();
            float[] sv = vectors.get(src.id());
            boolean s1Hit = sv != null && candidates.stream().filter(x -> vectors.containsKey(x.id()))
                    .sorted((x, y) -> Double.compare(Vectors.cosine(sv, vectors.get(y.id())), Vectors.cosine(sv, vectors.get(x.id()))))
                    .limit(MatchService.SHORTLIST).anyMatch(x -> x.id() == truth);   // Stage-1 recall, without the ranking model

            List<Suggestion> out;
            int attempt = 0;
            do {
                while (gov.coolRemainingSeconds() > 0) Thread.sleep(1000);   // we want the model's numbers, not the rate limit's
                out = svc.match(src, sv, candidates, vectors);
            } while (degraded(out) && gov.coolRemainingSeconds() > 0 && ++attempt < 2);
            if (++calls % 20 == 0) System.out.printf("  %d of %d calls%n", calls, c.callsNeeded());

            q++;
            if (s1Hit) stage1++;
            latency.add(gov.lastCallMs());   // the ranking request alone, not the governor's wait (E10)
            if (degraded(out)) degraded++;
            if (out.stream().limit(3).anyMatch(s -> s.matchedId() == truth)) top3++;
            for (Suggestion s : out) if (s.confidence() != null) { shown++; if (s.matchedId() == truth) shownTrue++; }
        }
        Collections.sort(latency);
        long p50 = latency.isEmpty() ? 0 : latency.get(latency.size() / 2);
        long p95 = latency.isEmpty() ? 0 : latency.get((int) Math.ceil(latency.size() * 0.95) - 1);
        return new Result(q, stage1, top3, shown, shownTrue, degraded, p50, p95);
    }

    /** True when the ranking call failed or was refused, so suggestions have similarity only and no confidence. */
    private static boolean degraded(List<Suggestion> out) { return !out.isEmpty() && out.get(0).confidence() == null; }
}
