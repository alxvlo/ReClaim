package asia.uap.reclaim.controller;

import asia.uap.reclaim.model.Claim;
import asia.uap.reclaim.model.ClaimForm;
import asia.uap.reclaim.model.ItemReport;
import asia.uap.reclaim.model.SessionUser;
import asia.uap.reclaim.service.ClaimService;
import asia.uap.reclaim.service.ReportService;
import asia.uap.reclaim.util.RuleException;
import asia.uap.reclaim.util.TableParams;
import asia.uap.reclaim.util.Web;
import java.io.IOException;
import java.util.List;
import java.util.Map;
import javax.servlet.ServletException;
import javax.servlet.annotation.WebServlet;
import javax.servlet.http.HttpServlet;
import javax.servlet.http.HttpServletRequest;
import javax.servlet.http.HttpServletResponse;

/** The student's side of claims: submit, edit, cancel, list. Staff and admin get 403 here (they decide or read elsewhere). */
@WebServlet({"/app/claims/new", "/app/claims/edit", "/app/claims/cancel", "/app/claims/mine"})
public class ClaimServlet extends HttpServlet {

    private static final Map<String, String> SORTS = Map.of("newest", "cl.claim_id", "item", "r.item_name", "status", "cl.status");
    private final ClaimService claims = new ClaimService();
    private final ReportService reports = new ReportService();

    @Override
    protected void doGet(HttpServletRequest req, HttpServletResponse resp) throws ServletException, IOException {
        SessionUser me = Web.user(req);
        if (denied(me, resp)) return;
        switch (req.getServletPath()) {
            case "/app/claims/new": {
                ItemReport item = reports.view(me, Web.id(req, "itemId"));
                if (item == null) { resp.sendError(HttpServletResponse.SC_NOT_FOUND); return; }
                showForm(req, resp, item, new ClaimForm(""), 0);
                return;
            }
            case "/app/claims/edit": {
                Claim cl = claims.view(me, Web.id(req, "id"));
                if (cl == null) { resp.sendError(HttpServletResponse.SC_NOT_FOUND); return; }
                if (!cl.isPending()) {
                    Web.flashError(req, "This claim can no longer be edited.");
                    Web.redirect(req, resp, "/app/claims/mine");
                    return;
                }
                showForm(req, resp, reports.view(me, cl.getItemId()), new ClaimForm(cl.getExplanation()), cl.getId());
                return;
            }
            case "/app/claims/mine": {
                req.setAttribute("pg", claims.search(me.getId(), "", "", TableParams.of(req, SORTS, "newest", false)));
                req.setAttribute("base", TableParams.base(req));
                req.getRequestDispatcher("/WEB-INF/pages/my_claims.jsp").forward(req, resp);
                return;
            }
            default:
                resp.sendError(HttpServletResponse.SC_METHOD_NOT_ALLOWED);
        }
    }

    @Override
    protected void doPost(HttpServletRequest req, HttpServletResponse resp) throws ServletException, IOException {
        SessionUser me = Web.user(req);
        if (denied(me, resp)) return;
        String path = req.getServletPath();
        if (path.endsWith("/cancel")) {
            try {
                claims.cancel(me, Web.id(req, "id"));
                Web.flash(req, "Claim cancelled.");
            } catch (RuleException e) {
                Web.flashError(req, e.getMessage());
            }
            Web.redirect(req, resp, "/app/claims/mine");
            return;
        }
        boolean isNew = path.endsWith("/new");
        int claimId = isNew ? 0 : Web.id(req, "id");
        ClaimForm form = new ClaimForm(Web.param(req, "explanation"));
        List<String> errors = form.validate();
        if (errors.isEmpty()) {
            try {
                if (isNew) claims.create(me, Web.id(req, "itemId"), form.getExplanation());
                else claims.update(me, claimId, form.getExplanation());
                Web.flash(req, isNew ? "Claim submitted. Staff will review it." : "Claim updated.");
                Web.redirect(req, resp, "/app/claims/mine");
                return;
            } catch (RuleException e) {
                errors = List.of(e.getMessage());
            }
        }
        int itemId = isNew ? Web.id(req, "itemId") : claims.view(me, claimId) == null ? 0 : claims.view(me, claimId).getItemId();
        ItemReport item = reports.view(me, itemId);
        if (item == null) { resp.sendError(HttpServletResponse.SC_NOT_FOUND); return; }
        req.setAttribute("errors", errors);
        showForm(req, resp, item, form, claimId);
    }

    private static boolean denied(SessionUser me, HttpServletResponse resp) throws IOException {
        if ("STUDENT".equals(me.getRole())) return false;
        resp.sendError(HttpServletResponse.SC_FORBIDDEN);
        return true;
    }

    private void showForm(HttpServletRequest req, HttpServletResponse resp, ItemReport item, ClaimForm form, int claimId)
            throws ServletException, IOException {
        req.setAttribute("item", item);
        req.setAttribute("form", form);
        req.setAttribute("claimId", claimId);
        req.getRequestDispatcher("/WEB-INF/pages/claim_form.jsp").forward(req, resp);
    }
}
