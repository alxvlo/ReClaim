package asia.uap.reclaim.controller;

import asia.uap.reclaim.dao.ActivityLogDAO;
import asia.uap.reclaim.dao.ClaimDAO;
import asia.uap.reclaim.dao.UserDAO;
import asia.uap.reclaim.model.RegisterForm;
import asia.uap.reclaim.model.SessionUser;
import asia.uap.reclaim.model.User;
import asia.uap.reclaim.util.Db;
import asia.uap.reclaim.util.Passwords;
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

/**
 * Admin portal: accounts (create, edit, suspend), a read-only claims list and the activity log. AuthFilter keeps /admin/* to ADMIN.
 * Accounts are never deleted. Each change and its activity-log row are one transaction (Db.tx).
 */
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

    private final UserDAO users = new UserDAO();
    private final ClaimDAO claims = new ClaimDAO();
    private final ActivityLogDAO log = new ActivityLogDAO();

    @Override
    protected void doGet(HttpServletRequest req, HttpServletResponse resp) throws ServletException, IOException {
        switch (req.getServletPath()) {
            case "/admin/accounts": {
                String q = Web.param(req, "q"), role = Web.param(req, "role"), active = Web.param(req, "active");
                TableParams t = TableParams.of(req, ACCOUNT_SORTS, "name", true);
                req.setAttribute("pg", Db.tx(c -> users.search(c, q, role, active, t)));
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
                int id = Web.id(req, "id");
                User u = Db.tx(c -> users.findById(c, id));
                if (u == null) { resp.sendError(HttpServletResponse.SC_NOT_FOUND); return; }
                req.setAttribute("account", u);
                req.setAttribute("roles", ROLES);
                forward(req, resp, "account_form");
                return;
            }
            case "/admin/claims": {
                String q = Web.param(req, "q"), status = Web.param(req, "status");
                TableParams t = TableParams.of(req, CLAIM_SORTS, "newest", false);
                req.setAttribute("pg", Db.tx(c -> claims.search(c, 0, status, q, t)));
                req.setAttribute("base", TableParams.base(req, "q", "status"));
                req.setAttribute("q", q);
                req.setAttribute("status", status);
                forward(req, resp, "admin_claims");
                return;
            }
            case "/admin/logs": {
                String q = Web.param(req, "q"), action = Web.param(req, "action"), entity = Web.param(req, "entity");
                TableParams t = TableParams.of(req, LOG_SORTS, "time", false);
                req.setAttribute("pg", Db.tx(c -> log.search(c, q, action, entity, t)));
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
        int id = Web.id(req, "id");
        if (path.equals("/admin/accounts/toggle")) {   // suspend an active account or reactivate a suspended one
            try {
                Db.tx(c -> {
                    if (id == me.getId()) throw new RuleException("You cannot suspend your own account.");
                    User u = users.findById(c, id);
                    if (u == null) throw new RuleException("Account not found.");
                    users.setActive(c, id, !u.isActive());
                    log.insert(c, me.getId(), u.isActive() ? "USER_SUSPENDED" : "USER_REACTIVATED", "USER", id, u.getEmail());
                    return null;
                });
                Web.flash(req, "Account updated.");
            } catch (RuleException e) {
                Web.flashError(req, e.getMessage());
            }
            Web.redirect(req, resp, "/admin/accounts");
            return;
        }
        boolean isNew = path.equals("/admin/accounts/new");
        String first = Web.param(req, "firstName"), last = Web.param(req, "lastName"), role = Web.param(req, "role");
        List<String> errors = new ArrayList<>();
        RegisterForm form = new RegisterForm(Web.param(req, "email"), first, last, Web.param(req, "password"), Web.param(req, "password"));
        errors.addAll(isNew ? form.validate() : RegisterForm.nameErrors(first, last));
        if (!ROLES.contains(role)) errors.add("Choose a role.");
        if (errors.isEmpty()) {
            try {
                if (isNew) {
                    String hash = Passwords.hash(form.getPassword()); // slow by design: keep it out of the transaction
                    Db.tx(c -> {
                        User u = new User(form.getEmail(), form.getFirstName(), form.getLastName(), hash, role);
                        if (!users.insert(c, u)) throw new RuleException("That email is already registered.");
                        log.insert(c, me.getId(), "USER_CREATED", "USER", u.getId(), u.getEmail() + " as " + role);
                        return null;
                    });
                } else {
                    Db.tx(c -> {
                        User old = users.findById(c, id);
                        if (old == null) throw new RuleException("Account not found.");
                        if (id == me.getId() && !old.getRole().equals(role)) throw new RuleException("You cannot change your own role.");
                        users.update(c, id, first, last, role);
                        log.insert(c, me.getId(), "USER_UPDATED", "USER", id,
                                old.getEmail() + ": " + old.getFullName() + " (" + old.getRole() + ") to " + first + " " + last + " (" + role + ")");
                        return null;
                    });
                }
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
        if (!isNew) req.setAttribute("account", Db.tx(c -> users.findById(c, id)));
        forward(req, resp, "account_form");
    }

    private void forward(HttpServletRequest req, HttpServletResponse resp, String page) throws ServletException, IOException {
        req.getRequestDispatcher("/WEB-INF/pages/" + page + ".jsp").forward(req, resp);
    }
}
