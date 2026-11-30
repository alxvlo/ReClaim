package asia.uap.reclaim.service;

import asia.uap.reclaim.dao.ItemReportDAO;
import asia.uap.reclaim.dao.MatchDAO;
import asia.uap.reclaim.model.ItemReport;
import asia.uap.reclaim.model.SessionUser;
import asia.uap.reclaim.smartmatch.AiGovernor;
import asia.uap.reclaim.smartmatch.GeminiClient;
import asia.uap.reclaim.smartmatch.MatchService;
import asia.uap.reclaim.smartmatch.Report;
import asia.uap.reclaim.smartmatch.Suggestion;
import asia.uap.reclaim.smartmatch.Vectors;
import asia.uap.reclaim.util.Db;
import java.io.IOException;
import java.io.Reader;
import java.nio.file.Files;
import java.nio.file.Path;
import java.sql.Connection;
import java.sql.SQLException;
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

/** runs Smart Match in the background */
public final class SmartMatchService {
    private static final Logger LOG = Logger.getLogger(SmartMatchService.class.getName());
    private static final MatchDAO DAO = new MatchDAO();
    private static final Object LOCK = new Object();
    private static final AtomicInteger DROPPED = new AtomicInteger(), DONE = new AtomicInteger(), FAILED = new AtomicInteger();
    private static volatile int highWater;

    // ponytail: one worker thread
    private static final ThreadPoolExecutor WORKER = new ThreadPoolExecutor(1, 1, 0, TimeUnit.MILLISECONDS,
            new ArrayBlockingQueue<>(50),
            r -> { Thread t = new Thread(r, "smartmatch-worker"); t.setDaemon(true); return t; },
            (r, e) -> DROPPED.incrementAndGet());

    private record Config(MatchService svc, AiGovernor gov, GeminiClient ai, int searchReserve) {}

    private static Config config;
    private static long configStamp = Long.MIN_VALUE;

    private SmartMatchService() {}

    /** gets the config, reloads it if the file changed */
    private static Config config() {
        Path f = Path.of(System.getProperty("catalina.base", "."), "conf", "smartmatch.properties");
        long stamp;
        try { stamp = Files.exists(f) ? Files.getLastModifiedTime(f).toMillis() : -1; } catch (IOException e) { stamp = -1; }
        synchronized (LOCK) {
            if (stamp != configStamp) { config = load(f, stamp); configStamp = stamp; }   // reload
            return config;
        }
    }

    private static Config load(Path f, long stamp) {
        if (stamp < 0) return null;
        Properties p = new Properties();
        try (Reader r = Files.newBufferedReader(f)) { p.load(r); } catch (IOException e) { LOG.warning("cannot read " + f); return null; }
        String key = p.getProperty("apiKey");
        if (key == null || key.isBlank() || key.startsWith("YOUR_")) return null;
        AiGovernor gov = AiGovernor.fromProperties(p);
        GeminiClient ai = GeminiClient.fromProperties(p, gov);
        return new Config(new MatchService(ai), gov, ai, Integer.parseInt(p.getProperty("search.reserve", "20")));
    }

    public static boolean enabled() { return config() != null; }

    /** queues a match for the report */
    public static void submit(int itemId) {
        Config cfg = config();
        if (cfg == null) return;
        WORKER.execute(() -> run(itemId, cfg));
        highWater = Math.max(highWater, WORKER.getQueue().size());
    }

    /** embeds the report, ranks the candidates and saves the matches */
    private static void run(int id, Config cfg) {
        String model = cfg.ai().embedModelId();
        try {
            Report report;
            float[] vector;
            String hash = null;
            try (Connection c = Db.connect()) {
                report = DAO.load(c, id);
                if (report == null) return;                                               // not open
                vector = DAO.storedVector(c, id, model);
                if (vector != null) hash = DAO.storedHash(c, id, model);
            }
            MatchService.Embedded e = cfg.svc().refreshEmbedding(report, hash);          // null = unchanged
            if (e != null && e.vector() == null) return;                                  // embedding failed
            if (e != null) vector = e.vector();
            Map<Integer, float[]> vectors = new HashMap<>();
            List<Report> candidates;
            try (Connection c = Db.connect()) {
                if (e != null) DAO.saveEmbedding(c, id, e.vector(), model, e.hash());
                candidates = DAO.candidates(c, report, model, vectors);
            }
            List<Suggestion> suggestions = MatchService.withReciprocals(cfg.svc().match(report, vector, candidates, vectors));
            if (!suggestions.isEmpty()) {
                try (Connection c = Db.connect()) {
                    DAO.upsert(c, suggestions);
                }
            }
            DONE.incrementAndGet();
        } catch (SQLException | RuntimeException ex) {
            FAILED.incrementAndGet();
            LOG.warning("smart match failed for item " + id + ": " + ex);
        }
    }

    // ---- Smart Search ----

    /** one result with its percent match */
    public record Hit(ItemReport item, long percent) {
        public ItemReport getItem() { return item; }
        public long getPercent() { return percent; }
    }

    // ponytail: remembers the last 200 searches
    private static final ItemReportDAO ITEMS = new ItemReportDAO();
    private static final Map<String, float[]> QUERY_VECTORS = Collections.synchronizedMap(new LinkedHashMap<>(16, .75f, true) {
        @Override protected boolean removeEldestEntry(Map.Entry<String, float[]> e) { return size() > 200; }
    });

    /** embeds the search text, null if the AI was not used */
    public static float[] embedSearch(String description, String where) {
        Config cfg = config();
        if (cfg == null) return null;
        String text = Report.searchText(description, where);
        String key = cfg.ai().embedModelId() + '\n' + text;
        float[] vector = QUERY_VECTORS.get(key);
        if (vector == null) {
            if (cfg.gov().dailyCap() - cfg.gov().used() <= cfg.searchReserve()) return null;   // keep some calls for reports
            vector = cfg.svc().tryEmbed(text);
            if (vector == null) return null;
            QUERY_VECTORS.put(key, vector);
        }
        return vector;
    }

    /** gets the 10 closest open reports */
    public static List<Hit> closest(Connection c, String type, float[] vector, LocalDate around) throws SQLException {
        Config cfg = config();
        if (cfg == null) return List.of();
        Map<Integer, float[]> vectors = new HashMap<>();
        Report searcher = new Report(0, type, "", "", "", "");   // dummy report for the search
        Map<Integer, Double> score = new HashMap<>();
        for (Report r : DAO.candidates(c, searcher, cfg.ai().embedModelId(), around, vectors)) score.put(r.id(), Vectors.cosine(vector, vectors.get(r.id())));
        List<Integer> best = score.keySet().stream().sorted((a, b) -> Double.compare(score.get(b), score.get(a))).limit(10).toList();
        List<Hit> out = new ArrayList<>();
        for (int id : best) {
            ItemReport item = ITEMS.findById(c, id);
            if (item != null) out.add(new Hit(item, Math.round(Math.max(0, score.get(id)) * 100)));
        }
        return out;
    }

    /** checks if the user may see the matches */
    public static boolean canSee(SessionUser viewer, ItemReport item) {
        return item.getReporterId() == viewer.getId() || viewer.isStaff();
    }

    /** the status shown to the admin */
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
        return new Status(c != null, c == null ? "" : c.ai().embedModel(), c == null ? "" : c.ai().rankModel(),
                c == null ? 0 : c.gov().used(), c == null ? 0 : c.gov().dailyCap(), c == null ? 0 : c.gov().coolRemainingSeconds(),
                WORKER.getQueue().size(), highWater, DROPPED.get(), DONE.get(), FAILED.get());
    }
}
