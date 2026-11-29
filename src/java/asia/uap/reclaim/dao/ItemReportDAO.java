package asia.uap.reclaim.dao;

import asia.uap.reclaim.model.ItemReport;
import asia.uap.reclaim.model.ReportType;
import asia.uap.reclaim.util.Page;
import asia.uap.reclaim.util.TableParams;
import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;

/** Item reports in MySQL. Reports are never deleted: "removing" one sets status REMOVED with a reason. */
public class ItemReportDAO {

    private static final String COLS = "r.item_id, r.reporter_id, r.report_type, r.item_name, r.category, r.description, r.location, "
            + "r.date_lost_found, r.academic_term, r.status, r.remove_reason, r.is_verified, r.is_flagged, r.flag_reason, "
            + "CONCAT(u.first_name, ' ', LEFT(u.last_name, 1), '.') AS short_name, CONCAT(u.first_name, ' ', u.last_name) AS full_name";
    private static final String FROM = " FROM item_reports r JOIN users u ON u.user_id = r.reporter_id";

    /** What the board and the staff and admin lists filter on. Blank text means no filter. */
    public static class Query {
        public String q = "", category = "", status = "", term = "";
        public ReportType type;
        public int reporterId;          // 0 = anyone
        public boolean includeRemoved;  // staff and admin only
        public boolean flaggedOnly;
        public boolean anyWord;         // Smart Search fallback: any word may match, best match first
        public LocalDate around;        // null = any date, else within 14 days either side
    }

    public int insert(Connection c, int reporterId, ReportType type, String name, String category, String description,
                      String location, LocalDate date, String term) throws SQLException {
        String sql = "INSERT INTO item_reports (reporter_id, report_type, item_name, category, description, location, "
                + "date_lost_found, academic_term) VALUES (?, ?, ?, ?, ?, ?, ?, ?)";
        try (PreparedStatement ps = c.prepareStatement(sql, Statement.RETURN_GENERATED_KEYS)) {
            ps.setInt(1, reporterId);
            ps.setString(2, type.name());
            ps.setString(3, name);
            ps.setString(4, category);
            ps.setString(5, description);
            ps.setString(6, location);
            ps.setObject(7, date);
            ps.setString(8, term);
            ps.executeUpdate();
            try (ResultSet keys = ps.getGeneratedKeys()) {
                keys.next();
                return keys.getInt(1);
            }
        }
    }

    public ItemReport findById(Connection c, int id) throws SQLException {
        try (PreparedStatement ps = c.prepareStatement("SELECT " + COLS + FROM + " WHERE r.item_id = ?")) {
            ps.setInt(1, id);
            try (ResultSet rs = ps.executeQuery()) {
                return rs.next() ? map(rs) : null;
            }
        }
    }

    /** Locks the item row until the transaction ends. Only the columns the claim rules and the log line need. */
    public ItemReport findForUpdate(Connection c, int id) throws SQLException {
        try (PreparedStatement ps = c.prepareStatement(
                "SELECT item_id, reporter_id, report_type, item_name, status, is_verified FROM item_reports WHERE item_id = ? FOR UPDATE")) {
            ps.setInt(1, id);
            try (ResultSet rs = ps.executeQuery()) {
                if (!rs.next()) return null;
                ItemReport r = new ItemReport();
                r.setId(rs.getInt("item_id"));
                r.setReporterId(rs.getInt("reporter_id"));
                r.setType(ReportType.valueOf(rs.getString("report_type")));
                r.setItemName(rs.getString("item_name"));
                r.setStatus(rs.getString("status"));
                r.setVerified(rs.getBoolean("is_verified"));
                return r;
            }
        }
    }

    /** Owner edit. The WHERE clause is the rule: own report, still OPEN. @return rows changed (0 = not allowed) */
    public int update(Connection c, int id, int ownerId, String name, String category, String description, String location,
                      LocalDate date, String term) throws SQLException {
        String sql = "UPDATE item_reports SET item_name = ?, category = ?, description = ?, location = ?, date_lost_found = ?, "
                + "academic_term = ? WHERE item_id = ? AND reporter_id = ? AND status = 'OPEN'";
        try (PreparedStatement ps = c.prepareStatement(sql)) {
            ps.setString(1, name);
            ps.setString(2, category);
            ps.setString(3, description);
            ps.setString(4, location);
            ps.setObject(5, date);
            ps.setString(6, term);
            ps.setInt(7, id);
            ps.setInt(8, ownerId);
            return ps.executeUpdate();
        }
    }

    /** Same reporter, type and date, item name equal ignoring case (the column collation), not counting removed reports. */
    public boolean existsDuplicate(Connection c, int reporterId, ReportType type, String name, LocalDate date, int exceptId)
            throws SQLException {
        String sql = "SELECT 1 FROM item_reports WHERE reporter_id = ? AND report_type = ? AND item_name = ? "
                + "AND date_lost_found = ? AND status <> 'REMOVED' AND item_id <> ?";
        try (PreparedStatement ps = c.prepareStatement(sql)) {
            ps.setInt(1, reporterId);
            ps.setString(2, type.name());
            ps.setString(3, name);
            ps.setObject(4, date);
            ps.setInt(5, exceptId);
            try (ResultSet rs = ps.executeQuery()) {
                return rs.next();
            }
        }
    }

    public void setStatus(Connection c, int id, String status) throws SQLException {
        exec(c, "UPDATE item_reports SET status = ? WHERE item_id = ?", status, id);
    }

    public void remove(Connection c, int id, String reason) throws SQLException {
        exec(c, "UPDATE item_reports SET status = 'REMOVED', remove_reason = ? WHERE item_id = ?", reason, id);
    }

