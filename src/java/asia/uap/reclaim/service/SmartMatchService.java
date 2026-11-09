package asia.uap.reclaim.service;

import asia.uap.reclaim.dao.ItemReportDAO;
import asia.uap.reclaim.dao.MatchDAO;
import asia.uap.reclaim.model.ItemReport;
import asia.uap.reclaim.model.SessionUser;
import asia.uap.reclaim.smartmatch.AiGovernor;
import asia.uap.reclaim.smartmatch.CompatEmbeddingProvider;
import asia.uap.reclaim.smartmatch.CompatRankingProvider;
import asia.uap.reclaim.smartmatch.EvalRun;
import asia.uap.reclaim.smartmatch.EvalRunner;
import asia.uap.reclaim.smartmatch.MatchService;
import asia.uap.reclaim.smartmatch.Report;
import asia.uap.reclaim.smartmatch.Vectors;
import asia.uap.reclaim.util.Db;
import java.io.IOException;
import java.io.Reader;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Duration;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Properties;
import java.util.concurrent.ArrayBlockingQueue;
import java.util.concurrent.ThreadPoolExecutor;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.logging.Logger;

/**
 * Smart Match as a background job. Filing or editing a report only enqueues its id; ONE worker thread does the embedding,
 * the shortlist and the ranking, so the request never waits on the AI. The queue holds 50 jobs; a full queue drops the job
 * (the report is already saved, and staff can press "Find matches again"). No AI model runs here: calls go out through
 * {@link AiGovernor} to a remote API configured in {@code <tomcat>\conf\smartmatch.properties}. Without a usable key everything
 * else works and the match panel is simply absent.
 */
public final class SmartMatchService {
    private static final Logger LOG = Logger.getLogger(SmartMatchService.class.getName());
    private static final MatchDAO DAO = new MatchDAO();
    private static final Object LOCK = new Object();
    private static final AtomicInteger DROPPED = new AtomicInteger(), DONE = new AtomicInteger(), FAILED = new AtomicInteger();
    private static volatile int highWater;

    // ponytail: one daemon worker per JVM; a second worker only if the free-tier spacing allows more than one call per few seconds.
    private static final ThreadPoolExecutor WORKER = new ThreadPoolExecutor(1, 1, 0, TimeUnit.MILLISECONDS,
            new ArrayBlockingQueue<>(50),
            r -> { Thread t = new Thread(r, "smartmatch-worker"); t.setDaemon(true); return t; },
            (r, e) -> DROPPED.incrementAndGet());

    private record Config(MatchService svc, AiGovernor gov, String model, String embedModel, String rankModel, int evalReserve, int searchReserve) {}

    private static Config config;
    private static long configStamp = Long.MIN_VALUE;

    private SmartMatchService() {}

    /** The config file is re-read when its modification time changes, so a key can be added or removed without a restart. */
    private static Config config() {
        Path f = Path.of(System.getProperty("catalina.base", "."), "conf", "smartmatch.properties");
        long stamp;
        try { stamp = Files.exists(f) ? Files.getLastModifiedTime(f).toMillis() : -1; } catch (IOException e) { stamp = -1; }
        synchronized (LOCK) {
            if (stamp != configStamp) { config = load(f, stamp); configStamp = stamp; }   // editing the file resets the governor's counters
            return config;
        }
    }

    private static Config load(Path f, long stamp) {
        if (stamp < 0) return null;
        Properties p = new Properties();
        try (Reader r = Files.newBufferedReader(f)) { p.load(r); } catch (IOException e) { LOG.warning("cannot read " + f); return null; }
        if (blankKey(p.getProperty("embed.apiKey")) || blankKey(p.getProperty("rank.apiKey"))) return null;
        Duration timeout = Duration.ofMillis(Long.parseLong(p.getProperty("timeout.ms", "8000")));
        String dims = p.getProperty("embed.dimensions", "").trim();
        AiGovernor gov = AiGovernor.fromProperties(p);
        CompatEmbeddingProvider emb = new CompatEmbeddingProvider(p.getProperty("embed.baseUrl"), p.getProperty("embed.apiKey"),
                p.getProperty("embed.model"), dims.isEmpty() ? null : Integer.valueOf(dims), timeout, gov);
        CompatRankingProvider rank = new CompatRankingProvider(p.getProperty("rank.baseUrl"), p.getProperty("rank.apiKey"),
                p.getProperty("rank.model"), Boolean.parseBoolean(p.getProperty("rank.jsonMode", "true")), timeout, gov);
        return new Config(new MatchService(emb, rank), gov, emb.modelId(), p.getProperty("embed.model"), p.getProperty("rank.model"),
                Integer.parseInt(p.getProperty("eval.live.reserve", "10")), Integer.parseInt(p.getProperty("search.reserve", "20")));
    }

