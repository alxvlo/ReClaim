package asia.uap.reclaim.smartmatch;

import com.sun.net.httpserver.HttpServer;
import java.io.OutputStream;
import java.io.StringReader;
import java.net.InetSocketAddress;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.util.concurrent.Executors;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Checks the LiveEval numbers (criteria E6 and E10, spec 2026-11-08-m2-final-design.md) on a tiny corpus with answers
 * worked out by hand, served by a fake OpenAI-compatible server. The expected numbers come from the requirement, not from
 * running the code.
 *
 * Corpus (ids by position): pairs 0..2 give lost = 0,2,4 and found = 1,3,5. The distractors are 6 (a FOUND decoy that
 * matches pair 3's lost report better than its true partner does), 7 (LOST filler) and 8 (FOUND filler). That makes 9 reports,
 * 6 queries and 15 calls. The fake ranker returns the most similar candidate, so only the query "lost report of pair 3" ranks
 * the wrong report first. Expected: Stage-1 recall@10 = 6/6, recall@3 = 5/6, shown = 6, shown and true = 5, degraded = 0.
 *
 * Run: pwsh scripts/selftest-smartmatch.ps1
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

        LiveEval.Corpus corpus = LiveEval.load(new StringReader(PAIRS), new StringReader(DISTRACTORS));

        // E6: hand-calculated numbers.
        check("E6 corpus: 9 reports, 6 queries, 15 calls needed", corpus.reports().size() == 9 && corpus.queries() == 6 && corpus.callsNeeded() == 15);
        reset();
        AiGovernor g = new AiGovernor(5, 1000, 60_000);
        LiveEval.Result r = LiveEval.run(svc(base, g), g, corpus);
        check("E6 full run: 6 queries, Stage-1 6/6, top-3 5/6, shown 6, shown true 5, degraded 0 (got "
              + r.queries() + "," + r.stage1Hits() + "," + r.top3Hits() + "," + r.shown() + "," + r.shownTrue() + "," + r.degraded() + ")",
              r.queries() == 6 && r.stage1Hits() == 6 && r.top3Hits() == 5 && r.shown() == 6 && r.shownTrue() == 5 && r.degraded() == 0);
        check("E6 percentages: recall@10 100, recall@3 83.3, precision 83.3",
              near(r.recall10(), 100) && near(r.recall3(), 83.33) && near(r.precision(), 83.33));
        check("E6 no wasted calls: exactly 9 embedding and 6 ranking requests (got " + embeds + "," + chats + ")", embeds.get() == 9 && chats.get() == 6);

        // E6: a 429 on request 11 (the second ranking call) with Retry-After 1 is waited out, then that query is asked again.
        reset(); limitAt = 11; limitSeconds = 1;
        AiGovernor g7 = new AiGovernor(5, 1000, 60_000);
        LiveEval.Result r7 = LiveEval.run(svc(base, g7), g7, corpus);
        check("E6 a 1 s cool-down is waited out and the query retried; same numbers as the clean run (got "
              + r7.queries() + "," + r7.top3Hits() + "," + r7.shown() + "," + r7.degraded() + ", chats " + chats + ")",
              r7.queries() == 6 && r7.top3Hits() == 5 && r7.shown() == 6 && r7.degraded() == 0 && chats.get() == 7);

        // E10: latency is the ranking request alone. With 500 ms spacing and a ranker that answers in 100 ms, expect about 100, not 500.
        reset(); chatDelayMs = 100;
        AiGovernor g10 = new AiGovernor(500, 1000, 60_000);
        LiveEval.Result r10 = LiveEval.run(svc(base, g10), g10, corpus);
        check("E10 latency excludes the governor's wait: p50 >= 100 ms and p95 < 300 ms with 500 ms spacing, counts unchanged (got p50 "
              + r10.p50Ms() + ", p95 " + r10.p95Ms() + ", " + r10.queries() + "," + r10.top3Hits() + ")",
              r10.p50Ms() >= 100 && r10.p95Ms() < 300 && r10.queries() == 6 && r10.top3Hits() == 5);

        srv.stop(0);
        ((java.util.concurrent.ExecutorService) srv.getExecutor()).shutdownNow();
        System.out.printf("%n%d passed, %d failed%n", passed, failed);
        System.exit(failed == 0 ? 0 : 1);
    }

    static MatchService svc(String base, AiGovernor g) {
        return new MatchService(new GeminiClient(base, "k", "fake", null, "fake", Duration.ofSeconds(5), g));
    }

    static void reset() { requests.set(0); embeds.set(0); chats.set(0); limitAt = 0; chatDelayMs = 0; }

    static boolean near(double x, double y) { return Math.abs(x - y) < 0.01; }

    static void handle(com.sun.net.httpserver.HttpExchange ex, boolean embedding) throws java.io.IOException {
        int n = requests.incrementAndGet();
        (embedding ? embeds : chats).incrementAndGet();   // counted when it arrives, so a 429 still counts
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
