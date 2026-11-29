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
 * Each change and its activity-log row are saved together (setAutoCommit(false) ... commit), or not at all (rollback).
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
        String page;
        try (Connection c = Db.connect()) {
            if (path.endsWith("/reports")) {
                ItemReportDAO.Query q = new ItemReportDAO.Query();
                q.includeRemoved = true; // staff and admin see removed reports; students never do
                q.q = Web.param(req, "q");
                q.type = ReportType.parse(req.getParameter("type"));
                q.status = Web.param(req, "status");
                q.flaggedOnly = "1".equals(req.getParameter("flagged"));
                req.setAttribute("pg", reports.search(c, q, TableParams.of(req, REPORT_SORTS, "newest", false)));
                req.setAttribute("base", TableParams.base(req, "q", "type", "status", "flagged"));
                req.setAttribute("q", q.q);
                req.setAttribute("type", q.type);
                req.setAttribute("status", q.status);
                req.setAttribute("flagged", q.flaggedOnly);
                req.setAttribute("readOnly", path.startsWith("/admin/"));
                page = "staff_reports";
            } else if (path.equals("/staff/claims")) {
                String status = req.getParameter("status") == null ? "PENDING" : Web.param(req, "status");
                String shown = "ALL".equals(status) ? "" : status;
                req.setAttribute("pg", claims.search(c, 0, shown, Web.param(req, "q"), TableParams.of(req, CLAIM_SORTS, "newest", false)));
                req.setAttribute("base", TableParams.base(req, "q", "status"));
                req.setAttribute("q", Web.param(req, "q"));
                req.setAttribute("status", status);
                page = "claims_queue";
            } else if (path.equals("/staff/claims/review")) {
                Claim claim = claims.findById(c, Web.id(req, "id"));
                if (claim == null) {
                    resp.sendError(HttpServletResponse.SC_NOT_FOUND);
                    return;
                }
                req.setAttribute("claim", claim);
                req.setAttribute("item", reports.findById(c, claim.getItemId()));
                page = "claim_review";
            } else {
                resp.sendError(HttpServletResponse.SC_METHOD_NOT_ALLOWED);
                return;
            }
        } catch (SQLException e) {
            throw new ServletException(e);
        }
        req.getRequestDispatcher("/WEB-INF/pages/" + page + ".jsp").forward(req, resp);
    }

    @Override
    protected void doPost(HttpServletRequest req, HttpServletResponse resp) throws ServletException, IOException {
        SessionUser me = Web.user(req);
        int id = Web.id(req, "id");
        String path = req.getServletPath();
        String back = "/app/items/view?id=" + id;
        if (path.equals("/staff/reports/rematch")) {
            SmartMatchService.submit(id);   // queued; the result shows on the item page when the worker gets to it
            Web.flash(req, "Looking for matches. Refresh in a few seconds.");
            Web.redirect(req, resp, back);
            return;
        }
        String done;   // the green message, shown only after the commit
        Connection c = null;
        try {
            c = Db.connect();
            c.setAutoCommit(false);   // the change and its log row are saved together
            switch (path) {
                case "/staff/reports/verify": {
                    boolean verify = !"unverify".equals(req.getParameter("action"));
                    ItemReport r = reports.findById(c, id);
                    if (r == null || r.isRemoved()) throw new RuleException("Report not found.");
                    if (r.getType() != ReportType.FOUND) throw new RuleException("Only found items are verified at the custody desk.");
                    reports.setVerified(c, id, verify, me.getId());
                    log.insert(c, me.getId(), verify ? "REPORT_VERIFIED" : "REPORT_UNVERIFIED", "REPORT", id, r.getItemName());
                    done = verify ? "Marked as verified at the custody desk." : "Verification removed.";
                    break;
                }
                case "/staff/reports/status": {   // CLAIMED to RETURNED: the item was handed over
                    ItemReport r = reports.findForUpdate(c, id);
                    if (r == null || !"CLAIMED".equals(r.getStatus())) throw new RuleException("Only a claimed item can be marked returned.");
                    reports.setStatus(c, id, "RETURNED");
                    log.insert(c, me.getId(), "REPORT_STATUS_CHANGED", "REPORT", id, "CLAIMED to RETURNED");
                    done = "Marked as returned.";
                    break;
                }
                case "/staff/reports/unflag": {
                    ItemReport r = reports.findById(c, id);
                    if (r == null) throw new RuleException("Report not found.");
                    reports.setFlag(c, id, false, null, me.getId());
                    log.insert(c, me.getId(), "REPORT_UNFLAGGED", "REPORT", id, r.getItemName());
                    done = "Flag cleared.";
                    back = "/staff/reports";
                    break;
                }
                case "/staff/claims/decide": {
                    String note = Web.param(req, "note");
                    back = "/staff/claims/review?id=" + id;
                    if (note.length() > 255) throw new RuleException("The note must be 255 characters or fewer.");
                    ItemReport item = lockItemThenClaim(c, id);
                    if ("reject".equals(req.getParameter("decision"))) {
                        claims.decide(c, id, "REJECTED", me.getId(), note);
                        log.insert(c, me.getId(), "CLAIM_REJECTED", "CLAIM", id, "item " + item.getItemName());
                        done = "Claim rejected.";
                    } else {
                        // Approve: the item must be verified and OPEN; the claim becomes APPROVED, the item CLAIMED, and every
                        // other pending claim on it REJECTED, all in this one transaction.
                        if (!item.isVerified()) throw new RuleException("Verify the item is at the custody desk before approving.");
                        if (!"OPEN".equals(item.getStatus())) throw new RuleException("The item is already " + item.getStatus() + ".");
                        claims.decide(c, id, "APPROVED", me.getId(), note);
                        for (int other : claims.pendingIds(c, item.getId(), id)) {
                            claims.decide(c, other, "REJECTED", me.getId(), "Another claim was approved.");
                            log.insert(c, me.getId(), "CLAIM_AUTO_REJECTED", "CLAIM", other, "item " + item.getItemName());
                        }
                        reports.setStatus(c, item.getId(), "CLAIMED");
                        log.insert(c, me.getId(), "CLAIM_APPROVED", "CLAIM", id, "item " + item.getItemName());
                        done = "Claim approved. The item is now claimed.";
                    }
                    break;
                }
                default:
                    resp.sendError(HttpServletResponse.SC_METHOD_NOT_ALLOWED);
                    return;
            }
            c.commit();
            Web.flash(req, done);
        } catch (RuleException e) {
            Db.rollback(c);
            Web.flashError(req, e.getMessage());
        } catch (SQLException e) {
            Db.rollback(c);
            throw new ServletException(e);
        } finally {
            Db.close(c);
        }
        Web.redirect(req, resp, back);
    }

    /**
     * Locks the claim's item row, then the claim row (SELECT ... FOR UPDATE), so two staff members deciding claims on the same item
     * queue up instead of deadlocking. The claim must still be PENDING once both are locked. Returns the locked item.
     */
    private ItemReport lockItemThenClaim(Connection c, int claimId) throws SQLException {
        int itemId = claims.itemIdOf(c, claimId);
        if (itemId == 0) throw new RuleException("Claim not found.");
        ItemReport item = reports.findForUpdate(c, itemId);
        Claim claim = claims.findForUpdate(c, claimId);
        if (claim == null || !"PENDING".equals(claim.getStatus())) throw new RuleException("This claim is no longer pending.");
        return item;
    }
}
