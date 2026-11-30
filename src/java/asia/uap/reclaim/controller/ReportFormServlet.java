package asia.uap.reclaim.controller;

import asia.uap.reclaim.dao.ActivityLogDAO;
import asia.uap.reclaim.dao.ItemReportDAO;
import asia.uap.reclaim.model.ItemReport;
import asia.uap.reclaim.model.ReportForm;
import asia.uap.reclaim.model.SessionUser;
import asia.uap.reclaim.service.SmartMatchService;
import asia.uap.reclaim.util.Db;
import asia.uap.reclaim.util.RuleException;
import asia.uap.reclaim.util.Web;
import java.io.IOException;
import java.sql.Connection;
import java.sql.SQLException;
import java.time.LocalDate;
import java.util.List;
import javax.servlet.ServletException;
import javax.servlet.annotation.WebServlet;
import javax.servlet.http.HttpServlet;
import javax.servlet.http.HttpServletRequest;
import javax.servlet.http.HttpServletResponse;

/** File a new report, or edit your own while it's still OPEN. Admins can't file reports. */
@WebServlet({"/app/reports/new", "/app/reports/edit"})
public class ReportFormServlet extends HttpServlet {

    private final ItemReportDAO reports = new ItemReportDAO();
    private final ActivityLogDAO log = new ActivityLogDAO();

    @Override
    protected void doGet(HttpServletRequest req, HttpServletResponse resp) throws ServletException, IOException {
        SessionUser me = Web.user(req);
        if (me.isAdmin()) {
            resp.sendError(HttpServletResponse.SC_FORBIDDEN);
            return;
        }
        if (!isEdit(req)) {
            // Smart Search's "File it as a report" passes along what the student already typed.
            showForm(req, resp, new ReportForm(req.getParameter("type"), "", "", Web.param(req, "description"), Web.param(req, "location"),
                    Web.param(req, "dateLostFound"), ""), 0);
            return;
        }
        ItemReport item;
        try (Connection c = Db.connect()) {
            item = Web.item(c, req, Web.id(req, "id"));
        } catch (SQLException e) {
            throw new ServletException(e);
        }
        if (item == null || item.getReporterId() != me.getId()) {
            resp.sendError(HttpServletResponse.SC_NOT_FOUND);
            return;
        }
        if (!"OPEN".equals(item.getStatus())) {
            Web.flashError(req, "This report can no longer be edited.");
            Web.redirect(req, resp, "/app/items/view?id=" + item.getId());
            return;
        }
        showForm(req, resp, new ReportForm(item.getType().name(), item.getItemName(), item.getCategory(), item.getDescription(),
                item.getLocation() == null ? "" : item.getLocation(), item.getDateLostFound().toString(), item.getTerm()), item.getId());
    }

    @Override
    protected void doPost(HttpServletRequest req, HttpServletResponse resp) throws ServletException, IOException {
        SessionUser me = Web.user(req);
        if (me.isAdmin()) {
            resp.sendError(HttpServletResponse.SC_FORBIDDEN);
            return;
        }
        ReportForm f = new ReportForm(req.getParameter("type"), Web.param(req, "itemName"), Web.param(req, "category"),
                Web.param(req, "description"), Web.param(req, "location"), Web.param(req, "dateLostFound"), Web.param(req, "term"));
        int id = isEdit(req) ? Web.id(req, "id") : 0;   // 0 means a new report
        boolean isNew = id == 0;
        String location = f.getLocation().isEmpty() ? null : f.getLocation();

        List<String> errors = f.validate();
        if (errors.isEmpty()) {
            Connection c = null;
            try {
                c = Db.connect();
                c.setAutoCommit(false);   // the report and its log row go in together
                // ponytail: check, then insert, so two identical submits at the same moment could both pass. Fixing it needs a unique key over reporter, type, date and name. Add if it matters.
                if (reports.existsDuplicate(c, me.getId(), f.getType(), f.getItemName(), f.getDate(), id)) {
                    throw new RuleException("You already filed this report.");
                }
                if (isNew) {
                    id = reports.insert(c, me.getId(), f.getType(), f.getItemName(), f.getCategory(), f.getDescription(),
                            location, f.getDate(), f.getTerm());
                    log.insert(c, me.getId(), "REPORT_CREATED", "REPORT", id, f.getType() + ": " + f.getItemName());
                } else {
                    // Owner edit, only while OPEN. The rule is in the UPDATE's WHERE, so 0 rows means refused. The type can't change.
                    if (reports.update(c, id, me.getId(), f.getItemName(), f.getCategory(), f.getDescription(), location, f.getDate(), f.getTerm()) == 0) {
                        throw new RuleException("This report can no longer be edited.");
                    }
                    log.insert(c, me.getId(), "REPORT_UPDATED", "REPORT", id, f.getItemName());
                }
                c.commit();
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
        if (!errors.isEmpty()) {
            req.setAttribute("errors", errors);
            showForm(req, resp, f, isNew ? 0 : id);
            return;
        }
        SmartMatchService.submit(id);   // after the commit. Only queues; unchanged text costs no embedding call.
        Web.flash(req, isNew ? "Report filed." : "Report updated.");
        Web.redirect(req, resp, "/app/items/view?id=" + id);
    }

    private static boolean isEdit(HttpServletRequest req) {
        return req.getServletPath().endsWith("/edit");
    }

    private void showForm(HttpServletRequest req, HttpServletResponse resp, ReportForm form, int editId)
            throws ServletException, IOException {
        req.setAttribute("form", form);
        req.setAttribute("editId", editId);
        req.setAttribute("today", LocalDate.now().toString());
        req.setAttribute("defaultTerm", ReportForm.termFor(LocalDate.now()));
        req.getRequestDispatcher("/WEB-INF/pages/report_form.jsp").forward(req, resp);
    }
}
