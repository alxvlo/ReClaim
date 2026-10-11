package asia.uap.reclaim.dao;

import asia.uap.reclaim.model.User;
import java.io.Serializable;
import java.util.Locale;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.atomic.AtomicInteger;

/** Milestone 1: in-memory, one instance per HTTP session. M2 swaps the bodies for JDBC. */
public class UserDAO implements Serializable {

    private final Map<String, User> byEmail = new ConcurrentHashMap<>();
    private final AtomicInteger nextId = new AtomicInteger(100); // 1 is the demo user

    /** @return false if the email is already registered (the demo email counts) */
    public boolean insert(User user) {
        String key = user.getEmail().toLowerCase(Locale.ROOT);
        if (key.equals(SeedData.DEMO_EMAIL) || byEmail.containsKey(key)) return false;
        user.setId(nextId.getAndIncrement());
        return byEmail.putIfAbsent(key, user) == null;
    }

    public User findByEmail(String email) {
        String key = email.toLowerCase(Locale.ROOT);
        return key.equals(SeedData.DEMO_EMAIL) ? SeedData.DEMO : byEmail.get(key);
    }
}
