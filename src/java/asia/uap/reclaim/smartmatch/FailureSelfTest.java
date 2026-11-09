package asia.uap.reclaim.smartmatch;

import com.sun.net.httpserver.HttpServer;
import java.io.OutputStream;
import java.net.InetSocketAddress;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.util.*;

/**
 * Offline proof of the failure-handling claims in Section 6.4/6.9. Spins up a fake
 * OpenAI-compatible server on localhost and replays the bad responses real APIs produce.
 * Run: pwsh scriptsselftest-smartmatch.ps1
 */
public final class FailureSelfTest {
    static String mode = "ok";
    static int passed = 0, failed = 0;

    public static void main(String[] a) throws Exception {
        HttpServer srv = HttpServer.create(new InetSocketAddress("127.0.0.1", 0), 0);
        srv.createContext("/v1/chat/completions", ex -> {
            String content = switch (mode) {
                case "ok"           -> "{\"matches\":[{\"item_id\":2,\"confidence\":91,\"reason\":\"Same silver calculator.\"}]}";
                case "hallucinate"  -> "{\"matches\":[{\"item_id\":999,\"confidence\":99,\"reason\":\"invented\"},{\"item_id\":2,\"confidence\":80,\"reason\":\"real\"}]}";
                case "fenced"       -> "```json\n[{\"item_id\":3,\"confidence\":70,\"reason\":\"ok\"}]\n```";
                case "lowconf"      -> "{\"matches\":[{\"item_id\":2,\"confidence\":40,\"reason\":\"weak\"}]}";
                case "malformed"    -> "Sure! Here are the matches: item 2 looks right.";
                default -> "";
            };
            if (mode.equals("slow")) sleep(3000);
            int code = mode.equals("ratelimit") ? 429 : 200;
            String body = "{\"choices\":[{\"message\":{\"content\":" + new com.google.gson.Gson().toJson(content) + "}}]}";
            byte[] b = body.getBytes(StandardCharsets.UTF_8);
            ex.sendResponseHeaders(code, b.length); try (OutputStream o = ex.getResponseBody()) { o.write(b); }
        });
        srv.createContext("/v1/embeddings", ex -> { ex.sendResponseHeaders(503, -1); ex.close(); });
        srv.setExecutor(java.util.concurrent.Executors.newCachedThreadPool());
        srv.start();
        String base = "http://127.0.0.1:" + srv.getAddress().getPort() + "/v1/";

        AiGovernor open = new AiGovernor(0, 1_000_000, 0);   // governance is off here: these checks are about failure handling
        RankingProvider ranker = new CompatRankingProvider(base, "test", "fake", true, Duration.ofSeconds(1), open);
        EmbeddingProvider deadEmbedder = new CompatEmbeddingProvider(base, "test", "fake", null, Duration.ofSeconds(1), open);
        MatchService svc = new MatchService(deadEmbedder, ranker);

        Report src = new Report(1, "lost", "Casio scientific calculator", "Electronics", "silver, lost after exam", "");
        List<Report> cands = List.of(
            new Report(2, "found", "silver calculator", "Electronics", "name in marker on the back", "Room 304"),
            new Report(3, "found", "black umbrella", "Umbrellas", "folding", "Guard house"));
        Map<Integer, float[]> vecs = Map.of(2, Vectors.normalise(new float[]{1, 0.2f}), 3, Vectors.normalise(new float[]{0.1f, 1}));
        float[] sv = Vectors.normalise(new float[]{1, 0.1f});

        mode = "ok";          check("valid JSON -> 1 suggestion with confidence", run(svc, src, sv, cands, vecs), l -> l.size() == 1 && l.get(0).confidence() == 91);
        mode = "hallucinate"; check("hallucinated item_id 999 discarded, real one kept", run(svc, src, sv, cands, vecs), l -> l.size() == 1 && l.get(0).matchedId() == 2);
        mode = "fenced";      check("code-fenced bare array still parsed", run(svc, src, sv, cands, vecs), l -> l.size() == 1 && l.get(0).matchedId() == 3);
        mode = "lowconf";     check("confidence < 60 filtered out", run(svc, src, sv, cands, vecs), List::isEmpty);
        mode = "malformed";   check("prose instead of JSON -> similarity-only fallback", run(svc, src, sv, cands, vecs), l -> !l.isEmpty() && l.get(0).confidence() == null && l.get(0).matchedId() == 2);
        mode = "slow";        long t = System.nanoTime();
                              List<Suggestion> s = run(svc, src, sv, cands, vecs);
                              long ms = (System.nanoTime() - t) / 1_000_000;
                              check("timeout after ~1s -> similarity-only fallback (took " + ms + " ms)", s, l -> !l.isEmpty() && l.get(0).confidence() == null && ms < 2000);
        mode = "ratelimit";   check("HTTP 429 -> similarity-only fallback", run(svc, src, sv, cands, vecs), l -> !l.isEmpty() && l.get(0).confidence() == null);
        check("embedding API 503 -> tryEmbed returns null, report still saveable", svc.tryEmbed(src) == null ? List.<Suggestion>of() : null, Objects::nonNull);
        check("null vector -> no suggestions, no exception (panel hidden)", svc.match(src, null, cands, vecs), List::isEmpty);
        mode = "ok";          check("reciprocal rows written for bidirectionality", MatchService.withReciprocals(run(svc, src, sv, cands, vecs)), l -> l.size() == 2 && l.get(1).sourceId() == 2 && l.get(1).matchedId() == 1);

        srv.stop(0);
        ((java.util.concurrent.ExecutorService) srv.getExecutor()).shutdownNow();
        System.out.printf("%n%d passed, %d failed%n", passed, failed);
        System.exit(failed == 0 ? 0 : 1);
    }

    static List<Suggestion> run(MatchService s, Report src, float[] sv, List<Report> c, Map<Integer, float[]> v) { return s.match(src, sv, c, v); }
    static void check(String name, List<Suggestion> r, java.util.function.Predicate<List<Suggestion>> ok) {
        boolean p = r != null && ok.test(r); if (p) passed++; else failed++;
        System.out.println((p ? "PASS  " : "FAIL  ") + name);
    }
    static void sleep(long ms) { try { Thread.sleep(ms); } catch (InterruptedException ignored) {} }
}
