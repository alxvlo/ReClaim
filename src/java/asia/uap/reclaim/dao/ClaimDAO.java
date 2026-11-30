package asia.uap.reclaim.dao;

import asia.uap.reclaim.model.Claim;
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

/** claims in MySQL */
public class ClaimDAO {

    private static final String SELECT = "SELECT cl.claim_id, cl.item_id, r.item_name, r.status AS item_status, r.is_verified, "
            + "cl.claimant_id, CONCAT(cu.first_name, ' ', cu.last_name) AS claimant_name, cl.explanation, cl.status, "
            + "CONCAT(du.first_name, ' ', du.last_name) AS decided_by_name, cl.decided_at, cl.decision_note, cl.created_at "
            + "FROM claims cl JOIN item_reports r ON r.item_id = cl.item_id JOIN users cu ON cu.user_id = cl.claimant_id "
            + "LEFT JOIN users du ON du.user_id = cl.decided_by";

    /** adds a claim, returns -1 if the user already has one */
    public int insert(Connection c, int itemId, int claimantId, String explanation) throws SQLException {
        try (PreparedStatement ps = c.prepareStatement("INSERT INTO claims (item_id, claimant_id, explanation) VALUES (?, ?, ?)",
                Statement.RETURN_GENERATED_KEYS)) {
            ps.setInt(1, itemId);
            ps.setInt(2, claimantId);
            ps.setString(3, explanation);
            try {
                ps.executeUpdate();
            } catch (SQLIntegrityConstraintViolationException e) {
                return -1;
            }
            try (ResultSet keys = ps.getGeneratedKeys()) {
                keys.next();
                return keys.getInt(1);
            }
        }
    }

    public Claim findById(Connection c, int id) throws SQLException {
        try (PreparedStatement ps = c.prepareStatement(SELECT + " WHERE cl.claim_id = ?")) {
            ps.setInt(1, id);
            try (ResultSet rs = ps.executeQuery()) {
                return rs.next() ? map(rs) : null;
            }
        }
    }

    /** gets the item id of a claim, 0 if none */
    public int itemIdOf(Connection c, int claimId) throws SQLException {
        try (PreparedStatement ps = c.prepareStatement("SELECT item_id FROM claims WHERE claim_id = ?")) {
            ps.setInt(1, claimId);
            try (ResultSet rs = ps.executeQuery()) {
                return rs.next() ? rs.getInt(1) : 0;
            }
        }
    }

    /** gets a claim and locks it */
    public Claim findForUpdate(Connection c, int id) throws SQLException {
        try (PreparedStatement ps = c.prepareStatement("SELECT claim_id, item_id, claimant_id, status FROM claims WHERE claim_id = ? FOR UPDATE")) {
            ps.setInt(1, id);
            try (ResultSet rs = ps.executeQuery()) {
                if (!rs.next()) return null;
                Claim cl = new Claim();
                cl.setId(rs.getInt("claim_id"));
                cl.setItemId(rs.getInt("item_id"));
                cl.setClaimantId(rs.getInt("claimant_id"));
                cl.setStatus(rs.getString("status"));
                return cl;
            }
        }
    }

    /** edits a pending claim of the claimant */
    public int updateExplanation(Connection c, int id, int claimantId, String explanation) throws SQLException {
        return exec(c, "UPDATE claims SET explanation = ? WHERE claim_id = ? AND claimant_id = ? AND status = 'PENDING'",
                explanation, id, claimantId);
    }

    /** cancels a pending claim of the claimant */
    public int delete(Connection c, int id, int claimantId) throws SQLException {
        return exec(c, "DELETE FROM claims WHERE claim_id = ? AND claimant_id = ? AND status = 'PENDING'", id, claimantId);
    }

    public void decide(Connection c, int id, String status, int staffId, String note) throws SQLException {
        exec(c, "UPDATE claims SET status = ?, decided_by = ?, decided_at = NOW(), decision_note = ? WHERE claim_id = ?",
                status, staffId, note, id);
    }