    private static boolean blankKey(String k) { return k == null || k.isBlank() || k.startsWith("YOUR_"); }

    public static boolean enabled() { return config() != null; }

    /** Queues a match for this report. Never blocks, never throws; does nothing when no key is configured. */
    public static void submit(int itemId) {
        Config cfg = config();
        if (cfg == null) return;
        WORKER.execute(() -> run(itemId, cfg));
        highWater = Math.max(highWater, WORKER.getQueue().size());
    }

    private record Loaded(Report report, String hash, float[] vector) {}

    private static void run(int id, Config cfg) {
        try {
            Loaded l = Db.tx(c -> {
                Report r = DAO.load(c, id);
                if (r == null) return null;
                float[] v = DAO.storedVector(c, id, cfg.model());
                return new Loaded(r, v == null ? null : DAO.storedHash(c, id, cfg.model()), v);
            });
            if (l == null) return;
            float[] vector = l.vector();
            MatchService.Embedded e = cfg.svc().refreshEmbedding(l.report(), l.hash());   // null = text unchanged, keep the stored vector
            if (e != null) {
                if (e.vector() == null) return;                                           // embedding failed or refused: report stays unmatched
                vector = e.vector();
                Db.tx(c -> { DAO.saveEmbedding(c, id, e.vector(), cfg.model(), e.hash()); return null; });
            }
            Map<Integer, float[]> vectors = new HashMap<>();
            List<Report> candidates = Db.tx(c -> DAO.candidates(c, l.report(), cfg.model(), vectors));
            var suggestions = MatchService.withReciprocals(cfg.svc().match(l.report(), vector, candidates, vectors));
            if (!suggestions.isEmpty()) Db.tx(c -> { DAO.upsert(c, suggestions); return null; });
            DONE.incrementAndGet();
        } catch (RuntimeException ex) {
            FAILED.incrementAndGet();
            LOG.warning("smart match failed for item " + id + ": " + ex);
        }
    }

    // ---- Smart Search (/app/search): a student describes an item, one embedding call, cosine against the stored vectors. ----

    /** One result: an OPEN report and how close it is (cosine, 0 to 100). */
    public record Hit(ItemReport item, long percent) {
        public ItemReport getItem() { return item; }
        public long getPercent() { return percent; }
    }

    // ponytail: in-memory LRU of 200 query vectors (lost on restart); enough for repeat searches and page refreshes.
    private static final ItemReportDAO ITEMS = new ItemReportDAO();
    private static final Map<String, float[]> QUERY_VECTORS = Collections.synchronizedMap(new LinkedHashMap<>(16, .75f, true) {
        @Override protected boolean removeEldestEntry(Map.Entry<String, float[]> e) { return size() > 200; }
    });

    /**
     * The 10 closest OPEN reports of the opposite type, best first; null when the AI was not used (off, below search.reserve,
     * refused or failed), so the caller falls back to keyword matches. A repeated text costs no call.
     */
    public static List<Hit> search(String type, String description, String where, LocalDate around) {
        Config cfg = config();
        if (cfg == null) return null;
        String text = Report.searchText(description, where);
        String key = cfg.model() + '\n' + text;
        float[] cached = QUERY_VECTORS.get(key);
        if (cached == null) {
            if (cfg.gov().dailyCap() - cfg.gov().used() <= cfg.searchReserve()) return null;   // keep the rest for new reports
            cached = cfg.svc().tryEmbedText(text);
            if (cached == null) return null;
            QUERY_VECTORS.put(key, cached);
        }
        float[] q = cached;
        Map<Integer, float[]> vectors = new HashMap<>();
        Report searcher = new Report(0, type, "", "", "", "");   // candidates() wants the searcher's type; id 0 excludes nothing
        Map<Integer, Double> score = new HashMap<>();
        for (Report r : Db.tx(c -> DAO.candidates(c, searcher, cfg.model(), around, vectors))) score.put(r.id(), Vectors.cosine(q, vectors.get(r.id())));
        List<Integer> best = score.keySet().stream().sorted((a, b) -> Double.compare(score.get(b), score.get(a))).limit(10).toList();
        return Db.tx(c -> {
            List<Hit> out = new ArrayList<>();
            for (int id : best) {
                ItemReport item = ITEMS.findById(c, id);
                if (item != null) out.add(new Hit(item, Math.round(Math.max(0, score.get(id)) * 100)));
            }
            return out;
        });
    }

