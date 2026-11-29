package asia.uap.reclaim.controller;

import asia.uap.reclaim.dao.ActivityLogDAO;
import asia.uap.reclaim.dao.ClaimDAO;
import asia.uap.reclaim.dao.ItemReportDAO;
import asia.uap.reclaim.model.Claim;
import asia.uap.reclaim.model.ItemReport;
import asia.uap.reclaim.model.ReportType;
import asia.uap.reclaim.model.SessionUser;
import asia.uap.reclaim.service.SmartMatchService;
import asia.uap.reclaim.util.Db;
import asia.uap.reclaim.util.RuleException;
import asia.uap.reclaim.util.TableParams;
import asia.uap.reclaim.util.Web;
import java.io.IOException;
import java.sql.Connection;
import java.sql.SQLException;
import java.util.Map;
import javax.servlet.ServletException;
import javax.servlet.annotation.WebServlet;
import javax.servlet.http.HttpServlet;
import javax.servlet.http.HttpServletRequest;
import javax.servlet.http.HttpServletResponse;

/**
 * Staff work: the report list (also read-only for admin at /admin/reports), verify, mark returned, clear flags, the claims queue,
 * the side-by-side review and the decision. AuthFilter keeps /staff/* to STAFF, so an admin can never reach a button here.
 * Each change and its activity-log row are one transaction (Db.tx): both are saved, or neither.
 */
@WebServlet({"/staff/reports", "/admin/reports", "/staff/reports/verify", "/staff/reports/status", "/staff/reports/unflag",
        "/staff/reports/rematch", "/staff/claims", "/staff/claims/review", "/staff/claims/decide"})
public class StaffServlet extends HttpServlet {

    private static final Map<String, String> REPORT_SORTS = Map.of("newest", "r.item_id", "name", "r.item_name",
            "status", "r.status", "date", "r.date_lost_found", "reporter", "full_name");
    private static final Map<String, String> CLAIM_SORTS = Map.of("newest", "cl.claim_id", "item", "r.item_name",
            "claimant", "claimant_name", "status", "cl.status");
    private final ItemReportDAO reports = new ItemReportDAO();
    private final ClaimDAO claims = new ClaimDAO();
    private final ActivityLogDAO log = new ActivityLogDAO();

    @Override
    protected void doGet(HttpServletRequest req, HttpServletResponse resp) throws ServletException, IOException {
        String path = req.getServletPath();
        if (path.endsWith("/reports")) {
            ItemReportDAO.Query q = new ItemReportDAO.Query();
            q.includeRemoved = true; // staff and admin see removed reports; students never do
            q.q = Web.param(req, "q");
            q.type = ReportType.parse(req.getParameter("type"));
            q.status = Web.param(req, "status");
            q.flaggedOnly = "1".equals(req.getParameter("flagged"));
            TableParams t = TableParams.of(req, REPORT_SORTS, "newest", false);
            req.setAttribute("pg", Db.tx(c -> reports.search(c, q, t)));
            req.setAttribute("base", TableParams.base(req, "q", "type", "status", "flagged"));
            req.setAttribute("q", q.q);
            req.setAttribute("type", q.type);
            req.setAttribute("status", q.status);
            req.setAttribute("flagged", q.flaggedOnly);
            req.setAttribute("readOnly", path.startsWith("/admin/"));
            req.getRequestDispatcher("/WEB-INF/pages/staff_reports.jsp").forward(req, resp);
        } else if (path.equals("/staff/claims")) {
            String status = req.getParameter("status") == null ? "PENDING" : Web.param(req, "status");
            String shown = "ALL".equals(status) ? "" : status, q = Web.param(req, "q");
            TableParams t = TableParams.of(req, CLAIM_SORTS, "newest", false);
            req.setAttribute("pg", Db.tx(c -> claims.search(c, 0, shown, q, t)));
            req.setAttribute("base", TableParams.base(req, "q", "status"));
            req.setAttribute("q", q);
            req.setAttribute("status", status);
            req.getRequestDispatcher("/WEB-INF/pages/claims_queue.jsp").forward(req, resp);
        } else if (path.equals("/staff/claims/review")) {
            int id = Web.id(req, "id");
            Claim claim = Db.tx(c -> claims.findById(c, id));
            if (claim == null) {
                resp.sendError(HttpServletResponse.SC_NOT_FOUND);
                return;
            }
            req.setAttribute("claim", claim);
            req.setAttribute("item", Db.tx(c -> reports.findById(c, claim.getItemId())));
            req.getRequestDispatcher("/WEB-INF/pages/claim_review.jsp").forward(req, resp);
        } else {
            resp.sendError(HttpServletResponse.SC_METHOD_NOT_ALLOWED);
        }
    }

