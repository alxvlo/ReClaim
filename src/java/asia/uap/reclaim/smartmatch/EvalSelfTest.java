package asia.uap.reclaim.smartmatch;

import com.sun.net.httpserver.HttpServer;
import java.io.OutputStream;
import java.io.StringReader;
import java.net.InetSocketAddress;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.Executors;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Evaluation-run criteria E1 to E4, E6, E9 and E10 (spec 2026-11-08-m2-final-design.md). A tiny corpus with hand-calculated answers,
 * served by a fake OpenAI-compatible server, so the expected numbers come from the requirement and not from running the code.
 *
 * Corpus (ids by position): pairs 0..2 give lost = 0,2,4 and found = 1,3,5; distractors are 6 (a FOUND decoy that matches
 * pair 3's lost report better than its true partner does), 7 (LOST filler) and 8 (FOUND filler). 9 reports, 6 queries, 15 calls.
 * The fake ranker returns the most similar candidate, so only the query "lost report of pair 3" ranks the wrong report first:
 * Stage-1 recall@10 = 6/6, recall@3 = 5/6, shown = 6, shown and true = 5, degraded = 0.
 *
 * Run: pwsh scripts\selftest-smartmatch.ps1
 */
public final class EvalSelfTest {
    static final String PAIRS = """
        [["pair1 lost thing","Misc","pair1 lost desc","Misc","pair1 found, desc","Hall"],
         ["pair2 lost thing","Misc","pair2 lost desc","Misc","pair2 found, desc","Hall"],
         ["pair3 lost thing","Misc","pair3 lost desc","Misc","pair3 extra, found desc","Hall"]]""";
    static final String DISTRACTORS = """
        [["found","Misc","pair3 decoy","pair3 decoy"],["lost","Misc","filler lost","filler"],["found","Misc","filler found","filler"]]""";
    static final String[] TOKENS = {"pair1", "pair2", "pair3", "extra", "filler"};

    static final AtomicInteger requests = new AtomicInteger(), embeds = new AtomicInteger(), chats = new AtomicInteger();
    static volatile int limitAt;           // the Nth request overall answers 429 with Retry-After: limitSeconds (0 = never)
    static volatile int limitSeconds = 60;
    static volatile int chatDelayMs;       // the fake ranker answers after this long (E10)
    static int passed, failed;

    public static void main(String[] a) throws Exception {
        HttpServer srv = HttpServer.create(new InetSocketAddress("127.0.0.1", 0), 0);
        srv.createContext("/v1/embeddings", ex -> handle(ex, true));
        srv.createContext("/v1/chat/completions", ex -> handle(ex, false));
        srv.setExecutor(Executors.newCachedThreadPool());
        srv.start();
        String base = "http://127.0.0.1:" + srv.getAddress().getPort() + "/v1/";

        EvalRunner.Corpus corpus = EvalRunner.loadCorpus(new StringReader(PAIRS), new StringReader(DISTRACTORS));

        // E6: shared runner, hand-calculated numbers.
        check("E6 corpus: 9 reports, 6 queries, 15 calls needed", corpus.reports().size() == 9 && corpus.queries() == 6 && corpus.callsNeeded() == 15);
        reset();
        AiGovernor g = new AiGovernor(5, 1000, 60_000);
        EvalRunner.Result r = EvalRunner.run(svc(base, g), g, corpus, new java.util.HashMap<>(), 0, false, (d, t) -> {}, () -> false);
        check("E6 full run: 6 queries, Stage-1 6/6, top-3 5/6, shown 6, shown true 5, degraded 0, complete (got "
              + r.queries() + "," + r.stage1Hits() + "," + r.top3Hits() + "," + r.shown() + "," + r.shownTrue() + "," + r.degraded() + "," + r.complete() + ")",
              r.queries() == 6 && r.stage1Hits() == 6 && r.top3Hits() == 5 && r.shown() == 6 && r.shownTrue() == 5 && r.degraded() == 0 && r.complete());
        check("E6 percentages: recall@10 100, recall@3 83.3, precision 83.3",
              near(r.getRecall10(), 100) && near(r.getRecall3(), 83.33) && near(r.getPrecision(), 83.33));
        check("E6 no wasted calls: exactly 9 embedding and 6 ranking requests (got " + embeds + "," + chats + ")", embeds.get() == 9 && chats.get() == 6);

        // E1: the pre-flight arithmetic. available = cap - used - reserve; ok when available >= needed and no cool-down.
        EvalRunner.Plan p1 = EvalRunner.plan(180, 30, 200, 0, 10);
        check("E1 cap 200, used 30, reserve 10: available 160, refused, message says need 180 and 160",
              !p1.ok() && p1.available() == 160 && p1.message().contains("180") && p1.message().contains("160"));
        check("E1 nothing used: available 190, ok", EvalRunner.plan(180, 0, 200, 0, 10).ok() && EvalRunner.plan(180, 0, 200, 0, 10).available() == 190);
        check("E1 boundary: used 10 is exactly enough (180), used 11 is not (179)",
              EvalRunner.plan(180, 10, 200, 0, 10).ok() && !EvalRunner.plan(180, 11, 200, 0, 10).ok());
        EvalRunner.Plan p4 = EvalRunner.plan(180, 0, 200, 45, 10);
        check("E1 a cool-down refuses whatever the quota, and says so", !p4.ok() && p4.message().toLowerCase().contains("cool"));

        // E3: stop is honoured before the next call, never mid-call: flag set after call 4, so exactly 4 requests.
        reset();
        AiGovernor g3 = new AiGovernor(5, 1000, 60_000);
        boolean[] stop = {false};
        EvalRunner.Result r3 = EvalRunner.run(svc(base, g3), g3, corpus, new java.util.HashMap<>(), 0, false, (d, t) -> { if (d >= 4) stop[0] = true; }, () -> stop[0]);
        check("E3 stop after call 4: exactly 4 requests, no queries, incomplete, reason says stopped (got "
              + requests + ", " + r3.queries() + ", " + r3.complete() + ", '" + r3.stopReason() + "')",
              requests.get() == 4 && r3.queries() == 0 && !r3.complete() && r3.stopReason().contains("stopped"));

        // E4: a 429 on request 11 (the second ranking call) ends the web run: no request after it, partial numbers kept.
        reset(); limitAt = 11; limitSeconds = 60;
        AiGovernor g4 = new AiGovernor(5, 1000, 60_000);
        EvalRunner.Result r4 = EvalRunner.run(svc(base, g4), g4, corpus, new java.util.HashMap<>(), 0, false, (d, t) -> {}, () -> false);
        check("E4 429 on request 11: nothing after it (requests " + requests + "), 1 query kept (the refused one is not counted), incomplete, reason says rate limit (got "
              + r4.queries() + ", " + r4.top3Hits() + ", '" + r4.stopReason() + "')",
              requests.get() == 11 && r4.queries() == 1 && r4.top3Hits() == 1 && !r4.complete() && r4.stopReason().toLowerCase().contains("rate limit"));

        // E4: the daily cap. 10 calls allowed = 9 embeddings + 1 ranking; the next call is not attempted.
        reset();
        AiGovernor g5 = new AiGovernor(5, 10, 60_000);
        EvalRunner.Result r5 = EvalRunner.run(svc(base, g5), g5, corpus, new java.util.HashMap<>(), 0, false, (d, t) -> {}, () -> false);
        check("E4 daily cap 10: 10 requests, 1 query, incomplete, reason says daily cap (got " + requests + ", " + r5.queries() + ", '" + r5.stopReason() + "')",
              requests.get() == 10 && r5.queries() == 1 && !r5.complete() && r5.stopReason().toLowerCase().contains("daily cap"));

        // E4: the live reserve. cap 20, reserve 8: calls are allowed while used < 12, so 12 requests (9 embeddings + 3 queries).
        reset();
        AiGovernor g6 = new AiGovernor(5, 20, 60_000);
        EvalRunner.Result r6 = EvalRunner.run(svc(base, g6), g6, corpus, new java.util.HashMap<>(), 8, false, (d, t) -> {}, () -> false);
        check("E4 reserve 8 of cap 20: 12 requests, 3 queries, incomplete, reason says reserve (got " + requests + ", " + r6.queries() + ", '" + r6.stopReason() + "')",
              requests.get() == 12 && r6.queries() == 3 && !r6.complete() && r6.stopReason().toLowerCase().contains("reserve"));

        // E6: the CLI keeps its old behaviour (wait out a cool-down, retry the query once) and reaches the same numbers.
        reset(); limitAt = 11; limitSeconds = 1;
        AiGovernor g7 = new AiGovernor(5, 1000, 60_000);
        EvalRunner.Result r7 = EvalRunner.run(svc(base, g7), g7, corpus, new java.util.HashMap<>(), 0, true, (d, t) -> {}, () -> false);
        check("E6 waiting mode: a 1 s cool-down is waited out and the query retried; same numbers as the clean run (got "
              + r7.queries() + "," + r7.top3Hits() + "," + r7.shown() + "," + r7.degraded() + "," + r7.complete() + ", chats " + chats + ")",
              r7.queries() == 6 && r7.top3Hits() == 5 && r7.shown() == 6 && r7.degraded() == 0 && r7.complete() && chats.get() == 7);

        // E9: resume. A 429 on request 4 (the 4th embedding) ends the web run with reports 0..2 embedded; the next run reuses them.
        EvalRun job = new EvalRun();
        java.util.Map<Integer, float[]> kept = job.vectors("fake");
        check("E9 before any run: 15 calls left", EvalRunner.callsLeft(corpus, kept) == 15);
        reset(); limitAt = 4; limitSeconds = 1;
        AiGovernor g9 = new AiGovernor(5, 1000, 60_000);
        EvalRunner.Result r9a = EvalRunner.run(svc(base, g9), g9, corpus, kept, 0, false, (d, t) -> {}, () -> false);
        check("E9 cut off at request 4: 4 requests, 3 embeddings kept, 12 calls left (got " + requests + ", " + kept.size() + ", " + EvalRunner.callsLeft(corpus, kept) + ")",
              requests.get() == 4 && !r9a.complete() && kept.size() == 3 && EvalRunner.callsLeft(corpus, kept) == 12);
        while (g9.coolRemainingSeconds() > 0) Thread.sleep(50);
        reset();
        EvalRunner.Result r9b = EvalRunner.run(svc(base, g9), g9, corpus, job.vectors("fake"), 0, false, (d, t) -> {}, () -> false);
        check("E9 resumed run: exactly 6 embedding and 6 ranking requests, clean-run numbers (got " + embeds + "," + chats + "; "
              + r9b.queries() + "," + r9b.stage1Hits() + "," + r9b.top3Hits() + "," + r9b.complete() + ")",
              embeds.get() == 6 && chats.get() == 6 && r9b.queries() == 6 && r9b.stage1Hits() == 6 && r9b.top3Hits() == 5 && r9b.complete());
        check("E9 a different embedding model starts from nothing", job.vectors("other").isEmpty() && EvalRunner.callsLeft(corpus, job.vectors("other")) == 15);

        // E10: latency is the ranking request only. 500 ms spacing, a ranker that answers after 100 ms: about 100 ms, not about 500.
        reset(); chatDelayMs = 100;
        AiGovernor g10 = new AiGovernor(500, 1000, 60_000);
        EvalRunner.Result r10 = EvalRunner.run(svc(base, g10), g10, corpus, new java.util.HashMap<>(), 0, false, (d, t) -> {}, () -> false);
        check("E10 latency excludes the governor's wait: p50 >= 100 ms and p95 < 300 ms with 500 ms spacing, counts unchanged (got p50 "
              + r10.p50Ms() + ", p95 " + r10.p95Ms() + ", " + r10.queries() + "," + r10.top3Hits() + ")",
              r10.p50Ms() >= 100 && r10.p95Ms() < 300 && r10.queries() == 6 && r10.top3Hits() == 5);

        // E2 and E3 at the job level: one run at a time; stop; the end state follows the result.
        EvalRun run = new EvalRun();
        CountDownLatch release = new CountDownLatch(1);
        boolean first = run.start((p, s) -> { while (!s.getAsBoolean()) Thread.sleep(10); return new EvalRunner.Result(2, 6, 2, 2, 2, 2, 0, 5, 9, false, "stopped by admin"); });
        boolean second = run.start((p, s) -> { release.countDown(); return null; });
        check("E2 a second Start while RUNNING is refused and its task never runs",
              first && !second && release.getCount() == 1 && run.snapshot().state() == EvalRun.State.RUNNING);
        run.stop();
        check("E3 stop ends the job as ABORTED and keeps the partial result", waitFor(run, EvalRun.State.ABORTED) && run.snapshot().result().queries() == 2);
        boolean again = run.start((p, s) -> { p.update(15, 15); return new EvalRunner.Result(6, 6, 6, 5, 6, 5, 0, 5, 9, true, ""); });
        check("E2 after the run ends a new one may start, and a complete result ends as DONE",
              again && waitFor(run, EvalRun.State.DONE) && run.snapshot().done() == 15 && run.snapshot().result().complete());
        run.start((p, s) -> { throw new IllegalStateException("boom"); });
        check("E4 an exception ends the job as FAILED with its message", waitFor(run, EvalRun.State.FAILED) && run.snapshot().message().contains("boom"));

        srv.stop(0);
        ((java.util.concurrent.ExecutorService) srv.getExecutor()).shutdownNow();
        System.out.printf("%n%d passed, %d failed%n", passed, failed);
        System.exit(failed == 0 ? 0 : 1);
    }

    static MatchService svc(String base, AiGovernor g) {
        return new MatchService(new CompatEmbeddingProvider(base, "k", "fake", null, Duration.ofSeconds(5), g),
                                new CompatRankingProvider(base, "k", "fake", true, Duration.ofSeconds(5), g));
    }

    static void reset() { requests.set(0); embeds.set(0); chats.set(0); limitAt = 0; chatDelayMs = 0; }

    static boolean near(double x, double y) { return Math.abs(x - y) < 0.01; }

    static boolean waitFor(EvalRun run, EvalRun.State s) throws InterruptedException {
        for (int i = 0; i < 300; i++) { if (run.snapshot().state() == s) return true; Thread.sleep(10); }
        return false;
    }

    static void handle(com.sun.net.httpserver.HttpExchange ex, boolean embedding) throws java.io.IOException {
        int n = requests.incrementAndGet();
        (embedding ? embeds : chats).incrementAndGet();   // counted on arrival, so a request answered 429 still counts
        String body = new String(ex.getRequestBody().readAllBytes(), StandardCharsets.UTF_8);
        if (n == limitAt) { ex.getResponseHeaders().add("Retry-After", String.valueOf(limitSeconds)); ex.sendResponseHeaders(429, -1); ex.close(); return; }
        if (!embedding && chatDelayMs > 0) try { Thread.sleep(chatDelayMs); } catch (InterruptedException e) { Thread.currentThread().interrupt(); }
        String out;
        if (embedding) {
            String text = body.toLowerCase();
            float[] v = new float[TOKENS.length];
            for (int i = 0; i < TOKENS.length; i++) { Matcher m = Pattern.compile(TOKENS[i]).matcher(text); while (m.find()) v[i]++; }
            StringBuilder sb = new StringBuilder("[");
            float[] nv = Vectors.normalise(v);
            for (int i = 0; i < nv.length; i++) sb.append(i == 0 ? "" : ",").append(nv[i]);
            out = "{\"data\":[{\"embedding\":" + sb + "]}]}";
        } else {
            Matcher m = Pattern.compile("- id (\\d+):").matcher(body);
            String id = m.find() ? m.group(1) : "-1";
            out = "{\"choices\":[{\"message\":{\"content\":\"{\\\"matches\\\":[{\\\"item_id\\\":" + id + ",\\\"confidence\\\":90,\\\"reason\\\":\\\"same\\\"}]}\"}}]}";
        }
        byte[] b = out.getBytes(StandardCharsets.UTF_8);
        ex.sendResponseHeaders(200, b.length); try (OutputStream o = ex.getResponseBody()) { o.write(b); }
    }

    static void check(String name, boolean ok) {
        if (ok) passed++; else failed++;
        System.out.println((ok ? "PASS  " : "FAIL  ") + name);
    }
}