    // ---- The evaluation run on /admin/smartmatch. Same governor as live matching; sample data only, never item_reports. ----

    private static final EvalRun EVAL = new EvalRun();
    private static EvalRunner.Corpus sample;

    private static synchronized EvalRunner.Corpus sample() throws IOException {
        if (sample == null) sample = EvalRunner.sampleCorpus();
        return sample;
    }

    /** What the page shows before Start: can today's AI budget hold the whole run, after the reserve kept for real reports? */
    public static EvalRunner.Plan evalPlan() {
        Config cfg = config();
        if (cfg == null) return new EvalRunner.Plan(false, 0, 0, "Smart Match is off: no AI key is configured, so there is nothing to evaluate.");
        try {
            return EvalRunner.plan(EvalRunner.callsLeft(sample(), EVAL.vectors(cfg.model())), cfg.gov().used(), cfg.gov().dailyCap(), cfg.gov().coolRemainingSeconds(), cfg.evalReserve());
        } catch (IOException e) {
            return new EvalRunner.Plan(false, 0, 0, "The sample data could not be read.");
        }
    }

    /** Null when the run started; otherwise the reason it did not (shown to the admin). Re-checks the plan: a disabled button is only a hint. */
    public static String startEval() {
        Config cfg = config();
        EvalRunner.Plan plan = evalPlan();
        if (cfg == null || !plan.ok()) return plan.message();
        try {
            EvalRunner.Corpus corpus = sample();
            return EVAL.start((progress, stop) -> EvalRunner.run(cfg.svc(), cfg.gov(), corpus, EVAL.vectors(cfg.model()), cfg.evalReserve(), false, progress, stop))
                    ? null : "An evaluation run is already going.";
        } catch (IOException e) {
            return "The sample data could not be read.";
        }
    }

    public static void stopEval() { EVAL.stop(); }

    public static EvalRun.Snapshot evalSnapshot() { return EVAL.snapshot(); }

    /** The owner and staff or admin may see an item's suggestions; no other student. */
    public static boolean canSee(SessionUser viewer, ItemReport item) {
        return item.getReporterId() == viewer.getId() || ReportService.isStaff(viewer) || ReportService.isAdmin(viewer);
    }

    public static List<MatchDAO.Row> panel(int itemId) {
        return Db.tx(c -> DAO.forItem(c, itemId));
    }

    /** For /admin/smartmatch. Never includes a key. */
    public record Status(boolean enabled, String embedModel, String rankModel, int callsToday, int dailyCap, long coolSeconds,
                         int queued, int queueHighWater, int dropped, int done, int failed) {
        public boolean isEnabled() { return enabled; }
        public String getEmbedModel() { return embedModel; }
        public String getRankModel() { return rankModel; }
        public int getCallsToday() { return callsToday; }
        public int getDailyCap() { return dailyCap; }
        public long getCoolSeconds() { return coolSeconds; }
        public int getQueued() { return queued; }
        public int getQueueHighWater() { return queueHighWater; }
        public int getDropped() { return dropped; }
        public int getDone() { return done; }
        public int getFailed() { return failed; }
    }

    public static Status status() {
        Config c = config();
        return new Status(c != null, c == null ? "" : c.embedModel(), c == null ? "" : c.rankModel(),
                c == null ? 0 : c.gov().used(), c == null ? 0 : c.gov().dailyCap(), c == null ? 0 : c.gov().coolRemainingSeconds(),
                WORKER.getQueue().size(), highWater, DROPPED.get(), DONE.get(), FAILED.get());
    }
}