    public List<Integer> pendingIds(Connection c, int itemId, int exceptId) throws SQLException {
        List<Integer> ids = new ArrayList<>();
        try (PreparedStatement ps = c.prepareStatement("SELECT claim_id FROM claims WHERE item_id = ? AND status = 'PENDING' AND claim_id <> ?")) {
            ps.setInt(1, itemId);
            ps.setInt(2, exceptId);
            try (ResultSet rs = ps.executeQuery()) {
                while (rs.next()) ids.add(rs.getInt(1));
            }
        }
        return ids;
    }

    /** gets the other claims on the same item */
    public List<Claim> others(Connection c, int itemId, int exceptId) throws SQLException {
        List<Claim> list = new ArrayList<>();
        try (PreparedStatement ps = c.prepareStatement(SELECT + " WHERE cl.item_id = ? AND cl.claim_id <> ? ORDER BY cl.claim_id")) {
            ps.setInt(1, itemId);
            ps.setInt(2, exceptId);
            try (ResultSet rs = ps.executeQuery()) {
                while (rs.next()) list.add(map(rs));
            }
        }
        return list;
    }

    /** searches claims, blank means no filter */
    public Page<Claim> search(Connection c, int claimantId, String status, String q, TableParams t) throws SQLException {
        StringBuilder where = new StringBuilder(" WHERE 1 = 1");
        List<Object> args = new ArrayList<>();
        if (claimantId > 0) { where.append(" AND cl.claimant_id = ?"); args.add(claimantId); }
        if (!status.isEmpty()) { where.append(" AND cl.status = ?"); args.add(status); }
        if (!q.isEmpty()) {
            where.append(" AND (r.item_name LIKE ? OR CONCAT(cu.first_name, ' ', cu.last_name) LIKE ?)");
            args.add(Sql.like(q));
            args.add(Sql.like(q));
        }
        String from = SELECT.substring(SELECT.indexOf(" FROM claims"));
        int total;
        try (PreparedStatement ps = c.prepareStatement("SELECT COUNT(*)" + from + where)) {
            Sql.bind(ps, args);
            try (ResultSet rs = ps.executeQuery()) {
                rs.next();
                total = rs.getInt(1);
            }
        }
        List<Claim> rows = new ArrayList<>();
        try (PreparedStatement ps = c.prepareStatement(SELECT + where + t.getOrderBy() + ", cl.claim_id DESC LIMIT ? OFFSET ?")) {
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

    /** gets the user's claim on an item */
    public Claim findByItemAndClaimant(Connection c, int itemId, int claimantId) throws SQLException {
        try (PreparedStatement ps = c.prepareStatement(SELECT + " WHERE cl.item_id = ? AND cl.claimant_id = ?")) {
            ps.setInt(1, itemId);
            ps.setInt(2, claimantId);
            try (ResultSet rs = ps.executeQuery()) {
                return rs.next() ? map(rs) : null;
            }
        }
    }

    private int exec(Connection c, String sql, Object... args) throws SQLException {
        try (PreparedStatement ps = c.prepareStatement(sql)) {
            for (int i = 0; i < args.length; i++) ps.setObject(i + 1, args[i]);
            return ps.executeUpdate();
        }
    }

    private Claim map(ResultSet rs) throws SQLException {
        Claim cl = new Claim();
        cl.setId(rs.getInt("claim_id"));
        cl.setItemId(rs.getInt("item_id"));
        cl.setItemName(rs.getString("item_name"));
        cl.setItemStatus(rs.getString("item_status"));
        cl.setItemVerified(rs.getBoolean("is_verified"));
        cl.setClaimantId(rs.getInt("claimant_id"));
        cl.setClaimantName(rs.getString("claimant_name"));
        cl.setExplanation(rs.getString("explanation"));
        cl.setStatus(rs.getString("status"));
        cl.setDecidedByName(rs.getString("decided_by_name"));
        cl.setDecisionNote(rs.getString("decision_note"));
        cl.setDecidedAt(rs.getObject("decided_at", LocalDateTime.class));
        cl.setCreatedAt(rs.getObject("created_at", LocalDateTime.class));
        return cl;
    }
}
