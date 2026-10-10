package asia.uap.reclaim.dao;

import asia.uap.reclaim.model.User;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.atomic.AtomicInteger;

/** Milestone 1: in-memory, held in application scope. M2 swaps the bodies for JDBC. */
public class UserDAO {

    private final Map<String, User> byEmail = new ConcurrentHashMap<>();
    private final AtomicInteger nextId = new AtomicInteger(1);

    /** @return false if the email is already registered */
    public boolean insert(User user) {
        String key = user.getEmail().toLowerCase();
        if (byEmail.containsKey(key)) return false;
        user.setId(nextId.getAndIncrement());
        return byEmail.putIfAbsent(key, user) == null;
    }

    public User findByEmail(String email) {
        return byEmail.get(email.toLowerCase());
    }
}
