package asia.uap.reclaim.dao;

import asia.uap.reclaim.smartmatch.Report;
import asia.uap.reclaim.smartmatch.Suggestion;
import asia.uap.reclaim.smartmatch.Vectors;
import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;

/**
 * Smart Match storage. Reports are read as {@link Report}, item attributes only. No user id, name or email is ever selected
 * here, so the PII boundary holds at the query and not just in the class.
 */
public class MatchDAO {

    /** One line of the match panel. */
    public record Row(int itemId, String itemName, String type, String category, double similarity, Integer confidence, String reason) {
        public int getItemId() { return itemId; }
        public String getItemName() { return itemName; }
        public String getType() { return type; }
        public String getCategory() { return category; }
        public Integer getConfidence() { return confidence; }
        public String getReason() { return reason; }
        public long getSimilarityPercent() { return Math.round(similarity * 100); }
    }

    /** The report as the matcher sees it, or null if it isn't OPEN. Removed, claimed and returned reports aren't matched. */
    public Report load(Connection c, int id) throws SQLException {
        try (PreparedStatement ps = c.prepareStatement(
                "SELECT item_id, report_type, item_name, category, description, location FROM item_reports WHERE item_id = ? AND status = 'OPEN'")) {
            ps.setInt(1, id);
            try (ResultSet rs = ps.executeQuery()) { return rs.next() ? map(rs) : null; }
        }
    }

    /** The hash of the text last embedded with this model, or null if there is none. */
    public String storedHash(Connection c, int id, String model) throws SQLException {
        try (PreparedStatement ps = c.prepareStatement(
                "SELECT embedding_hash FROM item_reports WHERE item_id = ? AND embedding_model = ? AND embedding IS NOT NULL")) {
            ps.setInt(1, id);
            ps.setString(2, model);
            try (ResultSet rs = ps.executeQuery()) { return rs.next() ? rs.getString(1) : null; }
        }
    }

    public float[] storedVector(Connection c, int id, String model) throws SQLException {
        try (PreparedStatement ps = c.prepareStatement(
                "SELECT embedding FROM item_reports WHERE item_id = ? AND embedding_model = ? AND embedding IS NOT NULL")) {
            ps.setInt(1, id);
            ps.setString(2, model);
            try (ResultSet rs = ps.executeQuery()) { return rs.next() ? Vectors.fromJson(rs.getString(1)) : null; }
        }
    }

    public void saveEmbedding(Connection c, int id, float[] vector, String model, String hash) throws SQLException {
        try (PreparedStatement ps = c.prepareStatement(
                "UPDATE item_reports SET embedding = ?, embedded_at = NOW(), embedding_model = ?, embedding_hash = ? WHERE item_id = ?")) {
            ps.setString(1, Vectors.toJson(vector));
            ps.setString(2, model);
            ps.setString(3, hash);
            ps.setInt(4, id);
            ps.executeUpdate();
        }
    }

    /**
     * OPEN reports of the opposite type that have a vector from the same model. Their vectors go into {@code vectorsOut}.
     * Category isn't a filter, since a finder and an owner often pick different ones.
     * ponytail: newest 500 only. Add an indexed prefilter (date window, FULLTEXT) if the board outgrows that.
     */
    public List<Report> candidates(Connection c, Report source, String model, Map<Integer, float[]> vectorsOut) throws SQLException {
        return candidates(c, source, model, null, vectorsOut);
    }

    /** Same, but a non-null {@code around} (Smart Search's "when") keeps only reports dated within 14 days of it. */
    public List<Report> candidates(Connection c, Report source, String model, LocalDate around, Map<Integer, float[]> vectorsOut)
            throws SQLException {
        String opposite = "LOST".equals(source.type()) ? "FOUND" : "LOST";
        List<Report> out = new ArrayList<>();
        try (PreparedStatement ps = c.prepareStatement(
                "SELECT item_id, report_type, item_name, category, description, location, embedding FROM item_reports "
                + "WHERE status = 'OPEN' AND report_type = ? AND item_id <> ? AND embedding_model = ? AND embedding IS NOT NULL "
                + (around == null ? "" : "AND date_lost_found BETWEEN ? AND ? ")
                + "ORDER BY item_id DESC LIMIT 500")) {
            ps.setString(1, opposite);
            ps.setInt(2, source.id());
            ps.setString(3, model);
            if (around != null) {
                ps.setDate(4, java.sql.Date.valueOf(around.minusDays(14)));
                ps.setDate(5, java.sql.Date.valueOf(around.plusDays(14)));
            }
            try (ResultSet rs = ps.executeQuery()) {
                while (rs.next()) {
                    Report r = map(rs);
                    out.add(r);
                    vectorsOut.put(r.id(), Vectors.fromJson(rs.getString("embedding")));
                }
            }
        }
        return out;
    }

    /** One row per ordered pair (uq_pair). A re-run updates the row instead of adding another. */
    public void upsert(Connection c, List<Suggestion> list) throws SQLException {
        try (PreparedStatement ps = c.prepareStatement(
                "INSERT INTO match_suggestions (source_item_id, matched_item_id, similarity, confidence, reason) VALUES (?, ?, ?, ?, ?) "
                + "ON DUPLICATE KEY UPDATE similarity = VALUES(similarity), confidence = VALUES(confidence), reason = VALUES(reason), "
                + "date_generated = NOW()")) {
            for (Suggestion s : list) {
                ps.setInt(1, s.sourceId());
                ps.setInt(2, s.matchedId());
                ps.setDouble(3, Math.max(0, Math.min(1, s.similarity())));
                ps.setObject(4, s.confidence());
                ps.setString(5, s.reason());
                ps.addBatch();
            }
            ps.executeBatch();
        }
    }

    /** For the panel: matches that are still OPEN, best first (AI confidence, then similarity). */
    public List<Row> forItem(Connection c, int id) throws SQLException {
        List<Row> out = new ArrayList<>();
        try (PreparedStatement ps = c.prepareStatement(
                "SELECT m.item_id, m.item_name, m.report_type, m.category, s.similarity, s.confidence, s.reason "
                + "FROM match_suggestions s JOIN item_reports m ON m.item_id = s.matched_item_id "
                + "WHERE s.source_item_id = ? AND m.status = 'OPEN' "
                + "ORDER BY (s.confidence IS NULL), s.confidence DESC, s.similarity DESC LIMIT 5")) {
            ps.setInt(1, id);
            try (ResultSet rs = ps.executeQuery()) {
                while (rs.next()) {
                    out.add(new Row(rs.getInt(1), rs.getString(2), rs.getString(3), rs.getString(4), rs.getDouble(5),
                            rs.getObject(6, Integer.class), rs.getString(7)));
                }
            }
        }
        return out;
    }

    private static Report map(ResultSet rs) throws SQLException {
        return new Report(rs.getInt("item_id"), rs.getString("report_type"), rs.getString("item_name"), rs.getString("category"),
                rs.getString("description"), rs.getString("location"));
    }
}