    public void setVerified(Connection c, int id, boolean verified, int staffId) throws SQLException {
        exec(c, "UPDATE item_reports SET is_verified = ?, verified_by = ?, verified_at = " + (verified ? "NOW()" : "NULL")
                + " WHERE item_id = ?", verified, verified ? staffId : null, id);
    }

    public void setFlag(Connection c, int id, boolean flagged, String reason, int userId) throws SQLException {
        exec(c, "UPDATE item_reports SET is_flagged = ?, flag_reason = ?, flagged_by = ? WHERE item_id = ?",
                flagged, flagged ? reason : null, flagged ? userId : null, id);
    }

    /**
     * Keyword search uses the FULLTEXT index (every word must start a word in the name, description or location).
     * Words under 3 characters are below InnoDB's index minimum, so a query containing one falls back to LIKE.
     */
    public Page<ItemReport> search(Connection c, Query f, TableParams t) throws SQLException {
        StringBuilder where = new StringBuilder(" WHERE 1 = 1");
        List<Object> args = new ArrayList<>();
        if (!f.includeRemoved) where.append(" AND r.status <> 'REMOVED'");
        if (f.reporterId > 0) { where.append(" AND r.reporter_id = ?"); args.add(f.reporterId); }
        if (f.type != null) { where.append(" AND r.report_type = ?"); args.add(f.type.name()); }
        if (!f.category.isEmpty()) { where.append(" AND r.category = ?"); args.add(f.category); }
        if (!f.status.isEmpty()) { where.append(" AND r.status = ?"); args.add(f.status); }
        if (!f.term.isEmpty()) { where.append(" AND r.academic_term = ?"); args.add(f.term); }
        if (f.flaggedOnly) where.append(" AND r.is_flagged = 1");
        if (f.around != null) {
            where.append(" AND r.date_lost_found BETWEEN ? AND ?");
            args.add(java.sql.Date.valueOf(f.around.minusDays(14)));
            args.add(java.sql.Date.valueOf(f.around.plusDays(14)));
        }
        String[] words = f.q.replaceAll("[^\\p{L}\\p{N}]+", " ").trim().split(" ");
        String relevance = null;   // anyWord: the boolean query, which also orders the rows
        if (f.anyWord) {
            StringBuilder any = new StringBuilder();
            for (String w : words) if (w.length() >= 3) any.append(w).append("* ");   // shorter words are not indexed
            if (any.length() > 0) {
                relevance = any.toString().trim();
                where.append(" AND MATCH(r.item_name, r.description, r.location) AGAINST (? IN BOOLEAN MODE)");
                args.add(relevance);
            }
        } else if (!words[0].isEmpty()) {
            boolean indexable = true;
            for (String w : words) indexable &= w.length() >= 3;
            if (indexable) {
                StringBuilder boolQuery = new StringBuilder();
                for (String w : words) boolQuery.append('+').append(w).append("* ");
                where.append(" AND MATCH(r.item_name, r.description, r.location) AGAINST (? IN BOOLEAN MODE)");
                args.add(boolQuery.toString().trim());
            } else {
                for (String w : words) {
                    where.append(" AND (r.item_name LIKE ? OR r.description LIKE ? OR r.location LIKE ?)");
                    for (int i = 0; i < 3; i++) args.add(Sql.like(w));
                }
            }
        }
        int total;
        try (PreparedStatement ps = c.prepareStatement("SELECT COUNT(*) FROM item_reports r" + where)) {
            Sql.bind(ps, args);
            try (ResultSet rs = ps.executeQuery()) {
                rs.next();
                total = rs.getInt(1);
            }
        }
        List<ItemReport> rows = new ArrayList<>();
        String order = relevance != null ? " ORDER BY MATCH(r.item_name, r.description, r.location) AGAINST (? IN BOOLEAN MODE) DESC"
                : f.flaggedOnly || f.includeRemoved ? " ORDER BY r.is_flagged DESC, " + t.getOrderBy().substring(10)
                : t.getOrderBy();
        try (PreparedStatement ps = c.prepareStatement("SELECT " + COLS + FROM + where + order + ", r.item_id DESC LIMIT ? OFFSET ?")) {
            List<Object> all = new ArrayList<>(args);
            if (relevance != null) all.add(relevance);
            all.add(t.getSize());
            all.add(t.getOffset());
            Sql.bind(ps, all);
            try (ResultSet rs = ps.executeQuery()) {
                while (rs.next()) rows.add(map(rs));
            }
        }
        return new Page<>(rows, total, t.getPage(), t.getSize());
    }

    private void exec(Connection c, String sql, Object... args) throws SQLException {
        try (PreparedStatement ps = c.prepareStatement(sql)) {
            for (int i = 0; i < args.length; i++) ps.setObject(i + 1, args[i]);
            ps.executeUpdate();
        }
    }

    private ItemReport map(ResultSet rs) throws SQLException {
        ItemReport r = new ItemReport();
        r.setId(rs.getInt("item_id"));
        r.setReporterId(rs.getInt("reporter_id"));
        r.setReporterName(rs.getString("short_name"));
        r.setReporterFullName(rs.getString("full_name"));
        r.setType(ReportType.valueOf(rs.getString("report_type")));
        r.setItemName(rs.getString("item_name"));
        r.setCategory(rs.getString("category"));
        r.setDescription(rs.getString("description"));
        r.setLocation(rs.getString("location"));
        r.setDateLostFound(rs.getObject("date_lost_found", LocalDate.class));
        r.setTerm(rs.getString("academic_term"));
        r.setStatus(rs.getString("status"));
        r.setRemoveReason(rs.getString("remove_reason"));
        r.setVerified(rs.getBoolean("is_verified"));
        r.setFlagged(rs.getBoolean("is_flagged"));
        r.setFlagReason(rs.getString("flag_reason"));
        return r;
    }
}
