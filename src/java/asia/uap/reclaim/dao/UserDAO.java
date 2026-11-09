package asia.uap.reclaim.dao;

import asia.uap.reclaim.model.User;
import asia.uap.reclaim.util.Page;
import asia.uap.reclaim.util.TableParams;
import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.SQLIntegrityConstraintViolationException;
import java.sql.Statement;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;

/** Users in MySQL. Users are suspended (is_active = 0), never deleted. */
public class UserDAO {

    private static final String COLS = "user_id, email, first_name, last_name, password_hash, role, is_active, created_at";

    /** @return false if the email is already registered (the email column is case-insensitive and unique) */
    public boolean insert(Connection c, User user) throws SQLException {
        String sql = "INSERT INTO users (email, first_name, last_name, password_hash, role) VALUES (?, ?, ?, ?, ?)";
        try (PreparedStatement ps = c.prepareStatement(sql, Statement.RETURN_GENERATED_KEYS)) {
            ps.setString(1, user.getEmail());
            ps.setString(2, user.getFirstName());
            ps.setString(3, user.getLastName());
            ps.setString(4, user.getPasswordHash());
            ps.setString(5, user.getRole());
            try {
                ps.executeUpdate();
            } catch (SQLIntegrityConstraintViolationException e) {
                return false;
            }
            try (ResultSet keys = ps.getGeneratedKeys()) {
                keys.next();
                user.setId(keys.getInt(1));
            }
            return true;
        }
    }

    public User findByEmail(Connection c, String email) throws SQLException {
        return one(c, "SELECT " + COLS + " FROM users WHERE email = ?", email);
    }

    public User findById(Connection c, int id) throws SQLException {
        return one(c, "SELECT " + COLS + " FROM users WHERE user_id = ?", id);
    }

    public void update(Connection c, int id, String firstName, String lastName, String role) throws SQLException {
        try (PreparedStatement ps = c.prepareStatement("UPDATE users SET first_name = ?, last_name = ?, role = ? WHERE user_id = ?")) {
            ps.setString(1, firstName);
            ps.setString(2, lastName);
            ps.setString(3, role);
            ps.setInt(4, id);
            ps.executeUpdate();
        }
    }

    public void setActive(Connection c, int id, boolean active) throws SQLException {
        try (PreparedStatement ps = c.prepareStatement("UPDATE users SET is_active = ? WHERE user_id = ?")) {
            ps.setBoolean(1, active);
            ps.setInt(2, id);
            ps.executeUpdate();
        }
    }

    /** q matches name or email; role and active ("1" or "0") are exact filters; blank means no filter. */
    public Page<User> search(Connection c, String q, String role, String active, TableParams t) throws SQLException {
        StringBuilder where = new StringBuilder(" WHERE 1 = 1");
        List<Object> args = new ArrayList<>();
        if (!q.isEmpty()) {
            where.append(" AND (CONCAT(first_name, ' ', last_name) LIKE ? OR email LIKE ?)");
            args.add(Sql.like(q));
            args.add(Sql.like(q));
        }
        if (!role.isEmpty()) {
            where.append(" AND role = ?");
            args.add(role);
        }
        if ("1".equals(active) || "0".equals(active)) {
            where.append(" AND is_active = ?");
            args.add(Integer.parseInt(active));
        }
        int total;
        try (PreparedStatement ps = c.prepareStatement("SELECT COUNT(*) FROM users" + where)) {
            Sql.bind(ps, args);
            try (ResultSet rs = ps.executeQuery()) {
                rs.next();
                total = rs.getInt(1);
            }
        }
        List<User> rows = new ArrayList<>();
        String sql = "SELECT " + COLS + " FROM users" + where + t.getOrderBy() + ", user_id LIMIT ? OFFSET ?";
        try (PreparedStatement ps = c.prepareStatement(sql)) {
            List<Object> all = new ArrayList<>(args);
            all.add(t.getSize());
            all.add(t.getOffset());
            Sql.bind(ps, all);
            try (ResultSet rs = ps.executeQuery()) {
                while (rs.next()) rows.add(map(rs));
            }
        }
        return new Page<>(rows, total, t.getPage(), t.getSize());
    }

    private User one(Connection c, String sql, Object arg) throws SQLException {
        try (PreparedStatement ps = c.prepareStatement(sql)) {
            ps.setObject(1, arg);
            try (ResultSet rs = ps.executeQuery()) {
                return rs.next() ? map(rs) : null;
            }
        }
    }

    private User map(ResultSet rs) throws SQLException {
        User u = new User(rs.getString("email"), rs.getString("first_name"), rs.getString("last_name"),
                rs.getString("password_hash"), rs.getString("role"));
        u.setId(rs.getInt("user_id"));
        u.setActive(rs.getBoolean("is_active"));
        u.setCreatedAt(rs.getObject("created_at", LocalDateTime.class));
        return u;
    }
}
