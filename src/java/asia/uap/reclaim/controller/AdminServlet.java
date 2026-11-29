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
import java.sql.Connection;
import java.sql.SQLException;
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
 * Accounts are never deleted. Each change and its activity-log row are saved together (setAutoCommit(false) ... commit), or not at all.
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
        String page;
        try (Connection c = Db.connect()) {
            switch (req.getServletPath()) {
                case "/admin/accounts": {
                    String q = Web.param(req, "q"), role = Web.param(req, "role"), active = Web.param(req, "active");
                    req.setAttribute("pg", users.search(c, q, role, active, TableParams.of(req, ACCOUNT_SORTS, "name", true)));
                    req.setAttribute("base", TableParams.base(req, "q", "role", "active"));
                    req.setAttribute("q", q);
                    req.setAttribute("role", role);
                    req.setAttribute("active", active);
                    page = "admin_accounts";
                    break;
                }
                case "/admin/accounts/new":
                    page = "account_form";
                    break;
                case "/admin/accounts/edit": {
                    User u = users.findById(c, Web.id(req, "id"));
                    if (u == null) { resp.sendError(HttpServletResponse.SC_NOT_FOUND); return; }
                    req.setAttribute("account", u);
                    page = "account_form";
                    break;
                }
                case "/admin/claims": {
                    String q = Web.param(req, "q"), status = Web.param(req, "status");
                    req.setAttribute("pg", claims.search(c, 0, status, q, TableParams.of(req, CLAIM_SORTS, "newest", false)));
                    req.setAttribute("base", TableParams.base(req, "q", "status"));
                    req.setAttribute("q", q);
                    req.setAttribute("status", status);
                    page = "admin_claims";
                    break;
                }
                case "/admin/logs": {
                    String q = Web.param(req, "q"), action = Web.param(req, "action"), entity = Web.param(req, "entity");
                    req.setAttribute("pg", log.search(c, q, action, entity, TableParams.of(req, LOG_SORTS, "time", false)));
                    req.setAttribute("base", TableParams.base(req, "q", "action", "entity"));
                    req.setAttribute("q", q);
                    req.setAttribute("action", action);
                    req.setAttribute("entity", entity);
                    req.setAttribute("actions", ACTIONS);
                    page = "admin_logs";
                    break;
                }
                default:
                    resp.sendError(HttpServletResponse.SC_METHOD_NOT_ALLOWED);
                    return;
            }
        } catch (SQLException e) {
            throw new ServletException(e);
        }
        req.setAttribute("roles", ROLES);
        req.getRequestDispatcher("/WEB-INF/pages/" + page + ".jsp").forward(req, resp);
    }

    @Override
    protected void doPost(HttpServletRequest req, HttpServletResponse resp) throws ServletException, IOException {
        SessionUser me = Web.user(req);
        String path = req.getServletPath();
        int id = Web.id(req, "id");
        if (path.equals("/admin/accounts/toggle")) {
            toggle(req, me, id);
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
            String hash = isNew ? Passwords.hash(form.getPassword()) : null; // slow by design: done before the connection is taken
            Connection c = null;
            try {
                c = Db.connect();
                c.setAutoCommit(false);   // the account change and its log row are saved together
                if (isNew) {
                    User u = new User(form.getEmail(), form.getFirstName(), form.getLastName(), hash, role);
                    if (!users.insert(c, u)) throw new RuleException("That email is already registered.");
                    log.insert(c, me.getId(), "USER_CREATED", "USER", u.getId(), u.getEmail() + " as " + role);
                } else {
                    User old = users.findById(c, id);
                    if (old == null) throw new RuleException("Account not found.");
                    if (id == me.getId() && !old.getRole().equals(role)) throw new RuleException("You cannot change your own role.");
                    users.update(c, id, first, last, role);
                    log.insert(c, me.getId(), "USER_UPDATED", "USER", id,
                            old.getEmail() + ": " + old.getFullName() + " (" + old.getRole() + ") to " + first + " " + last + " (" + role + ")");
                }
                c.commit();
                Web.flash(req, isNew ? "Account created." : "Account updated.");
                Web.redirect(req, resp, "/admin/accounts");
                return;
            } catch (RuleException e) {
                Db.rollback(c);
                errors.add(e.getMessage());
            } catch (SQLException e) {
                Db.rollback(c);
                throw new ServletException(e);
            } finally {
                Db.close(c);
            }
        }
        // Show the form again with the errors.
        req.setAttribute("errors", errors);
        req.setAttribute("roles", ROLES);
        req.setAttribute("form", form);
        if (!isNew) {
            try (Connection c = Db.connect()) {
                req.setAttribute("account", users.findById(c, id));
            } catch (SQLException e) {
                throw new ServletException(e);
            }
        }
        req.getRequestDispatcher("/WEB-INF/pages/account_form.jsp").forward(req, resp);
    }

    /** Suspends an active account or reactivates a suspended one, with its log row. An admin cannot suspend themselves. */
    private void toggle(HttpServletRequest req, SessionUser me, int id) throws ServletException {
        Connection c = null;
        try {
            if (id == me.getId()) throw new RuleException("You cannot suspend your own account.");
            c = Db.connect();
            c.setAutoCommit(false);
            User u = users.findById(c, id);
            if (u == null) throw new RuleException("Account not found.");
            users.setActive(c, id, !u.isActive());
            log.insert(c, me.getId(), u.isActive() ? "USER_SUSPENDED" : "USER_REACTIVATED", "USER", id, u.getEmail());
            c.commit();
            Web.flash(req, "Account updated.");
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
}
