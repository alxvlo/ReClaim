package asia.uap.reclaim.controller;

import asia.uap.reclaim.dao.ItemReportDAO;
import asia.uap.reclaim.model.Claim;
import asia.uap.reclaim.model.ReportType;
import asia.uap.reclaim.model.SessionUser;
import asia.uap.reclaim.service.ClaimService;
import asia.uap.reclaim.service.ReportService;
import asia.uap.reclaim.service.SmartMatchService;
import asia.uap.reclaim.util.RuleException;
import asia.uap.reclaim.util.TableParams;
import asia.uap.reclaim.util.Web;
import java.io.IOException;
import java.util.Map;
import javax.servlet.ServletException;
import javax.servlet.annotation.WebServlet;
import javax.servlet.http.HttpServlet;
import javax.servlet.http.HttpServletRequest;
import javax.servlet.http.HttpServletResponse;

/**
 * Staff work: the report list (also read-only for admin at /admin/reports), verify, mark returned, clear flags, the claims queue,
 * the side-by-side review and the decision. AuthFilter keeps /staff/* to STAFF, so an admin can never reach a button here.
 */
@WebServlet({"/staff/reports", "/admin/reports", "/staff/reports/verify", "/staff/reports/status", "/staff/reports/unflag",
        "/staff/reports/rematch", "/staff/claims", "/staff/claims/review", "/staff/claims/decide"})
public class StaffServlet extends HttpServlet {

    private static final Map<String, String> REPORT_SORTS = Map.of("newest", "r.item_id", "name", "r.item_name",
            "status", "r.status", "date", "r.date_lost_found", "reporter", "full_name");
    private static final Map<String, String> CLAIM_SORTS = Map.of("newest", "cl.claim_id", "item", "r.item_name",
            "claimant", "claimant_name", "status", "cl.status");
    private final ReportService reports = new ReportService();
    private final ClaimService claims = new ClaimService();

    @Override
    protected void doGet(HttpServletRequest req, HttpServletResponse resp) throws ServletException, IOException {
        SessionUser me = Web.user(req);
        String path = req.getServletPath();
        if (path.endsWith("/reports")) {
            ItemReportDAO.Query q = new ItemReportDAO.Query();
            q.includeRemoved = true; // staff and admin see removed reports; students never do
            q.q = Web.param(req, "q");
            q.type = ReportType.parse(req.getParameter("type"));
            q.status = Web.param(req, "status");
            q.flaggedOnly = "1".equals(req.getParameter("flagged"));
            req.setAttribute("pg", reports.search(q, TableParams.of(req, REPORT_SORTS, "newest", false)));
            req.setAttribute("base", TableParams.base(req, "q", "type", "status", "flagged"));
            req.setAttribute("q", q.q);
            req.setAttribute("type", q.type);
            req.setAttribute("status", q.status);
            req.setAttribute("flagged", q.flaggedOnly);
            req.setAttribute("readOnly", path.startsWith("/admin/"));
            req.getRequestDispatcher("/WEB-INF/pages/staff_reports.jsp").forward(req, resp);
        } else if (path.equals("/staff/claims")) {
            String status = req.getParameter("status") == null ? "PENDING" : Web.param(req, "status");
            String shown = "ALL".equals(status) ? "" : status;
            req.setAttribute("pg", claims.search(0, shown, Web.param(req, "q"), TableParams.of(req, CLAIM_SORTS, "newest", false)));
            req.setAttribute("base", TableParams.base(req, "q", "status"));
            req.setAttribute("q", Web.param(req, "q"));
            req.setAttribute("status", status);
            req.getRequestDispatcher("/WEB-INF/pages/claims_queue.jsp").forward(req, resp);
        } else if (path.equals("/staff/claims/review")) {
            Claim claim = claims.view(me, Web.id(req, "id"));
            if (claim == null) {
                resp.sendError(HttpServletResponse.SC_NOT_FOUND);
                return;
            }
            req.setAttribute("claim", claim);
            req.setAttribute("item", reports.view(me, claim.getItemId()));
            req.getRequestDispatcher("/WEB-INF/pages/claim_review.jsp").forward(req, resp);
        } else {
            resp.sendError(HttpServletResponse.SC_METHOD_NOT_ALLOWED);
        }
    }

    @Override
    protected void doPost(HttpServletRequest req, HttpServletResponse resp) throws IOException {
        SessionUser me = Web.user(req);
        int id = Web.id(req, "id");
        String path = req.getServletPath();
        String back = "/app/items/view?id=" + id;
        try {
            switch (path) {
                case "/staff/reports/verify": {
                    boolean verify = !"unverify".equals(req.getParameter("action"));
                    reports.verify(me, id, verify);
                    Web.flash(req, verify ? "Marked as verified at the custody desk." : "Verification removed.");
                    break;
                }
                case "/staff/reports/status":
                    reports.markReturned(me, id);
                    Web.flash(req, "Marked as returned.");
                    break;
                case "/staff/reports/rematch":
                    SmartMatchService.submit(id);   // queued; the result shows on the item page when the worker gets to it
                    Web.flash(req, "Looking for matches. Refresh in a few seconds.");
                    break;
                case "/staff/reports/unflag":
                    reports.unflag(me, id);
                    Web.flash(req, "Flag cleared.");
                    back = "/staff/reports";
                    break;
                case "/staff/claims/decide": {
                    String note = Web.param(req, "note");
                    if (note.length() > 255) throw new RuleException("The note must be 255 characters or fewer.");
                    back = "/staff/claims/review?id=" + id;
                    if ("reject".equals(req.getParameter("decision"))) {
                        claims.reject(me, id, note);
                        Web.flash(req, "Claim rejected.");
                    } else {
                        claims.approve(me, id, note);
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
}
