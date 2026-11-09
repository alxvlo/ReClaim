package asia.uap.reclaim.smartmatch;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonParser;
import java.io.IOException;
import java.io.InputStreamReader;
import java.io.Reader;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.function.BooleanSupplier;

/**
 * The section 6.9 evaluation, shared by the {@code LiveEval} command line and the /admin/smartmatch page, so both report the
 * same numbers. Stage 0 -> 1 -> 2 over an in-memory corpus of {@link Report}s: it imports nothing from {@code dao} and never
 * touches {@code item_reports} (criterion E5). Every call goes through the {@link AiGovernor}, so a run shares the daily cap
 * with live matching and is bounded by it.
 */
public final class EvalRunner {
    private EvalRunner() {}

    /** reports: pairs first (lost, found, lost, found, ...), then distractors. pairOf: report id -> pair index (distractors absent). */
    public record Corpus(List<Report> reports, Map<Integer, Integer> pairOf) {
        /** Every report of a pair is a query: 30 pairs = 60 queries. */
        public int queries() { return pairOf.size(); }
        /** One embedding per report plus one ranking call per query. */
        public int callsNeeded() { return reports.size() + queries(); }
    }

    public record Result(int queries, int planned, int stage1Hits, int top3Hits, int shown, int shownTrue, int degraded,
                         long p50Ms, long p95Ms, boolean complete, String stopReason) {
        private static double pct(int part, int whole) { return whole == 0 ? 0 : 100.0 * part / whole; }
        public double getRecall10() { return pct(stage1Hits, queries); }
        public double getRecall3() { return pct(top3Hits, queries); }
        public double getPrecision() { return pct(shownTrue, shown); }
        public int getQueries() { return queries; }
        public int getPlanned() { return planned; }
        public int getShown() { return shown; }
        public int getDegraded() { return degraded; }
        public long getP50Ms() { return p50Ms; }
        public long getP95Ms() { return p95Ms; }
        public boolean isComplete() { return complete; }
        public String getStopReason() { return stopReason; }
    }

    /** The pre-flight answer: can the whole run fit in what is left of today's cap, after the reserve kept for real reports? */
    public record Plan(boolean ok, int needed, int available, String message) {
        public boolean isOk() { return ok; }
        public int getNeeded() { return needed; }
        public int getAvailable() { return available; }
        public String getMessage() { return message; }
    }

    public interface Progress { void update(int callsDone, int callsTotal); }

