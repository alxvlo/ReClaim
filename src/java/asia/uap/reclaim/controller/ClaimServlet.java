package asia.uap.reclaim.controller;

import asia.uap.reclaim.dao.ActivityLogDAO;
import asia.uap.reclaim.dao.ClaimDAO;
import asia.uap.reclaim.dao.ItemReportDAO;
import asia.uap.reclaim.model.Claim;
import asia.uap.reclaim.model.ClaimForm;
import asia.uap.reclaim.model.ItemReport;
import asia.uap.reclaim.model.ReportType;
import asia.uap.reclaim.model.SessionUser;
import asia.uap.reclaim.util.Db;
import asia.uap.reclaim.util.RuleException;
import asia.uap.reclaim.util.TableParams;
import asia.uap.reclaim.util.Web;
import java.io.IOException;
import java.sql.Connection;
import java.sql.SQLException;
import java.util.List;
import java.util.Map;
import javax.servlet.ServletException;
import javax.servlet.annotation.WebServlet;
import javax.servlet.http.HttpServlet;
import javax.servlet.http.HttpServletRequest;
import javax.servlet.http.HttpServletResponse;

/**
 * The student's side of claims: submit, edit, cancel, list. Staff and admin get 403 here (they decide or read elsewhere).
 * Each change and its activity-log row are saved together (setAutoCommit(false) ... commit), or not at all (rollback).
 */
@WebServlet({"/app/claims/new", "/app/claims/edit", "/app/claims/cancel", "/app/claims/mine"})
public class ClaimServlet extends HttpServlet {

    private static final Map<String, String> SORTS = Map.of("newest", "cl.claim_id", "item", "r.item_name", "status", "cl.status");
    private final ClaimDAO claims = new ClaimDAO();
    private final ItemReportDAO reports = new ItemReportDAO();
    private final ActivityLogDAO log = new ActivityLogDAO();

    @Override
    protected void doGet(HttpServletRequest req, HttpServletResponse resp) throws ServletException, IOException {
        SessionUser me = Web.user(req);
        if (denied(me, resp)) return;
        String path = req.getServletPath();
        if (path.equals("/app/claims/mine")) {
            try (Connection c = Db.connect()) {
                req.setAttribute("pg", claims.search(c, me.getId(), "", "", TableParams.of(req, SORTS, "newest", false)));
            } catch (SQLException e) {
                throw new ServletException(e);
            }
            req.setAttribute("base", TableParams.base(req));
            req.getRequestDispatcher("/WEB-INF/pages/my_claims.jsp").forward(req, resp);
            return;
        }
        if (!path.equals("/app/claims/new") && !path.equals("/app/claims/edit")) {
            resp.sendError(HttpServletResponse.SC_METHOD_NOT_ALLOWED);
            return;
        }
        ItemReport item;
        Claim cl = null;
        try (Connection c = Db.connect()) {
            if (path.equals("/app/claims/new")) {
                item = Web.item(c, req, Web.id(req, "itemId"));
            } else {
                cl = mine(c, me, Web.id(req, "id"));
                item = cl == null ? null : Web.item(c, req, cl.getItemId());
            }
        } catch (SQLException e) {
            throw new ServletException(e);
        }
        if (cl != null && !cl.isPending()) {
            Web.flashError(req, "This claim can no longer be edited.");
            Web.redirect(req, resp, "/app/claims/mine");
            return;
        }
        if (item == null) {
            resp.sendError(HttpServletResponse.SC_NOT_FOUND);
            return;
        }
        showForm(req, resp, item, new ClaimForm(cl == null ? "" : cl.getExplanation()), cl == null ? 0 : cl.getId());
    }

