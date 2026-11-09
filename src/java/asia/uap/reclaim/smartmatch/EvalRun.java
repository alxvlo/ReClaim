package asia.uap.reclaim.smartmatch;

import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.function.BooleanSupplier;

/**
 * One evaluation run at a time, on a daemon thread, so no HTTP request waits 12 minutes. The only state is an immutable
 * {@link Snapshot} swapped in atomically, which the page reads without locking. Nothing is kept in the session or any application-wide store;
 * a Tomcat restart or redeploy forgets the run, which is fine for a one-off measurement whose numbers are copied into the report
 * (a redeploy mid-run lets the old run finish: at most its remaining calls, and the new instance has its own governor counters).
 */
public final class EvalRun {
    public enum State { IDLE, RUNNING, DONE, ABORTED, FAILED }

    public interface Task { EvalRunner.Result run(EvalRunner.Progress p, BooleanSupplier stop) throws Exception; }

    public record Snapshot(State state, int done, int total, EvalRunner.Result result, String message) {
        public State getState() { return state; }
        public boolean isRunning() { return state == State.RUNNING; }
        public int getDone() { return done; }
        public int getTotal() { return total; }
        public int getPercent() { return total == 0 ? 0 : 100 * done / total; }
        public EvalRunner.Result getResult() { return result; }
        public String getMessage() { return message; }
    }

    private volatile Snapshot snap = new Snapshot(State.IDLE, 0, 0, null, "");
    private volatile boolean stopFlag;

    /** False (and nothing started) while a run is already going. */
    public synchronized boolean start(Task task) {
        if (snap.state() == State.RUNNING) return false;
        stopFlag = false;
        snap = new Snapshot(State.RUNNING, 0, 0, null, "Starting.");
        Thread t = new Thread(() -> work(task), "smartmatch-eval");
        t.setDaemon(true);
        t.start();
        return true;
    }

    /** Takes effect before the next AI call; a call already on the wire is allowed to finish. */
    public void stop() { stopFlag = true; }

    public Snapshot snapshot() { return snap; }

    private String vectorModel;
    private Map<Integer, float[]> vectors = new ConcurrentHashMap<>();

    /** The sample embeddings kept from earlier runs (memory only, E9), for this embedding model; another model starts from nothing. */
    public synchronized Map<Integer, float[]> vectors(String model) {
        if (!model.equals(vectorModel)) { vectorModel = model; vectors = new ConcurrentHashMap<>(); }
        return vectors;
    }

    private void work(Task task) {
        try {
            EvalRunner.Result r = task.run((d, total) -> snap = new Snapshot(State.RUNNING, d, total, null, "Running."), () -> stopFlag);
            snap = new Snapshot(r.complete() ? State.DONE : State.ABORTED, snap.done(), snap.total(), r, r.complete() ? "Finished." : r.stopReason());
        } catch (Throwable e) {
            snap = new Snapshot(State.FAILED, snap.done(), snap.total(), null, e.getMessage() == null ? e.toString() : e.getMessage());
        }
    }
}