    /** pairs.json rows: [lostName, lostCategory, lostDescription, foundCategory, foundDescription, foundLocation];
     *  distractors.json rows: [type, category, name, description]. Same layout the Python and CLI evaluations always used. */
    public static Corpus loadCorpus(Reader pairs, Reader distractors) {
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

    /** The shipped sample data (pairs.json and distractors.json beside this class, inside the WAR). */
    public static Corpus sampleCorpus() throws IOException {
        try (Reader p = new InputStreamReader(EvalRunner.class.getResourceAsStream("pairs.json"), StandardCharsets.UTF_8);
             Reader d = new InputStreamReader(EvalRunner.class.getResourceAsStream("distractors.json"), StandardCharsets.UTF_8)) {
            return loadCorpus(p, d);
        }
    }

    public static Plan plan(int needed, int callsToday, int dailyCap, long coolSeconds, int reserve) {
        int available = Math.max(0, dailyCap - callsToday - reserve);
        String facts = "cap " + dailyCap + ", used " + callsToday + ", kept for real reports " + reserve;
        if (coolSeconds > 0)
            return new Plan(false, needed, available, "The AI provider is rate-limiting us for " + coolSeconds + " more seconds (cool-down). Try again after it ends.");
        if (available < needed)
            return new Plan(false, needed, available, "Need " + needed + " calls, only " + available + " available (" + facts + ").");
        return new Plan(true, needed, available, needed + " calls needed, " + available + " available (" + facts + ").");
    }

    /**
     * Runs the evaluation. Before every call it checks, in this order: the stop flag, the daily cap, the live reserve, and (when
     * {@code waitCooldown} is false, the web run) a rate-limit cool-down; any of them ends the run with the partial numbers and
     * the reason. The command line passes {@code waitCooldown = true}: it waits out a cool-down and retries a query once.
     */
    /** Calls a run still has to make: the embeddings not yet in {@code have}, plus one ranking per query (rankings are not kept). */
    public static int callsLeft(Corpus c, Map<Integer, float[]> have) {
        return (int) c.reports().stream().filter(r -> !have.containsKey(r.id())).count() + c.queries();
    }

    /** {@code vectors} holds the embeddings of earlier, cut-off runs (criterion E9): those reports are not embedded again, and new ones are added to it. */
    public static Result run(MatchService svc, AiGovernor gov, Corpus c, Map<Integer, float[]> vectors, int reserve, boolean waitCooldown,
                             Progress progress, BooleanSupplier stop) throws InterruptedException {
        List<Report> reports = c.reports();
        int total = callsLeft(c, vectors), done = 0;
        String ended = null;

        for (Report r : reports) {
            if (vectors.containsKey(r.id())) continue;
            if ((ended = gate(gov, reserve, waitCooldown, stop)) != null) break;
            float[] v = svc.tryEmbed(r);
            progress.update(++done, total);
            if (v != null) vectors.put(r.id(), v);
        }

        int q = 0, stage1 = 0, top3 = 0, shown = 0, shownTrue = 0, degraded = 0;
        List<Long> latency = new ArrayList<>();
        if (ended == null) {
            for (Report src : reports) {
                Integer pair = c.pairOf().get(src.id());
                if (pair == null) continue;
                if ((ended = gate(gov, reserve, waitCooldown, stop)) != null) break;
                int truth = reports.stream().filter(r -> pair.equals(c.pairOf().get(r.id())) && !r.type().equals(src.type())).findFirst().orElseThrow().id();
                List<Report> candidates = reports.stream().filter(r -> !r.type().equals(src.type())).toList();
                float[] sv = vectors.get(src.id());
                boolean s1Hit = sv != null && candidates.stream().filter(x -> vectors.containsKey(x.id()))
                        .sorted((x, y) -> Double.compare(Vectors.cosine(sv, vectors.get(y.id())), Vectors.cosine(sv, vectors.get(x.id()))))
                        .limit(MatchService.SHORTLIST).anyMatch(x -> x.id() == truth);   // Stage-1 recall, measured independently of the LLM

                List<Suggestion> out; int attempt = 0;
                do {
                    if (waitCooldown) while (gov.coolRemainingSeconds() > 0) Thread.sleep(1000);   // measure the model, not the rate limit
                    out = svc.match(src, sv, candidates, vectors);
                } while (waitCooldown && degradedResult(out) && gov.coolRemainingSeconds() > 0 && ++attempt < 2);
                progress.update(++done, total);

                if (!waitCooldown && degradedResult(out) && gov.coolRemainingSeconds() > 0) {
                    ended = coolMessage(gov);        // this query was cut off by the rate limit: not a measurement, so it is not counted
                    break;
                }
                q++;
                if (s1Hit) stage1++;
                latency.add(gov.lastCallMs());   // the ranking request only, not the wait for the governor's slot (E10)
                if (degradedResult(out)) degraded++;
                if (out.stream().limit(3).anyMatch(s -> s.matchedId() == truth)) top3++;
                for (Suggestion s : out) if (s.confidence() != null) { shown++; if (s.matchedId() == truth) shownTrue++; }
            }
        }
        Collections.sort(latency);
        long p50 = latency.isEmpty() ? 0 : latency.get(latency.size() / 2);
        long p95 = latency.isEmpty() ? 0 : latency.get((int) Math.ceil(latency.size() * 0.95) - 1);
        return new Result(q, c.queries(), stage1, top3, shown, shownTrue, degraded, p50, p95, ended == null, ended == null ? "" : ended);
    }

    private static boolean degradedResult(List<Suggestion> out) { return !out.isEmpty() && out.get(0).confidence() == null; }

    private static String coolMessage(AiGovernor gov) {
        return "Stopped: the AI provider hit a rate limit (cool-down " + gov.coolRemainingSeconds() + " s). Nothing is retried automatically.";
    }

    /** Null = go ahead with the next call; otherwise the reason the run ends here. */
    private static String gate(AiGovernor gov, int reserve, boolean waitCooldown, BooleanSupplier stop) {
        if (stop.getAsBoolean()) return "Run stopped by an admin.";
        if (gov.used() >= gov.dailyCap()) return "Stopped: the daily cap of " + gov.dailyCap() + " AI calls is reached.";
        if (reserve > 0 && gov.dailyCap() - gov.used() <= reserve)
            return "Stopped: only the live reserve of " + reserve + " calls is left, kept for students' reports.";
        if (!waitCooldown && gov.coolRemainingSeconds() > 0) return coolMessage(gov);
        return null;
    }
}