    @Override
    protected void doPost(HttpServletRequest req, HttpServletResponse resp) throws ServletException, IOException {
        SessionUser me = Web.user(req);
        if (denied(me, resp)) return;
        String path = req.getServletPath();
        if (path.endsWith("/cancel")) {
            cancel(req, me, Web.id(req, "id"));
            Web.redirect(req, resp, "/app/claims/mine");
            return;
        }
        boolean isNew = path.endsWith("/new");
        int claimId = isNew ? 0 : Web.id(req, "id");
        int itemId = isNew ? Web.id(req, "itemId") : 0;
        ClaimForm form = new ClaimForm(Web.param(req, "explanation"));
        List<String> errors = form.validate();
        if (errors.isEmpty()) {
            Connection c = null;
            try {
                c = Db.connect();
                c.setAutoCommit(false);   // the claim and its log row are saved together
                if (isNew) {
                    ItemReport item = reports.findForUpdate(c, itemId); // lock: the item cannot become CLAIMED between the check and the insert
                    if (item == null) throw new RuleException("Item not found.");
                    if (item.getReporterId() == me.getId()) throw new RuleException("You cannot claim your own report.");
                    if (item.getType() != ReportType.FOUND) throw new RuleException("Only found items can be claimed.");
                    if (!"OPEN".equals(item.getStatus())) throw new RuleException("This item is no longer open for claims.");
                    int id = claims.insert(c, itemId, me.getId(), form.getExplanation());
                    if (id < 0) throw new RuleException("You already have a claim on this item.");
                    log.insert(c, me.getId(), "CLAIM_CREATED", "CLAIM", id, "item " + item.getItemName());
                } else {
                    // The claimant's own claim only, and only while PENDING: both are in the UPDATE's WHERE.
                    if (claims.updateExplanation(c, claimId, me.getId(), form.getExplanation()) == 0) {
                        throw new RuleException("This claim can no longer be edited.");
                    }
                    log.insert(c, me.getId(), "CLAIM_UPDATED", "CLAIM", claimId, null);
                }
                c.commit();
                Web.flash(req, isNew ? "Claim submitted. Staff will review it." : "Claim updated.");
                Web.redirect(req, resp, "/app/claims/mine");
                return;
            } catch (RuleException e) {
                Db.rollback(c);
                errors = List.of(e.getMessage());
            } catch (SQLException e) {
                Db.rollback(c);
                throw new ServletException(e);
            } finally {
                Db.close(c);
            }
        }
        // Show the form again with the errors.
        ItemReport item;
        try (Connection c = Db.connect()) {
            Claim cl = isNew ? null : mine(c, me, claimId);
            item = Web.item(c, req, isNew ? itemId : cl == null ? 0 : cl.getItemId());
        } catch (SQLException e) {
            throw new ServletException(e);
        }
        if (item == null) { resp.sendError(HttpServletResponse.SC_NOT_FOUND); return; }
        req.setAttribute("errors", errors);
        showForm(req, resp, item, form, claimId);
    }

    /** Cancels (deletes) the student's own PENDING claim, with its log row. */
    private void cancel(HttpServletRequest req, SessionUser me, int id) throws ServletException {
        Connection c = null;
        try {
            c = Db.connect();
            c.setAutoCommit(false);
            Claim cl = claims.findById(c, id);
            if (cl == null || claims.delete(c, id, me.getId()) == 0) throw new RuleException("This claim can no longer be cancelled.");
            log.insert(c, me.getId(), "CLAIM_CANCELLED", "CLAIM", id, "item " + cl.getItemName());
            c.commit();
            Web.flash(req, "Claim cancelled.");
        } catch (RuleException e) {
            Db.rollback(c);
            Web.flashError(req, e.getMessage());
        } catch (SQLException e) {
            Db.rollback(c);
            throw new ServletException(e);
        } finally {
            Db.close(c);
        }
    }

    /** The claim if it is this student's own, else null: another student's explanation is never shown. */
    private Claim mine(Connection c, SessionUser me, int id) throws SQLException {
        Claim cl = claims.findById(c, id);
        return cl != null && cl.getClaimantId() == me.getId() ? cl : null;
    }

    private static boolean denied(SessionUser me, HttpServletResponse resp) throws IOException {
        if (me.isStudent()) return false;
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
