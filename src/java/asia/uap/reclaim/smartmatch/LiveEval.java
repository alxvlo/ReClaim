package asia.uap.reclaim.smartmatch;

import java.io.FileReader;
import java.io.Reader;
import java.nio.file.Path;
import java.time.Duration;
import java.util.Properties;

/**
 * Section 6.9 evaluation against a REAL provider, from the command line. The loop itself is {@link EvalRunner#run}, the same
 * code the /admin/smartmatch page runs, so the two always report the same numbers. Reads smartmatch.properties and the sample data,
 * prints Recall@3, Stage-1 Recall@10, precision, p95 latency. This one waits out a rate-limit cool-down instead of stopping.
 * Run: java -cp out:lib-gson.jar asia.uap.reclaim.smartmatch.LiveEval smartmatch.properties src/java/asia/uap/reclaim/smartmatch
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

        EvalRunner.Corpus corpus;
        try (Reader pairs = new FileReader(Path.of(a[1], "pairs.json").toFile());
             Reader distractors = new FileReader(Path.of(a[1], "distractors.json").toFile())) {
            corpus = EvalRunner.loadCorpus(pairs, distractors);
        }
        System.out.printf("%d reports, %d queries, %d calls needed; model %s%n", corpus.reports().size(), corpus.queries(), corpus.callsNeeded(), emb.modelId());
        EvalRunner.Result r = EvalRunner.run(new MatchService(emb, rank), gov, corpus, new java.util.HashMap<>(), 0, true,
                (done, total) -> { if (done % 20 == 0) System.out.printf("  %d of %d calls%n", done, total); }, () -> false);

        System.out.printf("queries %d of %d | Stage-1 recall@10 %.0f%% | end-to-end recall@3 %.0f%% | precision@>=%d %.0f%% (%d shown) | degraded %d | stage-2 latency p50 %d ms p95 %d ms%n",
                r.queries(), r.planned(), r.getRecall10(), r.getRecall3(), MatchService.MIN_CONFIDENCE, r.getPrecision(), r.shown(), r.degraded(), r.p50Ms(), r.p95Ms());
        if (!r.complete()) System.out.println("INCOMPLETE: " + r.stopReason());
    }
}