    @Override
    protected void doPost(HttpServletRequest req, HttpServletResponse resp) throws IOException {
        SessionUser me = Web.user(req);
        int id = Web.id(req, "id");
        String back = "/app/items/view?id=" + id;
        try {
            switch (req.getServletPath()) {
                case "/staff/reports/verify": {
                    boolean verify = !"unverify".equals(req.getParameter("action"));
                    Db.tx(c -> {
                        ItemReport r = reports.findById(c, id);
                        if (r == null || r.isRemoved()) throw new RuleException("Report not found.");
                        if (r.getType() != ReportType.FOUND) throw new RuleException("Only found items are verified at the custody desk.");
                        reports.setVerified(c, id, verify, me.getId());
                        log.insert(c, me.getId(), verify ? "REPORT_VERIFIED" : "REPORT_UNVERIFIED", "REPORT", id, r.getItemName());
                        return null;
                    });
                    Web.flash(req, verify ? "Marked as verified at the custody desk." : "Verification removed.");
                    break;
                }
                case "/staff/reports/status":   // CLAIMED to RETURNED: the item was handed over
                    Db.tx(c -> {
                        ItemReport r = reports.findForUpdate(c, id);
                        if (r == null || !"CLAIMED".equals(r.getStatus())) throw new RuleException("Only a claimed item can be marked returned.");
                        reports.setStatus(c, id, "RETURNED");
                        log.insert(c, me.getId(), "REPORT_STATUS_CHANGED", "REPORT", id, "CLAIMED to RETURNED");
                        return null;
                    });
                    Web.flash(req, "Marked as returned.");
                    break;
                case "/staff/reports/rematch":
                    SmartMatchService.submit(id);   // queued; the result shows on the item page when the worker gets to it
                    Web.flash(req, "Looking for matches. Refresh in a few seconds.");
                    break;
                case "/staff/reports/unflag":
                    Db.tx(c -> {
                        ItemReport r = reports.findById(c, id);
                        if (r == null) throw new RuleException("Report not found.");
                        reports.setFlag(c, id, false, null, me.getId());
                        log.insert(c, me.getId(), "REPORT_UNFLAGGED", "REPORT", id, r.getItemName());
                        return null;
                    });
                    Web.flash(req, "Flag cleared.");
                    back = "/staff/reports";
                    break;
                case "/staff/claims/decide": {
                    String note = Web.param(req, "note");
                    if (note.length() > 255) throw new RuleException("The note must be 255 characters or fewer.");
                    back = "/staff/claims/review?id=" + id;
                    if ("reject".equals(req.getParameter("decision"))) {
                        Db.tx(c -> {
                            Locked l = lock(c, id);
                            claims.decide(c, id, "REJECTED", me.getId(), note);
                            log.insert(c, me.getId(), "CLAIM_REJECTED", "CLAIM", id, "item " + l.item.getItemName());
                            return null;
                        });
                        Web.flash(req, "Claim rejected.");
                    } else {
                        // Approve: the item must be verified and OPEN; the claim becomes APPROVED, the item CLAIMED, and every
                        // other pending claim on it REJECTED, all in one transaction.
                        Db.tx(c -> {
                            Locked l = lock(c, id);
                            if (!l.item.isVerified()) throw new RuleException("Verify the item is at the custody desk before approving.");
                            if (!"OPEN".equals(l.item.getStatus())) throw new RuleException("The item is already " + l.item.getStatus() + ".");
                            claims.decide(c, id, "APPROVED", me.getId(), note);
                            for (int other : claims.pendingIds(c, l.claim.getItemId(), id)) {
                                claims.decide(c, other, "REJECTED", me.getId(), "Another claim was approved.");
                                log.insert(c, me.getId(), "CLAIM_AUTO_REJECTED", "CLAIM", other, "item " + l.item.getItemName());
                            }
                            reports.setStatus(c, l.claim.getItemId(), "CLAIMED");
                            log.insert(c, me.getId(), "CLAIM_APPROVED", "CLAIM", id, "item " + l.item.getItemName());
                            return null;
                        });
                        Web.flash(req, "Claim approved. The item is now claimed.");
                    }
                    break;
                }
                default:
                    resp.sendError(HttpServletResponse.SC_METHOD_NOT_ALLOWED);
                    return;
            }
        } catch (RuleException e) {
            Web.flashError(req, e.getMessage());
        }
        Web.redirect(req, resp, back);
    }

    private record Locked(ItemReport item, Claim claim) {}

    /**
     * Item row first, then claim row (SELECT ... FOR UPDATE), so two staff members deciding claims on the same item queue up
     * instead of deadlocking. The claim must still be PENDING once both are locked.
     */
    private Locked lock(Connection c, int claimId) throws SQLException {
        int itemId = claims.itemIdOf(c, claimId);
        if (itemId == 0) throw new RuleException("Claim not found.");
        ItemReport item = reports.findForUpdate(c, itemId);
        Claim claim = claims.findForUpdate(c, claimId);
        if (claim == null || !"PENDING".equals(claim.getStatus())) throw new RuleException("This claim is no longer pending.");
        return new Locked(item, claim);
    }
}
