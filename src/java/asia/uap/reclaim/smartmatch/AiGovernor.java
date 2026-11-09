package asia.uap.reclaim.smartmatch;

import java.time.LocalDate;
import java.util.Properties;
import java.util.concurrent.Callable;
import java.util.concurrent.locks.ReentrantLock;

/**
 * Every outbound AI request goes through here (adviser rule: remote APIs only, and they must be controlled).
 * Spacing (one call per delayMs, all threads), a daily cap, and a cool-down after a 429/503.
 * A refused call makes no request and throws {@link Refused}, which callers treat like any other failure.
 * One lock covers the whole call, so there is one request in flight at a time.
 * ponytail: in-memory counters (reset on restart), one lock for all callers; per-key limits or a persisted
 * count only if we ever run more than one Tomcat or share the key.
 */
public final class AiGovernor {
    /** The governor refused locally; no request was made. */
    public static final class Refused extends Exception {
        public Refused(String why) { super(why); }
    }
    /** The provider said 429/503. retryAfterMs < 0 means the response carried no Retry-After. */
    public static final class RateLimited extends Exception {
        final long retryAfterMs;
        public RateLimited(String msg, long retryAfterMs) { super(msg); this.retryAfterMs = retryAfterMs; }
    }

    private final long delayNanos, defaultCoolNanos; private final int dailyCap;
    private final ReentrantLock lock = new ReentrantLock(true);   // fair: waiting callers go in arrival order
    private long nextAllowed = System.nanoTime();
    private volatile long coolUntil; private volatile boolean cooling;    // volatile: the admin page reads them without waiting for a call in flight
    private LocalDate day = LocalDate.now(); private volatile int used;

    public AiGovernor(long delayMs, int dailyCap, long defaultCoolMs) {
        this.delayNanos = delayMs * 1_000_000; this.dailyCap = dailyCap; this.defaultCoolNanos = defaultCoolMs * 1_000_000;
    }

    /** call.delay.ms (default 6000), daily.cap (default 200), cool.default.ms (default 60000). */
    public static AiGovernor fromProperties(Properties p) {
        return new AiGovernor(Long.parseLong(p.getProperty("call.delay.ms", "6000")),
                Integer.parseInt(p.getProperty("daily.cap", "200")),
                Long.parseLong(p.getProperty("cool.default.ms", "60000")));
    }

    public int used() { return LocalDate.now().equals(day) ? used : 0; }
    public int dailyCap() { return dailyCap; }
    /** Seconds left of a rate-limit cool-down, rounded up (a cool-down with 0.4 s left is still a cool-down); 0 when calls are allowed. */
    public long coolRemainingSeconds() {
        long left = coolUntil - System.nanoTime();
        return cooling && left > 0 ? (left + 999_999_999L) / 1_000_000_000L : 0;
    }

    private static final ThreadLocal<Long> LAST_CALL_NANOS = ThreadLocal.withInitial(() -> 0L);

    /** How long this thread's last request took on the wire, without the wait for its slot; 0 if it was refused (E10). */
    public long lastCallMs() { return LAST_CALL_NANOS.get() / 1_000_000; }

    public <T> T call(Callable<T> c) throws Exception {
        LAST_CALL_NANOS.set(0L);
        lock.lockInterruptibly();
        try {
            if (cooling && System.nanoTime() - coolUntil < 0) throw new Refused("cooling down after a rate limit");
            cooling = false;
            LocalDate today = LocalDate.now();
            if (!today.equals(day)) { day = today; used = 0; }
            if (used >= dailyCap) throw new Refused("daily cap of " + dailyCap + " calls reached");
            long wait = nextAllowed - System.nanoTime();
            if (wait > 0) Thread.sleep(wait / 1_000_000, (int) (wait % 1_000_000));
            nextAllowed = System.nanoTime() + delayNanos;
            used++;
            long start = System.nanoTime();
            try { return c.call(); }
            catch (RateLimited e) {
                coolUntil = System.nanoTime() + (e.retryAfterMs >= 0 ? e.retryAfterMs * 1_000_000 : defaultCoolNanos);
                cooling = true;
                throw e;
            }
            finally { LAST_CALL_NANOS.set(System.nanoTime() - start); }
        } finally { lock.unlock(); }
    }
}
