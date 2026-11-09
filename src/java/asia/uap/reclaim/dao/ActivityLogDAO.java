package asia.uap.reclaim.dao;

import asia.uap.reclaim.model.LogEntry;
import asia.uap.reclaim.util.Page;
import asia.uap.reclaim.util.TableParams;
import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;

/** The audit trail. insert() takes the caller's connection, so the log row commits or rolls back with the change it describes. */
public class ActivityLogDAO {

    public void insert(Connection c, Integer actorId, String action, String entityType, int entityId, String details)
            throws SQLException {
        try (PreparedStatement ps = c.prepareStatement(
                "INSERT INTO activity_logs (actor_id, action, entity_type, entity_id, details) VALUES (?, ?, ?, ?, ?)")) {
            ps.setObject(1, actorId);
            ps.setString(2, action);
            ps.setString(3, entityType);
            ps.setInt(4, entityId);
            ps.setString(5, details != null && details.length() > 500 ? details.substring(0, 500) : details);
            ps.executeUpdate();
        }
    }

    /** q matches the actor's name or the details; action and entityType are exact filters; blank means no filter. */
    public Page<LogEntry> search(Connection c, String q, String action, String entityType, TableParams t) throws SQLException {
        StringBuilder where = new StringBuilder(" WHERE 1 = 1");
        List<Object> args = new ArrayList<>();
        if (!q.isEmpty()) {
            where.append(" AND (CONCAT(u.first_name, ' ', u.last_name) LIKE ? OR l.details LIKE ?)");
            args.add(Sql.like(q));
            args.add(Sql.like(q));
        }
        if (!action.isEmpty()) { where.append(" AND l.action = ?"); args.add(action); }
        if (!entityType.isEmpty()) { where.append(" AND l.entity_type = ?"); args.add(entityType); }
        String from = " FROM activity_logs l LEFT JOIN users u ON u.user_id = l.actor_id";
        int total;
        try (PreparedStatement ps = c.prepareStatement("SELECT COUNT(*)" + from + where)) {
            Sql.bind(ps, args);
            try (ResultSet rs = ps.executeQuery()) {
                rs.next();
                total = rs.getInt(1);
            }
        }
        List<LogEntry> rows = new ArrayList<>();
        String sql = "SELECT CONCAT(u.first_name, ' ', u.last_name) AS actor, l.action, l.entity_type, l.entity_id, l.details, l.created_at"
                + from + where + t.getOrderBy() + ", l.log_id DESC LIMIT ? OFFSET ?";
        try (PreparedStatement ps = c.prepareStatement(sql)) {
            List<Object> all = new ArrayList<>(args);
            all.add(t.getSize());
            all.add(t.getOffset());
            Sql.bind(ps, all);
            try (ResultSet rs = ps.executeQuery()) {
                while (rs.next()) {
                    String actor = rs.getString("actor");
                    rows.add(new LogEntry(actor == null ? "System" : actor, rs.getString("action"), rs.getString("entity_type"),
                            rs.getInt("entity_id"), rs.getString("details"), rs.getObject("created_at", LocalDateTime.class)));
                }
            }
        }
        return new Page<>(rows, total, t.getPage(), t.getSize());
    }
}
