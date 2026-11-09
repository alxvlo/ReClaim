package asia.uap.reclaim.controller;

import asia.uap.reclaim.model.ItemReport;
import asia.uap.reclaim.model.ReportForm;
import asia.uap.reclaim.model.SessionUser;
import asia.uap.reclaim.service.ReportService;
import asia.uap.reclaim.util.RuleException;
import asia.uap.reclaim.util.Web;
import java.io.IOException;
import java.time.LocalDate;
import java.util.List;
import javax.servlet.ServletException;
import javax.servlet.annotation.WebServlet;
import javax.servlet.http.HttpServlet;
import javax.servlet.http.HttpServletRequest;
import javax.servlet.http.HttpServletResponse;

/** File a new report, or edit your own while it is still OPEN. Administrators cannot file reports. */
@WebServlet({"/app/reports/new", "/app/reports/edit"})
public class ReportFormServlet extends HttpServlet {

    private final ReportService reports = new ReportService();

    @Override
    protected void doGet(HttpServletRequest req, HttpServletResponse resp) throws ServletException, IOException {
        SessionUser me = Web.user(req);
        if (ReportService.isAdmin(me)) {
            resp.sendError(HttpServletResponse.SC_FORBIDDEN);
            return;
        }
        if (!isEdit(req)) {
            // Smart Search's "File it as a report" passes what the student already typed.
            showForm(req, resp, new ReportForm(req.getParameter("type"), "", "", Web.param(req, "description"), Web.param(req, "location"),
                    Web.param(req, "dateLostFound"), ""), 0);
            return;
        }
        ItemReport item = reports.view(me, Web.id(req, "id"));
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
        if (ReportService.isAdmin(me)) {
            resp.sendError(HttpServletResponse.SC_FORBIDDEN);
            return;
        }
        ReportForm form = new ReportForm(req.getParameter("type"), Web.param(req, "itemName"), Web.param(req, "category"),
                Web.param(req, "description"), Web.param(req, "location"), Web.param(req, "dateLostFound"), Web.param(req, "term"));
        int editId = isEdit(req) ? Web.id(req, "id") : 0;

        List<String> errors = form.validate();
        int id = editId;
        if (errors.isEmpty()) {
            try {
                if (editId == 0) id = reports.create(me, form);
                else reports.update(me, editId, form);
            } catch (RuleException e) {
                errors = List.of(e.getMessage());
            }
        }
        if (!errors.isEmpty()) {
            req.setAttribute("errors", errors);
            showForm(req, resp, form, editId);
            return;
        }
        Web.flash(req, editId == 0 ? "Report filed." : "Report updated.");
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
