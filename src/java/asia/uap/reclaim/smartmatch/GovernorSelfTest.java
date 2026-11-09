package asia.uap.reclaim.smartmatch;

import com.sun.net.httpserver.HttpServer;
import java.io.OutputStream;
import java.net.InetSocketAddress;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.util.*;
import java.util.concurrent.*;
import java.util.concurrent.atomic.AtomicInteger;

/**
 * Final criteria F2 to F6 (spec 2026-11-08-m2-final-design.md): the call governor and the "no wasted calls" rules,
 * measured at a fake OpenAI-compatible server, so the numbers are what a real provider would see. No key needed.
 * Run: pwsh scripts\selftest-smartmatch.ps1
 */
public final class GovernorSelfTest {
    static final List<Long> arrivals = Collections.synchronizedList(new ArrayList<>());   // nanoTime of every request
    static final AtomicInteger embedHits = new AtomicInteger(), chatHits = new AtomicInteger();
    static volatile boolean limitNext;                                                    // next request answers 429, Retry-After: 2
    static int passed, failed;

    public static void main(String[] a) throws Exception {
        HttpServer srv = HttpServer.create(new InetSocketAddress("127.0.0.1", 0), 0);
        srv.createContext("/v1/embeddings", ex -> reply(ex, embedHits, "{\"data\":[{\"embedding\":[1.0,0.0]}]}"));
        srv.createContext("/v1/chat/completions", ex -> reply(ex, chatHits,
            "{\"choices\":[{\"message\":{\"content\":\"{\\\"matches\\\":[{\\\"item_id\\\":2,\\\"confidence\\\":91,\\\"reason\\\":\\\"same\\\"}]}\"}}]}"));
        srv.setExecutor(Executors.newCachedThreadPool());
        srv.start();
        String base = "http://127.0.0.1:" + srv.getAddress().getPort() + "/v1/";
        Report src = new Report(1, "lost", "Casio calculator", "Electronics", "silver", "");
        Report cand = new Report(2, "found", "silver calculator", "Electronics", "found in room", "Room 304");
        Map<Integer, float[]> vecs = Map.of(2, new float[]{1f, 0f});
        float[] sv = {1f, 0f};

        // F2: 20 calls requested at once reach the server no faster than one per call.delay.ms.
        // One ungoverned warm-up call first: the first request pays ~100 ms of connection set-up, which would
        // shrink the first arrival gap and say nothing about the governor (seen in a probe: gaps 99, 201, 200, 200, ...).
        emb(base, new AiGovernor(0, 1000, 0)).embed("warm-up");
        reset();
        long delay = 200;
        EmbeddingProvider e2 = emb(base, new AiGovernor(delay, 1000, 60_000));
        ExecutorService pool = Executors.newFixedThreadPool(20);
        List<Future<?>> fs = new ArrayList<>();
        for (int i = 0; i < 20; i++) fs.add(pool.submit(() -> { try { e2.embed("x"); } catch (Exception ignored) {} }));
        for (Future<?> f : fs) f.get();
        pool.shutdown();
        List<Long> t = new ArrayList<>(arrivals); Collections.sort(t);
        long minGapMs = Long.MAX_VALUE;
        for (int i = 1; i < t.size(); i++) minGapMs = Math.min(minGapMs, (t.get(i) - t.get(i - 1)) / 1_000_000);
        check("F2 20 calls at once: all 20 arrive, none closer than " + delay + " ms (min gap " + minGapMs + " ms)",
              t.size() == 20 && minGapMs >= delay - 20);

        // F3: with daily.cap=3 the fourth call makes no network request and takes the fallback path.
        reset();
        AiGovernor g3 = new AiGovernor(10, 3, 0);
        MatchService s3 = new MatchService(emb(base, g3), rank(base, g3));
        for (int i = 0; i < 3; i++) s3.tryEmbed(src);
        List<Suggestion> out3 = s3.match(src, sv, List.of(cand), vecs);
        check("F3 daily.cap=3: 4th call makes no request (embed hits " + embedHits + ", chat hits " + chatHits + ")",
              embedHits.get() == 3 && chatHits.get() == 0);
        check("F3 and the refused call takes the similarity-only path",
              out3.size() == 1 && out3.get(0).confidence() == null && out3.get(0).matchedId() == 2);

        // F4: after a 429 with Retry-After: 2, calls inside the next 2 seconds make no request; the call after does.
        reset();
        AiGovernor g4 = new AiGovernor(10, 1000, 60_000);
        MatchService s4 = new MatchService(emb(base, g4), rank(base, g4));
        limitNext = true;
        s4.tryEmbed(src);                                   // gets the 429
        int afterLimit = embedHits.get();
        s4.tryEmbed(src);                                   // t ~ 0 s
        Thread.sleep(1000);
        s4.tryEmbed(src);                                   // t ~ 1 s
        int duringCool = embedHits.get();
        Thread.sleep(1300);                                 // t ~ 2.3 s
        float[] after = s4.tryEmbed(src);
        check("F4 429 + Retry-After 2: no request during the 2 s (hits " + afterLimit + " -> " + duringCool + ")",
              afterLimit == 1 && duringCool == 1);
        check("F4 and the call after the cool-down goes through", embedHits.get() == 2 && after != null);

        // F5: an edit that leaves the canonical text unchanged makes zero embedding calls; changing the description makes one.
        reset();
        AiGovernor g5 = new AiGovernor(10, 1000, 0);
        MatchService s5 = new MatchService(emb(base, g5), rank(base, g5));
        MatchService.Embedded first = s5.refreshEmbedding(src, null);
        int h1 = embedHits.get();
        MatchService.Embedded same = s5.refreshEmbedding(src, first.hash());
        int h2 = embedHits.get();
        Report edited = new Report(1, "lost", "Casio calculator", "Electronics", "silver, scratched corner", "");
        MatchService.Embedded changed = s5.refreshEmbedding(edited, first.hash());
        check("F5 first save embeds once (hits " + h1 + ")", h1 == 1 && first.vector() != null);
        check("F5 edit with the same text: zero embedding calls (hits " + h1 + " -> " + h2 + ")", h2 == 1 && same == null);
        check("F5 changed description: exactly one more call, new hash",
              embedHits.get() == 2 && changed != null && changed.vector() != null && !changed.hash().equals(first.hash()));

        // F6: no candidates of the opposite type means zero ranking calls (and a candidate without a vector is no candidate).
        reset();
        AiGovernor g6 = new AiGovernor(10, 1000, 0);
        MatchService s6 = new MatchService(emb(base, g6), rank(base, g6));
        s6.match(src, sv, List.of(), Map.of());
        s6.match(src, sv, List.of(cand), Map.of());
        int none = chatHits.get();
        s6.match(src, sv, List.of(cand), vecs);
        check("F6 no candidates, or none with a vector: zero ranking calls (hits " + none + ")", none == 0);
        check("F6 control: one candidate with a vector makes exactly one ranking call", chatHits.get() == 1);

        srv.stop(0);
        ((ExecutorService) srv.getExecutor()).shutdownNow();
        System.out.printf("%n%d passed, %d failed%n", passed, failed);
        System.exit(failed == 0 ? 0 : 1);
    }

    static EmbeddingProvider emb(String base, AiGovernor g) { return new CompatEmbeddingProvider(base, "k", "fake", null, Duration.ofSeconds(5), g); }
    static RankingProvider rank(String base, AiGovernor g) { return new CompatRankingProvider(base, "k", "fake", true, Duration.ofSeconds(5), g); }
    static void reset() { arrivals.clear(); embedHits.set(0); chatHits.set(0); limitNext = false; }

    static void reply(com.sun.net.httpserver.HttpExchange ex, AtomicInteger hits, String body) throws java.io.IOException {
        arrivals.add(System.nanoTime()); hits.incrementAndGet();
        ex.getRequestBody().readAllBytes();
        if (limitNext) { limitNext = false; ex.getResponseHeaders().add("Retry-After", "2"); ex.sendResponseHeaders(429, -1); ex.close(); return; }
        byte[] b = body.getBytes(StandardCharsets.UTF_8);
        ex.sendResponseHeaders(200, b.length); try (OutputStream o = ex.getResponseBody()) { o.write(b); }
    }

    static void check(String name, boolean ok) {
        if (ok) passed++; else failed++;
        System.out.println((ok ? "PASS  " : "FAIL  ") + name);
    }
}
