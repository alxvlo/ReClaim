package asia.uap.reclaim.service;

import asia.uap.reclaim.dao.ActivityLogDAO;
import asia.uap.reclaim.dao.ItemReportDAO;
import asia.uap.reclaim.model.ItemReport;
import asia.uap.reclaim.model.ReportForm;
import asia.uap.reclaim.model.ReportType;
import asia.uap.reclaim.model.SessionUser;
import asia.uap.reclaim.util.Db;
import asia.uap.reclaim.util.Page;
import asia.uap.reclaim.util.RuleException;
import asia.uap.reclaim.util.TableParams;

/** Report rules. Each method is one transaction: the change and its activity-log row commit together or not at all. */
public class ReportService {

    private final ItemReportDAO reports = new ItemReportDAO();
    private final ActivityLogDAO log = new ActivityLogDAO();

    public static boolean isStaff(SessionUser u) { return "STAFF".equals(u.getRole()); }
    public static boolean isAdmin(SessionUser u) { return "ADMIN".equals(u.getRole()); }

    public int create(SessionUser u, ReportForm f) {
        if (isAdmin(u)) throw new RuleException("Administrators cannot file reports.");
        int newId = Db.tx(c -> {
            // ponytail: check-then-insert, so two simultaneous identical submits could both pass. A unique key needs a date+name column set; add if it matters.
            if (reports.existsDuplicate(c, u.getId(), f.getType(), f.getItemName(), f.getDate(), 0)) {
                throw new RuleException("You already filed this report.");
            }
            int id = reports.insert(c, u.getId(), f.getType(), f.getItemName(), f.getCategory(), f.getDescription(),
                    f.getLocation().isEmpty() ? null : f.getLocation(), f.getDate(), f.getTerm());
            log.insert(c, u.getId(), "REPORT_CREATED", "REPORT", id, f.getType() + ": " + f.getItemName());
            return id;
        });
        SmartMatchService.submit(newId);   // after the commit; only enqueues, never waits on the AI
        return newId;
    }

    /** The report as this viewer may see it: removed reports are hidden from students. */
    public ItemReport view(SessionUser viewer, int id) {
        ItemReport r = Db.tx(c -> reports.findById(c, id));
        if (r == null || ("REMOVED".equals(r.getStatus()) && !isStaff(viewer) && !isAdmin(viewer))) return null;
        return r;
    }

    /** Owner edit, only while OPEN. The type cannot change. */
    public void update(SessionUser u, int id, ReportForm f) {
        Db.tx(c -> {
            if (reports.existsDuplicate(c, u.getId(), f.getType(), f.getItemName(), f.getDate(), id)) {
                throw new RuleException("You already filed this report.");
            }
            int rows = reports.update(c, id, u.getId(), f.getItemName(), f.getCategory(), f.getDescription(),
                    f.getLocation().isEmpty() ? null : f.getLocation(), f.getDate(), f.getTerm());
            if (rows == 0) throw new RuleException("This report can no longer be edited.");
            log.insert(c, u.getId(), "REPORT_UPDATED", "REPORT", id, f.getItemName());
            return null;
        });
        SmartMatchService.submit(id);      // an unchanged text costs no embedding call (refreshEmbedding compares the hash)
    }

    /** Soft delete. The owner may remove an OPEN report; staff and admin may remove any report that is not already removed. */
    public void remove(SessionUser u, int id, String reason) {
        if (reason.length() < 5 || reason.length() > 255) throw new RuleException("Give a reason of 5 to 255 characters.");
        Db.tx(c -> {
            ItemReport r = reports.findById(c, id);
            if (r == null || "REMOVED".equals(r.getStatus())) throw new RuleException("Report not found.");
            boolean owner = r.getReporterId() == u.getId() && "OPEN".equals(r.getStatus());
            if (!owner && !isStaff(u) && !isAdmin(u)) throw new RuleException("You cannot remove this report.");
            reports.remove(c, id, reason);
            log.insert(c, u.getId(), "REPORT_REMOVED", "REPORT", id, r.getItemName() + ": " + reason);
            return null;
        });
    }

    public void verify(SessionUser staff, int id, boolean verified) {
        if (!isStaff(staff)) throw new RuleException("Only staff can verify items.");
        Db.tx(c -> {
            ItemReport r = reports.findById(c, id);
            if (r == null || "REMOVED".equals(r.getStatus())) throw new RuleException("Report not found.");
            if (r.getType() != ReportType.FOUND) throw new RuleException("Only found items are verified at the custody desk.");
            reports.setVerified(c, id, verified, staff.getId());
            log.insert(c, staff.getId(), verified ? "REPORT_VERIFIED" : "REPORT_UNVERIFIED", "REPORT", id, r.getItemName());
            return null;
        });
    }

    /** CLAIMED to RETURNED: the item was handed over. */
    public void markReturned(SessionUser staff, int id) {
        if (!isStaff(staff)) throw new RuleException("Only staff can mark an item returned.");
        Db.tx(c -> {
            ItemReport r = reports.findForUpdate(c, id);
            if (r == null || !"CLAIMED".equals(r.getStatus())) throw new RuleException("Only a claimed item can be marked returned.");
            reports.setStatus(c, id, "RETURNED");
            log.insert(c, staff.getId(), "REPORT_STATUS_CHANGED", "REPORT", id, "CLAIMED to RETURNED");
            return null;
        });
    }

    public void flag(SessionUser u, int id, String reason) {
        if (reason.length() < 5 || reason.length() > 255) throw new RuleException("Give a reason of 5 to 255 characters.");
        Db.tx(c -> {
            ItemReport r = reports.findById(c, id);
            if (r == null || "REMOVED".equals(r.getStatus())) throw new RuleException("Report not found.");
            reports.setFlag(c, id, true, reason, u.getId());
            log.insert(c, u.getId(), "REPORT_FLAGGED", "REPORT", id, r.getItemName() + ": " + reason);
            return null;
        });
    }

    public void unflag(SessionUser staff, int id) {
        if (!isStaff(staff)) throw new RuleException("Only staff can clear a flag.");
        Db.tx(c -> {
            ItemReport r = reports.findById(c, id);
            if (r == null) throw new RuleException("Report not found.");
            reports.setFlag(c, id, false, null, staff.getId());
            log.insert(c, staff.getId(), "REPORT_UNFLAGGED", "REPORT", id, r.getItemName());
            return null;
        });
    }

    public Page<ItemReport> search(ItemReportDAO.Query q, TableParams t) {
        return Db.tx(c -> reports.search(c, q, t));
    }
}
