package asia.uap.reclaim.service;

import asia.uap.reclaim.dao.ActivityLogDAO;
import asia.uap.reclaim.dao.ClaimDAO;
import asia.uap.reclaim.dao.ItemReportDAO;
import asia.uap.reclaim.model.Claim;
import asia.uap.reclaim.model.ItemReport;
import asia.uap.reclaim.model.ReportType;
import asia.uap.reclaim.model.SessionUser;
import asia.uap.reclaim.util.Db;
import asia.uap.reclaim.util.Page;
import asia.uap.reclaim.util.RuleException;
import asia.uap.reclaim.util.TableParams;

/**
 * Claim rules. Approving or rejecting always locks the item row first and the claim row second (FOR UPDATE), so two staff members
 * working on the same item queue up instead of deadlocking.
 */
public class ClaimService {

    private final ClaimDAO claims = new ClaimDAO();
    private final ItemReportDAO reports = new ItemReportDAO();
    private final ActivityLogDAO log = new ActivityLogDAO();

    public int create(SessionUser u, int itemId, String explanation) {
        if (!"STUDENT".equals(u.getRole())) throw new RuleException("Only students can submit claims.");
        return Db.tx(c -> {
            ItemReport item = reports.findForUpdate(c, itemId); // lock: the item cannot become CLAIMED between the check and the insert
            if (item == null) throw new RuleException("Item not found.");
            if (item.getReporterId() == u.getId()) throw new RuleException("You cannot claim your own report.");
            if (item.getType() != ReportType.FOUND) throw new RuleException("Only found items can be claimed.");
            if (!"OPEN".equals(item.getStatus())) throw new RuleException("This item is no longer open for claims.");
            int id = claims.insert(c, itemId, u.getId(), explanation);
            if (id < 0) throw new RuleException("You already have a claim on this item.");
            log.insert(c, u.getId(), "CLAIM_CREATED", "CLAIM", id, "item " + reports.findById(c, itemId).getItemName());
            return id;
        });
    }

    /** The claimant's own claim only, and only while PENDING. */
    public void update(SessionUser u, int id, String explanation) {
        Db.tx(c -> {
            if (claims.updateExplanation(c, id, u.getId(), explanation) == 0) {
                throw new RuleException("This claim can no longer be edited.");
            }
            log.insert(c, u.getId(), "CLAIM_UPDATED", "CLAIM", id, null);
            return null;
        });
    }

    public void cancel(SessionUser u, int id) {
        Db.tx(c -> {
            Claim cl = claims.findById(c, id);
            if (cl == null || claims.delete(c, id, u.getId()) == 0) throw new RuleException("This claim can no longer be cancelled.");
            log.insert(c, u.getId(), "CLAIM_CANCELLED", "CLAIM", id, "item " + cl.getItemName());
            return null;
        });
    }

    /** Approve: item must be verified and OPEN; the claim becomes APPROVED, the item CLAIMED, other pending claims REJECTED. */
    public void approve(SessionUser staff, int claimId, String note) {
        requireStaff(staff);
        Db.tx(c -> {
            Locked l = lock(c, claimId);
            if (!l.item.isVerified()) throw new RuleException("Verify the item is at the custody desk before approving.");
            if (!"OPEN".equals(l.item.getStatus())) throw new RuleException("The item is already " + l.item.getStatus() + ".");
            claims.decide(c, claimId, "APPROVED", staff.getId(), note);
            for (int other : claims.pendingIds(c, l.claim.getItemId(), claimId)) {
                claims.decide(c, other, "REJECTED", staff.getId(), "Another claim was approved.");
                log.insert(c, staff.getId(), "CLAIM_AUTO_REJECTED", "CLAIM", other, "item " + l.name);
            }
            reports.setStatus(c, l.claim.getItemId(), "CLAIMED");
            log.insert(c, staff.getId(), "CLAIM_APPROVED", "CLAIM", claimId, "item " + l.name);
            return null;
        });
    }

    public void reject(SessionUser staff, int claimId, String note) {
        requireStaff(staff);
        Db.tx(c -> {
            Locked l = lock(c, claimId);
            claims.decide(c, claimId, "REJECTED", staff.getId(), note);
            log.insert(c, staff.getId(), "CLAIM_REJECTED", "CLAIM", claimId, "item " + l.name);
            return null;
        });
    }

    /** A claim as its owner or staff may see it; null for anyone else (the explanation is private). */
    public Claim view(SessionUser u, int id) {
        Claim cl = Db.tx(c -> claims.findById(c, id));
        boolean mayRead = cl != null && (cl.getClaimantId() == u.getId() || ReportService.isStaff(u));
        return mayRead ? cl : null;
    }

    public Claim mineOn(SessionUser u, int itemId) {
        return Db.tx(c -> claims.findByItemAndClaimant(c, itemId, u.getId()));
    }

    /** claimantId 0 = all claims (staff queue, admin list). */
    public Page<Claim> search(int claimantId, String status, String q, TableParams t) {
        return Db.tx(c -> claims.search(c, claimantId, status, q, t));
    }

    private static void requireStaff(SessionUser u) {
        if (!ReportService.isStaff(u)) throw new RuleException("Only staff can decide claims.");
    }

    private static final class Locked {
        ItemReport item;
        Claim claim;
        String name;
    }

    /** Item row first, then claim row. The claim must still be PENDING once both are locked. */
    private Locked lock(java.sql.Connection c, int claimId) throws java.sql.SQLException {
        int itemId = claims.itemIdOf(c, claimId);
        if (itemId == 0) throw new RuleException("Claim not found.");
        Locked l = new Locked();
        l.item = reports.findForUpdate(c, itemId);
        l.claim = claims.findForUpdate(c, claimId);
        if (l.claim == null || !"PENDING".equals(l.claim.getStatus())) throw new RuleException("This claim is no longer pending.");
        l.name = reports.findById(c, itemId).getItemName();
        return l;
    }
}
