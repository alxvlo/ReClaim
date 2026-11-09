package asia.uap.reclaim.controller;

import asia.uap.reclaim.dao.ActivityLogDAO;
import asia.uap.reclaim.model.RegisterForm;
import asia.uap.reclaim.model.SessionUser;
import asia.uap.reclaim.model.User;
import asia.uap.reclaim.service.AccountService;
import asia.uap.reclaim.service.ClaimService;
import asia.uap.reclaim.util.Db;
import asia.uap.reclaim.util.RuleException;
import asia.uap.reclaim.util.TableParams;
import asia.uap.reclaim.util.Web;
import java.io.IOException;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import javax.servlet.ServletException;
import javax.servlet.annotation.WebServlet;
import javax.servlet.http.HttpServlet;
import javax.servlet.http.HttpServletRequest;
import javax.servlet.http.HttpServletResponse;

/** Admin portal: accounts (create, edit, suspend), a read-only claims list and the activity log. AuthFilter keeps /admin/* to ADMIN. */
@WebServlet({"/admin/accounts", "/admin/accounts/new", "/admin/accounts/edit", "/admin/accounts/toggle", "/admin/claims", "/admin/logs"})
public class AdminServlet extends HttpServlet {

    private static final List<String> ROLES = List.of("STUDENT", "STAFF", "ADMIN");
    private static final Map<String, String> ACCOUNT_SORTS = Map.of("name", "CONCAT(last_name, ' ', first_name)", "email", "email",
            "role", "role", "status", "is_active", "created", "created_at");
    private static final Map<String, String> CLAIM_SORTS = Map.of("newest", "cl.claim_id", "item", "r.item_name",
            "claimant", "claimant_name", "status", "cl.status");
    private static final Map<String, String> LOG_SORTS = Map.of("time", "l.created_at", "actor", "actor", "action", "l.action",
            "entity", "l.entity_type");
    private static final List<String> ACTIONS = List.of("USER_REGISTERED", "USER_CREATED", "USER_UPDATED", "USER_SUSPENDED",
            "USER_REACTIVATED", "REPORT_CREATED", "REPORT_UPDATED", "REPORT_REMOVED", "REPORT_STATUS_CHANGED", "REPORT_VERIFIED",
            "REPORT_UNVERIFIED", "REPORT_FLAGGED", "REPORT_UNFLAGGED", "CLAIM_CREATED", "CLAIM_UPDATED", "CLAIM_CANCELLED",
            "CLAIM_APPROVED", "CLAIM_REJECTED", "CLAIM_AUTO_REJECTED");

    private final AccountService accounts = new AccountService();
    private final ClaimService claims = new ClaimService();
    private final ActivityLogDAO logs = new ActivityLogDAO();

    @Override
    protected void doGet(HttpServletRequest req, HttpServletResponse resp) throws ServletException, IOException {
        switch (req.getServletPath()) {
            case "/admin/accounts": {
                String q = Web.param(req, "q"), role = Web.param(req, "role"), active = Web.param(req, "active");
                req.setAttribute("pg", accounts.list(q, role, active, TableParams.of(req, ACCOUNT_SORTS, "name", true)));
                req.setAttribute("base", TableParams.base(req, "q", "role", "active"));
                req.setAttribute("q", q);
                req.setAttribute("role", role);
                req.setAttribute("active", active);
                req.setAttribute("roles", ROLES);
                forward(req, resp, "admin_accounts");
                return;
            }
            case "/admin/accounts/new":
                req.setAttribute("roles", ROLES);
                forward(req, resp, "account_form");
                return;
            case "/admin/accounts/edit": {
                User u = accounts.find(Web.id(req, "id"));
                if (u == null) { resp.sendError(HttpServletResponse.SC_NOT_FOUND); return; }
                req.setAttribute("account", u);
                req.setAttribute("roles", ROLES);
                forward(req, resp, "account_form");
                return;
            }
            case "/admin/claims": {
                String q = Web.param(req, "q"), status = Web.param(req, "status");
                req.setAttribute("pg", claims.search(0, status, q, TableParams.of(req, CLAIM_SORTS, "newest", false)));
                req.setAttribute("base", TableParams.base(req, "q", "status"));
                req.setAttribute("q", q);
                req.setAttribute("status", status);
                forward(req, resp, "admin_claims");
                return;
            }
            case "/admin/logs": {
                String q = Web.param(req, "q"), action = Web.param(req, "action"), entity = Web.param(req, "entity");
                req.setAttribute("pg", Db.tx(c -> logs.search(c, q, action, entity, TableParams.of(req, LOG_SORTS, "time", false))));
                req.setAttribute("base", TableParams.base(req, "q", "action", "entity"));
                req.setAttribute("q", q);
                req.setAttribute("action", action);
                req.setAttribute("entity", entity);
                req.setAttribute("actions", ACTIONS);
                forward(req, resp, "admin_logs");
                return;
            }
            default:
                resp.sendError(HttpServletResponse.SC_METHOD_NOT_ALLOWED);
        }
    }

    @Override
    protected void doPost(HttpServletRequest req, HttpServletResponse resp) throws ServletException, IOException {
        SessionUser me = Web.user(req);
        String path = req.getServletPath();
        String role = Web.param(req, "role");
        if (path.equals("/admin/accounts/toggle")) {
            try {
                accounts.toggle(me, Web.id(req, "id"));
                Web.flash(req, "Account updated.");
            } catch (RuleException e) {
                Web.flashError(req, e.getMessage());
            }
            Web.redirect(req, resp, "/admin/accounts");
            return;
        }
        boolean isNew = path.equals("/admin/accounts/new");
        String first = Web.param(req, "firstName"), last = Web.param(req, "lastName");
        List<String> errors = new ArrayList<>();
        RegisterForm form = new RegisterForm(Web.param(req, "email"), first, last, Web.param(req, "password"), Web.param(req, "password"));
        errors.addAll(isNew ? form.validate() : RegisterForm.nameErrors(first, last));
        if (!ROLES.contains(role)) errors.add("Choose a role.");
        if (errors.isEmpty()) {
            try {
                if (isNew) accounts.create(form, role, me);
                else accounts.update(me, Web.id(req, "id"), first, last, role);
                Web.flash(req, isNew ? "Account created." : "Account updated.");
                Web.redirect(req, resp, "/admin/accounts");
                return;
            } catch (RuleException e) {
                errors.add(e.getMessage());
            }
        }
        req.setAttribute("errors", errors);
        req.setAttribute("roles", ROLES);
        req.setAttribute("form", form);
        if (!isNew) req.setAttribute("account", accounts.find(Web.id(req, "id")));
        forward(req, resp, "account_form");
    }

    private void forward(HttpServletRequest req, HttpServletResponse resp, String page) throws ServletException, IOException {
        req.getRequestDispatcher("/WEB-INF/pages/" + page + ".jsp").forward(req, resp);
    }
}
